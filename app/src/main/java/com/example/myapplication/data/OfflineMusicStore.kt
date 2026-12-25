package com.example.myapplication.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.hls.offline.HlsDownloader
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.OkHttpClient
import java.io.File
import java.net.URLEncoder

/**
 * Persistent custom ordering store for Downloaded tracks ("Скачанное").
 *
 * Keeps manual single/group reorder choices across app restarts while placing newly downloaded
 * tracks (absent from the persisted ID list) cleanly at the top, matching "Скачанное"'s
 * newest-first behavior.
 */
class DownloadedTrackOrderStore(private val orderFile: File) {
    private val gson = Gson()
    private val listType = object : TypeToken<List<Long>>() {}.type
    private val lock = Any()

    private val _order = MutableStateFlow(load())
    val order: StateFlow<List<Long>> = _order.asStateFlow()

    /** Returns [tracks] arranged by the saved manual order, with newly downloaded tracks on top. */
    fun applyOrder(tracks: List<FavoriteTrack>): List<FavoriteTrack> =
        TrackReorder.applyOrder(
            items = tracks,
            orderedKeys = _order.value,
            keySelector = FavoriteTrack::id,
            newItemsFirst = true
        )

    /** Persists an explicit ordered list of downloaded track IDs. */
    fun saveOrder(trackIds: List<Long>) {
        val normalized = trackIds.distinct()
        synchronized(lock) {
            if (_order.value == normalized) return
            _order.value = normalized
            writeAtomically(orderFile, gson.toJson(normalized))
        }
    }

    /** Moves a single track inside [currentTracks] and persists the resulting order. */
    fun moveTrack(currentTracks: List<FavoriteTrack>, fromIndex: Int, toIndex: Int): List<FavoriteTrack> {
        val reordered = TrackReorder.moveItem(currentTracks, fromIndex, toIndex)
        if (reordered !== currentTracks && reordered != currentTracks) {
            saveOrder(reordered.map { it.id })
        }
        return reordered
    }

    /** Moves a single or multi-select group of tracks inside [currentTracks] and persists the result. */
    fun moveTrackGroup(
        currentTracks: List<FavoriteTrack>,
        selectedTrackIds: Set<Long>,
        targetIndex: Int,
        anchorIndex: Int? = null
    ): List<FavoriteTrack> {
        val reordered = TrackReorder.moveGroup(
            items = currentTracks,
            selectedKeys = selectedTrackIds,
            targetIndex = targetIndex,
            anchorIndex = anchorIndex,
            keySelector = FavoriteTrack::id
        )
        if (reordered !== currentTracks && reordered != currentTracks) {
            saveOrder(reordered.map { it.id })
        }
        return reordered
    }

    /** Drops [trackId] from persisted custom order (e.g. when a download is deleted). */
    fun removeTrack(trackId: Long) {
        synchronized(lock) {
            val current = _order.value
            if (trackId !in current) return
            val updated = current.filterNot { it == trackId }
            _order.value = updated
            writeAtomically(orderFile, gson.toJson(updated))
        }
    }

    /** Prunes persisted IDs that no longer exist in [existingTrackIds]. */
    fun pruneTo(existingTrackIds: Set<Long>) {
        synchronized(lock) {
            val current = _order.value
            val pruned = current.filter { it in existingTrackIds }
            if (pruned.size == current.size) return
            _order.value = pruned
            writeAtomically(orderFile, gson.toJson(pruned))
        }
    }

    /** Clears any saved custom order so "Скачанное" falls back to natural newest-first order. */
    fun clear() {
        synchronized(lock) {
            _order.value = emptyList()
            runCatching { orderFile.delete() }
        }
    }

    private fun load(): List<Long> {
        if (!orderFile.isFile) return emptyList()
        return runCatching {
            val raw = orderFile.readText(Charsets.UTF_8)
            gson.fromJson<List<Long>>(raw, listType).orEmpty().distinct()
        }.getOrDefault(emptyList())
    }
}

/**
 * Snapshot of the signed-in user's SoundCloud Likes exposed as an album/collection for
 * "На устройстве" ("Лайки SoundCloud").
 */
