package com.example.myapplication

import com.example.myapplication.data.DownloadState
import com.example.myapplication.data.DownloadedTrackOrderStore
import com.example.myapplication.data.FavoriteTrack
import com.example.myapplication.data.Playlist
import com.example.myapplication.data.PlaylistStorage
import com.example.myapplication.data.PlaylistsRepository
import com.example.myapplication.data.SOUNDCLOUD_LIKED
import com.example.myapplication.data.SOUNDCLOUD_LIKED_PLAYLIST_ID
import com.example.myapplication.data.SharedLinks
import com.example.myapplication.data.SoundCloudFormat
import com.example.myapplication.data.SoundCloudLikeItem
import com.example.myapplication.data.SoundCloudLikesAlbum
import com.example.myapplication.data.SoundCloudLikesStore
import com.example.myapplication.data.SoundCloudMedia
import com.example.myapplication.data.SoundCloudService
import com.example.myapplication.data.SoundCloudTrack
import com.example.myapplication.data.SoundCloudTranscoding
import com.example.myapplication.data.SoundCloudUser
import com.example.myapplication.data.TrackReorder
import com.example.myapplication.data.appendClientIdIfMissing
import com.example.myapplication.data.isSoundCloudLiked
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.lang.reflect.Proxy

class LibraryDataTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class MemoryPlaylistStorage(initialJson: String? = null) : PlaylistStorage {
        var json: String? = initialJson
        override fun readJson(): String? = json
        override fun writeJson(json: String) {
            this.json = json
        }
    }

    private fun fav(
        id: Long,
        title: String = "Track $id",
        artist: String = "Artist $id",
        urn: String = "yandex:track:$id:3542",
        artworkUrl: String? = "https://img.example.com/$id.jpg",
        permalinkUrl: String? = null,
        downloadState: DownloadState = DownloadState.DOWNLOADED,
        streamUrl: String? = "/offline/track_$id.mp3"
    ) = FavoriteTrack(
        id = id,
        urn = urn,
        title = title,
        artworkUrl = artworkUrl,
        permalinkUrl = permalinkUrl,
        artist = artist,
        duration = 180_000L,
        streamUrl = streamUrl,
        downloadState = downloadState
    )

    private fun scTrack(
        id: Long,
        title: String = "SC Track $id",
        artworkUrl: String? = "https://i1.sndcdn.com/artworks-$id-large.jpg",
        playable: Boolean = true
    ) = SoundCloudTrack(
        id = id,
        urn = "soundcloud:tracks:$id",
        kind = "track",
        title = title,
        artworkUrl = artworkUrl,
        permalinkUrl = "https://soundcloud.com/artist/track-$id",
        user = SoundCloudUser(id = 10L, username = "Artist $id"),
        duration = 200_000L,
        streamable = playable,
        policy = if (playable) "ALLOW" else "SNIP",
        media = SoundCloudMedia(
            transcodings = listOf(
                SoundCloudTranscoding(
                    url = "https://api-v2.soundcloud.com/media/$id/stream/hls",
                    preset = "mp3_0_1",
                    snipped = !playable,
                    format = SoundCloudFormat(protocol = "hls", mimeType = "audio/mpeg")
                )
            )
        )
    )

    private fun newRepo(storage: MemoryPlaylistStorage = MemoryPlaylistStorage()): PlaylistsRepository =
        PlaylistsRepository(tempFolder.root, storage)

    // region 1. Saved Albums Editable + Smart Link + Backward Compatibility

    @Test
    fun savedAlbumIsEditableAndKeepsOriginalLinkOnRenameReorderAndRemove() {
        val storage = MemoryPlaylistStorage()
        val repo = newRepo(storage)
        val t1 = fav(101, "Airbag")
        val t2 = fav(102, "Paranoid Android")
        val t3 = fav(103, "Subterranean Homesick Alien")

        val album = repo.createFromSource(
            sourceKey = "yandex:album:3542",
            name = "OK Computer",
            artist = "Radiohead",
            artworkUrl = "https://img.example.com/ok.jpg",
            tracks = listOf(t1, t2, t3)
        )

        assertTrue(album.isLikedAlbum)
        assertTrue(album.isEditable)
        assertTrue(album.canShareOriginalAlbumLink)
        assertEquals("https://music.yandex.ru/album/3542", SharedLinks.linkOf(album))
        assertEquals("https://music.yandex.ru/album/3542", SharedLinks.shareTextOf(album))

        // Rename saved album -> keeps original album link.
        assertFalse(repo.renamePlaylist(album.id, "   "))
        assertTrue(repo.renamePlaylist(album.id, "OK Computer (Deluxe)"))
        val renamed = repo.get(album.id)!!
        assertEquals("OK Computer (Deluxe)", renamed.name)
        assertTrue(renamed.isLikedAlbum)
        assertEquals("https://music.yandex.ru/album/3542", SharedLinks.linkOf(renamed))

        // Reorder original tracks -> keeps original album link.
        repo.moveTrack(album.id, fromIndex = 2, toIndex = 0)
        val reordered = repo.get(album.id)!!
        assertEquals(listOf(103L, 101L, 102L), reordered.tracks.map { it.id })
        assertTrue(reordered.isLikedAlbum)
        assertEquals("https://music.yandex.ru/album/3542", SharedLinks.linkOf(reordered))

        // Remove an original track -> keeps original album link.
        repo.removeTrackFromPlaylist(album.id, 102L)
        val trimmed = repo.get(album.id)!!
        assertEquals(listOf(103L, 101L), trimmed.tracks.map { it.id })
        assertTrue(trimmed.isLikedAlbum)
        assertEquals("https://music.yandex.ru/album/3542", SharedLinks.linkOf(trimmed))

        // Re-adding the removed ORIGINAL track does NOT convert the saved album.
        assertFalse(repo.wouldConvertAlbumToPlaylist(album.id, listOf(t2)))
        val reAddResult = repo.addTrackToPlaylist(album.id, t2)
        assertEquals(1, reAddResult.addedCount)
        assertFalse(reAddResult.convertedAlbumToPlaylist)
        val restored = repo.get(album.id)!!
        assertEquals(listOf(103L, 101L, 102L), restored.tracks.map { it.id })
        assertTrue(restored.isLikedAlbum)
        assertEquals("https://music.yandex.ru/album/3542", SharedLinks.linkOf(restored))

        // Adding a duplicate already in the album is a no-op.
        val dupResult = repo.addTrackToPlaylist(album.id, t1)
        assertEquals(0, dupResult.addedCount)
        assertFalse(dupResult.convertedAlbumToPlaylist)
        assertTrue(repo.get(album.id)!!.isLikedAlbum)

        // Survives restart cleanly.
        val reloaded = newRepo(storage).get(album.id)!!
        assertEquals("OK Computer (Deluxe)", reloaded.name)
        assertEquals(listOf(103L, 101L, 102L), reloaded.tracks.map { it.id })
        assertTrue(reloaded.isLikedAlbum)
        assertEquals("https://music.yandex.ru/album/3542", SharedLinks.linkOf(reloaded))
    }

    @Test
    fun addingForeignTrackConvertsSavedAlbumToRegularPlaylistAndClearsAlbumLink() {
        val storage = MemoryPlaylistStorage()
        val repo = newRepo(storage)
        val t1 = fav(101, "Airbag", artist = "Radiohead")
        val t2 = fav(102, "Paranoid Android", artist = "Radiohead")
        val foreign = fav(999, "Creep", artist = "Radiohead", urn = "yandex:track:999:1111")

        val album = repo.createFromSource(
            sourceKey = "yandex:album:3542",
            name = "OK Computer",
            artist = "Radiohead",
            artworkUrl = "https://img.example.com/ok.jpg",
            tracks = listOf(t1, t2)
        )

        assertTrue(repo.wouldConvertAlbumToPlaylist(album.id, listOf(foreign)))
        assertNotNull(repo.findBySource("yandex:album:3542"))

        val result = repo.addTrackToPlaylist(album.id, foreign)
        assertEquals(1, result.addedCount)
        assertTrue(result.convertedAlbumToPlaylist)

        val converted = repo.get(album.id)!!
        assertFalse(converted.isLikedAlbum)
        assertTrue(converted.isEditable)
        assertNull(converted.sourceKey)
        assertNull(converted.artist)
        assertNull(converted.originalTrackIds)
        assertFalse(converted.canShareOriginalAlbumLink)
        assertNull(repo.findBySource("yandex:album:3542"))
        assertEquals(listOf(101L, 102L, 999L), converted.tracks.map { it.id })

        // Sharing no longer sends the original album link!
        assertNull(SharedLinks.linkOf(converted))
        val shareText = SharedLinks.shareTextOf(converted)
        assertNotNull(shareText)
        assertFalse(shareText!!.lines().any { it.trim() == "https://music.yandex.ru/album/3542" })
        assertTrue(shareText.contains("OK Computer"))
        assertTrue(shareText.contains("Creep"))

        // Still fully editable and persisted as a regular playlist after restart.
        val reloadedRepo = newRepo(storage)
        val reloaded = reloadedRepo.get(album.id)!!
        assertFalse(reloaded.isLikedAlbum)
        assertNull(SharedLinks.linkOf(reloaded))
        assertTrue(reloadedRepo.renamePlaylist(reloaded.id, "My Radiohead Mix"))
        reloadedRepo.moveTrack(reloaded.id, 2, 0)
        assertEquals(listOf(999L, 101L, 102L), reloadedRepo.get(reloaded.id)!!.tracks.map { it.id })
    }

    @Test
    fun updatePlaylistTracksWithForeignTrackAlsoConvertsSavedAlbum() {
        val repo = newRepo()
        val album = repo.createFromSource(
            sourceKey = "spotify:album:1A2B3C4D5E6F7G8H9I0J12",
            name = "In Rainbows",
            artist = "Radiohead",
            artworkUrl = null,
            tracks = listOf(fav(1), fav(2))
        )
        assertEquals(
            "https://open.spotify.com/album/1A2B3C4D5E6F7G8H9I0J12",
            SharedLinks.linkOf(album)
        )

        // Pure reorder via updatePlaylistTracks keeps album link.
        repo.updatePlaylistTracks(album.id, listOf(fav(2), fav(1)))
        assertEquals(
            "https://open.spotify.com/album/1A2B3C4D5E6F7G8H9I0J12",
            SharedLinks.linkOf(repo.get(album.id)!!)
        )

        // Introducing a foreign track via updatePlaylistTracks converts to regular playlist.
        repo.updatePlaylistTracks(album.id, listOf(fav(2), fav(777)))
        val converted = repo.get(album.id)!!
        assertFalse(converted.isLikedAlbum)
        assertNull(SharedLinks.linkOf(converted))
    }

    @Test
    fun legacyPersistedJsonWithoutOriginalTrackIdsIsBackwardCompatible() {
        // Simulates old device SharedPreferences JSON written before originalTrackIds/tracksEdited existed.
        val legacyJson = """
            [
              {
                "id": "legacy-album",
                "name": "Discovery",
                "sourceKey": "https://soundcloud.com/daft-punk/sets/discovery",
                "artist": "Daft Punk",
                "tracks": [
                  {"id": 10, "urn": "soundcloud:tracks:10", "title": "One More Time", "artist": "Daft Punk", "downloadState": "DOWNLOADING"},
                  {"id": 20, "urn": "soundcloud:tracks:20", "title": "Aerodynamic", "artist": "Daft Punk", "downloadState": "DOWNLOADED"}
                ]
              },
              {
                "id": "legacy-own",
                "name": "Night Drive",
                "tracks": [
                  {"id": 30, "urn": "soundcloud:tracks:30", "title": "Nightcall", "artist": "Kavinsky", "downloadState": "NONE"}
                ]
              }
            ]
        """.trimIndent()
        val storage = MemoryPlaylistStorage(legacyJson)
        val repo = newRepo(storage)

        val album = repo.get("legacy-album")!!
        val own = repo.get("legacy-own")!!

        // Legacy DOWNLOADING state reset cleanly to NONE.
        assertEquals(DownloadState.NONE, album.tracks.first().downloadState)
        assertEquals(DownloadState.DOWNLOADED, album.tracks.last().downloadState)

        // Regular legacy playlist remains regular.
        assertFalse(own.isLikedAlbum)
        assertNull(own.originalTrackIds)
        assertNull(SharedLinks.linkOf(own))

        // Legacy saved album backfills originalTrackIds from its persisted tracks.
        assertTrue(album.isLikedAlbum)
        assertEquals(setOf(10L, 20L), album.effectiveOriginalTrackIds)
        assertEquals("https://soundcloud.com/daft-punk/sets/discovery", SharedLinks.linkOf(album))

        // Removing + reordering legacy saved album keeps original album link.
        repo.removeTrackFromPlaylist("legacy-album", 20L)
        assertEquals("https://soundcloud.com/daft-punk/sets/discovery", SharedLinks.linkOf(repo.get("legacy-album")!!))

        // Adding a foreign track converts legacy saved album to regular playlist.
        val res = repo.addTrackToPlaylist("legacy-album", fav(999, "Foreign"))
        assertTrue(res.convertedAlbumToPlaylist)
        assertFalse(repo.get("legacy-album")!!.isLikedAlbum)
        assertNull(SharedLinks.linkOf(repo.get("legacy-album")!!))
    }

    @Test
    fun mergeTracksPreservesUserEditsWhileAppendingUnloadedOriginals() {
        val repo = newRepo()
        val album = repo.createFromSource(
            sourceKey = "https://soundcloud.com/band/sets/lp",
            name = "LP",
            artist = "Band",
            artworkUrl = null,
            tracks = listOf(fav(1), fav(2), fav(3))
        )

        // User removes track 2 and moves track 3 to top -> [3, 1].
        repo.removeTrackFromPlaylist(album.id, 2L)
        repo.moveTrack(album.id, fromIndex = 1, toIndex = 0)
        assertEquals(listOf(3L, 1L), repo.get(album.id)!!.tracks.map { it.id })

        // Background album hydration delivers full track list [1, 2, 3, 4].
        // Track 2 was intentionally removed by user -> must NOT come back;
        // Track 4 was unloaded earlier -> appended cleanly; custom order [3, 1] preserved!
        repo.mergeTracks(album.id, listOf(fav(1), fav(2), fav(3), fav(4)))
        val updated = repo.get(album.id)!!
        assertEquals(listOf(3L, 1L, 4L), updated.tracks.map { it.id })
        assertEquals(setOf(1L, 2L, 3L, 4L), updated.effectiveOriginalTrackIds)
        assertTrue(updated.isLikedAlbum)
    }

    // endregion

    // region 2. TrackReorder (moveItem, moveGroup, applyOrder)

    @Test
    fun moveItemHandlesUpDownSameAndBoundaryIndices() {
        val items = listOf("A", "B", "C", "D", "E")
        assertEquals(listOf("A", "C", "D", "B", "E"), TrackReorder.moveItem(items, 1, 3))
        assertEquals(listOf("A", "D", "B", "C", "E"), TrackReorder.moveItem(items, 3, 1))
        assertEquals(listOf("B", "C", "D", "E", "A"), TrackReorder.moveItem(items, 0, 99))
        assertEquals(listOf("E", "A", "B", "C", "D"), TrackReorder.moveItem(items, 4, -5))
        assertEquals(items, TrackReorder.moveItem(items, 2, 2))
        assertEquals(items, TrackReorder.moveItem(items, -1, 2))
        assertEquals(items, TrackReorder.moveItem(items, 10, 2))
        assertEquals(emptyList<String>(), TrackReorder.moveItem(emptyList<String>(), 0, 0))
        assertEquals(listOf("X"), TrackReorder.moveItem(listOf("X"), 0, 0))
    }

    @Test
    fun moveGroupSingleItemMatchesMoveItemAtEveryIndex() {
        val items = listOf("A", "B", "C", "D", "E")
        for (from in items.indices) {
            val key = items[from]
            for (target in -2..items.size + 2) {
                val expected = TrackReorder.moveItem(items, from, target)
                val actual = TrackReorder.moveGroup(items, setOf(key), target) { it }
                assertEquals("from=$from target=$target", expected, actual)
            }
        }
    }

    @Test
    fun moveGroupContiguousBlockStepsCleanlyUpAndDownWithoutSkippingOrOscillating() {
        val items = listOf("A", "B", "C", "D", "E")
        val sel = setOf("B", "C")

        // Drag up to index 0 -> [B, C, A, D, E]
        assertEquals(listOf("B", "C", "A", "D", "E"), TrackReorder.moveGroup(items, sel, 0) { it })
        // Target inside own contiguous block -> exact no-op
        assertEquals(items, TrackReorder.moveGroup(items, sel, 1) { it })
        assertEquals(items, TrackReorder.moveGroup(items, sel, 2) { it })
        // Drag down onto D (index 3) -> steps 1 slot past D (does NOT skip E!)
        assertEquals(listOf("A", "D", "B", "C", "E"), TrackReorder.moveGroup(items, sel, 3) { it })
        // Drag down onto E (index 4) -> moves cleanly to the end
        assertEquals(listOf("A", "D", "E", "B", "C"), TrackReorder.moveGroup(items, sel, 4) { it })
        // Out-of-bounds boundaries clamp cleanly
        assertEquals(listOf("B", "C", "A", "D", "E"), TrackReorder.moveGroup(items, sel, -10) { it })
        assertEquals(listOf("A", "D", "E", "B", "C"), TrackReorder.moveGroup(items, sel, 999) { it })

        // Step-by-step stepping [A, B] from top to bottom one row at a time:
        var list = listOf("A", "B", "C", "D", "E")
        val topPair = setOf("A", "B")
        list = TrackReorder.moveGroup(list, topPair, 2) { it }
        assertEquals(listOf("C", "A", "B", "D", "E"), list)
        list = TrackReorder.moveGroup(list, topPair, 3) { it }
        assertEquals(listOf("C", "D", "A", "B", "E"), list)
        list = TrackReorder.moveGroup(list, topPair, 4) { it }
        assertEquals(listOf("C", "D", "E", "A", "B"), list)
    }

    @Test
    fun moveGroupNonContiguousSelectionPreservesRelativeOrderAndAllItems() {
        val items = listOf("A", "B", "C", "D", "E", "F")
        val sel = setOf("B", "E")

        assertEquals(listOf("B", "E", "A", "C", "D", "F"), TrackReorder.moveGroup(items, sel, 0) { it })
        assertEquals(listOf("A", "B", "E", "C", "D", "F"), TrackReorder.moveGroup(items, sel, 1) { it })
        assertEquals(listOf("A", "C", "B", "E", "D", "F"), TrackReorder.moveGroup(items, sel, 2) { it })
        assertEquals(listOf("A", "C", "D", "B", "E", "F"), TrackReorder.moveGroup(items, sel, 3) { it })
        assertEquals(listOf("A", "C", "D", "B", "E", "F"), TrackReorder.moveGroup(items, sel, 4) { it })
        assertEquals(listOf("A", "C", "D", "F", "B", "E"), TrackReorder.moveGroup(items, sel, 5) { it })

        // Explicit anchorIndex: grabbing E(4) and dragging UP onto C(2) places block BEFORE C.
        assertEquals(
            listOf("A", "B", "E", "C", "D", "F"),
            TrackReorder.moveGroup(items, sel, targetIndex = 2, anchorIndex = 4) { it }
        )
        // Grabbing B(1) and dragging DOWN onto C(2) places block AFTER C.
        assertEquals(
            listOf("A", "C", "B", "E", "D", "F"),
            TrackReorder.moveGroup(items, sel, targetIndex = 2, anchorIndex = 1) { it }
        )

        // Alternating 3-item non-contiguous group {A, C, E}
        val alt = listOf("A", "B", "C", "D", "E")
        val altSel = setOf("A", "C", "E")
        assertEquals(listOf("A", "C", "E", "B", "D"), TrackReorder.moveGroup(alt, altSel, 0) { it })
        assertEquals(listOf("B", "A", "C", "E", "D"), TrackReorder.moveGroup(alt, altSel, 1) { it })
        assertEquals(listOf("B", "D", "A", "C", "E"), TrackReorder.moveGroup(alt, altSel, 4) { it })
    }

    @Test
    fun moveGroupEdgeCasesNeverCrashOrDropItems() {
        val items = listOf("A", "B", "C")
        assertEquals(items, TrackReorder.moveGroup(items, emptySet(), 0) { it })
        assertEquals(items, TrackReorder.moveGroup(items, setOf("Z"), 0) { it })
        assertEquals(items, TrackReorder.moveGroup(items, setOf("A", "B", "C"), 1) { it })
        assertEquals(emptyList<String>(), TrackReorder.moveGroup(emptyList<String>(), setOf("A"), 0) { it })
        assertEquals(listOf("A"), TrackReorder.moveGroup(listOf("A"), setOf("A"), 0) { it })
    }

    // endregion

    // region 3. Order Persistence (OfflineMusicStore / DownloadedTrackOrderStore & PlaylistsRepository)

    @Test
    fun downloadedOrderStorePersistsSingleAndGroupReordersAndPlacesNewDownloadsOnTop() {
        val orderFile = File(tempFolder.root, "downloaded_order.json")
        val store = DownloadedTrackOrderStore(orderFile)

        val natural = listOf(fav(4), fav(3), fav(2), fav(1)) // newest first
        // Before any manual reorder, natural order is unchanged.
        assertEquals(listOf(4L, 3L, 2L, 1L), store.applyOrder(natural).map { it.id })

        // Multi-select group drag: move non-contiguous {4, 2} to the bottom (index 3).
        val afterGroup = store.moveTrackGroup(natural, setOf(4L, 2L), targetIndex = 3)
        assertEquals(listOf(3L, 1L, 4L, 2L), afterGroup.map { it.id })

        // Simulate app restart with a fresh store reading the same file.
        val restartedStore = DownloadedTrackOrderStore(orderFile)
        assertEquals(listOf(3L, 1L, 4L, 2L), restartedStore.applyOrder(natural).map { it.id })

        // Brand-new download (track 5) arrives at the top of FavoritesRepository!
        val withNewDownload = listOf(fav(5), fav(4), fav(3), fav(2), fav(1))
        assertEquals(
            listOf(5L, 3L, 1L, 4L, 2L),
            restartedStore.applyOrder(withNewDownload).map { it.id }
        )

        // Removing a deleted track from saved order works cleanly.
        restartedStore.removeTrack(1L)
        assertEquals(
            listOf(5L, 3L, 4L, 2L),
            DownloadedTrackOrderStore(orderFile).applyOrder(withNewDownload.filterNot { it.id == 1L }).map { it.id }
        )
    }

    @Test
    fun playlistsRepositoryPersistsGroupReorderForBothOwnPlaylistsAndSavedAlbums() {
        val storage = MemoryPlaylistStorage()
        val repo = newRepo(storage)

        val own = repo.createPlaylist("Gym")
        repo.addTracksToPlaylist(own.id, listOf(fav(1), fav(2), fav(3), fav(4), fav(5)))
        repo.moveTrackGroup(own.id, setOf(2L, 5L), targetIndex = 0)

        val album = repo.createFromSource(
            sourceKey = "yandex:album:77",
            name = "Album",
            artist = "Artist",
            artworkUrl = null,
            tracks = listOf(fav(10), fav(20), fav(30), fav(40))
        )
        repo.moveTrackGroup(album.id, setOf(10L, 20L), targetIndex = 3)

        // Reload from persisted storage.
        val reloaded = newRepo(storage)
        assertEquals(listOf(2L, 5L, 1L, 3L, 4L), reloaded.get(own.id)!!.tracks.map { it.id })
        val reloadedAlbum = reloaded.get(album.id)!!
        assertEquals(listOf(30L, 40L, 10L, 20L), reloadedAlbum.tracks.map { it.id })
        assertTrue(reloadedAlbum.isLikedAlbum)
        assertEquals("https://music.yandex.ru/album/77", SharedLinks.linkOf(reloadedAlbum))
    }

    // endregion

    // region 4. SoundCloud Likes Album Store & Personal Link Safety

    @Test
    fun soundCloudLikesStorePaginatesFiltersCachesAndFallsBackOnError() = runTest {
        val cacheFile = File(tempFolder.root, "soundcloud_likes_cache.json")
        var now = 1_000_000L
        val store = SoundCloudLikesStore(cacheFile, nowMs = { now })

        val page1Tracks = listOf(
            scTrack(1, "Newest", artworkUrl = "https://i1.sndcdn.com/art-1-large.jpg", playable = true),
            scTrack(2, "Blocked Go+", artworkUrl = "https://i1.sndcdn.com/art-2-large.jpg", playable = false),
            scTrack(3, "Second", artworkUrl = "https://i1.sndcdn.com/art-3-large.jpg", playable = true)
        )
        val page2Tracks = listOf(
            scTrack(3, "Duplicate Second", artworkUrl = "https://i1.sndcdn.com/art-3-large.jpg", playable = true),
            scTrack(4, "Third", artworkUrl = "https://i1.sndcdn.com/art-4-large.jpg", playable = true)
        )

        var failNetwork = false
        var seenNextUrl: String? = null
        val fakeService = fakeSoundCloudService(
            onFirstPage = { _, _ ->
                if (failNetwork) throw IOException("No internet")
                com.example.myapplication.data.SoundCloudLikesResponse(
                    collection = page1Tracks.map { SoundCloudLikeItem("2026-12-25T00:00:00Z", it) },
                    nextHref = "https://api-v2.soundcloud.com/users/42/track_likes?offset=cursor2"
                )
            },
            onNextPage = { url ->
                seenNextUrl = url
                com.example.myapplication.data.SoundCloudLikesResponse(
                    collection = page2Tracks.map { SoundCloudLikeItem("2026-12-24T00:00:00Z", it) },
                    nextHref = null
                )
            }
        )

        val result = store.refresh(fakeService, userId = "42", clientId = "cid123", pageDelayMs = 0L)
        assertTrue(result.isSuccess)
        assertEquals(
            "https://api-v2.soundcloud.com/users/42/track_likes?offset=cursor2&client_id=cid123",
            seenNextUrl
        )

        val album = result.getOrThrow()
        assertEquals(3, album.count)
        assertEquals(listOf(1L, 3L, 4L), album.tracks.map { it.id })
        assertEquals("https://i1.sndcdn.com/art-1-t500x500.jpg", album.artworkUrl)
        assertEquals(3, album.collageArtworkUrls.size)

        val asPlaylist = album.toSoundCloudPlaylist("Лайки SoundCloud")
        assertTrue(asPlaylist.isSoundCloudLiked)
        assertEquals(SOUNDCLOUD_LIKED_PLAYLIST_ID, asPlaylist.id)
        assertEquals(SOUNDCLOUD_LIKED, asPlaylist.permalinkUrl)
        assertEquals(3, asPlaylist.trackCount)
        assertTrue(SharedLinks.isPersonalUrl(SOUNDCLOUD_LIKED))
        assertNull(SharedLinks.linkOf(asPlaylist))

        // Survives restart from disk cache.
        val restarted = SoundCloudLikesStore(cacheFile, nowMs = { now + 10_000L })
        assertEquals(listOf(1L, 3L, 4L), restarted.snapshotFor("42").tracks.map { it.id })
        // Different user does NOT see user 42's cached likes.
        assertTrue(restarted.snapshotFor("99").isEmpty)

        // Network failure keeps cached tracks intact (offline fallback).
        failNetwork = true
        val failed = restarted.refresh(fakeService, userId = "42", clientId = "cid123", pageDelayMs = 0L)
        assertTrue(failed.isFailure)
        assertEquals(listOf(1L, 3L, 4L), restarted.snapshotFor("42").tracks.map { it.id })

        // Optimistic like/unlike immediately updates cache.
        val t5 = scTrack(5, "Fresh Like", artworkUrl = "https://i1.sndcdn.com/art-5-large.jpg")
        restarted.recordLikeChange("42", t5, liked = true)
        assertEquals(listOf(5L, 1L, 3L, 4L), restarted.snapshotFor("42").tracks.map { it.id })
        restarted.recordLikeChange("42", t5, liked = false)
        assertEquals(listOf(1L, 3L, 4L), restarted.snapshotFor("42").tracks.map { it.id })
    }

    @Test
    fun appendClientIdIfMissingHandlesExistingAndMissingQueryParams() {
        assertEquals(
            "https://api-v2.soundcloud.com/likes?offset=2&client_id=abc",
            appendClientIdIfMissing("https://api-v2.soundcloud.com/likes?offset=2", "abc")
        )
        assertEquals(
            "https://api-v2.soundcloud.com/likes?client_id=existing",
            appendClientIdIfMissing("https://api-v2.soundcloud.com/likes?client_id=existing", "abc")
        )
        assertEquals(
            "https://api-v2.soundcloud.com/likes?client_id=abc",
            appendClientIdIfMissing("https://api-v2.soundcloud.com/likes", "abc")
        )
    }

    private fun fakeSoundCloudService(
        onFirstPage: (userId: String, clientId: String) -> com.example.myapplication.data.SoundCloudLikesResponse,
        onNextPage: (url: String) -> com.example.myapplication.data.SoundCloudLikesResponse
    ): SoundCloudService = Proxy.newProxyInstance(
        SoundCloudService::class.java.classLoader,
        arrayOf(SoundCloudService::class.java)
    ) { _, method, args ->
        when (method.name) {
            "getLikedTracks" -> onFirstPage(args[0] as String, args[1] as String)
            "getLikedTracksByUrl" -> onNextPage(args[0] as String)
            else -> throw UnsupportedOperationException("Unexpected call: ${method.name}")
        }
    } as SoundCloudService

    // endregion
}
