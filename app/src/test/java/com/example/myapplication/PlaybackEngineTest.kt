package com.example.myapplication

import com.example.myapplication.data.ActionErrorClassifier
import com.example.myapplication.data.ActionOutcome
import com.example.myapplication.data.ActionQueueNotice
import com.example.myapplication.data.CrossServiceRadioFilter
import com.example.myapplication.data.FilePendingActionStore
import com.example.myapplication.data.MultiServiceWaveMixer
import com.example.myapplication.data.PendingAction
import com.example.myapplication.data.PendingActionKind
import com.example.myapplication.data.PendingActionQueue
import com.example.myapplication.data.PendingActionService
import com.example.myapplication.data.PendingActionStore
import com.example.myapplication.data.PlaybackSessionGate
import com.example.myapplication.data.SPOTIFY_TRACK
import com.example.myapplication.data.SoundCloudTrack
import com.example.myapplication.data.SoundCloudUser
import com.example.myapplication.data.SoundCloudWebRequests
import com.example.myapplication.data.SpotifyFailure
import com.example.myapplication.data.WaveSource
import com.example.myapplication.data.YT_TRACK_URN
import com.example.myapplication.data.YandexArtist
import com.example.myapplication.data.YandexRotorFilter
import com.example.myapplication.data.YandexRotorItem
import com.example.myapplication.data.YandexTrack
import com.example.myapplication.data.YtMusicException
import com.example.myapplication.data.buildRadioHistorySnapshot
import com.example.myapplication.data.social.SupabaseException
import com.example.myapplication.data.wavePlayFingerprint
import com.example.myapplication.data.yandexTrackId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLException
import kotlin.random.Random

class PlaybackEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class InMemoryActionStore(initial: List<PendingAction> = emptyList()) : PendingActionStore {
        private var stored: List<PendingAction> = initial.toList()
        override fun read(): List<PendingAction> = stored.toList()
        override fun write(actions: List<PendingAction>) {
            stored = actions.toList()
        }
    }

    private fun track(
        id: Long,
        urn: String,
        title: String,
        artist: String,
        durationMs: Long = 180_000L
    ) = SoundCloudTrack(
        id = id,
        urn = urn,
        kind = "track",
        title = title,
        duration = durationMs,
        user = SoundCloudUser(username = artist),
        streamable = true
    )

    private fun httpException(code: Int, body: String = "error"): HttpException {
        val response = Response.error<Unit>(code, body.toResponseBody("application/json".toMediaType()))
        return HttpException(response)
    }

    // region 1. My Wave / Radio Stop-Cock

    @Test
    fun stopCockCancelsDelayedWaveWhenManualTrackStarts() = runTest {
        val gate = PlaybackSessionGate()
        val waveNetworkResult = CompletableDeferred<String>()
        var currentlyPlaying = "idle"
        var waveStartingSpinner = false

        // 1. User taps My Wave on slow internet
        val waveGen = gate.beginAsyncRadioStart()
        waveStartingSpinner = true
        val waveJob = launch {
            try {
                val pickedTrack = waveNetworkResult.await()
                if (!gate.isGenerationActive(waveGen)) return@launch
                currentlyPlaying = pickedTrack
            } finally {
                if (gate.isGenerationActive(waveGen)) waveStartingSpinner = false
            }
        }
        gate.registerWaveJob(waveGen, waveJob)
        testScheduler.runCurrent()
        assertTrue(waveJob.isActive)
        assertTrue(waveStartingSpinner)

        // 2. While My Wave is still fetching, user taps a manual track
        val manualGen = gate.beginManualPlayback()
        waveStartingSpinner = false
        currentlyPlaying = "manual-track-42"

        assertTrue(manualGen > waveGen)
        assertFalse(gate.isGenerationActive(waveGen))
        assertTrue(gate.isGenerationActive(manualGen))
        assertTrue(waveJob.isCancelled)
        assertFalse(waveStartingSpinner)

        // 3. Even if the slow network callback resolves afterward, it can NEVER overwrite manual playback
        waveNetworkResult.complete("wave-track-999")
        testScheduler.advanceUntilIdle()
        assertEquals("manual-track-42", currentlyPlaying)
        assertFalse(waveStartingSpinner)

        // Even an uncancelled external callback guarded by gate.isGenerationActive must abort
        if (gate.isGenerationActive(waveGen)) {
            currentlyPlaying = "stale-callback-overwrite"
        }
        assertEquals("manual-track-42", currentlyPlaying)
    }

    @Test
    fun stopCockImmediatelyCancelsStaleJobRegisteredAfterManualPlayback() = runTest {
        val gate = PlaybackSessionGate()
        val waveGen = gate.beginAsyncRadioStart()

        // User starts a manual track before the wave coroutine even registers its job handle
        gate.beginManualPlayback()

        val staleJob = launch { CompletableDeferred<Unit>().await() }
        gate.registerWaveJob(waveGen, staleJob)
        assertTrue(staleJob.isCancelled)
    }

    @Test
    fun stopCockPreservesLinkAttachedRadioOnlyForMatchingSeedUntilOverridden() = runTest {
        val gate = PlaybackSessionGate()
        val seedId = 777L

        // openLink flow: playFromLink starts manual playback, then immediately attaches radio for seedId
        gate.beginManualPlayback()
        val radioGen = gate.beginAsyncRadioStart(seedTrackId = seedId)
        val radioJob = launch { CompletableDeferred<Unit>().await() }
        gate.registerRadioJob(radioGen, radioJob, seedTrackId = seedId)
        testScheduler.runCurrent()

        assertTrue(gate.isAttachedSeed(seedId))
        // When playFromLink finishes resolving and clears previous radios with keepAttachedRadioForSeedId = seedId
        gate.beginManualPlayback(keepAttachedRadioForSeedId = seedId)
        assertTrue(radioJob.isActive)

        // Now user manually taps a different track (no keepAttachedRadioForSeedId) -> radio MUST cancel
        gate.beginManualPlayback()
        assertTrue(radioJob.isCancelled)
        assertFalse(gate.isAttachedSeed(seedId))
    }

    @Test
    fun stopCockCancelsInFlightRefillAndAutoContinueOnManualPlay() = runTest {
        val gate = PlaybackSessionGate()
        val radioGen = gate.beginAsyncRadioStart()
        val refillJob = launch { CompletableDeferred<Unit>().await() }
        val continueJob = launch { CompletableDeferred<Unit>().await() }
        gate.registerRefillJob(radioGen, refillJob)
        gate.registerContinueJob(radioGen, continueJob)
        testScheduler.runCurrent()

        assertTrue(refillJob.isActive)
        assertTrue(continueJob.isActive)

        gate.beginManualPlayback()
        assertTrue(refillJob.isCancelled)
        assertTrue(continueJob.isCancelled)
        assertFalse(gate.isGenerationActive(radioGen))
    }

    // endregion

    // region 2. Smart Pending Action Queue

    @Test
    fun classifiesTransientNetworkErrorsVsPermanentServiceRejectionsStrictly() {
        // Transient network exceptions -> MUST queue for retry
        val transientErrors = listOf(
            UnknownHostException("api.music.yandex.net"),
            SocketTimeoutException("timeout"),
            ConnectException("unreachable"),
            SSLException("connection reset by peer"),
            IOException("broken pipe"),
            httpException(408),
            httpException(429),
            httpException(500),
            httpException(502),
            httpException(503),
            YtMusicException(429, "rate limited"),
            YtMusicException(503, "backend unavailable"),
            SpotifyFailure("Rate limited", status = 429),
            SpotifyFailure("Server error", status = 502),
            SupabaseException(0, "network", "No connection")
        )
        for (error in transientErrors) {
            val outcome = ActionErrorClassifier.classifyThrowable(error, PendingActionService.YANDEX)
            assertTrue("Expected TransientFailure for $error, got $outcome", outcome is ActionOutcome.TransientFailure)
        }

        // SoundCloud WebView transient failures
        assertTrue(ActionErrorClassifier.classifySoundCloudWebResult(null) is ActionOutcome.TransientFailure)
        assertTrue(
            ActionErrorClassifier.classifySoundCloudWebResult(SoundCloudWebRequests.Result(0, "TypeError: Failed to fetch"))
                is ActionOutcome.TransientFailure
        )
        assertTrue(
            ActionErrorClassifier.classifySoundCloudWebResult(SoundCloudWebRequests.Result(503, "Service Unavailable"))
                is ActionOutcome.TransientFailure
        )

        // Permanent service rejections -> MUST NOT retry as network failure!
        // Note: SpotifyFailure and SupabaseException both extend IOException — verify they are NOT misclassified!
        val permanentErrors = listOf(
            httpException(400) to PendingActionService.YANDEX,
            httpException(401) to PendingActionService.YANDEX,
            httpException(403) to PendingActionService.SOUNDCLOUD,
            httpException(404) to PendingActionService.SOUNDCLOUD,
            httpException(422) to PendingActionService.YANDEX,
            httpException(451) to PendingActionService.YANDEX,
            YtMusicException(401, "unauthorized") to PendingActionService.YOUTUBE,
            YtMusicException(403, "forbidden") to PendingActionService.YOUTUBE,
            SpotifyFailure("Unauthorized", status = 401) to PendingActionService.SPOTIFY,
            SpotifyFailure("Forbidden", status = 403) to PendingActionService.SPOTIFY,
            SpotifyFailure("GraphQL refused access", status = null) to PendingActionService.SPOTIFY,
            SupabaseException(403, "42501", "RLS policy violation") to PendingActionService.SUPABASE,
            SupabaseException(400, "22P02", "invalid syntax") to PendingActionService.SUPABASE
        )
        for ((error, svc) in permanentErrors) {
            val outcome = ActionErrorClassifier.classifyThrowable(error, svc)
            assertTrue("Expected PermanentFailure for $error on $svc, got $outcome", outcome is ActionOutcome.PermanentFailure)
        }

        // DataDome captcha/ban on SoundCloud -> PermanentFailure with isAntiBot = true
        val ddBan = SoundCloudWebRequests.Result(403, """{"url":"https://geo.captcha-delivery.com/captcha/?t=bv"}""")
        val ddOutcome = ActionErrorClassifier.classifySoundCloudWebResult(ddBan)
        assertTrue(ddOutcome is ActionOutcome.PermanentFailure)
        assertTrue((ddOutcome as ActionOutcome.PermanentFailure).isAntiBot)
        assertNotNull(ddOutcome.captchaUrl)

        // 404 on unlike/unfollow is idempotent success
        val notFoundUnlike = ActionErrorClassifier.classifyThrowable(
            httpException(404),
            PendingActionService.SOUNDCLOUD,
            allowNotFoundAsSuccess = true
        )
        assertEquals(ActionOutcome.Success, notFoundUnlike)
    }

    @Test
    fun coalescesOppositeIntentsOnSameTrackAndArtistToLatestIntent() {
        val now = AtomicLong(1_000_000L)
        val queue = PendingActionQueue(InMemoryActionStore(), clock = now::get)

        val likeKey = PendingAction.trackLikeKey(PendingActionService.YANDEX, "12345:99")
        queue.enqueue(
            PendingAction(
                coalesceKey = likeKey,
                service = PendingActionService.YANDEX,
                kind = PendingActionKind.TRACK_LIKE,
                targetId = "12345:99",
                label = "Test Song"
            )
        )
        assertEquals(1, queue.pendingCount.value)
        assertEquals(PendingActionKind.TRACK_LIKE, queue.pendingForKey(likeKey)?.kind)

        // Opposite action (unlike) collapses to a single entry with the latest intent
        now.addAndGet(500L)
        queue.enqueue(
            PendingAction(
                coalesceKey = likeKey,
                service = PendingActionService.YANDEX,
                kind = PendingActionKind.TRACK_UNLIKE,
                targetId = "12345:99",
                label = "Test Song"
            )
        )
        assertEquals(1, queue.pendingCount.value)
        assertEquals(PendingActionKind.TRACK_UNLIKE, queue.pendingForKey(likeKey)?.kind)

        // Follow -> Unfollow -> Follow on same artist collapses to single ARTIST_FOLLOW
        val followKey = PendingAction.artistFollowKey(PendingActionService.SPOTIFY, "spotify:artist:4Z8W4fKeB5YxbusRsdQVPb")
        queue.enqueue(
            PendingAction(
                coalesceKey = followKey,
                service = PendingActionService.SPOTIFY,
                kind = PendingActionKind.ARTIST_FOLLOW,
                targetId = "spotify:artist:4Z8W4fKeB5YxbusRsdQVPb"
            )
        )
        queue.enqueue(
            PendingAction(
                coalesceKey = followKey,
                service = PendingActionService.SPOTIFY,
                kind = PendingActionKind.ARTIST_UNFOLLOW,
                targetId = "spotify:artist:4Z8W4fKeB5YxbusRsdQVPb"
            )
        )
        queue.enqueue(
            PendingAction(
                coalesceKey = followKey,
                service = PendingActionService.SPOTIFY,
                kind = PendingActionKind.ARTIST_FOLLOW,
                targetId = "spotify:artist:4Z8W4fKeB5YxbusRsdQVPb"
            )
        )
        assertEquals(2, queue.pendingCount.value)
        assertEquals(PendingActionKind.ARTIST_FOLLOW, queue.pendingForKey(followKey)?.kind)
    }

    @Test
    fun persistsQueueToDiskAcrossRestartAndFlushesCleanlyOnReconnect() = runTest {
        val file = tempFolder.newFile("pending_actions.json").apply { delete() }
        val now = AtomicLong(2_000_000L)

        // Session 1: offline like + offline follow
        val queue1 = PendingActionQueue(FilePendingActionStore(file), clock = now::get)
        val likeAction = PendingAction(
            coalesceKey = PendingAction.trackLikeKey(PendingActionService.YOUTUBE, "dQw4w9WgXcQ"),
            service = PendingActionService.YOUTUBE,
            kind = PendingActionKind.TRACK_LIKE,
            targetId = "dQw4w9WgXcQ",
            label = "Never Gonna Give You Up"
        )
        val outcome = queue1.executeOrEnqueue(likeAction) { throw UnknownHostException("offline") }
        assertTrue(outcome is ActionOutcome.TransientFailure)
        assertEquals(1, queue1.pendingCount.value)
        assertTrue(queue1.notice.value is ActionQueueNotice.QueuedForNetwork)
        assertTrue(file.isFile)

        // Session 2: recreate queue from disk after app restart
        val queue2 = PendingActionQueue(FilePendingActionStore(file), clock = now::get)
        assertEquals(1, queue2.pendingCount.value)
        assertEquals("dQw4w9WgXcQ", queue2.snapshot().single().targetId)

        // Before backoff elapses, non-forced flush does not fire prematurely
        var attempts = 0
        val earlyReport = queue2.flush(forceAll = false) {
            attempts++
            ActionOutcome.Success
        }
        assertEquals(0, attempts)
        assertEquals(1, earlyReport.remaining)

        // Network returns -> resetBackoffForReconnect + flush succeeds and clears persistence & notice
        queue2.resetBackoffForReconnect()
        val reconnectReport = queue2.flush(forceAll = true) {
            attempts++
            ActionOutcome.Success
        }
        assertEquals(1, attempts)
        assertEquals(1, reconnectReport.succeeded)
        assertEquals(0, reconnectReport.remaining)
        assertEquals(0, queue2.pendingCount.value)
        assertNull(queue2.notice.value)
        assertFalse(file.exists())
    }

    @Test
    fun serviceRejectionIsNotEnqueuedAndEmitsDistinctRejectedNotice() = runTest {
        val queue = PendingActionQueue(InMemoryActionStore())
        val action = PendingAction(
            coalesceKey = PendingAction.artistFollowKey(PendingActionService.SOUNDCLOUD, "999"),
            service = PendingActionService.SOUNDCLOUD,
            kind = PendingActionKind.ARTIST_FOLLOW,
            targetId = "999",
            label = "Artist 999"
        )

        val outcome = queue.executeOrEnqueue(action) { throw httpException(403) }
        assertTrue(outcome is ActionOutcome.PermanentFailure)
        assertEquals(0, queue.pendingCount.value)
        assertTrue(queue.snapshot().isEmpty())

        val notice = queue.notice.value
        assertTrue(notice is ActionQueueNotice.RejectedByService)
        assertEquals(403, (notice as ActionQueueNotice.RejectedByService).httpCode)
        assertEquals(PendingActionService.SOUNDCLOUD, notice.service)
    }

    @Test
    fun flushPreservesNewerCoalescedUserIntentArrivingMidFlight() = runTest {
        val now = AtomicLong(3_000_000L)
        val queue = PendingActionQueue(InMemoryActionStore(), clock = now::get)
        val key = PendingAction.trackLikeKey(PendingActionService.SPOTIFY, "${SPOTIFY_TRACK}4uLU6hMCjMI75M1A2tKUQC")

        queue.enqueue(
            PendingAction(
                coalesceKey = key,
                service = PendingActionService.SPOTIFY,
                kind = PendingActionKind.TRACK_LIKE,
                targetId = "${SPOTIFY_TRACK}4uLU6hMCjMI75M1A2tKUQC"
            )
        )
        queue.resetBackoffForReconnect()

        val inFlightStarted = CompletableDeferred<Unit>()
        val releaseInFlight = CompletableDeferred<Unit>()

        val flushJob = async {
            queue.flush(forceAll = true) {
                inFlightStarted.complete(Unit)
                releaseInFlight.await()
                ActionOutcome.Success
            }
        }
        inFlightStarted.await()

        // While TRACK_LIKE is still in flight, user taps Unlike!
        queue.enqueue(
            PendingAction(
                coalesceKey = key,
                service = PendingActionService.SPOTIFY,
                kind = PendingActionKind.TRACK_UNLIKE,
                targetId = "${SPOTIFY_TRACK}4uLU6hMCjMI75M1A2tKUQC"
            )
        )

        releaseInFlight.complete(Unit)
        flushJob.await()

        // Newer TRACK_UNLIKE intent MUST still be queued and NOT erased by the older like finishing!
        assertEquals(1, queue.pendingCount.value)
        assertEquals(PendingActionKind.TRACK_UNLIKE, queue.pendingForKey(key)?.kind)
    }

    @Test
    fun flushAppliesBoundedBackoffIsolatesFailingServiceAndPrunesExpiredFeedback() = runTest {
        assertEquals(5_000L, PendingActionQueue.computeBackoffMs(1))
        assertEquals(10_000L, PendingActionQueue.computeBackoffMs(2))
        assertEquals(20_000L, PendingActionQueue.computeBackoffMs(3))
        assertEquals(PendingActionQueue.MAX_BACKOFF_MS, PendingActionQueue.computeBackoffMs(10))

        val now = AtomicLong(5_000_000L)
        val queue = PendingActionQueue(InMemoryActionStore(), clock = now::get)

        // Expired radio feedback (created 20 min ago) should be pruned cleanly
        queue.enqueue(
            PendingAction(
                coalesceKey = PendingAction.radioFeedbackKey(PendingActionService.YANDEX, "sess1", "10", "skip"),
                service = PendingActionService.YANDEX,
                kind = PendingActionKind.RADIO_FEEDBACK,
                targetId = "10",
                silent = true,
                createdAtMs = now.get() - (20 * 60_000L)
            ),
            emitNotice = false
        )
        // Two Yandex likes (Yandex fails transiently -> second Yandex item short-circuited)
        queue.enqueue(
            PendingAction(
                coalesceKey = PendingAction.trackLikeKey(PendingActionService.YANDEX, "1"),
                service = PendingActionService.YANDEX,
                kind = PendingActionKind.TRACK_LIKE,
                targetId = "1"
            )
        )
        queue.enqueue(
            PendingAction(
                coalesceKey = PendingAction.trackLikeKey(PendingActionService.YANDEX, "2"),
                service = PendingActionService.YANDEX,
                kind = PendingActionKind.TRACK_LIKE,
                targetId = "2"
            )
        )
        // One Spotify like (Spotify is healthy -> should STILL flush in the same round!)
        queue.enqueue(
            PendingAction(
                coalesceKey = PendingAction.trackLikeKey(PendingActionService.SPOTIFY, "${SPOTIFY_TRACK}4uLU6hMCjMI75M1A2tKUQ1"),
                service = PendingActionService.SPOTIFY,
                kind = PendingActionKind.TRACK_LIKE,
                targetId = "${SPOTIFY_TRACK}4uLU6hMCjMI75M1A2tKUQ1"
            )
        )
        queue.resetBackoffForReconnect()

        val executed = mutableListOf<String>()
        val report = queue.flush(forceAll = true) { action ->
            executed += "${action.service}:${action.targetId}"
            if (action.service == PendingActionService.YANDEX) {
                throw SocketTimeoutException("yandex timeout")
            } else {
                ActionOutcome.Success
            }
        }

        assertEquals(1, report.expired)
        assertEquals(1, report.succeeded)
        assertEquals(2, report.deferred)
        assertEquals(2, report.remaining)
        // Yandex item #2 was skipped once Yandex #1 timed out, while Spotify still succeeded!
        assertEquals(listOf("YANDEX:1", "SPOTIFY:${SPOTIFY_TRACK}4uLU6hMCjMI75M1A2tKUQ1"), executed)
    }

    // endregion

    // region 3. Radio Already-Listened Tracks Dedup

    @Test
    fun radioFiltersAlreadyListenedTracksAcrossServicesByIdFingerprintPlayLogAndIsrc() {
        val listenedYt = track(-2_000_000_000_001L, "${YT_TRACK_URN}vidAAA11111", "Heronwater - Зависим (Official Audio)", "Heronwater - Topic")
        val listenedSc = track(55501L, "soundcloud:tracks:55501", "Midnight City", "M83")
        val listenedSpSingle = track(-4_000_000_000_001L, "${SPOTIFY_TRACK}1111111111111111111111", "Blinding Lights", "The Weeknd")

        val isrcs = mapOf(
            listenedSpSingle.id to "USUG11904206",
            -4_000_000_000_002L to "USUG11904206" // Album reissue with different Spotify ID & title variant, SAME ISRC!
        )
        val snapshot = buildRadioHistorySnapshot(
            listeningHistory = listOf(listenedYt, listenedSc, listenedSpSingle),
            playLogEntries = listOf(
                Triple(yandexTrackId("88801"), "PlayLog Song", "PlayLog Artist")
            ),
            yandexWaveHeard = listOf("77701:1"),
            isrcLookup = { isrcs[it.id] }
        )

        assertEquals("playlog artist::playlog song", wavePlayFingerprint("PlayLog Song", "PlayLog Artist"))
        assertTrue(snapshot.yandexHeardIds.any { it.substringBefore(':') == "88801" })
        assertTrue(snapshot.yandexHeardIds.any { it.substringBefore(':') == "77701" })

        val seed = track(-4_000_000_000_010L, "${SPOTIFY_TRACK}2222222222222222222222", "Seed Track", "Seed Artist")
        val mixer = MultiServiceWaveMixer(
            random = Random(42),
            initialSeenIds = snapshot.heardIds,
            initialSeenFingerprints = snapshot.heardFingerprints,
            initialSeenIsrcs = snapshot.heardIsrcs,
            initialRecentIds = snapshot.recentIds,
            initialRecentFingerprints = snapshot.recentFingerprints,
            isrcResolver = { isrcs[it.id] }
        )
        mixer.markQueued(listOf(seed))

        // Candidates returned by Spotify Radio include cross-service repeats, ISRC reissue, PlayLog repeat, and 2 fresh songs
        val spCopyOfYt = track(-4_000_000_000_101L, "${SPOTIFY_TRACK}3333333333333333333333", "Зависим [Explicit]", "Heronwater")
        val spCopyOfSc = track(-4_000_000_000_102L, "${SPOTIFY_TRACK}4444444444444444444444", "Midnight City - Remastered", "M83")
        val spAlbumReissue = track(-4_000_000_000_002L, "${SPOTIFY_TRACK}5555555555555555555555", "Blinding Lights (Album Edition)", "The Weeknd")
        val spCopyOfPlayLog = track(-4_000_000_000_103L, "${SPOTIFY_TRACK}6666666666666666666666", "PlayLog Song", "PlayLog Artist")
        val fresh1 = track(-4_000_000_000_201L, "${SPOTIFY_TRACK}7777777777777777777777", "Brand New One", "Fresh Artist 1")
        val fresh2 = track(-4_000_000_000_202L, "${SPOTIFY_TRACK}8888888888888888888888", "Brand New Two", "Fresh Artist 2")

        val batch = mixer.mix(
            byService = mapOf(
                WaveSource.SPOTIFY to listOf(seed, spCopyOfYt, spCopyOfSc, spAlbumReissue, spCopyOfPlayLog, fresh1, fresh2)
            ),
            targetCount = 10
        )

        // ONLY the 2 fresh unheard tracks are returned; ZERO already-listened tracks leak in even though batch.size < targetCount!
        assertEquals(setOf(fresh1.id, fresh2.id), batch.map { it.id }.toSet())
    }

    @Test
    fun radioFallsBackGracefullyOnlyWhenEntirePoolExhaustedProtectingRecentAndSessionTracks() {
        // 20 tracks in ListeningHistory (newest first: track 20..1)
        val historyNewestFirst = (20 downTo 1).map { i ->
            track(1000L + i, "soundcloud:tracks:${1000 + i}", "Heard Song $i", "Artist $i")
        }
        val snapshot = buildRadioHistorySnapshot(listeningHistory = historyNewestFirst)

        val seed = track(9999L, "soundcloud:tracks:9999", "Seed", "Seed Artist")
        val mixer = MultiServiceWaveMixer(
            random = Random(7),
            initialSeenIds = snapshot.heardIds,
            initialSeenFingerprints = snapshot.heardFingerprints,
            initialRecentIds = snapshot.recentIds,
            initialRecentFingerprints = snapshot.recentFingerprints
        )
        mixer.markQueued(listOf(seed))

        // Entire candidate pool consists ONLY of seed + the 20 already-listened tracks (0 unheard!)
        val batch = mixer.mix(
            byService = mapOf(WaveSource.SOUNDCLOUD to listOf(seed) + historyNewestFirst),
            targetCount = 5
        )

        // Graceful fallback returns tracks from the OLDEST 5 (tracks 1..5), NEVER repeating seed or newest 15 (tracks 6..20)!
        assertEquals(5, batch.size)
        assertFalse(batch.any { it.id == seed.id })
        val recent15Ids = historyNewestFirst.take(15).map { it.id }.toSet()
        assertTrue(
            "Fallback must not pick recently played tracks: got ${batch.map { it.title }}",
            batch.none { it.id in recent15Ids }
        )
    }

    @Test
    fun yandexCrossServiceRadioFilterBlocksCrossServiceListenedWithoutPoisoningFallback() {
        // User listened to "Old Hit" long ago and "Freshly Played" just now on Spotify (no Yandex IDs!)
        val recentlyListenedOnSpotify = track(-4_000_000_000_301L, "${SPOTIFY_TRACK}aaaaaaaaaaaaaaaaaaaaaa", "Freshly Played", "Pop Star")
        val olderListenedOnSpotify = track(-4_000_000_000_302L, "${SPOTIFY_TRACK}bbbbbbbbbbbbbbbbbbbbbb", "Old Hit", "Classic Band")
        // Pad 16 intermediate tracks so olderListenedOnSpotify sits outside the 15-track recent guard
        val fillers = (1..16).map { i ->
            track(-4_000_000_000_400L - i, "${SPOTIFY_TRACK}ccccccccccccccccccccc${'a' + (i % 10)}", "Filler $i", "Filler Artist $i")
        }
        val snapshot = buildRadioHistorySnapshot(
            listeningHistory = listOf(recentlyListenedOnSpotify) + fillers + listOf(olderListenedOnSpotify)
        )

        val rotorFilter = YandexRotorFilter(heardBefore = snapshot.yandexHeardIds)
        val crossFilter = CrossServiceRadioFilter(
            initialHistoryIds = snapshot.heardIds,
            initialHistoryFingerprints = snapshot.heardFingerprints,
            initialRecentIds = snapshot.recentIds,
            initialRecentFingerprints = snapshot.recentFingerprints
        )

        fun rotorItem(id: String, title: String, artist: String) = YandexRotorItem(
            type = "track",
            track = YandexTrack(
                id = id,
                title = title,
                artists = listOf(YandexArtist(id = "1", name = artist)),
                durationMs = 200_000L,
                coverUri = null,
                available = true
            )
        )

        val rawSequence = listOf(
            rotorItem("501", "Freshly Played", "Pop Star"),
            rotorItem("502", "Old Hit", "Classic Band")
        )

        // Step 1 (normal pass): BOTH tracks are filtered out by crossFilter BEFORE rotorFilter runs
        val normalEligible = rawSequence.filter { item ->
            val t = item.track!!.toSoundCloudTrack()
            crossFilter.wouldAccept(t, allowHeardBefore = false)
        }
        val normalAccepted = rotorFilter.accept(normalEligible, allowHeardBefore = false)
        assertTrue(normalAccepted.isEmpty())

        // Step 2 (pool exhausted fallback): because rotorFilter wasn't poisoned in Step 1,
        // "Old Hit" recovers cleanly while "Freshly Played" stays protected!
        val fallbackEligible = rawSequence.filter { item ->
            val t = item.track!!.toSoundCloudTrack()
            crossFilter.wouldAccept(t, allowHeardBefore = true, allowRecentHistory = false)
        }
        val fallbackAccepted = rotorFilter.accept(fallbackEligible, allowHeardBefore = true)
        crossFilter.markSessionGiven(fallbackAccepted)

        assertEquals(listOf("Old Hit"), fallbackAccepted.map { it.title })
    }

    // endregion
}
