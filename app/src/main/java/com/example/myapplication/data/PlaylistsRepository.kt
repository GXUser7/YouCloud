package com.example.myapplication.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

data class Playlist(
    val id: String,
    val name: String,
    val tracks: List<FavoriteTrack> = emptyList(),
    val artworkUrl: String? = null,
    // Set when this playlist is a liked album or set: the source's key (see [sourceKey]), so the
    // heart on the album finds this copy again instead of saving a second one. Null for playlists
    // made by hand — and for every entry saved before albums could be liked, since Gson leaves
    // missing fields null whatever the default says.
    // Cleared automatically when a foreign track is added, converting the album into a regular
    // editable playlist so sharing no longer sends the original album link.
    val sourceKey: String? = null,
    val artist: String? = null,
    // Track IDs that belonged to the original saved album/set. Nullable because Gson bypasses
    // Kotlin constructors when decoding legacy persisted JSON saved before this field existed.
    val originalTrackIds: List<Long>? = null,
    // True once the user manually reordered or removed tracks, so background album hydration
    // ([PlaylistsRepository.mergeTracks]) preserves their edits instead of overwriting them.
    val tracksEdited: Boolean = false
) {
    val isLikedAlbum: Boolean get() = sourceKey != null

    /** Both regular playlists and saved albums in the library are editable. */
    val isEditable: Boolean get() = true

    /**
     * Original track IDs for a saved album; falls back to current track IDs for legacy JSON
     * persisted before [originalTrackIds] existed. Empty for regular playlists.
     */
    val effectiveOriginalTrackIds: Set<Long>
        get() = when {
            sourceKey == null -> emptySet()
            originalTrackIds != null -> originalTrackIds.toSet()
            else -> tracks.orEmpty().mapTo(HashSet()) { it.id }
        }

    /** True when [trackId] is not part of the original saved album. Always false for regular playlists. */
    fun isForeignTrack(trackId: Long): Boolean =
        sourceKey != null && trackId !in effectiveOriginalTrackIds

    /** True if a saved album currently contains any track outside its original track list. */
    val hasForeignTracks: Boolean
        get() {
            if (sourceKey == null) return false
            val originals = originalTrackIds?.toSet() ?: return false
            return tracks.orEmpty().any { it.id !in originals }
        }

    /**
     * True while this entry is still a saved album with no foreign tracks added, so sharing
     * should send the original service album link.
     */
    val canShareOriginalAlbumLink: Boolean
        get() = sourceKey != null && !hasForeignTracks

    /** Tracks saved on the device through this playlist (not through "Скачанное"). */
    val downloadedCount: Int get() = tracks.orEmpty().count { it.downloadState == DownloadState.DOWNLOADED }
}

/** Result of adding one or more tracks to a playlist or saved album. */
data class AddTracksResult(
    val addedCount: Int,
    val convertedAlbumToPlaylist: Boolean
)

/**
 * Stable key of an album or set, used to recognise it once liked. Yandex albums carry
 * "yandex:album:<id>" as their permalink; SoundCloud sets their web URL.
 */
fun SoundCloudPlaylist.sourceKey(): String =
    permalinkUrl?.takeIf { it.isNotBlank() } ?: "soundcloud:set:$id"

internal interface PlaylistStorage {
    fun readJson(): String?
    fun writeJson(json: String)
}

