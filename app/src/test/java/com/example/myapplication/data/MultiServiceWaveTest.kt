package com.example.myapplication.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MultiServiceWaveTest {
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

    @Test
    fun deduplicatesSameSongAcrossDifferentServices() {
        val mixer = MultiServiceWaveMixer(Random(42))
        val ya = track(-1001L, "yandex:track:1", "Зависим", "Heronwater")
        val yt = track(-2001L, "${YT_TRACK_URN}abc12345678", "Heronwater - Зависим (Official Audio)", "Heronwater - Topic")
        val sp = track(-3001L, "spotify:track:7nA9LnuXcL6bt6GUsTml4F", "Зависим [Explicit]", "Heronwater")
        val sc = track(4001L, "soundcloud:tracks:4001", "Другой трек", "Другой артист")

        assertEquals(waveTrackFingerprint(ya), waveTrackFingerprint(yt))
        assertEquals(waveTrackFingerprint(ya), waveTrackFingerprint(sp))

        val mixed = mixer.mix(
            mapOf(
                WaveSource.YANDEX to listOf(ya),
                WaveSource.YOUTUBE to listOf(yt),
                WaveSource.SPOTIFY to listOf(sp),
                WaveSource.SOUNDCLOUD to listOf(sc)
            ),
            targetCount = 10
        )
        assertEquals(2, mixed.size)
        assertEquals(1, mixed.count { waveLeadArtistKey(it) == "heronwater" })
        assertTrue(mixed.any { it.id == sc.id })
    }

    @Test
    fun interleavesConnectedServicesBalancedWithoutLongStreaks() {
        val mixer = MultiServiceWaveMixer(Random(7))
        val byService = mapOf(
            WaveSource.YANDEX to (1..4).map { track(-100L - it, "yandex:track:$it", "Ya $it", "YaArtist $it") },
            WaveSource.SOUNDCLOUD to (1..4).map { track(200L + it, "soundcloud:tracks:$it", "Sc $it", "ScArtist $it") },
            WaveSource.YOUTUBE to (1..4).map { track(-300L - it, "${YT_TRACK_URN}vid$it", "Yt $it", "YtArtist $it") },
            WaveSource.SPOTIFY to (1..4).map { track(-400L - it, "spotify:track:4uLU6hMCjMI75M1A2tKUQ$it", "Sp $it", "SpArtist $it") }
        )

        val mixed = mixer.mix(byService, targetCount = 8)
        assertEquals(8, mixed.size)
        // Cold-start balanced pass: first 4 tracks come from 4 distinct services.
        assertEquals(4, mixed.take(4).map(::waveSourceOf).toSet().size)
        assertEquals(4, mixed.drop(4).map(::waveSourceOf).toSet().size)
    }

    @Test
    fun respectsDislikedArtistsAndDiscoverExclusionsAcrossServices() {
        val mixer = MultiServiceWaveMixer(Random(1))
        val hated = track(-10L, "yandex:track:10", "Bad Song", "Toxic Artist")
        mixer.recordDislike(hated)

        val hatedOnYt = track(-20L, "${YT_TRACK_URN}v1", "Another Song", "Toxic Artist - Topic")
        val alreadyLiked = track(30L, "soundcloud:tracks:30", "Liked Song", "Good Artist")
        val freshSong = track(-40L, "spotify:track:4uLU6hMCjMI75M1A2tKUQA", "Fresh Song", "New Artist")

        val mixed = mixer.mix(
            mapOf(
                WaveSource.YOUTUBE to listOf(hatedOnYt),
                WaveSource.SOUNDCLOUD to listOf(alreadyLiked),
                WaveSource.SPOTIFY to listOf(freshSong)
            ),
            targetCount = 1,
            excludeIds = setOf(alreadyLiked.id)
        )
        assertEquals(listOf(freshSong.id), mixed.map { it.id })
        assertFalse(mixed.any { it.id == hatedOnYt.id })
    }

    @Test
    fun prioritizesPositiveTracksAsNextSeedsAndBridgesToOtherServices() {
        val mixer = MultiServiceWaveMixer(Random(3))
        val enjoyed = track(500L, "soundcloud:tracks:500", "Loved SC", "SC Hero")
        val fallback = track(501L, "soundcloud:tracks:501", "Other SC", "SC Other")
        mixer.recordPositive(enjoyed, activeSources = listOf(WaveSource.SOUNDCLOUD, WaveSource.SPOTIFY, WaveSource.YOUTUBE))

        assertEquals(enjoyed.id, mixer.pickSeed(WaveSource.SOUNDCLOUD, listOf(fallback))?.id)
        assertEquals(fallback.id, mixer.pickSeed(WaveSource.SOUNDCLOUD, listOf(fallback))?.id)
        // Other services receive the enjoyed track as a live cross-service vibe anchor.
        assertEquals(enjoyed.id, mixer.consumeCrossBridgeAnchor(WaveSource.SPOTIFY)?.id)
        assertEquals(enjoyed.id, mixer.consumeCrossBridgeAnchor(WaveSource.YOUTUBE)?.id)
        assertNull(mixer.consumeCrossBridgeAnchor(WaveSource.SOUNDCLOUD))
        assertNull(mixer.consumeCrossBridgeAnchor(WaveSource.SPOTIFY))
    }

    @Test
    fun identifiesSoundCloudTracksExcludingLocalAndOtherServices() {
        assertTrue(isSoundCloudTrack(track(12345L, "soundcloud:tracks:12345", "SC", "Artist")))
        assertTrue(isSoundCloudTrack(SoundCloudTrack(id = 12346L, urn = null, title = "Legacy SC")))
        assertFalse(isSoundCloudTrack(track(100_000_000_001L, "local:track:1", "Local", "Phone")))
        assertFalse(isSoundCloudTrack(track(-100L, "yandex:track:1", "Ya", "Artist")))
        assertFalse(isSoundCloudTrack(track(-200L, "${YT_TRACK_URN}abcdefghijk", "YT", "Artist")))
        assertFalse(isSoundCloudTrack(track(-300L, "spotify:track:4uLU6hMCjMI75M1A2tKUQC", "Sp", "Artist")))
    }

    @Test
    fun deduplicatesEmbeddedArtistSoundCloudUploadsAndPersistsSeenHistoryAcrossSessions() {
        val scRepost = track(9001L, "soundcloud:tracks:9001", "GONE.Fludd - КОД ГИАС (Sped Up)", "phonk_archive")
        val spOriginal = track(-9002L, "spotify:track:7jt5qt0YwLHJ2EdWX6mQTi", "КОД ГИАС", "GONE.Fludd")
        assertEquals("gone fludd::код гиас", waveTrackFingerprint(scRepost))
        assertEquals("gone fludd::код гиас", waveTrackFingerprint(spOriginal))

        val firstMixer = MultiServiceWaveMixer(Random(11))
        val firstBatch = firstMixer.mix(
            mapOf(WaveSource.SOUNDCLOUD to listOf(scRepost)),
            targetCount = 4
        )
        assertEquals(listOf(scRepost.id), firstBatch.map { it.id })

        val secondMixer = MultiServiceWaveMixer(
            random = Random(11),
            initialSeenIds = firstMixer.seenIdsSnapshot(),
            initialSeenFingerprints = firstMixer.seenFingerprintsSnapshot()
        )
        val freshTrack = track(-9003L, "yandex:track:9003", "Новый трек", "Новый артист")
        val secondBatch = secondMixer.mix(
            mapOf(
                WaveSource.SPOTIFY to listOf(spOriginal),
                WaveSource.YANDEX to listOf(freshTrack)
            ),
            targetCount = 4
        )
        assertEquals(listOf(freshTrack.id), secondBatch.map { it.id })
    }

    @Test
    fun preservesNativeRankAndBoostsCrossServiceConsensus() {
        val mixer = MultiServiceWaveMixer(Random(9))
        val topRank = track(1L, "soundcloud:tracks:1", "Best Match", "Artist Top")
        val midTracks = (2..15).map { i ->
            track(i.toLong(), "soundcloud:tracks:$i", "Mid Song $i", "MidArtist $i")
        }
        val consensusOnSc = track(99L, "soundcloud:tracks:99", "Shared Gem", "Shared Artist")
        val consensusOnSp = track(-99L, "spotify:track:4uLU6hMCjMI75M1A2tKUQ9", "Shared Gem", "Shared Artist")
        val spOther = track(-100L, "spotify:track:4uLU6hMCjMI75M1A2tKUQ8", "Other Sp", "Other Artist")

        val mixed = mixer.mix(
            mapOf(
                WaveSource.SOUNDCLOUD to listOf(topRank) + midTracks + listOf(consensusOnSc),
                WaveSource.SPOTIFY to listOf(spOther, consensusOnSp)
            ),
            targetCount = 3
        )
        assertEquals(3, mixed.size)
        // Top-ranked native match and cross-service consensus track both outrank rank-15 filler.
        assertTrue(mixed.any { it.id == topRank.id })
        assertTrue(mixed.any { waveLeadArtistKey(it) == "shared artist" })
    }

    @Test
    fun filtersNoisyUploadsUnlessAnchorSharesTag() {
        val clean = track(10L, "soundcloud:tracks:10", "Midnight City", "M83", durationMs = 240_000L)
        val spedUp = track(11L, "soundcloud:tracks:11", "Midnight City (Sped Up)", "TikTokEdits", durationMs = 150_000L)
        val snippet = track(12L, "soundcloud:tracks:12", "Intro Snippet", "SmallClip", durationMs = 28_000L)
        val oneHour = track(13L, "soundcloud:tracks:13", "Chill Beats 1 Hour Loop", "LoopChannel", durationMs = 3_600_000L)
        val slowed = track(14L, "soundcloud:tracks:14", "Night Drive (Slowed + Reverb)", "PhonkLab", durationMs = 210_000L)

        val mixer = MultiServiceWaveMixer(Random(5))
        val mixed = mixer.mix(
            mapOf(WaveSource.SOUNDCLOUD to listOf(spedUp, snippet, oneHour, slowed, clean)),
            targetCount = 1
        )
        assertEquals(listOf(clean.id), mixed.map { it.id })

        // When user is actively listening to a slowed anchor, slowed variants are no longer penalized.
        val slowedAnchor = track(15L, "soundcloud:tracks:15", "Phonk Drift (Slowed)", "PhonkKing", durationMs = 190_000L)
        assertTrue(waveHygienePenalty(slowed, anchor = null) >= 0.6)
        assertEquals(0.0, waveHygienePenalty(slowed, anchor = slowedAnchor), 1e-6)
    }

    @Test
    fun earlySkipPenalizesServiceAndTriggersVibePivotAfterThreeSkips() {
        val mixer = MultiServiceWaveMixer(Random(17))
        val anchor = track(-1L, "yandex:track:1", "Original Vibe", "Anchor Artist")
        mixer.setSessionAnchor(anchor, listOf(WaveSource.YANDEX, WaveSource.SOUNDCLOUD, WaveSource.SPOTIFY))

        val sc1 = track(101L, "soundcloud:tracks:101", "Bad 1", "SkipArt1")
        val sc2 = track(102L, "soundcloud:tracks:102", "Bad 2", "SkipArt2")
        val sc3 = track(103L, "soundcloud:tracks:103", "Bad 3", "SkipArt3")

        val out1 = mixer.recordSkip(sc1, playedMs = 4_000L, durationMs = 200_000L)
        assertTrue(out1.earlySkip)
        assertFalse(out1.vibePivot)
        assertEquals("skipart1", out1.purgeArtist)
        assertTrue(mixer.isSkippedArtist(sc1))

        val out2 = mixer.recordSkip(sc2, playedMs = 6_000L, durationMs = 200_000L)
        assertTrue(out2.earlySkip)
        assertFalse(out2.vibePivot)

        val out3 = mixer.recordSkip(sc3, playedMs = 5_000L, durationMs = 200_000L)
        assertTrue(out3.earlySkip)
        assertTrue(out3.vibePivot)
        // Vibe pivot clears stale anchor so the next fetch switches taste clusters.
        assertNull(mixer.currentAnchor)

        // Repeatedly skipping SoundCloud while liking Spotify shifts bandit preference toward Spotify.
        val spGood = track(-201L, "spotify:track:4uLU6hMCjMI75M1A2tKUQ1", "Great", "SpHero")
        repeat(4) { mixer.recordPositive(spGood, weight = 1.5) }
        val means = mixer.serviceBanditMeans(listOf(WaveSource.SPOTIFY, WaveSource.SOUNDCLOUD))
        assertTrue(means[WaveSource.SPOTIFY]!! > means[WaveSource.SOUNDCLOUD]!! + 0.25)
    }

    @Test
    fun lateSkipCountsAsImplicitPositiveAndResetsSkipStreak() {
        val mixer = MultiServiceWaveMixer(Random(21))
        val skipped = track(301L, "soundcloud:tracks:301", "Meh", "MehArtist")
        mixer.recordSkip(skipped, playedMs = 3_000L, durationMs = 180_000L)
        mixer.recordSkip(skipped, playedMs = 3_000L, durationMs = 180_000L)

        // Listening 75% of a song before pressing next counts as positive and resets the streak.
        val enjoyed = track(-302L, "spotify:track:4uLU6hMCjMI75M1A2tKUQ2", "Good Track", "GoodArtist")
        val out = mixer.recordSkip(enjoyed, playedMs = 150_000L, durationMs = 200_000L)
        assertFalse(out.earlySkip)
        assertFalse(out.vibePivot)
        assertNotNull(mixer.currentAnchor)
        assertEquals(enjoyed.id, mixer.currentAnchor?.id)
    }

    @Test
    fun buildsTimeDecayedTasteProfileAndCapsComfortFavorites() {
        val now = 1_750_000_000_000L
        val recentPlay = WavePlaySample(id = 1L, artist = "Recent Hero", atMs = now - 86_400_000L, playedMs = 200_000L)
        val oldPlay = WavePlaySample(id = 2L, artist = "Old Artist", atMs = now - 90L * 86_400_000L, playedMs = 180_000L)
        val profile = buildWaveTasteProfile(listOf(recentPlay, oldPlay), emptyList(), emptyList(), nowMs = now)

        assertTrue(profile.artistScore("recent hero") > profile.artistScore("old artist") * 5.0)

        // Comfort favorite quota caps favorites to ~22% when fresher discovery tracks exist.
        val favs = (1..6).map { i -> track(100L + i, "soundcloud:tracks:${100 + i}", "Fav $i", "FavArtist $i") }
        val fresh = (1..8).map { i -> track(200L + i, "soundcloud:tracks:${200 + i}", "Fresh $i", "FreshArtist $i") }
        val mixer = MultiServiceWaveMixer(Random(13))
        val mixed = mixer.mix(
            byService = mapOf(WaveSource.SOUNDCLOUD to favs + fresh),
            targetCount = 8,
            comfortFavoriteIds = favs.mapTo(HashSet()) { it.id }
        )
        val favCount = mixed.count { t -> favs.any { it.id == t.id } }
        assertTrue("Expected comfort favorites capped around ~20%, got $favCount of ${mixed.size}", favCount in 1..2)
    }

    @Test
    fun enforcesTenTrackArtistCooldownWindow() {
        val mixer = MultiServiceWaveMixer(Random(29))
        val repeated = track(1L, "soundcloud:tracks:1", "Track 1", "Repeat Artist")
        val fillers = (2..8).map { i -> track(i.toLong(), "soundcloud:tracks:$i", "Filler $i", "Other Artist $i") }
        mixer.markQueued(listOf(repeated) + fillers)

        val repeatAgain = track(50L, "soundcloud:tracks:50", "Track 2", "Repeat Artist")
        val fresh = track(51L, "soundcloud:tracks:51", "Fresh Song", "Brand New Artist")
        val mixed = mixer.mix(
            mapOf(WaveSource.SOUNDCLOUD to listOf(repeatAgain, fresh)),
            targetCount = 1
        )
        assertEquals(listOf(fresh.id), mixed.map { it.id })
    }

    @Test
    fun interleaveByRankPreservesTopMatchesFromMultipleSeeds() {
        val a1 = track(1L, "soundcloud:tracks:1", "A1", "Art1")
        val a2 = track(2L, "soundcloud:tracks:2", "A2", "Art2")
        val b1 = track(3L, "soundcloud:tracks:3", "B1", "Art3")
        val b2 = track(4L, "soundcloud:tracks:4", "B2", "Art4")
        assertEquals(listOf(a1, b1, a2, b2), interleaveByRank(listOf(listOf(a1, a2), listOf(b1, b2))))
    }
}
