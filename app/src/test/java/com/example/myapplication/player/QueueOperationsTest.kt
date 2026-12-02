package com.example.myapplication.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueOperationsTest {

    private data class Track(val id: Long, val title: String = "T$id")

    private val t1 = Track(1)
    private val t2 = Track(2)
    private val t3 = Track(3)
    private val t4 = Track(4)
    private val t5 = Track(5)

    // ------------------------------------------------------------------------- removeAt

    @Test
    fun removeBeforeCurrentAdjustsCurrentIndexWithoutRestart() {
        val res = QueueOperations.removeAt(listOf(t1, t2, t3, t4), removeIndex = 0, currentIndex = 2)!!
        assertEquals(listOf(t2, t3, t4), res.updatedQueue)
        assertEquals(t1, res.removedItem)
        assertFalse(res.removedWasCurrent)
        assertEquals(1, res.newCurrentIndex)
        assertFalse(res.shouldAdvanceToPrevious)
        assertFalse(res.shouldWrapToFirst)
    }

    @Test
    fun removeAfterCurrentPreservesCurrentIndex() {
        val res = QueueOperations.removeAt(listOf(t1, t2, t3, t4), removeIndex = 3, currentIndex = 1)!!
        assertEquals(listOf(t1, t2, t3), res.updatedQueue)
        assertEquals(t4, res.removedItem)
        assertFalse(res.removedWasCurrent)
        assertEquals(1, res.newCurrentIndex)
    }

    @Test
    fun removeCurrentInMiddleAdvancesToNextAtSameIndex() {
        val res = QueueOperations.removeAt(listOf(t1, t2, t3, t4), removeIndex = 1, currentIndex = 1)!!
        assertEquals(listOf(t1, t3, t4), res.updatedQueue)
        assertEquals(t2, res.removedItem)
        assertTrue(res.removedWasCurrent)
        assertEquals(1, res.newCurrentIndex)
        assertEquals(t3, res.updatedQueue[res.newCurrentIndex])
        assertFalse(res.shouldAdvanceToPrevious)
        assertFalse(res.shouldWrapToFirst)
    }

    @Test
    fun removeCurrentLastTrackStepsBackToPreviousWhenRepeatAllOff() {
        val res = QueueOperations.removeAt(listOf(t1, t2, t3), removeIndex = 2, currentIndex = 2, repeatAll = false)!!
        assertEquals(listOf(t1, t2), res.updatedQueue)
        assertTrue(res.removedWasCurrent)
        assertEquals(1, res.newCurrentIndex)
        assertEquals(t2, res.updatedQueue[res.newCurrentIndex])
        assertTrue(res.shouldAdvanceToPrevious)
        assertFalse(res.shouldWrapToFirst)
    }

    @Test
    fun removeCurrentLastTrackWrapsToFirstWhenRepeatAllOn() {
        val res = QueueOperations.removeAt(listOf(t1, t2, t3), removeIndex = 2, currentIndex = 2, repeatAll = true)!!
        assertEquals(listOf(t1, t2), res.updatedQueue)
        assertTrue(res.removedWasCurrent)
        assertEquals(0, res.newCurrentIndex)
        assertEquals(t1, res.updatedQueue[res.newCurrentIndex])
        assertFalse(res.shouldAdvanceToPrevious)
        assertTrue(res.shouldWrapToFirst)
    }

    @Test
    fun removeSingleItemEmptiesQueueCleanly() {
        val res = QueueOperations.removeAt(listOf(t1), removeIndex = 0, currentIndex = 0)!!
        assertTrue(res.updatedQueue.isEmpty())
        assertTrue(res.removedWasCurrent)
        assertEquals(-1, res.newCurrentIndex)
    }

    @Test
    fun removeOutOfBoundsReturnsNull() {
        assertNull(QueueOperations.removeAt(emptyList<Track>(), 0, -1))
        assertNull(QueueOperations.removeAt(listOf(t1, t2), -1, 0))
        assertNull(QueueOperations.removeAt(listOf(t1, t2), 2, 0))
    }

    // ------------------------------------------------------------------------- playNext

    @Test
    fun playNextOnEmptyOrIdleStartsPlayingDirectly() {
        val emptyRes = QueueOperations.playNext(emptyList(), -1, t1) { it.id }
        assertEquals(QueueOperations.InsertAction.StartPlaying, emptyRes.action)
        assertEquals(listOf(t1), emptyRes.updatedQueue)
        assertEquals(0, emptyRes.newCurrentIndex)

        val idleRes = QueueOperations.playNext(listOf(t2, t3), -1, t1) { it.id }
        assertEquals(QueueOperations.InsertAction.StartPlaying, idleRes.action)
        assertEquals(listOf(t1), idleRes.updatedQueue)
    }

    @Test
    fun playNextInsertsImmediatelyAfterCurrentAndSupportsRapidBackToBackCalls() {
        val r1 = QueueOperations.playNext(listOf(t1, t2, t3), currentIndex = 0, track = t4) { it.id }
        assertEquals(QueueOperations.InsertAction.InsertAt(1), r1.action)
        assertEquals(listOf(t1, t4, t2, t3), r1.updatedQueue)
        assertEquals(0, r1.newCurrentIndex)

        val r2 = QueueOperations.playNext(r1.updatedQueue, currentIndex = r1.newCurrentIndex, track = t5) { it.id }
        assertEquals(QueueOperations.InsertAction.InsertAt(1), r2.action)
        assertEquals(listOf(t1, t5, t4, t2, t3), r2.updatedQueue)
        assertEquals(0, r2.newCurrentIndex)
    }

    @Test
    fun playNextMovesExistingTrackWithoutCreatingDuplicates() {
        // Track already ahead in queue -> moved right after current.
        val ahead = QueueOperations.playNext(listOf(t1, t2, t3, t4), currentIndex = 0, track = t4) { it.id }
        assertEquals(QueueOperations.InsertAction.Move(fromIndex = 3, toIndex = 1), ahead.action)
        assertEquals(listOf(t1, t4, t2, t3), ahead.updatedQueue)
        assertEquals(0, ahead.newCurrentIndex)

        // Track already before current -> moved right after current while current shifts left by 1.
        val before = QueueOperations.playNext(listOf(t1, t2, t3, t4), currentIndex = 2, track = t1) { it.id }
        assertEquals(QueueOperations.InsertAction.Move(fromIndex = 0, toIndex = 2), before.action)
        assertEquals(listOf(t2, t3, t1, t4), before.updatedQueue)
        assertEquals(1, before.newCurrentIndex)
        assertEquals(t3, before.updatedQueue[before.newCurrentIndex])
        assertEquals(t1, before.updatedQueue[before.newCurrentIndex + 1])

        // Already next -> no-op.
        val alreadyNext = QueueOperations.playNext(listOf(t1, t2, t3), currentIndex = 0, track = t2) { it.id }
        assertEquals(QueueOperations.InsertAction.AlreadyAtTarget, alreadyNext.action)

        // Currently playing -> no-op.
        val current = QueueOperations.playNext(listOf(t1, t2, t3), currentIndex = 1, track = t2) { it.id }
        assertEquals(QueueOperations.InsertAction.AlreadyPlaying, current.action)
    }

    // ------------------------------------------------------------------------- addToQueue & clearUpNext

    @Test
    fun addToQueueAppendsOrMovesExistingToEnd() {
        val emptyRes = QueueOperations.addToQueue(emptyList(), -1, t1) { it.id }
        assertEquals(QueueOperations.InsertAction.StartPlaying, emptyRes.action)

        val appended = QueueOperations.addToQueue(listOf(t1, t2), currentIndex = 0, track = t3) { it.id }
        assertEquals(QueueOperations.InsertAction.InsertAt(2), appended.action)
        assertEquals(listOf(t1, t2, t3), appended.updatedQueue)

        val movedFromHistory = QueueOperations.addToQueue(listOf(t1, t2, t3), currentIndex = 1, track = t1) { it.id }
        assertEquals(QueueOperations.InsertAction.Move(fromIndex = 0, toIndex = 2), movedFromHistory.action)
        assertEquals(listOf(t2, t3, t1), movedFromHistory.updatedQueue)
        assertEquals(0, movedFromHistory.newCurrentIndex)
        assertEquals(t2, movedFromHistory.updatedQueue[movedFromHistory.newCurrentIndex])

        val alreadyEnd = QueueOperations.addToQueue(listOf(t1, t2, t3), currentIndex = 0, track = t3) { it.id }
        assertEquals(QueueOperations.InsertAction.AlreadyAtTarget, alreadyEnd.action)
    }

    @Test
    fun clearUpNextRemovesEverythingAfterCurrent() {
        val res = QueueOperations.clearUpNext(listOf(t1, t2, t3, t4), currentIndex = 1)!!
        assertEquals(listOf(t1, t2), res.keptQueue)
        assertEquals(listOf(t3, t4), res.removedItems)
        assertEquals(2, res.removeFromIndex)
        assertEquals(4, res.removeToIndexExclusive)

        assertNull(QueueOperations.clearUpNext(listOf(t1, t2), currentIndex = 1))
        assertNull(QueueOperations.clearUpNext(emptyList<Track>(), currentIndex = -1))
    }

    // ------------------------------------------------------------------------- My Wave / Radio tail reconciliation

    @Test
    fun radioTailReconciliationSurvivesRemovingTailOrPlayNextInsertion() {
        // Removing a non-tail track keeps the existing tailId intact.
        assertEquals(
            4L,
            QueueOperations.reconcileRadioTailId(listOf(t1, t3, t4), currentTailId = 4L) { it.id }
        )
        // Removing the tail track reassigns tailId to the new last track so My Wave keeps refilling!
        assertEquals(
            3L,
            QueueOperations.reconcileRadioTailId(listOf(t1, t2, t3), currentTailId = 4L) { it.id }
        )
        // playNext inserted t5 after t1 in [t1, t5, t2, t3, t4]: tailId remains 4L.
        assertEquals(
            4L,
            QueueOperations.reconcileRadioTailId(listOf(t1, t5, t2, t3, t4), currentTailId = 4L) { it.id }
        )
        // Empty queue clears tailId.
        assertNull(QueueOperations.reconcileRadioTailId(emptyList<Track>(), currentTailId = 4L) { it.id })
    }

    // ------------------------------------------------------------------------- Initial scroll index

    @Test
    fun initialQueueScrollIndexAccountsForHeadersAndBounds() {
        assertEquals(0, QueueOperations.initialQueueScrollIndex(queueSize = 0, currentQueueIndex = -1, headerCount = 0))
        assertEquals(0, QueueOperations.initialQueueScrollIndex(queueSize = 10, currentQueueIndex = -1, headerCount = 1))
        // Playing track 0 with header keeps header visible at top.
        assertEquals(0, QueueOperations.initialQueueScrollIndex(queueSize = 10, currentQueueIndex = 0, headerCount = 1))
        // Playing track 12 without header opens at item 12.
        assertEquals(12, QueueOperations.initialQueueScrollIndex(queueSize = 30, currentQueueIndex = 12, headerCount = 0))
        // Playing track 12 with 1 header item (note) opens at LazyColumn item 13.
        assertEquals(13, QueueOperations.initialQueueScrollIndex(queueSize = 30, currentQueueIndex = 12, headerCount = 1))
    }

    // ------------------------------------------------------------------------- Listen Together guest URL validation

    @Test
    fun validateGuestStreamUrlAcceptsSpotifySourcesAndRejectsUnsafeUrls() {
        // Spotify resolved to YouTube: works even with zero signed-in services on guest.
        assertEquals(
            "ytmusic://track/dQw4w9WgXcQ",
            QueueOperations.validateGuestStreamUrl(
                hostUrl = "ytmusic://track/dQw4w9WgXcQ",
                isSpotify = true,
                isYandex = false,
                hasYandexToken = false,
                hasSoundCloudClientId = false
            )
        )
        // Spotify resolved to Yandex HTTPS: accepted even when guest HAS Yandex so both play the exact same audio.
        assertEquals(
            "https://s123.storage.yandex.net/get-mp3/abc/123.mp3",
            QueueOperations.validateGuestStreamUrl(
                hostUrl = "https://s123.storage.yandex.net/get-mp3/abc/123.mp3",
                isSpotify = true,
                isYandex = false,
                hasYandexToken = true,
                hasSoundCloudClientId = false
            )
        )
        // Spotify resolved to SoundCloud CDN HTTPS: accepted without guest SC login.
        assertEquals(
            "https://cf-media.sndcdn.com/track.mp3?Policy=abc",
            QueueOperations.validateGuestStreamUrl(
                hostUrl = "https://cf-media.sndcdn.com/track.mp3?Policy=abc",
                isSpotify = true,
                isYandex = false,
                hasYandexToken = false,
                hasSoundCloudClientId = false
            )
        )
        // Spotify SoundCloud placeholder requires guest SoundCloud clientId.
        assertNull(
            QueueOperations.validateGuestStreamUrl(
                hostUrl = "soundcloud://track/12345678",
                isSpotify = true,
                isYandex = false,
                hasYandexToken = false,
                hasSoundCloudClientId = false
            )
        )
        assertEquals(
            "soundcloud://track/12345678",
            QueueOperations.validateGuestStreamUrl(
                hostUrl = "soundcloud://track/12345678",
                isSpotify = true,
                isYandex = false,
                hasYandexToken = false,
                hasSoundCloudClientId = true
            )
        )
        // Unsafe or malformed URLs are always rejected.
        assertNull(QueueOperations.validateGuestStreamUrl("file:///etc/passwd", true, false, false, false))
        assertNull(QueueOperations.validateGuestStreamUrl("content://media/external/audio/1", true, false, false, false))
        assertNull(QueueOperations.validateGuestStreamUrl("https://evil.example.com/a.mp3", true, false, false, false))
        assertNull(QueueOperations.validateGuestStreamUrl("ytmusic://track/bad", true, false, false, false))
    }

    // ------------------------------------------------------------------------- Variant C timeline & Undo restore

    @Test
    fun classifyTimelineNodeDistinguishesHistoryCurrentPinnedAndUpcoming() {
        val pinned = setOf(20L, 40L)

        // Radio / My Wave active: pinned upcoming track gets PINNED_UPCOMING; pinned history stays HISTORY.
        assertEquals(
            QueueOperations.TimelineNodeKind.HISTORY,
            QueueOperations.classifyTimelineNode(index = 0, currentIndex = 2, trackId = 20L, isRadioActive = true, pinnedIds = pinned)
        )
        assertEquals(
            QueueOperations.TimelineNodeKind.CURRENT,
            QueueOperations.classifyTimelineNode(index = 2, currentIndex = 2, trackId = 30L, isRadioActive = true, pinnedIds = pinned)
        )
        assertEquals(
            QueueOperations.TimelineNodeKind.PINNED_UPCOMING,
            QueueOperations.classifyTimelineNode(index = 3, currentIndex = 2, trackId = 40L, isRadioActive = true, pinnedIds = pinned)
        )
        assertEquals(
            QueueOperations.TimelineNodeKind.UPCOMING,
            QueueOperations.classifyTimelineNode(index = 4, currentIndex = 2, trackId = 50L, isRadioActive = true, pinnedIds = pinned)
        )

        // Normal queue (non-radio): pinned set does not highlight normal upcoming rows.
        assertEquals(
            QueueOperations.TimelineNodeKind.UPCOMING,
            QueueOperations.classifyTimelineNode(index = 3, currentIndex = 2, trackId = 40L, isRadioActive = false, pinnedIds = pinned)
        )

        // Negative / missing current index treats every row as UPCOMING (or PINNED_UPCOMING if radio).
        assertEquals(
            QueueOperations.TimelineNodeKind.UPCOMING,
            QueueOperations.classifyTimelineNode(index = 0, currentIndex = -1, trackId = 10L, isRadioActive = false, pinnedIds = pinned)
        )
    }

    @Test
    fun restoreTrackAtHandlesBeforeCurrentAfterCurrentEmptyAndDuplicates() {
        val queue = listOf(10L, 20L, 30L)

        // Restore before current (index 0, currentIndex 1 -> shifts current to 2).
        val before = QueueOperations.restoreTrackAt(queue, currentIndex = 1, track = 5L, targetIndex = 0) { it }
        assertNotNull(before)
        assertEquals(listOf(5L, 10L, 20L, 30L), before!!.updatedQueue)
        assertEquals(0, before.insertIndex)
        assertEquals(2, before.newCurrentIndex)
        assertFalse(before.needsStartPlaying)

        // Restore after current (index 2, currentIndex 1 -> keeps current at 1).
        val after = QueueOperations.restoreTrackAt(queue, currentIndex = 1, track = 25L, targetIndex = 2) { it }
        assertNotNull(after)
        assertEquals(listOf(10L, 20L, 25L, 30L), after!!.updatedQueue)
        assertEquals(2, after.insertIndex)
        assertEquals(1, after.newCurrentIndex)
        assertFalse(after.needsStartPlaying)

        // Out-of-bounds target clamps safely to end of queue.
        val clamped = QueueOperations.restoreTrackAt(queue, currentIndex = 0, track = 99L, targetIndex = 99) { it }
        assertNotNull(clamped)
        assertEquals(listOf(10L, 20L, 30L, 99L), clamped!!.updatedQueue)
        assertEquals(3, clamped.insertIndex)

        // Restore into empty queue flags needsStartPlaying = true.
        val emptyRestore = QueueOperations.restoreTrackAt(emptyList(), currentIndex = -1, track = 7L, targetIndex = 0) { it }
        assertNotNull(emptyRestore)
        assertEquals(listOf(7L), emptyRestore!!.updatedQueue)
        assertEquals(0, emptyRestore.insertIndex)
        assertEquals(0, emptyRestore.newCurrentIndex)
        assertTrue(emptyRestore.needsStartPlaying)

        // Already present track ID returns null (idempotent Undo).
        assertNull(QueueOperations.restoreTrackAt(queue, currentIndex = 1, track = 20L, targetIndex = 1) { it })
    }

    @Test
    fun restoreClearedUpNextReinsertsRightAfterCurrentAndDeduplicatesWaveRefills() {
        // After clearUpNext on [1, 2], wave refilled track 4 ahead of Undo.
        val queue = listOf(1L, 2L, 4L)
        val cleared = listOf(3L, 4L, 5L, 5L)

        val result = QueueOperations.restoreClearedUpNext(queue, currentIndex = 1, removedTracks = cleared) { it }
        assertNotNull(result)
        assertEquals(2, result!!.insertIndex)
        assertEquals(listOf(3L, 5L), result.itemsToInsert)
        assertEquals(listOf(1L, 2L, 3L, 5L, 4L), result.updatedQueue)

        // All removed tracks already back in queue -> null no-op.
        assertNull(QueueOperations.restoreClearedUpNext(listOf(1L, 2L, 3L), currentIndex = 0, removedTracks = listOf(2L, 3L)) { it })
        // Empty removed list -> null no-op.
        assertNull(QueueOperations.restoreClearedUpNext(queue, currentIndex = 1, removedTracks = emptyList()) { it })
    }
}