class PlaylistsRepository internal constructor(
    private val filesDir: File,
    private val storage: PlaylistStorage
) {
    constructor(context: Context) : this(
        filesDir = context.filesDir,
        storage = object : PlaylistStorage {
            private val preferences = context.getSharedPreferences("playlists_store", Context.MODE_PRIVATE)
            override fun readJson(): String? = preferences.getString("playlists", null)
            override fun writeJson(json: String) {
                preferences.edit().putString("playlists", json).apply()
            }
        }
    )

    private val gson = Gson()
    private val listType = object : TypeToken<List<Playlist>>() {}.type
    private val lock = Any()

    private val _playlists = MutableStateFlow(load())
    val playlists = _playlists.asStateFlow()

    fun createPlaylist(name: String): Playlist = synchronized(lock) {
        val newPlaylist = Playlist(
            id = UUID.randomUUID().toString(),
            name = name
        )
        updateLocked(_playlists.value + newPlaylist)
        newPlaylist
    }

    fun get(playlistId: String): Playlist? = _playlists.value.firstOrNull { it.id == playlistId }

    fun findBySource(sourceKey: String): Playlist? =
        _playlists.value.firstOrNull { it.sourceKey == sourceKey }

    /**
     * Saves a liked album. It goes to the front of the list, so the library shows it right after
     * "Скачанное", newest first.
     */
    fun createFromSource(
        sourceKey: String,
        name: String,
        artist: String?,
        artworkUrl: String?,
        tracks: List<FavoriteTrack>
    ): Playlist = synchronized(lock) {
        findBySource(sourceKey)?.let { return it }
        val distinctTracks = tracks.distinctBy { it.id }
        val playlist = Playlist(
            id = UUID.randomUUID().toString(),
            name = name,
            tracks = distinctTracks,
            artworkUrl = artworkUrl ?: distinctTracks.firstNotNullOfOrNull { it.artworkUrl },
            sourceKey = sourceKey,
            artist = artist,
            originalTrackIds = distinctTracks.map { it.id },
            tracksEdited = false
        )
        updateLocked(listOf(playlist) + _playlists.value)
        playlist
    }

    /**
     * Replaces a liked album's track list with a fresher one (the full list arrives after the
     * first few tracks) while keeping what was already downloaded for each track. If the user has
     * already reordered or removed tracks in this saved album, their edits are preserved and only
     * newly loaded original tracks (not previously known) are appended.
     */
    fun mergeTracks(playlistId: String, fresh: List<FavoriteTrack>) = mutate { current ->
        current.map { playlist ->
            if (playlist.id != playlistId) return@map playlist
            val distinctFresh = fresh.distinctBy { it.id }
            val saved = playlist.tracks.associateBy { it.id }
            val freshById = distinctFresh.associateBy { it.id }
            val previousOriginals = playlist.effectiveOriginalTrackIds
            val expandedOriginals = if (playlist.sourceKey != null) {
                (playlist.originalTrackIds ?: playlist.tracks.map { it.id })
                    .plus(distinctFresh.map { it.id })
                    .distinct()
            } else {
                null
            }
            val merged = if (!playlist.tracksEdited) {
                distinctFresh.map { track ->
                    val old = saved[track.id] ?: return@map track
                    track.copy(
                        downloadState = old.downloadState,
                        streamUrl = old.streamUrl,
                        localArtworkPath = old.localArtworkPath
                    )
                }
            } else {
                val updatedExisting = playlist.tracks.map { old ->
                    val incoming = freshById[old.id] ?: return@map old
                    incoming.copy(
                        downloadState = old.downloadState,
                        streamUrl = old.streamUrl,
                        localArtworkPath = old.localArtworkPath
                    )
                }
                val unloadedOriginals = distinctFresh.filter {
                    it.id !in saved && it.id !in previousOriginals
                }
                updatedExisting + unloadedOriginals
            }
            if (merged == playlist.tracks && expandedOriginals == playlist.originalTrackIds) {
                playlist
            } else {
                playlist.copy(
                    tracks = merged,
                    originalTrackIds = expandedOriginals
                )
            }
        }
    }

    /**
     * Renames a regular playlist or saved album. Renaming a saved album preserves its original
     * album provenance ([Playlist.sourceKey]) and share link.
     */
    fun renamePlaylist(playlistId: String, newName: String): Boolean {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return false
        var found = false
        mutate { current ->
            current.map { playlist ->
                if (playlist.id == playlistId) {
                    found = true
                    if (playlist.name == cleaned) playlist else playlist.copy(name = cleaned)
                } else {
                    playlist
                }
            }
        }
        return found
    }

    /** Download bookkeeping for one track of one playlist; "Скачанное" is not touched. */
    fun updateTrackDownload(
        playlistId: String,
        trackId: Long,
        state: DownloadState,
        streamUrl: String? = null,
        localArtworkPath: String? = null
    ) = mutate { current ->
        current.map { playlist ->
            if (playlist.id != playlistId) return@map playlist
            playlist.copy(tracks = playlist.tracks.map { track ->
                if (track.id != trackId) {
                    track
                } else {
                    track.copy(
                        downloadState = state,
                        streamUrl = if (state == DownloadState.DOWNLOADED) streamUrl else null,
                        localArtworkPath = localArtworkPath ?: track.localArtworkPath
                    )
                }
            })
        }
    }

    /** Updates cached local artwork for a track in a playlist without touching its download state. */
    fun updateTrackArtwork(playlistId: String, trackId: Long, localArtworkPath: String?) = mutate { current ->
        current.map { playlist ->
            if (playlist.id != playlistId) return@map playlist
            playlist.copy(tracks = playlist.tracks.map { track ->
                if (track.id != trackId) track else track.copy(localArtworkPath = localArtworkPath)
            })
        }
    }

    /** A copy of [trackId] saved through any playlist, for playing it offline from anywhere. */
    fun downloadedStreamUrl(trackId: Long): String? =
        _playlists.value.firstNotNullOfOrNull { playlist ->
            playlist.tracks.firstOrNull {
                it.id == trackId && it.downloadState == DownloadState.DOWNLOADED && !it.streamUrl.isNullOrBlank()
            }?.streamUrl
        }

    /** Whether any playlist other than [exceptPlaylistId] still plays from [streamUrl]. */
    fun usesStream(streamUrl: String, exceptPlaylistId: String? = null): Boolean =
        _playlists.value.any { playlist ->
            playlist.id != exceptPlaylistId && playlist.tracks.any { it.streamUrl == streamUrl }
        }

    fun deletePlaylist(playlistId: String) = mutate { current ->
        current.filterNot { it.id == playlistId }
    }

    /**
     * Checks whether adding [tracks] to [playlistId] would add at least one foreign track to a
     * saved album and therefore convert it into a regular editable playlist.
     */
    fun wouldConvertAlbumToPlaylist(playlistId: String, tracks: List<FavoriteTrack>): Boolean {
        val playlist = get(playlistId) ?: return false
        if (!playlist.isLikedAlbum) return false
        val existingIds = playlist.tracks.mapTo(HashSet()) { it.id }
        val originalIds = playlist.effectiveOriginalTrackIds
        return tracks.any { it.id !in existingIds && it.id !in originalIds }
    }

    /**
     * Adds [track] to a playlist or saved album. If the target is a saved album and [track] is not
     * part of the original album, the saved album automatically converts into a regular editable
     * playlist (clearing [Playlist.sourceKey], [Playlist.artist], and [Playlist.originalTrackIds]).
     */
    fun addTrackToPlaylist(playlistId: String, track: FavoriteTrack): AddTracksResult =
        addTracksToPlaylist(playlistId, listOf(track))

    /**
     * Batch-adds [tracks] (deduplicated, preserving order) to a playlist or saved album.
     * Adding any foreign track to a saved album converts it into a regular editable playlist so
     * sharing no longer sends the original album link.
     */
    fun addTracksToPlaylist(playlistId: String, tracks: List<FavoriteTrack>): AddTracksResult = synchronized(lock) {
        if (tracks.isEmpty()) return@synchronized AddTracksResult(0, false)
        var outcome = AddTracksResult(0, false)
        val updated = _playlists.value.map { playlist ->
            if (playlist.id != playlistId) return@map playlist
            val existingIds = playlist.tracks.mapTo(HashSet()) { it.id }
            val toAdd = tracks.distinctBy { it.id }.filterNot { it.id in existingIds }
            if (toAdd.isEmpty()) return@map playlist
            val originalIds = if (playlist.isLikedAlbum) playlist.effectiveOriginalTrackIds else emptySet()
            val hasForeign = playlist.isLikedAlbum && toAdd.any { it.id !in originalIds }
            outcome = AddTracksResult(addedCount = toAdd.size, convertedAlbumToPlaylist = hasForeign)
            val newTracks = playlist.tracks + toAdd
            val newArtwork = playlist.artworkUrl ?: toAdd.firstNotNullOfOrNull { it.artworkUrl }
            if (hasForeign) {
                playlist.copy(
                    tracks = newTracks,
                    artworkUrl = newArtwork,
                    sourceKey = null,
                    artist = null,
                    originalTrackIds = null,
                    tracksEdited = true
                )
            } else {
                playlist.copy(
                    tracks = newTracks,
                    artworkUrl = newArtwork,
                    tracksEdited = true
                )
            }
        }
        if (outcome.addedCount > 0) {
            updateLocked(updated)
        }
        outcome
    }

    /**
     * Removes [trackId] from a playlist or saved album. Removing original tracks from a saved
     * album keeps its original album provenance and share link intact.
     */
    fun removeTrackFromPlaylist(playlistId: String, trackId: Long) =
        removeTracksFromPlaylist(playlistId, setOf(trackId))

    /** Batch-removes [trackIds] from a playlist or saved album while keeping original album provenance. */
    fun removeTracksFromPlaylist(playlistId: String, trackIds: Set<Long>) {
        if (trackIds.isEmpty()) return
        mutate { current ->
            current.map { playlist ->
                if (playlist.id != playlistId) return@map playlist
                val updatedTracks = playlist.tracks.filterNot { it.id in trackIds }
                if (updatedTracks.size == playlist.tracks.size) return@map playlist
                playlist.copy(
                    tracks = updatedTracks,
                    artworkUrl = if (playlist.artworkUrl == playlist.tracks.firstOrNull()?.artworkUrl) {
                        updatedTracks.firstOrNull()?.artworkUrl
                    } else {
                        playlist.artworkUrl
                    },
                    tracksEdited = true
                )
            }
        }
    }

    fun updatePlaylistArtwork(playlistId: String, artworkUrl: String?) = mutate { current ->
        current.map { playlist ->
            if (playlist.id == playlistId) {
                playlist.copy(artworkUrl = artworkUrl)
            } else {
                playlist
            }
        }
    }

    /**
     * Replaces a playlist or saved album's track list. If the target is a saved album and any track
     * in [tracks] is foreign to its original track list, it automatically converts into a regular
     * editable playlist; otherwise (e.g. reorder or removal of original tracks) album provenance
     * and original link are preserved.
     */
    fun updatePlaylistTracks(playlistId: String, tracks: List<FavoriteTrack>) = mutate { current ->
        current.map { playlist ->
            if (playlist.id != playlistId) return@map playlist
            val cleanTracks = tracks.distinctBy { it.id }
            val originalIds = if (playlist.isLikedAlbum) playlist.effectiveOriginalTrackIds else emptySet()
            val hasForeign = playlist.isLikedAlbum && cleanTracks.any { it.id !in originalIds }
            val newArtwork = playlist.artworkUrl ?: cleanTracks.firstOrNull()?.artworkUrl
            if (hasForeign) {
                playlist.copy(
                    tracks = cleanTracks,
                    artworkUrl = newArtwork,
                    sourceKey = null,
                    artist = null,
                    originalTrackIds = null,
                    tracksEdited = true
                )
            } else {
                playlist.copy(
                    tracks = cleanTracks,
                    artworkUrl = newArtwork,
                    tracksEdited = playlist.tracksEdited || cleanTracks != playlist.tracks
                )
            }
        }
    }

    /**
     * Moves a single track inside a playlist or saved album and persists the new order.
     * Reordering original tracks in a saved album preserves its original album link.
     */
    fun moveTrack(playlistId: String, fromIndex: Int, toIndex: Int): List<FavoriteTrack>? = synchronized(lock) {
        val target = _playlists.value.firstOrNull { it.id == playlistId } ?: return@synchronized null
        val reordered = TrackReorder.moveItem(target.tracks, fromIndex, toIndex)
        if (reordered !== target.tracks && reordered != target.tracks) {
            updateLocked(_playlists.value.map { playlist ->
                if (playlist.id == playlistId) {
                    playlist.copy(tracks = reordered, tracksEdited = true)
                } else {
                    playlist
                }
            })
        }
        reordered
    }

    /**
     * Moves one or more selected tracks together as a contiguous block inside a playlist or saved
     * album using [TrackReorder.moveGroup] and persists the new order.
     * Reordering original tracks in a saved album preserves its original album link.
     */
    fun moveTrackGroup(
        playlistId: String,
        selectedTrackIds: Set<Long>,
        targetIndex: Int,
        anchorIndex: Int? = null
    ): List<FavoriteTrack>? = synchronized(lock) {
        val target = _playlists.value.firstOrNull { it.id == playlistId } ?: return@synchronized null
        val reordered = TrackReorder.moveGroup(
            items = target.tracks,
            selectedKeys = selectedTrackIds,
            targetIndex = targetIndex,
            anchorIndex = anchorIndex,
            keySelector = FavoriteTrack::id
        )
        if (reordered !== target.tracks && reordered != target.tracks) {
            updateLocked(_playlists.value.map { playlist ->
                if (playlist.id == playlistId) {
                    playlist.copy(tracks = reordered, tracksEdited = true)
                } else {
                    playlist
                }
            })
        }
        reordered
    }

    private fun load(): List<Playlist> {
        val json = storage.readJson() ?: return emptyList()
        val list = runCatching { gson.fromJson<List<Playlist>>(json, listType) }
            .getOrDefault(emptyList())
        // Same path rebasing as FavoritesRepository: Android may move filesDir between launches,
        // and an album saved on the device must not lose its files over it.
        return list.map { playlist ->
            val normalizedTracks = playlist.tracks.orEmpty().map { track ->
                val url = rebase(track.streamUrl, "offline_music", mustExist = false)
                val art = rebase(track.localArtworkPath, "offline_art", mustExist = true)
                // The download queue lives in memory: a track still "downloading" at launch was
                // cut off with the process and would otherwise spin forever.
                val state = if (track.downloadState == DownloadState.DOWNLOADING) DownloadState.NONE else track.downloadState
                if (url != track.streamUrl || art != track.localArtworkPath || state != track.downloadState) {
                    track.copy(streamUrl = url, localArtworkPath = art, downloadState = state)
                } else {
                    track
                }
            }
            // Backward compatibility: saved albums persisted before originalTrackIds existed treat
            // their saved track list as their original track set so removals/reorders keep the
            // original album link while adding any foreign track converts to a regular playlist.
            val normalizedOriginalIds = when {
                playlist.sourceKey == null -> null
                playlist.originalTrackIds != null -> playlist.originalTrackIds
                else -> normalizedTracks.map { it.id }
            }
            playlist.copy(
                tracks = normalizedTracks,
                originalTrackIds = normalizedOriginalIds
            )
        }
    }

    private fun rebase(path: String?, folder: String, mustExist: Boolean): String? {
        if (path == null || !path.contains("/files/$folder/")) return path
        val file = File(File(filesDir, folder), path.substringAfterLast("/"))
        return if (!mustExist || (file.exists() && file.length() > 0L)) file.absolutePath else null
    }

    private fun mutate(transform: (List<Playlist>) -> List<Playlist>) {
        synchronized(lock) {
            updateLocked(transform(_playlists.value))
        }
    }

    private fun updateLocked(value: List<Playlist>) {
        _playlists.value = value
        storage.writeJson(gson.toJson(value))
    }
}