data class SoundCloudLikesAlbum(
    val userId: String? = null,
    val tracks: List<SoundCloudTrack> = emptyList(),
    val updatedAtMs: Long = 0L
) {
    val count: Int get() = tracks.size
    val isEmpty: Boolean get() = tracks.isEmpty()

    /** Primary cover artwork: highest-res artwork of the newest liked track that has one. */
    val artworkUrl: String?
        get() = tracks.firstNotNullOfOrNull { it.artworkUrl?.takeIf(String::isNotBlank) }
            ?.let { ArtworkUrls.highRes(it) ?: it }

    /** Up to 4 distinct cover URLs for a 2x2 collage card in "На устройстве". */
    val collageArtworkUrls: List<String>
        get() = tracks.mapNotNull { it.artworkUrl?.takeIf(String::isNotBlank) }
            .distinct()
            .take(4)

    /** True if this cached snapshot belongs to [activeUserId] and is within [freshMs]. */
    fun isFreshFor(activeUserId: String, freshMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
        userId == activeUserId && updatedAtMs > 0L && (nowMs - updatedAtMs) in 0L..freshMs

    /** Adapts this snapshot into a [SoundCloudPlaylist] compatible with `openYtSet` and collection screens. */
    fun toSoundCloudPlaylist(title: String = "Лайки SoundCloud"): SoundCloudPlaylist = SoundCloudPlaylist(
        id = SOUNDCLOUD_LIKED_PLAYLIST_ID,
        title = title,
        tracks = tracks,
        trackCount = tracks.size,
        artworkUrl = artworkUrl,
        permalinkUrl = SOUNDCLOUD_LIKED
    )
}

/**
 * Disk-backed cache and paginated loader for the user's SoundCloud Likes ("Лайки SoundCloud").
 * Keeps the last successful snapshot across restarts and falls back to it on transient errors.
 */
class SoundCloudLikesStore(
    private val cacheFile: File,
    private val nowMs: () -> Long = System::currentTimeMillis
) {
    private val gson = Gson()
    private val lock = Any()

    private val _likes = MutableStateFlow(load())
    val likes: StateFlow<SoundCloudLikesAlbum> = _likes.asStateFlow()

    /** Returns the cached snapshot if it belongs to [userId], otherwise an empty snapshot for [userId]. */
    fun snapshotFor(userId: String): SoundCloudLikesAlbum {
        val current = _likes.value
        return if (userId.isNotBlank() && current.userId == userId) {
            current
        } else {
            SoundCloudLikesAlbum(userId = userId.takeIf { it.isNotBlank() })
        }
    }

    /** Saves an explicit list of liked tracks for [userId] (newest first, deduplicated by track id). */
    fun updateFromTracks(userId: String, tracks: List<SoundCloudTrack>): SoundCloudLikesAlbum {
        val snapshot = SoundCloudLikesAlbum(
            userId = userId,
            tracks = tracks.distinctBy { it.id },
            updatedAtMs = nowMs()
        )
        synchronized(lock) {
            _likes.value = snapshot
            writeAtomically(cacheFile, gson.toJson(snapshot))
        }
        return snapshot
    }

    /**
     * Optimistically updates the cached SoundCloud Likes when the user likes or unlikes a track,
     * keeping count and cover artwork immediately in sync without waiting for a full reload.
     */
    fun recordLikeChange(userId: String, track: SoundCloudTrack, liked: Boolean) {
        if (userId.isBlank()) return
        synchronized(lock) {
            val current = _likes.value
            val baseTracks = if (current.userId == userId) current.tracks else emptyList()
            val updatedTracks = if (liked) {
                listOf(track) + baseTracks.filterNot { it.id == track.id }
            } else {
                baseTracks.filterNot { it.id == track.id }
            }
            if (current.userId == userId && updatedTracks == baseTracks) return
            val snapshot = SoundCloudLikesAlbum(
                userId = userId,
                tracks = updatedTracks,
                updatedAtMs = current.updatedAtMs
            )
            _likes.value = snapshot
            writeAtomically(cacheFile, gson.toJson(snapshot))
        }
    }

    /**
     * Fetches all SoundCloud Likes pages for [userId] newest-first and updates the disk cache.
     * On network or API failure, leaves any existing cached snapshot untouched and returns
     * `Result.failure(e)` so the UI can keep rendering cached tracks.
     */
    suspend fun refresh(
        service: SoundCloudService,
        userId: String,
        clientId: String,
        maxPages: Int = DEFAULT_MAX_PAGES,
        pageDelayMs: Long = DEFAULT_PAGE_DELAY_MS,
        playableFilter: (SoundCloudTrack) -> Boolean = { it.kind == "track" && soundCloudPlaysWhole(it) }
    ): Result<SoundCloudLikesAlbum> {
        if (userId.isBlank() || clientId.isBlank()) {
            return Result.failure(IllegalStateException("SoundCloud credentials missing"))
        }
        return try {
            val collected = ArrayList<SoundCloudTrack>()
            val seenIds = HashSet<Long>()
            val seenUrls = HashSet<String>()
            var nextUrl: String? = null
            var pages = 0

            while (pages < maxPages) {
                val response = if (nextUrl == null) {
                    service.getLikedTracks(userId = userId, clientId = clientId, limit = PAGE_LIMIT)
                } else {
                    service.getLikedTracksByUrl(nextUrl)
                }
                pages++

                response.collection.orEmpty().forEach { item ->
                    val track = item.track ?: return@forEach
                    if (playableFilter(track) && seenIds.add(track.id)) {
                        collected += track
                    }
                }

                val rawNextHref = response.nextHref?.takeIf { it.isNotBlank() } ?: break
                val resolvedNext = appendClientIdIfMissing(rawNextHref, clientId)
                if (!seenUrls.add(resolvedNext)) break
                nextUrl = resolvedNext
                if (pageDelayMs > 0L) delay(pageDelayMs)
            }

            Result.success(updateFromTracks(userId, collected))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun clear() {
        synchronized(lock) {
            _likes.value = SoundCloudLikesAlbum()
            runCatching { cacheFile.delete() }
        }
    }

    private fun load(): SoundCloudLikesAlbum {
        if (!cacheFile.isFile) return SoundCloudLikesAlbum()
        return runCatching {
            val decoded = gson.fromJson(cacheFile.readText(Charsets.UTF_8), SoundCloudLikesAlbum::class.java)
            if (decoded == null) {
                SoundCloudLikesAlbum()
            } else {
                decoded.copy(tracks = decoded.tracks.orEmpty().distinctBy { it.id })
            }
        }.getOrDefault(SoundCloudLikesAlbum())
    }

    companion object {
        const val FRESH_MS = PageCache.PLAYLIST_FRESH_MS
        private const val PAGE_LIMIT = 50
        private const val DEFAULT_MAX_PAGES = 40
        private const val DEFAULT_PAGE_DELAY_MS = 200L
    }
}

internal fun appendClientIdIfMissing(rawUrl: String, clientId: String): String {
    if (clientId.isBlank()) return rawUrl
    val query = rawUrl.substringAfter('?', missingDelimiterValue = "")
    val hasClientId = query.isNotEmpty() && query.split('&').any { part ->
        part.substringBefore('=').equals("client_id", ignoreCase = true)
    }
    if (hasClientId) return rawUrl
    val separator = if ('?' in rawUrl) '&' else '?'
    val encoded = URLEncoder.encode(clientId, Charsets.UTF_8.name())
    return "$rawUrl${separator}client_id=$encoded"
}

private fun writeAtomically(target: File, content: String) {
    runCatching {
        target.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }
}

@UnstableApi
class OfflineMusicStore private constructor(context: Context) {
    // Shared with the video cache: one database, one helper holding it open.
    val databaseProvider = StandaloneDatabaseProvider(context)
    private val downloadDirectory = File(context.filesDir, "offline_music").apply { mkdirs() }
    private val artworkDirectory = File(context.filesDir, "offline_art").apply { mkdirs() }
    private val hlsCacheDirectory = File(downloadDirectory, "hls_cache").apply { mkdirs() }
    private val cache = SimpleCache(hlsCacheDirectory, NoOpCacheEvictor(), databaseProvider)
    private val downloadedOrderStore = DownloadedTrackOrderStore(File(downloadDirectory, "downloaded_order.json"))
    private val soundCloudLikesStore = SoundCloudLikesStore(File(downloadDirectory, "soundcloud_likes_cache.json"))

    /** Persisted manual ordering of "Скачанное" track IDs (empty until user reorders). */
    val downloadedTrackOrder: StateFlow<List<Long>> get() = downloadedOrderStore.order

    /** Applies the saved manual ordering onto [tracks], placing newly downloaded tracks on top. */
    fun applyDownloadedOrder(tracks: List<FavoriteTrack>): List<FavoriteTrack> =
        downloadedOrderStore.applyOrder(tracks)

    /** Persists an explicit track ID ordering for "Скачанное". */
    fun saveDownloadedOrder(trackIds: List<Long>) = downloadedOrderStore.saveOrder(trackIds)

    /** Moves a single track inside "Скачанное" and persists the resulting order. */
    fun moveDownloadedTrack(currentTracks: List<FavoriteTrack>, fromIndex: Int, toIndex: Int): List<FavoriteTrack> =
        downloadedOrderStore.moveTrack(currentTracks, fromIndex, toIndex)

    /** Moves a single or multi-select group of tracks inside "Скачанное" and persists the result. */
    fun moveDownloadedTrackGroup(
        currentTracks: List<FavoriteTrack>,
        selectedTrackIds: Set<Long>,
        targetIndex: Int,
        anchorIndex: Int? = null
    ): List<FavoriteTrack> = downloadedOrderStore.moveTrackGroup(currentTracks, selectedTrackIds, targetIndex, anchorIndex)

    /** Removes a deleted track's ID from the persisted "Скачанное" custom order. */
    fun removeFromDownloadedOrder(trackId: Long) = downloadedOrderStore.removeTrack(trackId)

    /** Prunes persisted "Скачанное" order IDs that no longer exist in [existingTrackIds]. */
    fun pruneDownloadedOrder(existingTrackIds: Set<Long>) = downloadedOrderStore.pruneTo(existingTrackIds)

    /** Resets custom "Скачанное" ordering back to default newest-first order. */
    fun clearDownloadedOrder() = downloadedOrderStore.clear()

    /** Cached & refreshed SoundCloud Likes snapshot for the "Лайки SoundCloud" card in "На устройстве". */
    val soundCloudLikes: StateFlow<SoundCloudLikesAlbum> get() = soundCloudLikesStore.likes

    /** Returns the cached SoundCloud Likes snapshot belonging to [userId] (empty if different user). */
    fun soundCloudLikesFor(userId: String): SoundCloudLikesAlbum = soundCloudLikesStore.snapshotFor(userId)

    /** Refreshes SoundCloud Likes from [service] and persists the snapshot; preserves cache on failure. */
    suspend fun refreshSoundCloudLikes(
        service: SoundCloudService,
        userId: String,
        clientId: String,
        maxPages: Int = 40,
        pageDelayMs: Long = 200L
    ): Result<SoundCloudLikesAlbum> = soundCloudLikesStore.refresh(
        service = service,
        userId = userId,
        clientId = clientId,
        maxPages = maxPages,
        pageDelayMs = pageDelayMs
    )

    /** Updates the cached SoundCloud Likes immediately when the user likes or unlikes a track. */
    fun recordSoundCloudLikeChange(userId: String, track: SoundCloudTrack, liked: Boolean) =
        soundCloudLikesStore.recordLikeChange(userId, track, liked)

    /** Clears cached SoundCloud Likes (e.g. on SoundCloud logout or cache clear). */
    fun clearSoundCloudLikesCache() = soundCloudLikesStore.clear()

    // One client for every download: a client of its own per file brought its own connection pool
    // and threads each time, kept alive for minutes after — a hundred of them for a playlist.
    private val http by lazy { OkHttpClient() }

    // What downloads are written through.
    val cacheDataSourceFactory: CacheDataSource.Factory = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context))
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    /**
     * What playback reads through: a file on the phone as it is; a download kept here, without
     * writing anything to it; anything else through the [StreamCache]. Played through the
     * downloads' cache, every track heard from the internet was written into it and never left.
     * Lazy: the stream cache shares this store's database, so it can't be made while this is.
     */
    val playbackDataSourceFactory: androidx.media3.datasource.DataSource.Factory by lazy {
        LocalOrCachedDataSource.Factory(
            cached = CacheDataSource.Factory()
                .setCache(cache)
                .setCacheWriteDataSinkFactory(null)
                .setUpstreamDataSourceFactory(StreamCache.dataSourceFactory(appContext))
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR),
            local = DefaultDataSource.Factory(appContext)
        )
    }
    private val appContext = context.applicationContext

    /**
     * Takes out of the downloads' cache what playback left in it that is surely no download: YouTube
     * tracks (kept as files when downloaded), Yandex's links (so are they), files on the phone
     * copied in. What SoundCloud streamed stays: it can't be told from SoundCloud downloads.
     */
    fun dropStreamedLeftovers() {
        val leftovers = cache.keys.filter { key ->
            key.startsWith("ytmusic:") || key.contains("/get-mp3/") ||
                key.startsWith("file:") || key.startsWith("content:")
        }
        var freed = 0L
        for (key in leftovers) {
            freed += cache.getCachedBytes(key, 0, Long.MAX_VALUE)
            cache.removeResource(key)
        }
        Log.d("OfflineMusicStore", "Dropped ${leftovers.size} streamed leftovers, ${freed / 1024 / 1024} MB")
    }

    fun downloadHls(streamUrl: String, onProgress: (Float) -> Unit = {}) {
        val mediaItem = MediaItem.Builder()
            .setUri(streamUrl)
            .build()

        HlsDownloader(mediaItem, cacheDataSourceFactory)
            .download { _, bytesDownloaded, percentDownloaded ->
                if (percentDownloaded >= 0f) {
                    onProgress(percentDownloaded)
                } else if (bytesDownloaded > 0L) {
                    onProgress(0f)
                }
            }
    }

    fun removeHls(streamUrl: String) {
        val mediaItem = MediaItem.Builder()
            .setUri(streamUrl)
            .build()

        HlsDownloader(mediaItem, cacheDataSourceFactory).remove()
    }

    /** If [youTubeId] is already cached whole in [StreamCache], copies it straight to offline storage. */
    suspend fun copyCachedYouTube(youTubeId: String, trackId: String): String? {
        val cachedKey = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            StreamCache.cachedYouTubeKey(appContext, youTubeId)
        } ?: return null
        return copyFromStreamCache(cachedKey, trackId, StreamCache.extensionForYouTubeKey(cachedKey))
    }

    /** If [spotifyId] is already cached whole in [StreamCache], copies it straight to offline storage. */
    suspend fun copyCachedSpotify(spotifyId: String, trackId: String): String? {
        val cachedKey = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            StreamCache.cachedSpotifyKey(appContext, spotifyId)
        } ?: return null
        return copyFromStreamCache(cachedKey, trackId, StreamCache.extensionForSpotifyKey(cachedKey))
    }

    /**
     * Copies an audio track that is already completely present in [StreamCache] into the offline
     * music folder, finishing in milliseconds without hitting yt-dlp or the network.
     */
    suspend fun copyFromStreamCache(
        cacheKey: String,
        trackId: String,
        extension: String
    ): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val finalFile = File(downloadDirectory, "track_${trackId}.$extension")
        val tempFile = File.createTempFile("track_${trackId}_", ".tmp", downloadDirectory)
        try {
            if (!StreamCache.copyCachedToFile(appContext, cacheKey, tempFile)) return@withContext null
            coroutineContext.ensureActive()
            finalFile.delete()
            if (!tempFile.renameTo(finalFile)) throw java.io.IOException("Could not save cached recording")
            Log.i("OfflineMusicStore", "Copied $cacheKey from StreamCache (${finalFile.length() / 1024} KB)")
            finalFile.absolutePath
        } catch (e: java.io.IOException) {
            Log.w("OfflineMusicStore", "Failed to copy cached track $cacheKey: ${e.message}")
            null
        } finally {
            tempFile.delete()
        }
    }

    /**
     * @param chunked fetch in bounded ranges. YouTube serves a whole file at barely more than
     *   playback speed and a ranged request at full speed, so its audio comes down in pieces.
     * @param expectedLength known byte size if available, letting [RangedDownload] launch all
     *   parallel chunk workers at t=0 without waiting for a single-threaded first chunk.
     */
    suspend fun downloadProgressive(
        url: String,
        trackId: String,
        extension: String = "mp3",
        chunked: Boolean = false,
        userAgent: String? = null,
        expectedLength: Long = -1L,
        onRejected403: (() -> Unit)? = null,
        onProgress: (Float) -> Unit = {}
    ): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val finalFile = File(downloadDirectory, "track_${trackId}.$extension")
        val tempFile = File.createTempFile("track_${trackId}_", ".tmp", downloadDirectory)
        try {
            if (chunked) {
                val headers = if (userAgent == null) emptyMap() else mapOf("User-Agent" to userAgent)
                when (RangedDownload.toFileOutcome(url, headers, tempFile, onProgress, expectedLength)) {
                    RangedDownload.Outcome.OK -> Unit
                    RangedDownload.Outcome.REJECTED_403 -> {
                        onRejected403?.invoke()
                        return@withContext null
                    }
                    RangedDownload.Outcome.FAILED -> return@withContext null
                }
            } else {
                val request = okhttp3.Request.Builder().url(url)
                    .apply { userAgent?.let { header("User-Agent", it) } }.build()
                http.newCall(request).execute().use { response ->
                    if (response.code == 403) {
                        onRejected403?.invoke()
                        return@withContext null
                    }
                    if (response.code != 200) return@withContext null
                    val body = response.body ?: return@withContext null
                    val expected = body.contentLength()
                    var size = 0L
                    tempFile.outputStream().use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                coroutineContext.ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                                size += count
                                if (expected > 0) onProgress((size.toFloat() / expected).coerceIn(0f, 1f))
                            }
                        }
                    }
                    if (size <= 0 || (expected >= 0 && size != expected)) {
                        throw java.io.IOException("Incomplete recording")
                    }
                }
            }
            coroutineContext.ensureActive()
            finalFile.delete()
            if (!tempFile.renameTo(finalFile)) throw java.io.IOException("Could not save recording")
            finalFile.absolutePath
        } catch (e: java.io.IOException) {
            Log.w("OfflineMusicStore", "Failed to download progressive track: ${e.javaClass.simpleName}")
            null
        } finally {
            tempFile.delete()
        }
    }

    /** Where the cached cover for [trackId] lives, whether or not it has been fetched yet. */
    fun artworkFile(trackId: Long): File = File(artworkDirectory, "art_$trackId.jpg")

    /**
     * Saves a track's cover next to its audio so it survives going offline. Android Auto renders
     * browse lists in its own process and fetches artwork itself, so a remote URL leaves the car
     * with blank tiles the moment there is no connection — which is exactly where an offline
     * library gets used.
     *
     * Downscaled to at most [MAX_ARTWORK_PX] on the long edge: the car and the track rows never
     * show it larger, and full-size covers would waste a lot of space across a big library.
     */
    fun downloadArtwork(url: String, trackId: Long): String? {
        val target = artworkFile(trackId)
        if (target.exists() && target.length() > 0L) return target.absolutePath
        return try {
            val client = http
            val request = okhttp3.Request.Builder().url(url).build()
            val bytes = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.bytes() ?: return null
            }
            val decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return null
            val longest = maxOf(decoded.width, decoded.height)
            val scaled = if (longest > MAX_ARTWORK_PX) {
                val ratio = MAX_ARTWORK_PX.toFloat() / longest
                android.graphics.Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }
            val temp = File.createTempFile("art_${trackId}_", ".tmp", artworkDirectory)
            try {
                temp.outputStream().use { out ->
                    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
                }
                if (scaled !== decoded) scaled.recycle()
                decoded.recycle()
                if (temp.length() <= 0L) {
                    return null
                }
                target.delete()
                if (temp.renameTo(target)) target.absolutePath else null
            } finally {
                temp.delete()
            }
        } catch (e: Exception) {
            Log.e("OfflineMusicStore", "Failed to cache artwork for $trackId", e)
            null
        }
    }

    fun removeArtwork(trackId: Long) {
        try {
            val file = artworkFile(trackId)
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            Log.e("OfflineMusicStore", "Failed to remove artwork for $trackId", e)
        }
    }

    fun removeProgressive(localPath: String) {
        try {
            val file = File(localPath)
            if (file.exists()) {
                file.delete()
            }
        } catch (e: Exception) {
            Log.e("OfflineMusicStore", "Failed to remove progressive track", e)
        }
    }

    fun release() {
        cache.release()
    }

    companion object {
        private const val MAX_ARTWORK_PX = 640

        @Volatile
        private var instance: OfflineMusicStore? = null

        fun getInstance(context: Context): OfflineMusicStore =
            instance ?: synchronized(this) {
                instance ?: OfflineMusicStore(context.applicationContext).also { instance = it }
            }
    }
}
