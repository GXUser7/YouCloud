package com.example.myapplication.data

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.util.UnstableApi
import com.example.myapplication.i18n.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference

/**
 * Spotify supplies the catalog. The player resolves a matching complete recording using:
 * 1. Fast-Path 0 (persisted valid / manual mapping across YouTube, Yandex, SoundCloud),
 * 2. Parallel Stage-1 race (spclient ISRC -> Quoted YTM Songs || Yandex Music || YTM Text Songs || SoundCloud),
 * 3. Stage-2 fallback (YTM Album lookup -> YTM Videos -> YTWeb -> SoundCloud -> Fallback query),
 * with strict anti-cover/anti-zero-overlap guards and top-5 selectable alternatives.
 */
internal object SpotifyAudio {
    private const val TAG = "SpotifyAudio"

    data class Stream(
        val url: String,
        val extension: String,
        val userAgent: String? = null,
        val chunked: Boolean = false,
        val cacheKey: String? = null,
        val candidateKey: String = "",
        val expectedDurationMs: Long = 0L,
        val contentLength: Long = -1L,
        val fastPath: Boolean = false
    )

    data class ResolvedVariant(
        val source: String,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val views: Long? = null,
        val matchMode: String = "strict",
        val candidateKey: String = "",
        val isManualOverride: Boolean = false
    )

    private const val CACHE_TTL_MS = 25 * 60_000L
    private const val FAILED_TTL_MS = 10 * 60_000L
    private const val UNMATCHED_TTL_MS = 10 * 60_000L
    private const val VARIANTS_FILE = "spotify_variants.json"

    private class InFlightResolve(
        val deferred: kotlinx.coroutines.CompletableDeferred<Stream>,
        val priority: AtomicReference<YtDlp.Priority>
    ) {
        fun promote(incoming: YtDlp.Priority) {
            while (true) {
                val cur = priority.get()
                if (incoming.ordinal >= cur.ordinal) return
                if (priority.compareAndSet(cur, incoming)) return
            }
        }
    }

    private val cache = android.util.LruCache<String, Pair<Long, Stream>>(128)
    private val failedCandidates = android.util.LruCache<String, MutableMap<String, Long>>(64)
    private val unmatchedCache = android.util.LruCache<String, Long>(64)
    private val inFlight = java.util.concurrent.ConcurrentHashMap<String, InFlightResolve>()
    private val resolvedVariants = java.util.concurrent.ConcurrentHashMap<String, ResolvedVariant>()
    private val candidateOptions = java.util.concurrent.ConcurrentHashMap<String, List<ResolvedVariant>>()
    @Volatile
    private var variantsLoaded = false
    private val gson = com.google.gson.Gson()
    @Volatile
    private var currentYtAuth: YtAuth? = null
    private val ytClient = YouTubeMusicClient { currentYtAuth }
    @Volatile
    private var sharedSettings: SettingsRepository? = null
    private val sharedYandexService by lazy {
        YandexMusicApi.createService { sharedSettings?.yandexTokenValue().orEmpty() }
    }
    private val sharedSoundCloudService by lazy {
        SoundCloudApi.createService(
            oauthTokenProvider = { sharedSettings?.oauthTokenValue().orEmpty() },
            clientIdProvider = { sharedSettings?.clientId?.value.orEmpty() },
            onClientIdRefreshed = { refreshed -> sharedSettings?.saveClientId(refreshed) }
        )
    }
    private val sharedScResolver by lazy { SoundCloudPlaybackResolver(sharedSoundCloudService) }

    /** Drops resolved Spotify audio links, persisted mappings, negative cache, and temporary failure memory. */
    fun clearCache(context: Context? = null) {
        synchronized(cache) { cache.evictAll() }
        synchronized(failedCandidates) { failedCandidates.evictAll() }
        synchronized(unmatchedCache) { unmatchedCache.evictAll() }
        candidateOptions.clear()
        resolvedVariants.clear()
        SpotifyMetaStore.clear(context)
        val appContext = context?.applicationContext ?: return
        kotlin.concurrent.thread(name = "spotify-variant-clear", isDaemon = true) {
            runCatching { java.io.File(appContext.filesDir, VARIANTS_FILE).delete() }
        }
    }

    private fun ensureVariantsLoaded(context: Context?) {
        if (variantsLoaded || context == null) return
        synchronized(resolvedVariants) {
            if (variantsLoaded) return
            variantsLoaded = true
            runCatching {
                val file = java.io.File(context.applicationContext.filesDir, VARIANTS_FILE)
                if (file.exists()) {
                    val type = object : com.google.gson.reflect.TypeToken<Map<String, ResolvedVariant>>() {}.type
                    val map: Map<String, ResolvedVariant>? = gson.fromJson(file.readText(), type)
                    if (map != null) {
                        for ((k, v) in map) {
                            // Never keep legacy auto-picked "popular" junk from older builds on boot.
                            if (v.isManualOverride || v.matchMode != "popular") {
                                resolvedVariants[k] = v
                            }
                        }
                    }
                }
            }
        }
    }

    private fun persistVariantsAsync(context: Context) {
        val appContext = context.applicationContext
        kotlin.concurrent.thread(name = "spotify-variant-save", isDaemon = true) {
            runCatching {
                val snapshot = LinkedHashMap<String, ResolvedVariant>()
                for ((k, v) in resolvedVariants.entries.take(500)) {
                    if (v.isManualOverride || v.matchMode == "strict" || v.matchMode == "isrc") {
                        snapshot[k] = v
                    }
                }
                java.io.File(appContext.filesDir, VARIANTS_FILE).writeText(gson.toJson(snapshot))
            }
        }
    }

    private fun rememberVariant(context: Context, spotifyId: String, variant: ResolvedVariant) {
        ensureVariantsLoaded(context)
        resolvedVariants[spotifyId] = variant
        // Only persist authoritative or manually chosen mappings to disk — never pin loose/popular guesses.
        if (variant.isManualOverride || variant.matchMode == "strict" || variant.matchMode == "isrc") {
            persistVariantsAsync(context)
        }
    }

    private fun rememberCandidateOptions(spotifyId: String, ranked: List<ScoredCandidate>) {
        if (ranked.isEmpty()) return
        val top = ranked
            .filter { it.matchMode != "popular" }
            .ifEmpty { ranked }
            .distinctBy { it.key }
            .take(5)
            .map { cand ->
                ResolvedVariant(
                    source = cand.sourceLabel.ifBlank {
                        when (cand.kind) {
                            SourceKind.YOUTUBE -> "YouTube Music"
                            SourceKind.YANDEX -> tr("Яндекс Музыка")
                            SourceKind.SOUNDCLOUD -> "SoundCloud"
                        }
                    },
                    title = cand.track.title.orEmpty(),
                    artist = cand.track.artistNames.orEmpty(),
                    durationMs = cand.track.duration,
                    views = cand.track.playbackCount,
                    matchMode = cand.matchMode,
                    candidateKey = cand.key
                )
            }
        if (top.isNotEmpty()) candidateOptions[spotifyId] = top
    }

    fun resolvedVariant(context: Context?, spotifyId: String): ResolvedVariant? {
        ensureVariantsLoaded(context)
        return resolvedVariants[spotifyId]
    }

