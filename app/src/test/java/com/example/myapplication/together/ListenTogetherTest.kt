package com.example.myapplication.together

import com.example.myapplication.data.SoundCloudTrack
import com.example.myapplication.data.SoundCloudUser
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

/**
 * A host and a guest listening together, in one process: their messages cross a network that
 * takes its time (and not always the same), the host's clock is seconds apart from the guest's,
 * and the guest's player takes a moment to start a track — what two real phones do.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ListenTogetherTest {
    private val trackA = SoundCloudTrack(id = 1, urn = "soundcloud:tracks:1", title = "A", duration = 300_000)
    private val trackB = SoundCloudTrack(id = 2, urn = "soundcloud:tracks:2", title = "B", duration = 300_000)
    private val trackC = SoundCloudTrack(id = 3, urn = "soundcloud:tracks:3", title = "C", duration = 300_000)

    /** A player whose position moves with virtual time, at its speed, once it has loaded. */
    private class FakePlayer(
        private val scope: CoroutineScope,
        private val now: () -> Long,
        private val loadMs: Long = 0,
        // What a jump takes to sound again: a guest's player reaching the new place.
        private val seekMs: Long = 0
    ) : TogetherPlayer {
        override val currentTrack = MutableStateFlow<SoundCloudTrack?>(null)
        override val isPlaying = MutableStateFlow(false)
        override val currentTrackId = MutableStateFlow<Long?>(null)
        override val isBuffering = MutableStateFlow(false)
        private var pos = 0L
        private var at = 0L
        private var startsAt = 0L
        private var wants = false
        var speed = 1f
            private set
        val played = mutableListOf<Pair<SoundCloudTrack, List<SoundCloudTrack>>>()
        val playedNext = mutableListOf<SoundCloudTrack>()
        val addedToQueue = mutableListOf<SoundCloudTrack>()
        val jumpedTo = mutableListOf<Long>()
        val removedIds = mutableListOf<Long>()
        var followedUrl: String? = null
        var directUrlProvider: ((SoundCloudTrack) -> String?) = { "https://direct/${it.id}" }
        // The host's queue after the track playing; a guest's, as the host said it.
        var queue: List<SoundCloudTrack> = emptyList()
        var followedNext: List<SoundCloudTrack> = emptyList()
        var byItself = false
        var crossfade: Int? = null
        var cantPlay: Pair<Long, String>? = null
        var readyOverride: Boolean? = null

        override fun livePositionMs(): Long {
            val t = now()
            if (!isPlaying.value || t <= startsAt) return pos
            return pos + ((t - max(at, startsAt)) * speed).toLong()
        }

        override fun isReadyFor(trackId: Long) = readyOverride ?: (currentTrackId.value == trackId && !isBuffering.value)
        override fun wantsToPlay() = wants
        override fun changedByItself() = byItself
        override fun upcoming(count: Int) = queue.take(count)
        override fun crossfadeSeconds() = 4
        override fun useCrossfade(seconds: Int?) {
            crossfade = seconds
        }
        override fun failureOf(trackId: Long) = cantPlay?.takeIf { it.first == trackId }?.second
        override fun followUpcoming(next: List<Pair<SoundCloudTrack, String?>>) {
            followedNext = next.map { it.first }
        }

        private fun rebase() {
            pos = livePositionMs()
            at = now()
        }

        private fun start(track: SoundCloudTrack, fromMs: Long, playing: Boolean) {
            byItself = false
            currentTrack.value = track
            currentTrackId.value = track.id
            pos = fromMs
            at = now()
            startsAt = now() + loadMs
            wants = playing
            isPlaying.value = playing
            if (loadMs > 0) {
                isBuffering.value = true
                scope.launch {
                    delay(loadMs)
                    isBuffering.value = false
                }
            }
        }

        override fun togglePlayPause() = setPlaying(!isPlaying.value)
        override fun skip(next: Boolean) = start(if (next) trackB else trackA, 0, true)
        override fun seekTo(positionMs: Long) {
            pos = positionMs
            at = now()
            startsAt = now() + seekMs
        }

        override fun playQueue(track: SoundCloudTrack, queue: List<SoundCloudTrack>) {
            played += track to queue
            start(track, 0, true)
        }

        override fun playNext(track: SoundCloudTrack) {
            playedNext += track
            queue = listOf(track) + queue.filterNot { it.id == track.id }
        }

        override fun addToQueue(track: SoundCloudTrack) {
            addedToQueue += track
            queue = queue.filterNot { it.id == track.id } + track
        }

        override fun jumpToQueuedTrack(trackId: Long, fallbackTrack: SoundCloudTrack?) {
            jumpedTo += trackId
            val target = queue.firstOrNull { it.id == trackId } ?: fallbackTrack ?: return
            queue = queue.dropWhile { it.id != trackId }.drop(1)
            start(target, 0, true)
        }

        override fun removeFromQueueById(trackId: Long) {
            removedIds += trackId
            queue = queue.filterNot { it.id == trackId }
        }

        override fun follow(track: SoundCloudTrack, url: String?, startMs: Long, playing: Boolean, next: List<Pair<SoundCloudTrack, String?>>) {
            followedUrl = url
            followedNext = next.map { it.first }
            // No way to play it here: the track before stays.
            if (cantPlay?.first == track.id) return
            start(track, startMs, playing)
        }

        override fun setPlaying(playing: Boolean) {
            rebase()
            // Loading still, it plays once it has loaded: no sooner.
            if (playing && startsAt > now()) at = startsAt
            wants = playing
            isPlaying.value = playing
        }

        override fun setSpeed(speed: Float) {
            rebase()
            this.speed = speed
        }

        override suspend fun directUrlFor(track: SoundCloudTrack): String? = directUrlProvider(track)
        override fun shareable(track: SoundCloudTrack) = track

        private val trackB get() = SoundCloudTrack(id = 2, urn = "soundcloud:tracks:2", title = "B")
        private val trackA get() = SoundCloudTrack(id = 1, urn = "soundcloud:tracks:1", title = "A")
    }

    /** One end of a network between "H" (host) and "G" (guest) whose messages take a while. */
    private class FakeLink(
        private val scope: CoroutineScope,
        private val me: String,
        initial: TogetherState
    ) : TogetherLink {
        lateinit var other: FakeLink
        override val state = MutableStateFlow(initial)
        override val messages = MutableSharedFlow<Pair<String, TogetherMessage>>(extraBufferCapacity = 64)
        private var sent = 0
        val received = mutableListOf<TogetherMessage>()

        private fun deliver(message: TogetherMessage) {
            // 20 ms one way, now and then 120: Bluetooth on a busy band.
            val latency = if (sent++ % 4 == 3) 120L else 20L
            scope.launch {
                delay(latency)
                // Through JSON, as over the air.
                val copy = Gson().fromJson(Gson().toJson(message), TogetherMessage::class.java)
                other.received += copy
                other.messages.emit(me to copy)
            }
        }

        override fun send(to: String, message: TogetherMessage) = deliver(message)
        override fun broadcast(message: TogetherMessage) = deliver(message)
        override fun fits(message: TogetherMessage) = Gson().toJson(message).length <= 30_000
        override fun leave() {
            state.value = TogetherState.Idle
        }
    }

    private class Pair2(val host: ListenTogether, val guest: ListenTogether, val hostPlayer: FakePlayer, val guestPlayer: FakePlayer, val guestLink: FakeLink)

    private fun TestScope.setUp(guestLoadMs: Long = 400): Pair2 {
        val scope = backgroundScope
        // The host's clock 7 s ahead of the guest's: the phones were switched on at other times.
        val hostNow = { testScheduler.currentTime + 7_000 }
        val guestNow = { testScheduler.currentTime }
        val hostLink = FakeLink(scope, "H", TogetherState.Hosting(listOf(TogetherPeer("G", "Гость"))))
        val guestLink = FakeLink(scope, "G", TogetherState.Idle)
        hostLink.other = guestLink
        guestLink.other = hostLink
        val hostPlayer = FakePlayer(scope, hostNow)
        val guestPlayer = FakePlayer(scope, guestNow, loadMs = guestLoadMs, seekMs = 150)
        val host = ListenTogether(hostLink, hostPlayer, scope, hostNow)
        // Signed in to nothing: the host sends it addresses to play by.
        val guest = ListenTogether(guestLink, guestPlayer, scope, guestNow, signedIn = { emptySet() })
        hostPlayer.playQueue(trackA, listOf(trackA))
        hostPlayer.seekTo(30_000)
        guestLink.state.value = TogetherState.Joined(TogetherPeer("H", "Ведущий"))
        return Pair2(host, guest, hostPlayer, guestPlayer, guestLink)
    }

    private fun gap(p: Pair2) = abs(p.hostPlayer.livePositionMs() - p.guestPlayer.livePositionMs())

    @Test
    fun guestPlaysTheHostsTrackLevelWithIt() = runTest {
        val p = setUp()
        advanceTimeBy(1_500)
        assertEquals(trackA.id, p.guestPlayer.currentTrackId.value)
        assertTrue(p.guestPlayer.isPlaying.value)
        assertEquals("https://direct/1", p.guestPlayer.followedUrl)
        // A track takes 400 ms to start on the guest: caught up within half a minute, and kept.
        advanceTimeBy(30_000)
        assertTrue("gap ${gap(p)} ms", gap(p) <= 60)
        advanceTimeBy(60_000)
        assertTrue("gap ${gap(p)} ms", gap(p) <= 60)
        assertEquals(1f, p.guestPlayer.speed)
    }

    @Test
    fun aJumpOnTheHostIsFollowed() = runTest {
        val p = setUp(guestLoadMs = 0)
        advanceTimeBy(10_000)
        p.hostPlayer.seekTo(120_000)
        // Told at once, not at the next heartbeat; the guest's jump lands where the host is.
        advanceTimeBy(2_000)
        assertTrue("gap ${gap(p)} ms", gap(p) <= 60)
    }

    @Test
    fun aGuestsButtonsDriveTheHost() = runTest {
        val p = setUp(guestLoadMs = 0)
        advanceTimeBy(3_000)
        assertTrue(p.guest.relay("toggle"))
        advanceTimeBy(1_000)
        assertFalse(p.hostPlayer.isPlaying.value)
        assertFalse(p.guestPlayer.isPlaying.value)

        assertTrue(p.guest.relayPlay(trackB, listOf(trackA, trackB)))
        advanceTimeBy(1_500)
        assertEquals(trackB.id, p.hostPlayer.played.last().first.id)
        assertEquals(listOf(trackB.id), p.hostPlayer.played.last().second.map { it.id })
        assertEquals(trackB.id, p.guestPlayer.currentTrackId.value)
        assertTrue(p.guestPlayer.isPlaying.value)
    }

    @Test
    fun notAGuestRelaysNothing() = runTest {
        val p = setUp()
        p.guestLink.state.value = TogetherState.Idle
        assertFalse(p.guest.relay("toggle"))
        assertFalse(p.guest.relayPlay(trackB, listOf(trackB)))
    }

    @Test
    fun aMessageCrossesAsJson() {
        val track = trackA.copy(
            user = SoundCloudUser(id = 5, username = "Artist", description = "long"),
            artists = listOf(SoundCloudUser(username = "One"), SoundCloudUser(username = "Two"))
        )
        val message = TogetherMessage(t = "state", seq = 3, track = track.slim(), playing = true, pos = 1234, at = 99)
        val back = Gson().fromJson(Gson().toJson(message), TogetherMessage::class.java)
        assertEquals(message, back)
        assertEquals(null, back.track?.user?.description)
        assertEquals(listOf("One", "Two"), back.track?.artists?.map { it.username })
    }

    @Test
    fun aPickedTrackWaitsForTheGuestAndStartsOnBoth() = runTest {
        val p = setUp(guestLoadMs = 2_000)
        advanceTimeBy(5_000)
        // A downloaded track on the host, which would play at once; the guest takes 2 s to load it.
        p.hostPlayer.playQueue(trackB, listOf(trackB))
        advanceTimeBy(1_000)
        assertFalse("the host holds it while the guest loads", p.hostPlayer.isPlaying.value)
        assertTrue(p.host.waiting.value)
        assertTrue(p.guest.waiting.value)
        assertTrue(p.hostPlayer.livePositionMs() < 50)
        advanceTimeBy(2_500)
        assertTrue(p.hostPlayer.isPlaying.value)
        assertTrue(p.guestPlayer.isPlaying.value)
        assertFalse(p.host.waiting.value)
        // Started together, from the start: neither has had to catch up.
        assertTrue("host at ${p.hostPlayer.livePositionMs()}", p.hostPlayer.livePositionMs() < 1_500)
        assertTrue("gap ${gap(p)} ms", gap(p) <= 60)
    }

    @Test
    fun aGuestThatCantPlayIsNotWaitedFor() = runTest {
        val p = setUp(guestLoadMs = 0)
        advanceTimeBy(5_000)
        p.guestPlayer.cantPlay = trackB.id to TogetherServices.YANDEX
        val notices = mutableListOf<TogetherNotice>()
        backgroundScope.launch { p.host.notices.collect { notices += it } }
        p.hostPlayer.playQueue(trackB, listOf(trackB))
        advanceTimeBy(1_500)
        assertTrue(p.hostPlayer.isPlaying.value)
        assertEquals(TogetherServices.YANDEX, (notices.single() as TogetherNotice.GuestCantPlay).reason)
    }

    @Test
    fun theGuestHasTheHostsNextTracksAndCrossfade() = runTest {
        val p = setUp(guestLoadMs = 0)
        p.hostPlayer.queue = listOf(trackB, trackC)
        advanceTimeBy(4_000)
        assertEquals(listOf(trackB.id, trackC.id), p.guestPlayer.followedNext.map { it.id })
        assertEquals(4, p.guestPlayer.crossfade)
        p.guestLink.state.value = TogetherState.Idle
        advanceTimeBy(100)
        assertEquals(null, p.guestPlayer.crossfade)
    }

    @Test
    fun aTrackTheGuestPlayedOnToByItselfIsNotLoadedAgain() = runTest {
        val p = setUp(guestLoadMs = 0)
        advanceTimeBy(5_000)
        val followed = p.guestPlayer.followedUrl
        // Both players reach the next track on their own, a moment apart: the guest's first.
        p.guestPlayer.followedUrl = "untouched"
        p.guestPlayer.currentTrack.value = trackB
        p.guestPlayer.currentTrackId.value = trackB.id
        advanceTimeBy(100)
        p.hostPlayer.byItself = true
        p.hostPlayer.currentTrack.value = trackB
        p.hostPlayer.currentTrackId.value = trackB.id
        advanceTimeBy(2_000)
        assertEquals("https://direct/1", followed)
        assertEquals("untouched", p.guestPlayer.followedUrl)
        // Nobody waited: the guest had it.
        assertTrue(p.hostPlayer.isPlaying.value)
    }

    @Test
    fun spotifyTracksDoNotRequireGuestSpotifySignIn() {
        val spotifyTrack = SoundCloudTrack(
            id = -9_000_000_001L,
            urn = "spotify:track:4uLU6hMCjMI75M1A2tKUQC",
            title = "Spotify Song",
            duration = 210_000L,
            user = SoundCloudUser(username = "Artist")
        )
        assertEquals(TogetherServices.SPOTIFY, TogetherServices.of(spotifyTrack))
        assertFalse(TogetherServices.SPOTIFY in TogetherServices.ALL)
        val slim = spotifyTrack.slim()
        assertEquals(spotifyTrack.urn, slim.urn)
        assertEquals(spotifyTrack.title, slim.title)
        assertEquals(spotifyTrack.duration, slim.duration)
        assertEquals("Artist", slim.user?.username)
    }

    @Test
    fun spotifyTrackAlwaysSharesHostsResolvedAudioSourceEvenWhenGuestHasYandex() = runTest {
        val scope = backgroundScope
        val hostNow = { testScheduler.currentTime + 7_000 }
        val guestNow = { testScheduler.currentTime }
        val hostLink = FakeLink(scope, "H", TogetherState.Hosting(listOf(TogetherPeer("G", "Гость"))))
        val guestLink = FakeLink(scope, "G", TogetherState.Idle)
        hostLink.other = guestLink
        guestLink.other = hostLink
        val hostPlayer = FakePlayer(scope, hostNow)
        val guestPlayer = FakePlayer(scope, guestNow, loadMs = 0)
        val spotifyTrack = SoundCloudTrack(
            id = -4_000_000_123L,
            urn = "spotify:track:4uLU6hMCjMI75M1A2tKUQC",
            title = "Never Gonna Give You Up",
            artworkUrl = "https://i.scdn.co/image/cover",
            permalinkUrl = "https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC",
            duration = 213_000L,
            user = SoundCloudUser(username = "Rick Astley"),
            artists = listOf(SoundCloudUser(username = "Rick Astley"))
        )
        hostPlayer.directUrlProvider = { t ->
            if (t.id == spotifyTrack.id) "ytmusic://track/dQw4w9WgXcQ" else "https://direct/${t.id}"
        }
        val host = ListenTogether(hostLink, hostPlayer, scope, hostNow)
        // Guest IS signed in to Yandex/SoundCloud/YouTube: host must still send Spotify's resolved audio source.
        val guest = ListenTogether(guestLink, guestPlayer, scope, guestNow, signedIn = { TogetherServices.ALL.toSet() })
        hostPlayer.playQueue(spotifyTrack, listOf(spotifyTrack))
        guestLink.state.value = TogetherState.Joined(TogetherPeer("H", "Ведущий"))

        advanceTimeBy(1_500)
        assertEquals(spotifyTrack.id, guestPlayer.currentTrackId.value)
        assertEquals("ytmusic://track/dQw4w9WgXcQ", guestPlayer.followedUrl)
        assertEquals("spotify:track:4uLU6hMCjMI75M1A2tKUQC", guestPlayer.currentTrack.value?.urn)
        assertEquals(213_000L, guestPlayer.currentTrack.value?.duration)
        assertEquals("https://i.scdn.co/image/cover", guestPlayer.currentTrack.value?.artworkUrl)
        // Keep references live so Kotlin doesn't warn about unused host/guest.
        assertFalse(host.isGuest)
        assertTrue(guest.isGuest)
    }

    @Test
    fun spotifyTrackRebroadcastsResolvedUrlOnceHostFinishesResolving() = runTest {
        val p = setUp(guestLoadMs = 0)
        advanceTimeBy(2_000)

        val spotifyTrack = SoundCloudTrack(
            id = -4_000_000_999L,
            urn = "spotify:track:1111111111111111111111",
            title = "Async Spotify",
            duration = 180_000L,
            user = SoundCloudUser(username = "Artist")
        )
        // Host hasn't resolved Spotify yet when track starts; guest is still trying to load it.
        var resolvedUrl: String? = null
        p.hostPlayer.directUrlProvider = { t -> if (t.id == spotifyTrack.id) resolvedUrl else "https://direct/${t.id}" }
        p.hostPlayer.readyOverride = false
        p.guestPlayer.readyOverride = false

        p.hostPlayer.playQueue(spotifyTrack, listOf(spotifyTrack))
        advanceTimeBy(300)
        assertEquals(null, p.guestPlayer.followedUrl)

        // Host finishes resolving Spotify -> becomes ready -> rebroadcasts exact audio URL to waiting guest.
        resolvedUrl = "https://s42.storage.yandex.net/get-mp3/xyz/track.mp3"
        p.hostPlayer.readyOverride = true
        advanceTimeBy(400)
        assertEquals("https://s42.storage.yandex.net/get-mp3/xyz/track.mp3", p.guestPlayer.followedUrl)
    }

    @Test
    fun guestPlayNextAddToQueueJumpRemoveAndHostNotifySyncQueue() = runTest {
        val p = setUp(guestLoadMs = 0)
        advanceTimeBy(2_000)

        val spotifyNext = SoundCloudTrack(
            id = -4_000_000_777L,
            urn = "spotify:track:2222222222222222222222",
            title = "Queued Spotify",
            duration = 195_000L,
            user = SoundCloudUser(username = "Band")
        )

        // Guest relays play_next and add_queue.
        assertTrue(p.guest.relayPlayNext(spotifyNext))
        assertTrue(p.guest.relayAddToQueue(trackC))
        advanceTimeBy(500)
        assertEquals(listOf(spotifyNext.id), p.hostPlayer.playedNext.map { it.id })
        assertEquals(listOf(trackC.id), p.hostPlayer.addedToQueue.map { it.id })
        assertEquals(listOf(spotifyNext.id, trackC.id), p.guestPlayer.followedNext.map { it.id })

        // Guest removes an upcoming track from host queue.
        assertTrue(p.guest.relayRemove(trackC.id))
        advanceTimeBy(500)
        assertEquals(listOf(trackC.id), p.hostPlayer.removedIds)
        assertEquals(listOf(spotifyNext.id), p.guestPlayer.followedNext.map { it.id })

        // Guest jumps to an upcoming track in host queue without replacing host queue.
        assertTrue(p.guest.relayJump(spotifyNext))
        advanceTimeBy(500)
        assertEquals(listOf(spotifyNext.id), p.hostPlayer.jumpedTo)
        assertEquals(spotifyNext.id, p.hostPlayer.currentTrackId.value)

        // Host mutates queue and notifies immediately (well before 3s heartbeat).
        p.hostPlayer.queue = listOf(trackB)
        p.host.notifyQueueChanged()
        advanceTimeBy(300)
        assertEquals(listOf(trackB.id), p.guestPlayer.followedNext.map { it.id })
    }
}
