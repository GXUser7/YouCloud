package com.example.myapplication.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenBackStackTest {

    @Test
    fun albumOpenedFromDownloads_uncoversAndReturnsToDownloadsWithoutHomeFlash() {
        val nav = ScreenBackStack()
        assertEquals(AppScreen.HOME, nav.current)
        assertNull(nav.pageUnder(AppScreen.HOME))

        // Open Downloads folder from Home.
        assertEquals(AppScreen.DOWNLOADS, nav.replaceRoot(AppScreen.DOWNLOADS))
        assertNull(nav.pageUnder(AppScreen.DOWNLOADS))

        // Player opens over Downloads (screen unchanged), then opens album -> YTM_SET_DETAIL.
        assertEquals(AppScreen.YTM_SET_DETAIL, nav.push(AppScreen.YTM_SET_DETAIL))
        assertEquals(AppScreen.DOWNLOADS, nav.pageUnder(AppScreen.YTM_SET_DETAIL))

        // Close album: returns to Downloads, and pageUnder(YTM_SET_DETAIL) stays DOWNLOADS
        // across the handoff frames so AnimatedContent snaps cleanly without flashing Home.
        assertEquals(AppScreen.DOWNLOADS, nav.pop(AppScreen.YTM_SET_DETAIL))
        assertEquals(AppScreen.DOWNLOADS, nav.pageUnder(AppScreen.YTM_SET_DETAIL))

        // Downloads itself sits over Home.
        assertNull(nav.pageUnder(AppScreen.DOWNLOADS))
        assertEquals(AppScreen.HOME, nav.pop(AppScreen.DOWNLOADS))
        assertNull(nav.pageUnder(AppScreen.DOWNLOADS))
    }

    @Test
    fun artistAndAlbumFromAnyLibraryPage_returnToExactOrigin() {
        val origins = listOf(
            AppScreen.DOWNLOADS,
            AppScreen.HISTORY,
            AppScreen.PLAYLISTS,
            AppScreen.PLAYLIST_DETAIL,
            AppScreen.YANDEX_PLAYLIST_DETAIL,
            AppScreen.SEARCH,
            AppScreen.PROFILE,
            AppScreen.PERSON,
            AppScreen.FRIENDS,
            AppScreen.CHATS,
            AppScreen.CHAT,
            AppScreen.SETTINGS
        )
        for (origin in origins) {
            val nav = ScreenBackStack()
            nav.replaceRoot(origin)
            assertNull("origin=$origin sits over home", nav.pageUnder(origin))

            nav.push(AppScreen.YTM_SET_DETAIL)
            assertEquals("album over $origin", origin, nav.pageUnder(AppScreen.YTM_SET_DETAIL))
            assertEquals(origin, nav.pop(AppScreen.YTM_SET_DETAIL))
            assertEquals("handoff album->$origin", origin, nav.pageUnder(AppScreen.YTM_SET_DETAIL))

            nav.push(AppScreen.ARTIST_DETAIL)
            assertEquals("artist over $origin", origin, nav.pageUnder(AppScreen.ARTIST_DETAIL))
            assertEquals(origin, nav.pop(AppScreen.ARTIST_DETAIL))
            assertEquals("handoff artist->$origin", origin, nav.pageUnder(AppScreen.ARTIST_DETAIL))
        }
    }

    @Test
    fun playlistsDetail_returnsToPlaylistsWhenOpenedFromPlaylists_orHomeWhenFromHome() {
        val fromHome = ScreenBackStack()
        fromHome.push(AppScreen.PLAYLIST_DETAIL)
        assertNull(fromHome.pageUnder(AppScreen.PLAYLIST_DETAIL))
        assertEquals(AppScreen.HOME, fromHome.pop(AppScreen.PLAYLIST_DETAIL))

        val fromPlaylists = ScreenBackStack()
        fromPlaylists.replaceRoot(AppScreen.PLAYLISTS)
        fromPlaylists.push(AppScreen.PLAYLIST_DETAIL)
        assertEquals(AppScreen.PLAYLISTS, fromPlaylists.pageUnder(AppScreen.PLAYLIST_DETAIL))
        assertEquals(AppScreen.PLAYLISTS, fromPlaylists.pop(AppScreen.PLAYLIST_DETAIL))
        assertEquals(AppScreen.PLAYLISTS, fromPlaylists.pageUnder(AppScreen.PLAYLIST_DETAIL))

        fromPlaylists.push(AppScreen.YANDEX_PLAYLIST_DETAIL)
        assertEquals(AppScreen.PLAYLISTS, fromPlaylists.pageUnder(AppScreen.YANDEX_PLAYLIST_DETAIL))
        assertEquals(AppScreen.PLAYLISTS, fromPlaylists.pop(AppScreen.YANDEX_PLAYLIST_DETAIL))
        assertEquals(AppScreen.PLAYLISTS, fromPlaylists.pageUnder(AppScreen.YANDEX_PLAYLIST_DETAIL))
    }

    @Test
    fun deepChain_unwindsStepByStep() {
        val nav = ScreenBackStack()
        nav.push(AppScreen.PROFILE)
        nav.push(AppScreen.FRIENDS)
        nav.push(AppScreen.PERSON)
        nav.push(AppScreen.YTM_SET_DETAIL)
        nav.push(AppScreen.ARTIST_DETAIL)

        assertEquals(AppScreen.YTM_SET_DETAIL, nav.pageUnder(AppScreen.ARTIST_DETAIL))
        assertEquals(AppScreen.YTM_SET_DETAIL, nav.pop(AppScreen.ARTIST_DETAIL))
        assertEquals(AppScreen.YTM_SET_DETAIL, nav.pageUnder(AppScreen.ARTIST_DETAIL))

        assertEquals(AppScreen.PERSON, nav.pageUnder(AppScreen.YTM_SET_DETAIL))
        assertEquals(AppScreen.PERSON, nav.pop(AppScreen.YTM_SET_DETAIL))
        assertEquals(AppScreen.PERSON, nav.pageUnder(AppScreen.YTM_SET_DETAIL))

        assertEquals(AppScreen.FRIENDS, nav.pageUnder(AppScreen.PERSON))
        assertEquals(AppScreen.FRIENDS, nav.pop(AppScreen.PERSON))

        assertEquals(AppScreen.PROFILE, nav.pageUnder(AppScreen.FRIENDS))
        assertEquals(AppScreen.PROFILE, nav.pop(AppScreen.FRIENDS))

        assertNull(nav.pageUnder(AppScreen.PROFILE))
        assertEquals(AppScreen.HOME, nav.pop(AppScreen.PROFILE))
    }

    @Test
    fun revisitingDetailScreen_movesToTopWithoutCreatingCycle() {
        val nav = ScreenBackStack()
        nav.replaceRoot(AppScreen.DOWNLOADS)
        nav.push(AppScreen.YTM_SET_DETAIL) // Album A
        nav.push(AppScreen.ARTIST_DETAIL)  // Artist X from Album A
        nav.push(AppScreen.YTM_SET_DETAIL) // Album B from Artist X's player

        // Album B sits over Artist X, and Artist X now sits over Downloads (not cleared Album A).
        assertEquals(AppScreen.ARTIST_DETAIL, nav.pageUnder(AppScreen.YTM_SET_DETAIL))
        assertEquals(AppScreen.ARTIST_DETAIL, nav.pop(AppScreen.YTM_SET_DETAIL))
        assertEquals(AppScreen.ARTIST_DETAIL, nav.pageUnder(AppScreen.YTM_SET_DETAIL))

        assertEquals(AppScreen.DOWNLOADS, nav.pageUnder(AppScreen.ARTIST_DETAIL))
        assertEquals(AppScreen.DOWNLOADS, nav.pop(AppScreen.ARTIST_DETAIL))
        assertEquals(AppScreen.DOWNLOADS, nav.pageUnder(AppScreen.ARTIST_DETAIL))

        assertNull(nav.pageUnder(AppScreen.DOWNLOADS))
        assertEquals(AppScreen.HOME, nav.pop(AppScreen.DOWNLOADS))
    }

    @Test
    fun openingDetailFromMixDetail_returnsToHomeInsteadOfZombieMixDetail() {
        val nav = ScreenBackStack()
        assertEquals(AppScreen.MIX_DETAIL, nav.openMix())
        assertNull(nav.pageUnder(AppScreen.MIX_DETAIL))

        // Opening an album or artist clears _selectedMix, so closing must return to HOME.
        assertEquals(AppScreen.YTM_SET_DETAIL, nav.push(AppScreen.YTM_SET_DETAIL))
        assertNull(nav.pageUnder(AppScreen.YTM_SET_DETAIL))
        assertEquals(AppScreen.HOME, nav.pop(AppScreen.YTM_SET_DETAIL))
        assertNull(nav.pageUnder(AppScreen.YTM_SET_DETAIL))
    }

    @Test
    fun duplicatePop_isNoOpAndPreservesLowerScreens() {
        val nav = ScreenBackStack()
        nav.replaceRoot(AppScreen.PLAYLISTS)
        nav.push(AppScreen.PLAYLIST_DETAIL)

        // Simulates onDeletePlaylist calling deletePlaylist (which closes) + closePlaylist again.
        assertEquals(AppScreen.PLAYLISTS, nav.pop(AppScreen.PLAYLIST_DETAIL))
        assertEquals(AppScreen.PLAYLISTS, nav.pop(AppScreen.PLAYLIST_DETAIL))
        assertEquals(AppScreen.PLAYLISTS, nav.current)
        assertEquals(AppScreen.PLAYLISTS, nav.pageUnder(AppScreen.PLAYLIST_DETAIL))
    }

    @Test
    fun chatNotificationChain_andShowcasePickSearch_behaveConsistently() {
        val nav = ScreenBackStack()
        nav.replaceChain(AppScreen.CHATS, AppScreen.CHAT)
        assertEquals(AppScreen.CHATS, nav.pageUnder(AppScreen.CHAT))
        assertEquals(AppScreen.CHATS, nav.pop(AppScreen.CHAT))
        assertNull(nav.pageUnder(AppScreen.CHATS))
        assertEquals(AppScreen.HOME, nav.pop(AppScreen.CHATS))

        // Profile showcase pick opens Search over Profile.
        nav.push(AppScreen.PROFILE)
        nav.push(AppScreen.SEARCH)
        assertEquals(AppScreen.PROFILE, nav.pageUnder(AppScreen.SEARCH))
        assertEquals(AppScreen.PROFILE, nav.pop(AppScreen.SEARCH))
        assertEquals(AppScreen.PROFILE, nav.pageUnder(AppScreen.SEARCH))

        // Direct openSearch replaces root over Home.
        nav.replaceRoot(AppScreen.SEARCH)
        assertNull(nav.pageUnder(AppScreen.SEARCH))
        assertEquals(AppScreen.HOME, nav.pop(AppScreen.SEARCH))
    }

    @Test
    fun repushingCurrentTopScreen_preservesStackBeneath() {
        val nav = ScreenBackStack()
        nav.replaceRoot(AppScreen.DOWNLOADS)
        nav.push(AppScreen.ARTIST_DETAIL)
        // Simulates retryArtist() or tapping a related artist on ARTIST_DETAIL.
        nav.push(AppScreen.ARTIST_DETAIL)

        assertEquals(AppScreen.DOWNLOADS, nav.pageUnder(AppScreen.ARTIST_DETAIL))
        assertEquals(AppScreen.DOWNLOADS, nav.pop(AppScreen.ARTIST_DETAIL))
    }

    @Test
    fun pushingNewScreenAfterPop_clearsStaleLastPopped() {
        val nav = ScreenBackStack()
        nav.replaceRoot(AppScreen.DOWNLOADS)
        nav.push(AppScreen.YTM_SET_DETAIL)
        assertEquals(AppScreen.DOWNLOADS, nav.pop(AppScreen.YTM_SET_DETAIL))
        assertEquals(AppScreen.HOME, nav.pop(AppScreen.DOWNLOADS))

        // Now open an album directly from Home: must NOT see stale DOWNLOADS under it.
        nav.push(AppScreen.YTM_SET_DETAIL)
        assertNull(nav.pageUnder(AppScreen.YTM_SET_DETAIL))
    }
}