    /** Up to 5 ranked alternative matches collected for [spotifyId], for the source switcher dialog. */
    fun alternativeVariants(spotifyId: String): List<ResolvedVariant> =
        candidateOptions[spotifyId].orEmpty()

    /** Saves a user-chosen audio source override and evicts cached streams so playback reloads it immediately. */
    fun selectManualVariant(context: Context, spotifyId: String, variant: ResolvedVariant) {
        ensureVariantsLoaded(context)
        val chosen = variant.copy(isManualOverride = true)
        resolvedVariants[spotifyId] = chosen
        persistVariantsAsync(context)
        val snapshot = synchronized(cache) { cache.snapshot() }
        for ((k, _) in snapshot) {
            if (k.startsWith("$spotifyId:")) cache.remove(k)
        }
        synchronized(failedCandidates) { failedCandidates.remove(spotifyId) }
        synchronized(unmatchedCache) {
            val uSnap = unmatchedCache.snapshot()
            for ((k, _) in uSnap) {
                if (k.startsWith("$spotifyId:")) unmatchedCache.remove(k)
            }
        }
        Log.i(TAG, "[$spotifyId] Manual source override selected -> ${chosen.candidateKey} (${chosen.source})")
    }

    fun resolvedVariantSummary(context: Context?, spotifyId: String): String {
        val v = resolvedVariant(context, spotifyId) ?: return tr("Вариант ещё подбирается…")
        val sec = (v.durationMs / 1000L).coerceAtLeast(0L)
        val dur = "%d:%02d".format(sec / 60L, sec % 60L)
        val mode = when {
            v.isManualOverride -> " · " + tr("выбрано вручную")
            v.matchMode == "isrc" -> " · " + tr("по ISRC")
            v.matchMode == "popular" -> " · " + tr("популярный вариант YouTube")
            v.matchMode == "loose" -> " · " + tr("свободная длительность")
            else -> ""
        }
        val artistPart = v.artist.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
        return "${v.source}: ${v.title}$artistPart ($dur$mode)"
    }

    fun uri(track: SoundCloudTrack): String? {
        val id = track.spotifyId ?: return null
        return Uri.Builder().scheme("spotify").authority("track").appendPath(id)
            .appendQueryParameter("title", track.title.orEmpty())
            .appendQueryParameter("duration", track.duration.toString())
            .apply {
                (track.artists.orEmpty().ifEmpty { listOfNotNull(track.user) }).mapNotNull { it.username }.take(8)
                    .forEach { appendQueryParameter("artist", it) }
            }
            .build().toString()
    }

    fun fromUri(uri: Uri): SoundCloudTrack? {
        if (uri.scheme != "spotify" || uri.host != "track" || uri.pathSegments.size != 1) return null
        val id = uri.lastPathSegment?.takeIf(String::isSpotifyId) ?: return null
        val ref = SPOTIFY_TRACK + id
        val title = uri.getQueryParameter("title")?.takeIf { it.isNotBlank() && it.length <= 512 } ?: return null
        val duration = uri.getQueryParameter("duration")?.toLongOrNull()?.takeIf { it in 1..86_400_000 } ?: return null
        val artists = uri.getQueryParameters("artist").take(8).filter { it.isNotBlank() && it.length <= 256 }
            .map { SoundCloudUser(username = it) }
        return SoundCloudTrack(spotifyKey(ref), urn = ref, kind = "track", title = title, duration = duration, user = artists.firstOrNull(), artists = artists)
    }

    @UnstableApi
    fun markStreamFailed(spotifyId: String, context: Context? = null, reason: String? = null) {
        val now = android.os.SystemClock.elapsedRealtime()
        val matched = mutableListOf<Stream>()
        val snapshot = synchronized(cache) { cache.snapshot() }
        for ((key, entry) in snapshot) {
            if (key.startsWith("$spotifyId:")) {
                matched += entry.second
                cache.remove(key)
            }
        }
        val failedMap = synchronized(failedCandidates) {
            failedCandidates.get(spotifyId) ?: LinkedHashMap<String, Long>().also { failedCandidates.put(spotifyId, it) }
        }
        for (stream in matched) {
            if (stream.fastPath && stream.candidateKey.startsWith("yt:")) {
                YouTubeStreams.markFastPathRejected()
                YouTubeStreams.invalidate(stream.candidateKey.removePrefix("yt:"))
            } else if (stream.candidateKey.isNotEmpty()) {
                synchronized(failedMap) { failedMap[stream.candidateKey] = now + FAILED_TTL_MS }
            }
            Log.w(TAG, "[$spotifyId] Marked failed ${stream.candidateKey} (${reason ?: "playback error"})")
            val cacheKey = stream.cacheKey
            if (context != null && cacheKey != null) {
                val appContext = context.applicationContext
                kotlin.concurrent.thread(name = "spotify-cache-drop", isDaemon = true) {
                    runCatching { StreamCache.cache(appContext).removeResource(cacheKey) }
                }
            }
        }
    }

    private fun activeFailedKeys(spotifyId: String, now: Long): Set<String> {
        val map = synchronized(failedCandidates) { failedCandidates.get(spotifyId) } ?: return emptySet()
        return synchronized(map) {
            val it = map.entries.iterator()
            while (it.hasNext()) {
                if (it.next().value <= now) it.remove()
            }
            map.keys.toSet()
        }
    }

    internal enum class SourceKind { YOUTUBE, YANDEX, SOUNDCLOUD }

    internal const val TIER_STRICT = 150_000L
    internal const val TIER_LOOSE = 80_000L
    internal const val BONUS_ISRC = 45_000L
    internal const val BONUS_YT_SONG = 26_000L
    internal const val BONUS_YANDEX = 26_000L
    internal const val BONUS_YT_VIDEO = 22_000L
    internal const val BONUS_YT_WEB = 20_000L
    internal const val BONUS_SOUNDCLOUD = 0L
    internal const val BONUS_SC_PRIORITY = 36_000L
    internal const val BONUS_YT_FALLBACK_SONG = 18_000L
    internal const val BONUS_YT_FALLBACK_VIDEO = 15_000L
    internal const val BONUS_YT_FALLBACK_WEB = 14_000L

    private data class ScoredCandidate(
        val key: String,
        val kind: SourceKind,
        val track: SoundCloudTrack,
        val score: Long,
        val officialChannel: Boolean = false,
        val sourceLabel: String = "",
        val matchMode: String = "strict"
    )

    private sealed class RaceSignal {
        data class YandexDone(val strict: List<ScoredCandidate>, val loose: List<ScoredCandidate>, val rawCount: Int) : RaceSignal()
        data class IsrcDone(val hits: List<ScoredCandidate>, val videoIds: Set<String>) : RaceSignal()
        data class YtSongsDone(
            val strict: List<ScoredCandidate>,
            val loose: List<ScoredCandidate>,
            val popular: List<ScoredCandidate>,
            val songIds: Set<Long>,
            val rawCount: Int,
            val firstRaw: SoundCloudTrack?
        ) : RaceSignal()
    }

    suspend fun awaitInFlight(spotifyId: String) {
        val prefix = "$spotifyId:"
        val running = inFlight.entries.firstOrNull { it.key.startsWith(prefix) }?.value ?: return
        runCatching { running.deferred.await() }
    }

