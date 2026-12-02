package com.example.myapplication.ui

import com.example.myapplication.data.SPOTIFY_ARTIST
import com.example.myapplication.data.SoundCloudTrack
import com.example.myapplication.data.SoundCloudUser
import com.example.myapplication.data.YT_ARTIST_REF
import com.example.myapplication.data.YT_LIVE_URN
import com.example.myapplication.data.YT_TRACK_URN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackContextMenuTest {

    @Test
    fun navigableArtistsOf_localTrackReturnsEmpty() {
        val track = SoundCloudTrack(
            id = 1L,
            urn = "local:123",
            title = "Voice Memo",
            user = SoundCloudUser(id = 42L, username = "Me", permalinkUrl = "https://soundcloud.com/me")
        )
        assertTrue(navigableArtistsOf(track).isEmpty())
    }

    @Test
    fun navigableArtistsOf_spotifyMultiArtistFiltersNonSpotifyEntriesAndDeduplicates() {
        val a1 = SoundCloudUser(username = "SODA LUV", permalinkUrl = "${SPOTIFY_ARTIST}1111111111111111111111")
        val a2 = SoundCloudUser(username = "ТРАВМА", permalinkUrl = "${SPOTIFY_ARTIST}2222222222222222222222")
        val broken = SoundCloudUser(username = "NoRef", permalinkUrl = null)
        val dup = SoundCloudUser(username = "SODA LUV", permalinkUrl = "${SPOTIFY_ARTIST}1111111111111111111111")
        val track = SoundCloudTrack(
            id = 2L,
            urn = "spotify:track:3333333333333333333333",
            title = "Champagne 5quirt 2",
            artists = listOf(a1, broken, a2, dup)
        )
        assertEquals(listOf(a1, a2), navigableArtistsOf(track))
    }

    @Test
    fun navigableArtistsOf_youTubeFiltersOnlyYtArtistRefs() {
        val ch1 = SoundCloudUser(username = "Jamie Paige", permalinkUrl = "${YT_ARTIST_REF}UC123")
        val noRef = SoundCloudUser(username = "OK Glass", permalinkUrl = null)
        val track = SoundCloudTrack(
            id = 3L,
            urn = "ytmusic:track:dQw4w9WgXcQ",
            title = "BIRDBRAIN",
            artists = listOf(ch1, noRef)
        )
        assertEquals(listOf(ch1), navigableArtistsOf(track))
    }

    @Test
    fun navigableArtistsOf_youTubeLiveWithoutChannelRefStillProvidesChannelEntry() {
        val track = SoundCloudTrack(
            id = 4L,
            urn = "${YT_LIVE_URN}jfKfPfyJRdk",
            title = "lofi hip hop radio",
            user = SoundCloudUser(username = "Lofi Girl")
        )
        val artists = navigableArtistsOf(track)
        assertEquals(1, artists.size)
        assertEquals("Lofi Girl", artists.first().username)
    }

    @Test
    fun navigableArtistsOf_yandexMultiArtistAndUrnFallback() {
        val y1 = SoundCloudUser(id = 100L, username = "тёмный принц", permalinkUrl = "yandex:artist:100")
        val y2 = SoundCloudUser(id = 200L, username = "tewiq", permalinkUrl = "yandex:artist:200")
        val multi = SoundCloudTrack(
            id = 5L,
            urn = "yandex:track:999:555",
            title = "ПАПА",
            artists = listOf(y1, y2)
        )
        assertEquals(listOf(y1, y2), navigableArtistsOf(multi))

        val fallback = SoundCloudTrack(
            id = 6L,
            urn = "yandex:track:999:555",
            title = "ПАПА",
            user = SoundCloudUser(username = "тёмный принц")
        )
        assertEquals(1, navigableArtistsOf(fallback).size)
    }

    @Test
    fun navigableArtistsOf_soundCloudUsesTrackUserIdFallback() {
        val track = SoundCloudTrack(
            id = 7L,
            title = "type london",
            user = SoundCloudUser(id = null, username = "onda andar"),
            userId = 777L
        )
        val artists = navigableArtistsOf(track)
        assertEquals(1, artists.size)
        assertEquals(777L, artists.first().id)
    }

    @Test
    fun trackShareUrl_handlesAllFourServicesLiveAndLocal() {
        val sp = SoundCloudTrack(id = 1L, urn = "spotify:track:4cOdK2wGLETKBW3PvgPWqT", title = "Song")
        assertEquals("https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT", trackShareUrl(sp))

        val yt = SoundCloudTrack(id = 2L, urn = "${YT_TRACK_URN}dQw4w9WgXcQ", title = "Song")
        assertEquals("https://music.youtube.com/watch?v=dQw4w9WgXcQ", trackShareUrl(yt))

        val live = SoundCloudTrack(id = 3L, urn = "${YT_LIVE_URN}jfKfPfyJRdk", title = "Live")
        assertEquals("https://www.youtube.com/watch?v=jfKfPfyJRdk", trackShareUrl(live))

        val ya = SoundCloudTrack(id = 4L, urn = "yandex:track:12345:67890", title = "Song")
        assertEquals("https://music.yandex.ru/album/67890/track/12345", trackShareUrl(ya))

        val sc = SoundCloudTrack(id = 5L, title = "Song", permalinkUrl = "https://soundcloud.com/a/b")
        assertEquals("https://soundcloud.com/a/b", trackShareUrl(sc))

        val local = SoundCloudTrack(id = 6L, urn = "local:99", title = "Local")
        assertNull(trackShareUrl(local))
    }

    @Test
    fun trackCanOpenAlbum_matchesSupportedServicesOnly() {
        assertTrue(trackCanOpenAlbum(SoundCloudTrack(id = 1L, urn = "spotify:track:4cOdK2wGLETKBW3PvgPWqT")))
        assertTrue(trackCanOpenAlbum(SoundCloudTrack(id = 2L, urn = "${YT_TRACK_URN}dQw4w9WgXcQ")))
        assertTrue(trackCanOpenAlbum(SoundCloudTrack(id = 3L, urn = "yandex:track:123:456")))
        assertFalse(trackCanOpenAlbum(SoundCloudTrack(id = 4L, permalinkUrl = "https://soundcloud.com/a/b")))
        assertFalse(trackCanOpenAlbum(SoundCloudTrack(id = 5L, urn = "${YT_LIVE_URN}jfKfPfyJRdk")))
        assertFalse(trackCanOpenAlbum(SoundCloudTrack(id = 6L, urn = "local:1")))
    }
}