    suspend fun resolve(
        context: Context,
        settings: SettingsRepository,
        track: SoundCloudTrack,
        urgent: Boolean,
        priority: YtDlp.Priority = if (urgent) YtDlp.Priority.URGENT else YtDlp.Priority.PREFETCH
    ): Stream {
        val id = track.spotifyId ?: throw unavailable()
        val ytAuth = settings.ytMusicAuth()
        val yandexToken = settings.yandexTokenValue()
        val clientId = settings.clientId.value
        val priorityPref = settings.spotifyAudioPriority.value
        val ytSignedIn = ytAuth != null
        val scConnected = settings.isSoundCloudConnected()
        val yaConnected = yandexToken.isNotBlank()
        val key = "$id:${priorityPref.name}:${ytAuth?.cookie.orEmpty().hashCode()}:$scConnected:$yaConnected"
        val now = android.os.SystemClock.elapsedRealtime()
        cache.get(key)?.takeIf { (expires, _) -> expires > now }?.let {
            Log.d(TAG, "[$id] Cache hit -> ${it.second.candidateKey}")
            return it.second
        }
        synchronized(unmatchedCache) { unmatchedCache.get(key) }?.takeIf { it > now }?.let {
            Log.d(TAG, "[$id] Negative cache hit (Spotify-only)")
            throw exclusiveUnavailable()
        }
        val existing = inFlight[key]
        if (existing != null) {
            existing.promote(priority)
            Log.d(TAG, "[$id] Joining in-flight resolve (priority=$priority)")
            return existing.deferred.await()
        }
        val mine = InFlightResolve(kotlinx.coroutines.CompletableDeferred(), AtomicReference(priority))
        val prev = inFlight.putIfAbsent(key, mine)
        if (prev != null) {
            prev.promote(priority)
            Log.d(TAG, "[$id] Joining in-flight resolve (priority=$priority)")
            return prev.deferred.await()
        }
        try {
            val resolved = resolveInternal(
                context = context,
                settings = settings,
                track = track,
                id = id,
                key = key,
                ytAuth = ytAuth,
                yandexToken = yandexToken,
                clientId = clientId,
                priorityPref = priorityPref,
                ytSignedIn = ytSignedIn,
                scConnected = scConnected,
                yaConnected = yaConnected,
                now = now
            ) {
                mine.priority.get()
            }
            mine.deferred.complete(resolved)
            return resolved
        } catch (t: Throwable) {
            mine.deferred.completeExceptionally(t)
            throw t
        } finally {
            inFlight.remove(key, mine)
        }
    }

    private suspend fun resolveInternal(
        context: Context,
        settings: SettingsRepository,
        track: SoundCloudTrack,
        id: String,
        key: String,
        ytAuth: YtAuth?,
        yandexToken: String,
        clientId: String,
        priorityPref: SpotifyAudioPriority,
        ytSignedIn: Boolean,
        scConnected: Boolean,
        yaConnected: Boolean,
        now: Long,
        priority: () -> YtDlp.Priority
    ): Stream = withContext(Dispatchers.IO) {
        val primaryQuery = spotifyAudioQuery(track).trim()
        if (primaryQuery.isEmpty() || track.duration <= 0) {
            Log.w(TAG, "[$id] Invalid metadata for resolve: query='$primaryQuery' duration=${track.duration}")
            throw unavailable()
        }

        // Anonymous YouTube Music search (`WEB_REMIX` + visitorData) works even when not signed in to Google.
        val preferSoundCloud = priorityPref == SpotifyAudioPriority.SOUNDCLOUD && scConnected

        val startedAt = now
        val artistsText = track.artists.orEmpty().mapNotNull { it.username }
            .ifEmpty { listOfNotNull(track.user?.username) }.joinToString(", ")
        Log.i(
            TAG,
            "[$id] Resolving '${track.title}' by [$artistsText] (${track.duration / 1000}s) priority=${priority()} " +
                "pref=${priorityPref.name} connected={ytAuth=$ytSignedIn, ya=$yaConnected, sc=$scConnected} query='$primaryQuery'"
        )

        ensureVariantsLoaded(context)
        SpotifyMetaStore.ensureLoaded(context)
        val failed = activeFailedKeys(id, now)
        if (failed.isNotEmpty()) Log.d(TAG, "[$id] Skipping failed candidates: $failed")
        var networkError: IOException? = null
        currentYtAuth = ytAuth
        sharedSettings = settings
        val yt = ytClient
        val yandexService = if (yaConnected) sharedYandexService else null
        val soundCloudService = if (scConnected) sharedSoundCloudService else null
        val scResolver = if (scConnected) sharedScResolver else null

        suspend fun <T> tryResolve(source: String, call: suspend () -> T): T? = try {
            call()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.w(TAG, "[$id] $source stream IO error: $e")
            networkError = e
            null
        } catch (e: Exception) {
            Log.w(TAG, "[$id] $source stream error: ${e.javaClass.simpleName}: ${e.message}")
            null
        }

        // Fast-path 0: replay persisted valid or manually chosen mapping across YT / Yandex / SoundCloud.
        val remembered = resolvedVariants[id]
        if (remembered != null &&
            remembered.candidateKey.isNotEmpty() &&
            remembered.candidateKey !in failed &&
            isPlausibleCachedVariant(track, remembered)
        ) {
            val cKey = remembered.candidateKey
            val honor = remembered.isManualOverride
            if (cKey.startsWith("yt:") && (honor || !preferSoundCloud)) {
                val vid = cKey.removePrefix("yt:").takeIf { it.isNotBlank() }
                if (vid != null) {
                    val stream = tryResolve(cKey) {
                        withContext(Dispatchers.IO) { YouTubeStreams.resolve(context, vid, ytAuth, priority = priority) }
                    }
                    if (stream != null) {
                        val extension = if (stream.mimeType?.startsWith("audio/webm") == true) "webm" else "m4a"
                        val itag = Uri.parse(stream.url).getQueryParameter("itag") ?: "0"
                        val cacheKey = "${StreamCache.KEY_PREFIX}spotify:$id:yt_${vid}_$itag"
                        Log.i(TAG, "[$id] Fast-path 0 $cKey (ext=$extension, manual=$honor) in ${android.os.SystemClock.elapsedRealtime() - startedAt} ms")
                        return@withContext remember(
                            key,
                            Stream(
                                url = stream.url,
                                extension = extension,
                                userAgent = stream.userAgent,
                                chunked = true,
                                cacheKey = cacheKey,
                                candidateKey = cKey,
                                expectedDurationMs = remembered.durationMs.takeIf { it > 0L } ?: track.duration,
                                contentLength = stream.contentLength,
                                fastPath = stream.fastPath
                            )
                        )
                    }
                }
            } else if (cKey.startsWith("ya:") && yaConnected && (honor || !preferSoundCloud)) {
                val raw = cKey.removePrefix("ya:").takeIf { it.isNotBlank() }
                if (raw != null) {
                    val url = tryResolve(cKey) { YandexMusicApi.resolveTrackStream(raw, yandexToken) }
                    if (url != null) {
                        val cacheKey = "${StreamCache.KEY_PREFIX}spotify:$id:ya_$raw"
                        Log.i(TAG, "[$id] Fast-path 0 $cKey (manual=$honor) in ${android.os.SystemClock.elapsedRealtime() - startedAt} ms")
                        return@withContext remember(
                            key,
                            Stream(
                                url = url,
                                extension = "mp3",
                                cacheKey = cacheKey,
                                candidateKey = cKey,
                                expectedDurationMs = remembered.durationMs.takeIf { it > 0L } ?: track.duration
                            )
                        )
                    }
                }
            } else if (cKey.startsWith("sc:") && scConnected && soundCloudService != null && scResolver != null && (honor || preferSoundCloud)) {
                val scId = cKey.removePrefix("sc:").toLongOrNull()
                if (scId != null) {
                    val url = tryResolve(cKey) {
                        val scTrack = soundCloudService.getTrack(scId, settings.clientId.value)
                        scResolver.resolve(scTrack, settings.clientId.value, progressiveFirst = true, progressiveOnly = true)
                    }
                    if (url != null) {
                        val cacheKey = "${StreamCache.KEY_PREFIX}spotify:$id:sc_$scId"
                        Log.i(TAG, "[$id] Fast-path 0 $cKey (manual=$honor) in ${android.os.SystemClock.elapsedRealtime() - startedAt} ms")
                        return@withContext remember(
                            key,
                            Stream(
                                url = url,
                                extension = "mp3",
                                cacheKey = cacheKey,
                                candidateKey = cKey,
                                expectedDurationMs = remembered.durationMs.takeIf { it > 0L } ?: track.duration
                            )
                        )
                    }
                }
            }
        }

        val triedKeys = HashSet<String>()
        var ytAttempts = 0
        var ytRejected = 0
        var scAttempts = 0
        var yaAttempts = 0

        suspend fun resolveYouTubeCandidate(cand: ScoredCandidate): Stream? {
            if (cand.key in triedKeys || ytAttempts >= 5 || ytAttempts + ytRejected >= 8) return null
            triedKeys += cand.key
            val vid = cand.track.youTubeVideoId ?: return null
            val stream = tryResolve(cand.key) {
                withContext(Dispatchers.IO) { YouTubeStreams.resolve(context, vid, ytAuth, priority = priority) }
            }
            if (stream == null) {
                ytAttempts++
                Log.w(TAG, "[$id] ${cand.key} returned null stream (score=${cand.score})")
                return null
            }
            val views = stream.viewCount ?: cand.track.playbackCount
            if (cand.matchMode != "isrc" &&
                spotifyYouTubeMetadataRejected(track, cand.officialChannel, stream.category, stream.tags, views)
            ) {
                ytRejected++
                Log.w(TAG, "[$id] Rejected ${cand.key}: category=${stream.category}, views=$views")
                return null
            }
            ytAttempts++
            val extension = if (stream.mimeType?.startsWith("audio/webm") == true) "webm" else "m4a"
            val itag = Uri.parse(stream.url).getQueryParameter("itag") ?: "0"
            val cacheKey = "${StreamCache.KEY_PREFIX}spotify:$id:yt_${vid}_$itag"
            Log.i(
                TAG,
                "[$id] Resolved via ${cand.key} (mode=${cand.matchMode}, score=${cand.score}, ext=$extension) " +
                    "in ${android.os.SystemClock.elapsedRealtime() - startedAt} ms"
            )
            rememberVariant(
                context,
                id,
                ResolvedVariant(
                    source = cand.sourceLabel.ifBlank { "YouTube Music" },
                    title = cand.track.title.orEmpty(),
                    artist = cand.track.artistNames.orEmpty(),
                    durationMs = cand.track.duration,
                    views = views,
                    matchMode = cand.matchMode,
                    candidateKey = cand.key
                )
            )
            return remember(
                key,
                Stream(
                    url = stream.url,
                    extension = extension,
                    userAgent = stream.userAgent,
                    chunked = true,
                    cacheKey = cacheKey,
                    candidateKey = cand.key,
                    expectedDurationMs = cand.track.duration,
                    contentLength = stream.contentLength,
                    fastPath = stream.fastPath
                )
            )
        }

        suspend fun resolveYandexCandidate(cand: ScoredCandidate): Stream? {
            if (!yaConnected || cand.key in triedKeys || yaAttempts >= 3) return null
            triedKeys += cand.key
            yaAttempts++
            val raw = cand.track.urn?.removePrefix("yandex:track:")?.substringBefore(':') ?: return null
            val url = tryResolve(cand.key) { YandexMusicApi.resolveTrackStream(raw, yandexToken) }
            if (url == null) {
                Log.w(TAG, "[$id] ${cand.key} returned null stream (score=${cand.score})")
                return null
            }
            val cacheKey = "${StreamCache.KEY_PREFIX}spotify:$id:ya_$raw"
            Log.i(TAG, "[$id] Resolved via ${cand.key} (score=${cand.score}) in ${android.os.SystemClock.elapsedRealtime() - startedAt} ms")
            rememberVariant(
                context,
                id,
                ResolvedVariant(
                    source = tr("Яндекс Музыка"),
                    title = cand.track.title.orEmpty(),
                    artist = cand.track.artistNames.orEmpty(),
                    durationMs = cand.track.duration,
                    matchMode = cand.matchMode,
                    candidateKey = cand.key
                )
            )
            return remember(
                key,
                Stream(
                    url = url,
                    extension = "mp3",
                    cacheKey = cacheKey,
                    candidateKey = cand.key,
                    expectedDurationMs = cand.track.duration
                )
            )
        }

        suspend fun resolveSoundCloudCandidate(cand: ScoredCandidate): Stream? {
            val resolver = scResolver ?: return null
            if (cand.key in triedKeys || scAttempts >= 3) return null
            triedKeys += cand.key
            scAttempts++
            // spotify:// uses ExoPlayer DefaultMediaSourceFactory (ProgressiveMediaSource), so progressive-only avoids M3U8 parse failure.
            val url = tryResolve(cand.key) {
                resolver.resolve(cand.track, settings.clientId.value, progressiveFirst = true, progressiveOnly = true)
            }
            if (url == null) {
                Log.w(TAG, "[$id] ${cand.key} returned null progressive stream (score=${cand.score})")
                return null
            }
            val cacheKey = "${StreamCache.KEY_PREFIX}spotify:$id:sc_${cand.track.id}"
            Log.i(TAG, "[$id] Resolved via ${cand.key} (score=${cand.score}) in ${android.os.SystemClock.elapsedRealtime() - startedAt} ms")
            rememberVariant(
                context,
                id,
                ResolvedVariant(
                    source = "SoundCloud",
                    title = cand.track.title.orEmpty(),
                    artist = cand.track.artistNames.orEmpty(),
                    durationMs = cand.track.duration,
                    views = cand.track.playbackCount,
                    matchMode = cand.matchMode,
                    candidateKey = cand.key
                )
            )
            return remember(
                key,
                Stream(
                    url = url,
                    extension = "mp3",
                    cacheKey = cacheKey,
                    candidateKey = cand.key,
                    expectedDurationMs = cand.track.duration
                )
            )
        }

        // Pull any already-cached album/explicit/ISRC hint synchronously before starting network race.
        var trackMeta: SpotifyTrackMeta? = SpotifyMetaStore.get(context, id)

        suspend fun searchCandidates(
            query: String,
            label: String,
            tryFastRace: Boolean,
            allowIsrcRace: Boolean
        ): Pair<Stream?, List<ScoredCandidate>> {
            suspend fun <T> safeSearch(source: String, timeoutMs: Long, call: suspend () -> T): T? = try {
                withTimeoutOrNull(timeoutMs) { call() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Log.w(TAG, "[$id] $source search IO error for '$query': $e")
                networkError = e
                null
            } catch (e: Exception) {
                Log.w(TAG, "[$id] $source search failed for '$query': ${e.javaClass.simpleName}: ${e.message}")
                null
            }

            val ytSongBonus = if (preferSoundCloud) BONUS_YT_FALLBACK_SONG else BONUS_YT_SONG
            val ytVideoBonus = if (preferSoundCloud) BONUS_YT_FALLBACK_VIDEO else BONUS_YT_VIDEO
            val ytWebBonus = if (preferSoundCloud) BONUS_YT_FALLBACK_WEB else BONUS_YT_WEB
            val yaBonus = if (preferSoundCloud) BONUS_YT_FALLBACK_SONG else BONUS_YANDEX
            val scBonus = if (preferSoundCloud) BONUS_SC_PRIORITY else BONUS_SOUNDCLOUD

            val strictPool = mutableListOf<ScoredCandidate>()
            val loosePool = mutableListOf<ScoredCandidate>()
            val popularPool = mutableListOf<ScoredCandidate>()

            var scRaw: List<SoundCloudTrack> = emptyList()
            var scPlayable: List<SoundCloudTrack> = emptyList()
            var scProgressive: List<SoundCloudTrack> = emptyList()
            var scMatched = 0
            var scHlsOnlyMatched = 0
            var scConsumed = false
            fun collectSoundCloud(raw: List<SoundCloudTrack>) {
                if (scConsumed) return
                scRaw = raw
                scPlayable = raw.filter(::soundCloudPlaysWhole)
                scProgressive = scPlayable.filter { sc ->
                    sc.media?.transcodings.orEmpty().any { isWholeStream(it) && it.format?.protocol == "progressive" }
                }
                for (scTrack in scPlayable) {
                    val hasProgressive = scTrack in scProgressive
                    val cKey = "sc:${scTrack.id}"
                    if (cKey in failed) continue
                    val score = spotifyMatchScore(track, scTrack, allowArtistMismatch = true, targetMeta = trackMeta)
                    if (score != null) {
                        if (!hasProgressive) {
                            scHlsOnlyMatched++
                            continue
                        }
                        scMatched++
                        strictPool += ScoredCandidate(cKey, SourceKind.SOUNDCLOUD, scTrack, TIER_STRICT + score + scBonus, sourceLabel = "SoundCloud", matchMode = "strict")
                    } else if (hasProgressive) {
                        spotifyLooseDurationMatchScore(track, scTrack, allowArtistMismatch = true, targetMeta = trackMeta)?.let { loose ->
                            loosePool += ScoredCandidate(cKey, SourceKind.SOUNDCLOUD, scTrack, TIER_LOOSE + loose + scBonus, sourceLabel = "SoundCloud", matchMode = "loose")
                        }
                    }
                }
                scConsumed = true
            }

            var received = 0
            var yaDone = yandexService == null
            var isrcDone = !allowIsrcRace
            var ytSongsDone = false
            var yaRawCount = 0
            var ytSongsRawCount = 0
            var ytSongsMatched = 0
            var yaMatched = 0
            var firstYtSongRaw: SoundCloudTrack? = null
            val songIds = HashSet<Long>()
            val isrcVideoIds = HashSet<String>()

            // Dedicated Stage-1 scope: cancelled immediately in `finally` on early win (never blocks on straggler HTTP sockets,
            // and never contains unstarted LAZY jobs that could deadlock a `coroutineScope`).
            val raceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val metaJob = raceScope.async {
                    if (!allowIsrcRace) return@async trackMeta
                    val cur = trackMeta
                    if (cur?.isrc != null) return@async cur
                    val fetched = safeSearch("SpotifyMeta", 1_600L) { SpotifyClient.get(context).fetchTrackMetadata(id) }
                    val merged = fetched ?: cur
                    if (merged != null) trackMeta = merged
                    merged
                }

                val scJob = raceScope.async {
                    if (soundCloudService == null) emptyList()
                    else safeSearch("SoundCloud", 3_500L) {
                        soundCloudService.searchTracks(query, settings.clientId.value, limit = 15).collection
                    }.orEmpty()
                }

                if (preferSoundCloud) {
                    collectSoundCloud(withTimeoutOrNull(4_000L) { scJob.await() }.orEmpty())
                    if (tryFastRace && strictPool.isNotEmpty()) {
                        val topSc = strictPool.sortedByDescending { it.score }
                        rememberCandidateOptions(id, topSc)
                        for (cand in topSc.take(2)) {
                            val fastStream = resolveSoundCloudCandidate(cand)
                            if (fastStream != null) {
                                return fastStream to emptyList()
                            }
                        }
                    }
                }

                val raceChannel = Channel<RaceSignal>(Channel.UNLIMITED)
                var activeRacers = 0

                // Racer A: Yandex Music (~250–450ms, 320kbps/FLAC, strict anti-cover guard).
                if (yandexService != null) {
                    activeRacers++
                    raceScope.launch {
                        val yaStrict = mutableListOf<ScoredCandidate>()
                        val yaLoose = mutableListOf<ScoredCandidate>()
                        var rawSize = 0
                        try {
                            val rawList = safeSearch("Yandex", 3_500L) {
                                yandexService.searchTracks(query).result?.tracks?.results.orEmpty()
                            }.orEmpty()
                            rawSize = rawList.size
                            for (yaTrack in rawList) {
                                if (spotifyYandexTrackRejected(track, yaTrack)) continue
                                val mapped = yaTrack.toSoundCloudTrack()
                                val matchTrack = mapped.copy(title = yaTrack.fullTitle())
                                val rawId = mapped.urn?.removePrefix("yandex:track:")?.substringBefore(':') ?: continue
                                val cKey = "ya:$rawId"
                                if (cKey in failed) continue
                                val score = spotifyMatchScore(
                                    target = track,
                                    candidate = matchTrack,
                                    targetMeta = trackMeta,
                                    candidateAlbum = yaTrack.albums?.firstOrNull()?.title,
                                    isYandex = true
                                )
                                if (score != null) {
                                    yaStrict += ScoredCandidate(cKey, SourceKind.YANDEX, mapped, TIER_STRICT + score + yaBonus, officialChannel = true, sourceLabel = tr("Яндекс Музыка"), matchMode = "strict")
                                } else {
                                    spotifyLooseDurationMatchScore(
                                        target = track,
                                        candidate = matchTrack,
                                        targetMeta = trackMeta,
                                        candidateAlbum = yaTrack.albums?.firstOrNull()?.title,
                                        isYandex = true
                                    )?.let { loose ->
                                        yaLoose += ScoredCandidate(cKey, SourceKind.YANDEX, mapped, TIER_LOOSE + loose + yaBonus, officialChannel = true, sourceLabel = tr("Яндекс Музыка"), matchMode = "loose")
                                    }
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "[$id] Yandex scorer failed: ${e.message}")
                        } finally {
                            raceChannel.trySend(RaceSignal.YandexDone(yaStrict, yaLoose, rawSize))
                        }
                    }
                }

                // Racer B: Quoted ISRC on YouTube Music Songs (100% precision on pre-2024 catalog, 0 hits on 2024+).
                if (allowIsrcRace) {
                    activeRacers++
                    raceScope.launch {
                        val hits = mutableListOf<ScoredCandidate>()
                        val vids = HashSet<String>()
                        try {
                            val meta = withTimeoutOrNull(1_800L) { metaJob.await() }
                            val isrc = meta?.isrc
                            if (isrc != null) {
                                // CRITICAL: always wrap ISRC in double quotes with FILTER_SONGS (unquoted returns junk!).
                                val raw = safeSearch("YTM-ISRC", 3_500L) { yt.searchAudioSongs("\"$isrc\"") }.orEmpty()
                                for (song in raw) {
                                    val vid = song.youTubeVideoId ?: continue
                                    vids += vid
                                    val cKey = "yt:$vid"
                                    if (cKey in failed) continue
                                    // Sanity duration check (|dt| <= 10s) prevents wrong master / radio edits even on ISRC hits.
                                    if (song.duration > 0L && kotlin.math.abs(song.duration - track.duration) <= 10_000L) {
                                        val durBonus = maxOf(0L, 2_000L - kotlin.math.abs(song.duration - track.duration) / 5L)
                                        hits += ScoredCandidate(
                                            key = cKey,
                                            kind = SourceKind.YOUTUBE,
                                            track = song,
                                            score = TIER_STRICT + BONUS_ISRC + 10_000L + durBonus,
                                            officialChannel = true,
                                            sourceLabel = "YouTube Music",
                                            matchMode = "isrc"
                                        )
                                    }
                                }
                                if (hits.isNotEmpty()) {
                                    Log.i(TAG, "[$id] Quoted ISRC '$isrc' matched ${hits.size} YTM Art Track(s)!")
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "[$id] YTM-ISRC scorer failed: ${e.message}")
                        } finally {
                            raceChannel.trySend(RaceSignal.IsrcDone(hits, vids))
                        }
                    }
                }

                // Racer C: YouTube Music text search (FILTER_SONGS).
                activeRacers++
                raceScope.launch {
                    val sStrict = mutableListOf<ScoredCandidate>()
                    val sLoose = mutableListOf<ScoredCandidate>()
                    val sPop = mutableListOf<ScoredCandidate>()
                    val sIds = HashSet<Long>()
                    var rawSize = 0
                    var firstRaw: SoundCloudTrack? = null
                    try {
                        val ytSongsRaw = safeSearch("YTM-Songs", 3_800L) { yt.searchAudioSongs(query) }.orEmpty()
                        rawSize = ytSongsRaw.size
                        firstRaw = ytSongsRaw.firstOrNull()
                        for (song in ytSongsRaw) {
                            sIds += song.id
                            val vid = song.youTubeVideoId ?: continue
                            val cKey = "yt:$vid"
                            if (cKey in failed) continue
                            val official = spotifyHasOfficialChannel(track, song)
                            val score = spotifyMatchScore(track, song, targetMeta = trackMeta)
                            if (score != null) {
                                sStrict += ScoredCandidate(cKey, SourceKind.YOUTUBE, song, TIER_STRICT + score + ytSongBonus, official, "YouTube Music", "strict")
                            } else {
                                val loose = spotifyLooseDurationMatchScore(track, song, targetMeta = trackMeta)
                                if (loose != null) {
                                    sLoose += ScoredCandidate(cKey, SourceKind.YOUTUBE, song, TIER_LOOSE + loose + ytSongBonus, official, "YouTube Music", "loose")
                                } else {
                                    spotifyPopularYouTubeFallbackScore(track, song)?.let { pop ->
                                        sPop += ScoredCandidate(cKey, SourceKind.YOUTUBE, song, pop + 1_000L, official, "YouTube Music", "popular")
                                    }
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "[$id] YTM-Songs scorer failed: ${e.message}")
                    } finally {
                        raceChannel.trySend(RaceSignal.YtSongsDone(sStrict, sLoose, sPop, sIds, rawSize, firstRaw))
                    }
                }

                fun handleSignal(sig: RaceSignal) {
                    received++
                    when (sig) {
                        is RaceSignal.YandexDone -> {
                            yaDone = true
                            yaRawCount = sig.rawCount
                            yaMatched += sig.strict.size
                            strictPool += sig.strict
                            loosePool += sig.loose
                        }
                        is RaceSignal.IsrcDone -> {
                            isrcDone = true
                            isrcVideoIds += sig.videoIds
                            strictPool += sig.hits
                        }
                        is RaceSignal.YtSongsDone -> {
                            ytSongsDone = true
                            ytSongsRawCount = sig.rawCount
                            ytSongsMatched += sig.strict.size
                            firstYtSongRaw = sig.firstRaw
                            songIds += sig.songIds
                            strictPool += sig.strict
                            loosePool += sig.loose
                            popularPool += sig.popular
                        }
                    }
                }

                // Collect fast racers with a hard outer timeout, short-circuiting as soon as an authoritative winner streams!
                val raceDeadlineMs = android.os.SystemClock.elapsedRealtime() + 5_500L
                while (received < activeRacers) {
                    val remaining = (raceDeadlineMs - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(1L)
                    val sig = withTimeoutOrNull(remaining) { raceChannel.receive() } ?: break
                    handleSignal(sig)

                    // At this point SoundCloud (if preferred) has already been tried, so any Stage-1 authoritative win can return immediately!
                    if (tryFastRace) {
                        // 1. Instant Yandex studio win (~300–450ms total, 0 yt-dlp needed!).
                        if (sig is RaceSignal.YandexDone && sig.strict.isNotEmpty()) {
                            val bestYa = sig.strict.maxBy { it.score }
                            rememberCandidateOptions(id, strictPool.sortedByDescending { it.score })
                            val fastStream = resolveYandexCandidate(bestYa)
                            if (fastStream != null) {
                                return fastStream to emptyList()
                            }
                        }

                        // 2. Quoted-ISRC YTM Art Track win: give Yandex up to 150ms if still running, then resolve!
                        if (sig is RaceSignal.IsrcDone && sig.hits.isNotEmpty()) {
                            if (!yaDone && received < activeRacers) {
                                withTimeoutOrNull(150L) { raceChannel.receive() }?.let { handleSignal(it) }
                                val yaBest = strictPool.filter { it.kind == SourceKind.YANDEX && it.key !in triedKeys }.maxByOrNull { it.score }
                                if (yaBest != null) {
                                    rememberCandidateOptions(id, strictPool.sortedByDescending { it.score })
                                    resolveYandexCandidate(yaBest)?.let { fastStream ->
                                        return fastStream to emptyList()
                                    }
                                }
                            }
                            val bestIsrc = sig.hits.maxBy { it.score }
                            rememberCandidateOptions(id, strictPool.sortedByDescending { it.score })
                            val fastStream = resolveYouTubeCandidate(bestIsrc)
                            if (fastStream != null) {
                                return fastStream to emptyList()
                            }
                        }

                        // 3. YTM Text Songs strict win: once Yandex & ISRC finished (or brief 180ms grace), resolve immediately!
                        if (sig is RaceSignal.YtSongsDone && sig.strict.isNotEmpty()) {
                            if ((!yaDone || !isrcDone) && received < activeRacers) {
                                withTimeoutOrNull(180L) {
                                    while ((!yaDone || !isrcDone) && received < activeRacers) {
                                        handleSignal(raceChannel.receive())
                                    }
                                }
                            }
                            val ordered = strictPool
                                .filter { it.key !in triedKeys }
                                .map { cand ->
                                    val vid = cand.track.youTubeVideoId
                                    if (cand.kind == SourceKind.YOUTUBE && vid != null && vid in isrcVideoIds && cand.matchMode != "isrc") {
                                        cand.copy(score = cand.score + 4_000L)
                                    } else cand
                                }
                                .sortedByDescending { it.score }
                            rememberCandidateOptions(id, ordered)
                            for (cand in ordered.take(2)) {
                                val fastStream = when (cand.kind) {
                                    SourceKind.YANDEX -> resolveYandexCandidate(cand)
                                    SourceKind.YOUTUBE -> resolveYouTubeCandidate(cand)
                                    SourceKind.SOUNDCLOUD -> resolveSoundCloudCandidate(cand)
                                }
                                if (fastStream != null) {
                                    return fastStream to emptyList()
                                }
                            }
                        }
                    }
                }

                if (!scConsumed) {
                    collectSoundCloud(withTimeoutOrNull(1_500L) { scJob.await() }.orEmpty())
                }
            } finally {
                raceScope.cancel()
            }

            // Stage 2 (Fallback only): ONLY runs if Stage 1 yielded no playable strict candidate.
            // Every async job launched here is eagerly started and awaited inside a bounded timeout.
            var ytMatched = ytSongsMatched
            var ytAlbumTracks: List<SoundCloudTrack> = emptyList()
            var ytVideosRaw: List<SoundCloudTrack> = emptyList()
            var ytWebTracks: List<SoundCloudTrack> = emptyList()
            val needStage2 = strictPool.none { it.key !in triedKeys }
            if (needStage2) {
                val stage2 = withTimeoutOrNull(5_500L) {
                    coroutineScope {
                        val albumName = trackMeta?.album?.takeIf { it.isNotBlank() }
                        val albumJob = if (albumName != null) {
                            val leadArtist = track.artists?.firstOrNull()?.username ?: track.user?.username
                            val albumQuery = listOfNotNull(albumName, leadArtist).joinToString(" ")
                            async { safeSearch("YTM-Album", 3_500L) { yt.searchAlbumTracks(albumQuery) }.orEmpty() }
                        } else null
                        val videosJob = async { safeSearch("YTM-Videos", 4_000L) { yt.searchAudioVideos(query) }.orEmpty() }
                        val webJob = async {
                            safeSearch("YTWeb", 4_000L) { YouTubeWeb.search(query, ytAuth).tracks }
                                .orEmpty()
                                .filter { it.youTubeVideoId != null && it.liveVideoId == null && it.duration > 0 }
                        }
                        Triple(
                            albumJob?.await().orEmpty(),
                            videosJob.await().filterNot { it.id in songIds },
                            webJob.await()
                        )
                    }
                }
                if (stage2 != null) {
                    ytAlbumTracks = stage2.first
                    ytVideosRaw = stage2.second
                    ytWebTracks = stage2.third
                }
            }

            for (albumSong in ytAlbumTracks) {
                val vid = albumSong.youTubeVideoId ?: continue
                if (albumSong.id in songIds) continue
                val cKey = "yt:$vid"
                if (cKey in failed) continue
                val official = spotifyHasOfficialChannel(track, albumSong)
                val score = spotifyMatchScore(track, albumSong, targetMeta = trackMeta, candidateAlbum = trackMeta?.album)
                if (score != null) {
                    ytMatched++
                    strictPool += ScoredCandidate(cKey, SourceKind.YOUTUBE, albumSong, TIER_STRICT + score + ytSongBonus, official, "YouTube Music", "strict")
                }
            }

            for (video in ytVideosRaw) {
                val vid = video.youTubeVideoId ?: continue
                val cKey = "yt:$vid"
                if (cKey in failed) continue
                val official = spotifyHasOfficialChannel(track, video)
                val score = spotifyMatchScore(track, video, targetMeta = trackMeta)
                if (score != null) {
                    ytMatched++
                    strictPool += ScoredCandidate(cKey, SourceKind.YOUTUBE, video, TIER_STRICT + score + ytVideoBonus, official, "YouTube Music", "strict")
                } else {
                    val loose = spotifyLooseDurationMatchScore(track, video, targetMeta = trackMeta)
                    if (loose != null) {
                        loosePool += ScoredCandidate(cKey, SourceKind.YOUTUBE, video, TIER_LOOSE + loose + ytVideoBonus, official, "YouTube Music", "loose")
                    } else {
                        spotifyPopularYouTubeFallbackScore(track, video)?.let { pop ->
                            popularPool += ScoredCandidate(cKey, SourceKind.YOUTUBE, video, pop, official, "YouTube", "popular")
                        }
                    }
                }
            }

            for (webTrack in ytWebTracks) {
                val vid = webTrack.youTubeVideoId ?: continue
                val cKey = "yt:$vid"
                if (cKey in failed) continue
                val official = spotifyHasOfficialChannel(track, webTrack)
                val score = spotifyMatchScore(track, webTrack, targetMeta = trackMeta)
                if (score != null) {
                    if (ytSongsMatched == 0) {
                        ytMatched++
                        strictPool += ScoredCandidate(cKey, SourceKind.YOUTUBE, webTrack, TIER_STRICT + score + ytWebBonus, official, "YouTube", "strict")
                    } else {
                        loosePool += ScoredCandidate(cKey, SourceKind.YOUTUBE, webTrack, TIER_LOOSE + score + ytWebBonus, official, "YouTube", "strict")
                    }
                } else {
                    val loose = spotifyLooseDurationMatchScore(track, webTrack, targetMeta = trackMeta)
                    if (loose != null) {
                        loosePool += ScoredCandidate(cKey, SourceKind.YOUTUBE, webTrack, TIER_LOOSE + loose + ytWebBonus, official, "YouTube", "loose")
                    } else {
                        spotifyPopularYouTubeFallbackScore(track, webTrack)?.let { pop ->
                            popularPool += ScoredCandidate(cKey, SourceKind.YOUTUBE, webTrack, pop, official, "YouTube", "popular")
                        }
                    }
                }
            }

            val combined = buildList {
                addAll(strictPool.sortedByDescending { it.score })
                addAll(loosePool.sortedByDescending { it.score })
                addAll(popularPool.sortedByDescending { it.score })
            }.distinctBy { it.key }

            Log.i(
                TAG,
                "[$id] Search($label) isrc=${trackMeta?.isrc ?: "-"} raw={ytmS=$ytSongsRawCount, ytmA=${ytAlbumTracks.size}, ytmV=${ytVideosRaw.size}, ytw=${ytWebTracks.size}, ya=$yaRawCount, sc=${scRaw.size}/${scProgressive.size}prog} " +
                    "matched={yt=$ytMatched, ya=$yaMatched, sc=$scMatched, scHlsOnly=$scHlsOnlyMatched, loose=${loosePool.size}, popular=${popularPool.size}}"
            )
            if (strictPool.isEmpty()) {
                val sampleRejects = buildList {
                    firstYtSongRaw?.let { add("ytmS:${spotifyMatchRejectReason(track, it)}") }
                    ytVideosRaw.firstOrNull()?.let { add("ytmV:${spotifyMatchRejectReason(track, it)}") }
                    scPlayable.firstOrNull()?.let { add("sc:${spotifyMatchRejectReason(track, it, allowArtistMismatch = true)}") }
                }
                if (sampleRejects.isNotEmpty()) {
                    Log.i(TAG, "[$id] Sample rejects($label): ${sampleRejects.joinToString(" | ")}")
                }
            }
            return null to combined
        }

        val (fastStream, primaryRanked) = searchCandidates(primaryQuery, "primary", tryFastRace = true, allowIsrcRace = true)
        if (fastStream != null) return@withContext fastStream
        var ranked = primaryRanked
        val hasPrimaryStrictOrLoose = ranked.any { it.matchMode != "popular" && it.key !in triedKeys }
        if (!hasPrimaryStrictOrLoose) {
            // Optional free Deezer ISRC fallback if spclient didn't yield an ISRC and primary search missed!
            if (trackMeta?.isrc == null) {
                val leadArtist = track.artists?.firstOrNull()?.username ?: track.user?.username.orEmpty()
                val deezerIsrc = withTimeoutOrNull(2_000L) {
                    SpotifyClient.get(context).fetchDeezerIsrcFallback(leadArtist, track.title.orEmpty(), track.duration)
                }
                if (deezerIsrc != null) {
                    val updatedMeta = (trackMeta ?: SpotifyTrackMeta()).copy(isrc = deezerIsrc)
                    trackMeta = updatedMeta
                    SpotifyMetaStore.put(context, id, updatedMeta)
                    val isrcSongs = withTimeoutOrNull(3_000L) { yt.searchAudioSongs("\"$deezerIsrc\"") }.orEmpty()
                    val isrcHits = isrcSongs.mapNotNull { song ->
                        val vid = song.youTubeVideoId ?: return@mapNotNull null
                        val cKey = "yt:$vid"
                        if (cKey in failed || song.duration <= 0L || kotlin.math.abs(song.duration - track.duration) > 10_000L) null
                        else ScoredCandidate(cKey, SourceKind.YOUTUBE, song, TIER_STRICT + BONUS_ISRC + 10_000L, true, "YouTube Music", "isrc")
                    }
                    if (isrcHits.isNotEmpty()) {
                        ranked = (isrcHits + ranked).distinctBy { it.key }
                    }
                }
            }
            if (ranked.none { it.matchMode != "popular" && it.key !in triedKeys }) {
                spotifyAudioFallbackQuery(track)?.let { fallbackQuery ->
                    val (fallbackFast, fallbackRanked) = searchCandidates(fallbackQuery, "fallback", tryFastRace = true, allowIsrcRace = false)
                    if (fallbackFast != null) return@withContext fallbackFast
                    if (fallbackRanked.isNotEmpty()) {
                        val fallbackStrictOrLoose = fallbackRanked.filter { it.matchMode != "popular" }
                        val fallbackPopular = fallbackRanked.filter { it.matchMode == "popular" }
                        ranked = (fallbackStrictOrLoose + ranked + fallbackPopular).distinctBy { it.key }
                    }
                }
            }
        }

        rememberCandidateOptions(id, ranked)

        for (cand in ranked) {
            if (cand.key in triedKeys) continue
            when (cand.kind) {
                SourceKind.YOUTUBE -> resolveYouTubeCandidate(cand)?.let { return@withContext it }
                SourceKind.YANDEX -> resolveYandexCandidate(cand)?.let { return@withContext it }
                SourceKind.SOUNDCLOUD -> resolveSoundCloudCandidate(cand)?.let { return@withContext it }
            }
        }

        val error = networkError
        Log.w(
            TAG,
            "[$id] FAILED to resolve '${track.title}' (candidates=${ranked.size}, netErr=${error != null}) " +
                "in ${android.os.SystemClock.elapsedRealtime() - startedAt} ms"
        )
        if (error != null) throw IOException(tr("Не удалось найти источник звука для трека Spotify."), error)
        if (ranked.isEmpty()) {
            synchronized(unmatchedCache) { unmatchedCache.put(key, android.os.SystemClock.elapsedRealtime() + UNMATCHED_TTL_MS) }
            throw exclusiveUnavailable()
        }
        throw unavailable()
    }

    private fun latestCachedStream(spotifyId: String): Stream? {
        val now = android.os.SystemClock.elapsedRealtime()
        val prefix = "$spotifyId:"
        val snapshot = synchronized(cache) { cache.snapshot() }
        return snapshot.entries
            .filter { (key, entry) -> key.startsWith(prefix) && entry.first > now }
            .maxByOrNull { (_, entry) -> entry.first }
            ?.value?.second
    }

    fun cachedMimeType(spotifyId: String): String? = when (latestCachedStream(spotifyId)?.extension?.lowercase()) {
        "webm" -> "audio/webm"
        "m4a", "mp4", "aac" -> "audio/mp4"
        "mp3" -> "audio/mpeg"
        else -> null
    }

    fun cachedYouTubeVideoId(spotifyId: String): String? =
        (latestCachedStream(spotifyId)?.candidateKey ?: resolvedVariants[spotifyId]?.candidateKey)
            ?.takeIf { it.startsWith("yt:") }?.removePrefix("yt:")?.takeIf { it.isNotBlank() }

    fun cachedYandexTrackId(spotifyId: String): String? =
        (latestCachedStream(spotifyId)?.candidateKey ?: resolvedVariants[spotifyId]?.candidateKey)
            ?.takeIf { it.startsWith("ya:") }?.removePrefix("ya:")?.takeIf { it.isNotBlank() }

    fun cachedSoundCloudTrackId(spotifyId: String): Long? =
        (latestCachedStream(spotifyId)?.candidateKey ?: resolvedVariants[spotifyId]?.candidateKey)
            ?.takeIf { it.startsWith("sc:") }?.removePrefix("sc:")?.toLongOrNull()

    fun cachedDirectStreamUrl(spotifyId: String): String? {
        val stream = latestCachedStream(spotifyId) ?: return null
        if (!stream.url.startsWith("https://")) return null
        return if (stream.candidateKey.startsWith("ya:") || stream.candidateKey.startsWith("sc:")) stream.url else null
    }

    private fun remember(key: String, stream: Stream): Stream {
        cache.put(key, (android.os.SystemClock.elapsedRealtime() + CACHE_TTL_MS) to stream)
        return stream
    }

    private fun unavailable() = TrackUnavailableException(tr("Не удалось найти источник звука для трека Spotify."))
    private fun exclusiveUnavailable() = TrackUnavailableException(tr("Трек доступен только в Spotify — совпадений в других сервисах не найдено"))
}
