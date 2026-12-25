package com.example.myapplication.data

import kotlinx.coroutines.Job
import java.text.Normalizer
import java.util.EnumMap
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** Which connected service contributed a track to the multi-service wave. */
enum class WaveSource {
    YANDEX,
    SOUNDCLOUD,
    YOUTUBE,
    SPOTIFY
}

/** True for real SoundCloud tracks (excluding local device files and other services). */
fun isSoundCloudTrack(track: SoundCloudTrack): Boolean {
    if (track.id <= 0L) return false
    if (track.spotifyId != null || track.youTubeVideoId != null || track.liveVideoId != null) return false
    val urn = track.urn
    return urn == null || urn.startsWith("soundcloud:")
}

fun waveSourceOf(track: SoundCloudTrack): WaveSource = when {
    track.spotifyId != null -> WaveSource.SPOTIFY
    track.youTubeVideoId != null || track.liveVideoId != null -> WaveSource.YOUTUBE
    track.urn?.startsWith("yandex:") == true -> WaveSource.YANDEX
    else -> WaveSource.SOUNDCLOUD
}

private val waveBracketNoise = Regex(
    """\s*[\[(](?:(?:feat\.?|ft\.?|featuring|with|prod\.?\s+by)\s+[^)\]]+|(?:official\s+)?(?:audio|video|music\s+video|lyric\s+video|lyrics?|visualizer|clip|mv)|audio\s+only|original\s+audio|full\s+song|hd|uhd|4k|hq|explicit(?:\s+version|\s+edit)?|clean(?:\s+version|\s+edit)?|video\s+edit|bonus\s+track|(?:single|album|extended|short|radio)\s+version|radio\s+edit|original\s+mix|deluxe(?:\s+edition)?|remaster(?:ed)?(?:\s+\d{4})?|\d{4}\s+remaster(?:ed)?|sped\s+up(?:\s+version)?|slowed(?:\s*(?:\+|&|and)\s*reverb)?|nightcore|daycore)[)\]]""",
    RegexOption.IGNORE_CASE
)
private val waveDashNoise = Regex(
    """\s+[-–—]\s+(?:(?:\d{4}\s+)?remaster(?:ed)?(?:\s+\d{4})?|(?:single|album|extended|short|radio)\s+version|(?:radio|video|clean|explicit)\s+edit|explicit|clean|bonus\s+track|original\s+mix|deluxe(?:\s+edition)?|sped\s+up(?:\s+version)?|slowed(?:\s*(?:\+|&|and)\s*reverb)?|nightcore|daycore)$""",
    RegexOption.IGNORE_CASE
)
private val waveEditionOnlyPart = Regex(
    """^(?:(?:\d{4}\s+)?remaster(?:ed)?(?:\s+\d{4})?|(?:single|album|extended|short|radio|solo|acoustic|live|instrumental)\s+(?:version|ver\.?|edit|mix)|(?:radio|video|clean|explicit)\s+edit|sped\s+up|slowed(?:\s*(?:\+|&|and)\s*reverb)?|nightcore|daycore|ost|op\d*|ed\d*)$""",
    RegexOption.IGNORE_CASE
)
private val waveTrailingFeat = Regex("""\s+(?:feat\.?|ft\.?|featuring)\s+[^-–—]+$""", RegexOption.IGNORE_CASE)
private val waveTitleSplit = Regex("""\s*[-–—|]\s+|\s+[-–—|:]\s*""")
private val waveArtistSep = Regex("""\s*(?:,|&|\+|/|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b|\bwith\b|\bx\b|\bи\b)\s*""", RegexOption.IGNORE_CASE)
private val waveMarks = Regex("\\p{M}+")
private val waveNonAlnum = Regex("[^\\p{L}\\p{N}]+")
private val waveApostrophe = Regex("""['’`ʼ]""")

// Variant/hygiene detectors: noisy re-uploads penalized unless the session's anchor itself matches.
private val tagSpedUp = Regex("""\b(?:sped\s*up|speed\s*up|tiktok\s*(?:version|edit)|тик\s*ток)\b""", RegexOption.IGNORE_CASE)
private val tagSlowed = Regex("""\b(?:slowed(?:\s*(?:\+|&|and|\s)\s*reverb)?|reverb\s*version|chopped\s*and\s*screwed|8d\s*audio|bass\s*boosted)\b""", RegexOption.IGNORE_CASE)
private val tagNightcore = Regex("""\b(?:nightcore|daycore|anti[-\s]?nightcore|pitch\s*shifted)\b""", RegexOption.IGNORE_CASE)
private val tagInstrumental = Regex("""\b(?:karaoke|instrumental|acapella|a\s*cappella|minus\s*one|минус|караоке)\b""", RegexOption.IGNORE_CASE)
private val tagLongLoop = Regex("""\b(?:\d+\s*(?:hour|hours|hr|hrs|час|часа|часов)|1h\s*loop|extended\s*loop|seamless\s*loop)\b""", RegexOption.IGNORE_CASE)
private val tagPodcast = Regex("""\b(?:podcast|подкаст|interview|интервью|audiobook|аудиокнига)\b""", RegexOption.IGNORE_CASE)
private val tagLive = Regex("""(?:[\[(]\s*live(?:\s+at|\s+from|\s+session|\s+version)?[^)\]]*[\])]|\blive\s+(?:at|from|session|performance|in\s+concert)\b|\bконцерт\b)""", RegexOption.IGNORE_CASE)

internal enum class WaveVariantTag {
    SPED_UP,
    SLOWED,
    NIGHTCORE,
    INSTRUMENTAL,
    LONG_LOOP,
    PODCAST,
    LIVE
}

internal fun waveVariantTags(track: SoundCloudTrack): Set<WaveVariantTag> {
    val title = track.title.orEmpty()
    if (title.isBlank()) return emptySet()
    val tags = HashSet<WaveVariantTag>(2)
    if (tagSpedUp.containsMatchIn(title)) tags += WaveVariantTag.SPED_UP
    if (tagSlowed.containsMatchIn(title)) tags += WaveVariantTag.SLOWED
    if (tagNightcore.containsMatchIn(title)) tags += WaveVariantTag.NIGHTCORE
    if (tagInstrumental.containsMatchIn(title)) tags += WaveVariantTag.INSTRUMENTAL
    if (tagLongLoop.containsMatchIn(title)) tags += WaveVariantTag.LONG_LOOP
    if (tagPodcast.containsMatchIn(title)) tags += WaveVariantTag.PODCAST
    if (tagLive.containsMatchIn(title)) tags += WaveVariantTag.LIVE
    return tags
}

internal fun isWaveDurationHealthy(durationMs: Long, anchorDurationMs: Long = 0L): Boolean {
    if (durationMs <= 0L) return true
    if (durationMs < MIN_HEALTHY_DURATION_MS) return false
    if (durationMs > MAX_HEALTHY_DURATION_MS && anchorDurationMs <= MAX_HEALTHY_DURATION_MS) return false
    return true
}

/**
 * Returns a `[0.0, 0.75]` hygiene penalty for unsolicited noisy variants (sped-up, slowed,
 * nightcore, karaoke, 1-hour loops, podcasts, <45s snippets, >9m mixes). If the listener's own
 * current vibe anchor carries the same tag (e.g. listening to slowed phonk), that tag is allowed.
 */
internal fun waveHygienePenalty(track: SoundCloudTrack, anchor: SoundCloudTrack? = null): Double {
    var penalty = 0.0
    if (!isWaveDurationHealthy(track.duration, anchor?.duration ?: 0L)) {
        penalty = max(penalty, 0.70)
    }
    val anchorTags = anchor?.let(::waveVariantTags).orEmpty()
    val unsolicited = waveVariantTags(track) - anchorTags
    if (unsolicited.any { it != WaveVariantTag.LIVE }) {
        penalty = max(penalty, 0.65)
    } else if (WaveVariantTag.LIVE in unsolicited) {
        penalty = max(penalty, 0.22)
    }
    return penalty
}

/** Merges multiple ranked candidate lists while preserving each source's native relevance order. */
internal fun interleaveByRank(lists: List<List<SoundCloudTrack>>): List<SoundCloudTrack> {
    if (lists.isEmpty()) return emptyList()
    val maxLen = lists.maxOfOrNull { it.size } ?: 0
    if (maxLen == 0) return emptyList()
    val out = ArrayList<SoundCloudTrack>(lists.sumOf { it.size })
    val seen = HashSet<Long>()
    for (rank in 0 until maxLen) {
        for (list in lists) {
            val item = list.getOrNull(rank) ?: continue
            if (seen.add(item.id)) out.add(item)
        }
    }
    return out
}

/** Lightweight play entry mapped from [com.example.myapplication.player.PlayLog.Play]. */
data class WavePlaySample(
    val id: Long,
    val artist: String,
    val atMs: Long,
    val playedMs: Long
)

/** Recency- and replay-weighted listener taste profile built from PlayLog, favorites and history. */
data class WaveTasteProfile(
    val artistAffinity: Map<String, Double> = emptyMap(),
    val trackWeights: Map<Long, Double> = emptyMap(),
    val favoriteIds: Set<Long> = emptySet()
) {
    fun artistScore(artistKey: String): Double =
        if (artistKey.length < 2) 0.0 else (artistAffinity[artistKey] ?: 0.0)

    fun seedWeight(track: SoundCloudTrack): Double {
        val tWeight = trackWeights[track.id] ?: 0.0
        val aWeight = artistScore(waveLeadArtistKey(track))
        return (0.25 + tWeight + aWeight * 0.85).coerceIn(0.2, 6.0)
    }

    companion object {
        val EMPTY = WaveTasteProfile()
    }
}

/**
 * Builds a time-decayed taste profile (21-day tau) from [plays], [favorites] and [recentHistory]
 * so recent replayed tracks drive session anchors and scoring instead of a uniform random lottery.
 */
fun buildWaveTasteProfile(
    plays: List<WavePlaySample>,
    favorites: List<SoundCloudTrack>,
    recentHistory: List<SoundCloudTrack>,
    nowMs: Long = System.currentTimeMillis()
): WaveTasteProfile {
    val rawArtist = HashMap<String, Double>()
    val rawTrack = HashMap<Long, Double>()
    val favoriteIds = HashSet<Long>(favorites.size)

    for (play in plays) {
        val ageDays = ((nowMs - play.atMs).coerceAtLeast(0L)) / 86_400_000.0
        val decay = exp(-ageDays / TASTE_DECAY_DAYS)
        val listenFactor = (play.playedMs / 180_000.0).coerceIn(0.35, 2.5)
        val weight = decay * listenFactor
        if (weight <= 0.01) continue
        rawTrack[play.id] = (rawTrack[play.id] ?: 0.0) + weight
        val artistKey = waveNormalize(play.artist.split(waveArtistSep).firstOrNull().orEmpty())
            .removeSuffix(" topic")
            .removeSuffix(" vevo")
            .removeSuffix(" official")
            .trim()
        if (artistKey.length >= 2) {
            rawArtist[artistKey] = (rawArtist[artistKey] ?: 0.0) + weight
        }
    }

    favorites.forEach { track ->
        favoriteIds.add(track.id)
        rawTrack[track.id] = (rawTrack[track.id] ?: 0.0) + 0.85
        val artistKey = waveLeadArtistKey(track)
        if (artistKey.length >= 2) {
            rawArtist[artistKey] = (rawArtist[artistKey] ?: 0.0) + 0.45
        }
    }

    recentHistory.take(80).forEachIndexed { index, track ->
        val recency = 0.45 * exp(-index / 25.0)
        rawTrack[track.id] = (rawTrack[track.id] ?: 0.0) + recency
        val artistKey = waveLeadArtistKey(track)
        if (artistKey.length >= 2) {
            rawArtist[artistKey] = (rawArtist[artistKey] ?: 0.0) + recency * 0.5
        }
    }

    val maxArtist = rawArtist.values.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
    val normArtist = rawArtist.mapValues { (_, v) -> (v / maxArtist).coerceIn(0.0, 1.0) }
    val maxTrack = rawTrack.values.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
    val normTrack = rawTrack.mapValues { (_, v) -> (v / maxTrack * 3.0).coerceIn(0.0, 3.0) }

    return WaveTasteProfile(
        artistAffinity = normArtist,
        trackWeights = normTrack,
        favoriteIds = favoriteIds
    )
}

/** Result of reporting a track leave/skip to [MultiServiceWaveMixer.recordSkip]. */
internal data class WaveSkipOutcome(
    val earlySkip: Boolean,
    val vibePivot: Boolean,
    val purgeArtist: String?
)

private fun waveNormalize(text: String): String =
    Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFKD)
        .replace(waveMarks, "")
        .replace(waveApostrophe, "")
        .replace(waveNonAlnum, " ")
        .trim()

private fun cleanWaveTitle(raw: String): String {
    var cur = raw.trim()
    repeat(3) {
        val cleaned = cur
            .replace(waveBracketNoise, "")
            .replace(waveDashNoise, "")
            .replace(waveTrailingFeat, "")
            .trim()
        if (cleaned == cur) return@repeat
        cur = cleaned
    }
    return cur
}

internal fun waveLeadArtistKey(track: SoundCloudTrack): String {
    val raw = track.artists?.firstOrNull()?.username
        ?: track.user?.username
        ?: return ""
    val first = raw.split(waveArtistSep).firstOrNull().orEmpty()
    return waveNormalize(first)
        .removeSuffix(" topic")
        .removeSuffix(" vevo")
        .removeSuffix(" official")
        .trim()
}

/**
 * Cross-service track fingerprint (`leadArtist::cleanTitle`) so the same song coming from Yandex,
 * YouTube Music, Spotify or SoundCloud isn't queued twice in a multi-service wave.
 */
fun waveTrackFingerprint(track: SoundCloudTrack): String {
    val artist = waveLeadArtistKey(track)
    var rawTitle = cleanWaveTitle(track.title.orEmpty())
    val parts = waveTitleSplit.split(rawTitle, limit = 2)
    if (parts.size == 2) {
        val leftNorm = waveNormalize(parts[0])
        val rightClean = cleanWaveTitle(parts[1])
        val rightNorm = waveNormalize(rightClean)
        if (artist.isNotEmpty() && leftNorm.contains(artist) && rightNorm.isNotEmpty()) {
            rawTitle = rightClean
        } else if (isSoundCloudTrack(track) && leftNorm.length in 2..36 && rightNorm.length >= 2 && !waveEditionOnlyPart.matches(rightClean)) {
            // SoundCloud titles commonly embed "Real Artist - Song Title" while user.username is a repost/archive channel.
            val embeddedArtist = parts[0].split(waveArtistSep).firstOrNull()?.let(::waveNormalize).orEmpty()
            if (embeddedArtist.length >= 2) {
                return "$embeddedArtist::$rightNorm"
            }
        }
    }
    val title = waveNormalize(cleanWaveTitle(rawTitle))
    return if (artist.isNotEmpty() && title.isNotEmpty()) "$artist::$title" else "id:${track.id}"
}

/** All equivalent fingerprints for [track] (uploader-based and embedded-title-artist-based). */
internal fun waveTrackFingerprints(track: SoundCloudTrack): Set<String> {
    val out = LinkedHashSet<String>(3)
    out += waveTrackFingerprint(track)
    val artist = waveLeadArtistKey(track)
    val cleaned = cleanWaveTitle(track.title.orEmpty())
    val normFull = waveNormalize(cleaned)
    if (artist.isNotEmpty() && normFull.isNotEmpty()) {
        out += "$artist::$normFull"
    }
    val parts = waveTitleSplit.split(cleaned, limit = 2)
    if (parts.size == 2) {
        val embeddedArtist = parts[0].split(waveArtistSep).firstOrNull()?.let(::waveNormalize).orEmpty()
        val rightNorm = waveNormalize(cleanWaveTitle(parts[1]))
        if (embeddedArtist.length >= 2 && rightNorm.length >= 2 && !waveEditionOnlyPart.matches(parts[1].trim())) {
            out += "$embeddedArtist::$rightNorm"
            if (artist.isNotEmpty()) out += "$artist::$rightNorm"
        }
    }
    return out
}

/**
 * Cross-service track fingerprint built from raw PlayLog title + artist strings (when no full
 * [SoundCloudTrack] object is available).
 */
fun wavePlayFingerprint(title: String, artist: String): String? {
    val lead = waveNormalize(artist.split(waveArtistSep).firstOrNull().orEmpty())
        .removeSuffix(" topic")
        .removeSuffix(" vevo")
        .removeSuffix(" official")
        .trim()
    val cleanTitle = waveNormalize(cleanWaveTitle(title))
    return if (lead.length >= 2 && cleanTitle.isNotEmpty()) "$lead::$cleanTitle" else null
}

/**
 * Monotonic generation gate ("stop-cock") coordinating manual playback starts vs async Wave/Radio
 * loading, refills, and auto-continue jobs.
 *
 * Starting any manual track/album/playlist/favorite/mix/queue playback calls [beginManualPlayback],
 * which immediately cancels all in-flight wave/radio/refill/continue jobs and increments the
 * generation token so any delayed async network response can never overwrite newly started playback.
 */
internal class PlaybackSessionGate {
    private val generation = AtomicLong(0L)
    private val lock = Any()
    private var waveJob: Job? = null
    private var radioJob: Job? = null
    private var refillJob: Job? = null
    private var continueJob: Job? = null
    private var attachedSeedTrackId: Long? = null

    val currentGeneration: Long get() = generation.get()

    fun isGenerationActive(token: Long): Boolean = generation.get() == token

    /**
     * Cancels in-flight wave/radio/refill/auto-continue jobs and bumps the generation.
     * [keepAttachedRadioForSeedId] is used only by link-playback handoffs where the link starts
     * playing a track and immediately attaches that exact track's radio right behind it.
     */
    fun beginManualPlayback(keepAttachedRadioForSeedId: Long? = null): Long {
        val next = generation.incrementAndGet()
        val toCancel = ArrayList<Job>(4)
        synchronized(lock) {
            waveJob?.let(toCancel::add)
            waveJob = null
            refillJob?.let(toCancel::add)
            refillJob = null
            continueJob?.let(toCancel::add)
            continueJob = null
            val keepRadio = keepAttachedRadioForSeedId != null && attachedSeedTrackId == keepAttachedRadioForSeedId
            if (!keepRadio) {
                radioJob?.let(toCancel::add)
                radioJob = null
                attachedSeedTrackId = null
            }
        }
        toCancel.forEach { it.cancel() }
        return next
    }

    /**
     * Cancels any still-loading wave/radio start job without disrupting an already-active radio
     * (used when the user edits the current queue or skips tracks while a slow wave is still loading).
     */
    fun cancelPendingAsyncStart(): Long {
        val toCancel = ArrayList<Job>(2)
        val next = synchronized(lock) {
            val hadPending = waveJob?.isActive == true || radioJob?.isActive == true
            if (hadPending) {
                waveJob?.let(toCancel::add)
                waveJob = null
                radioJob?.let(toCancel::add)
                radioJob = null
                attachedSeedTrackId = null
                generation.incrementAndGet()
            } else {
                generation.get()
            }
        }
        toCancel.forEach { it.cancel() }
        return next
    }

    /** Begins an async Wave or Track Radio load, cancelling prior async radio/wave/refill jobs. */
    fun beginAsyncRadioStart(seedTrackId: Long? = null): Long {
        val next = generation.incrementAndGet()
        val toCancel = ArrayList<Job>(4)
        synchronized(lock) {
            waveJob?.let(toCancel::add)
            waveJob = null
            radioJob?.let(toCancel::add)
            radioJob = null
            refillJob?.let(toCancel::add)
            refillJob = null
            continueJob?.let(toCancel::add)
            continueJob = null
            attachedSeedTrackId = seedTrackId
        }
        toCancel.forEach { it.cancel() }
        return next
    }

    fun registerWaveJob(token: Long, job: Job) {
        val stale = synchronized(lock) {
            if (generation.get() != token) {
                true
            } else {
                waveJob = job
                false
            }
        }
        if (stale) job.cancel()
    }

    fun registerRadioJob(token: Long, job: Job, seedTrackId: Long? = null) {
        val stale = synchronized(lock) {
            if (generation.get() != token) {
                true
            } else {
                radioJob = job
                attachedSeedTrackId = seedTrackId
                false
            }
        }
        if (stale) job.cancel()
    }

    fun clearAttachedSeed(token: Long) {
        synchronized(lock) {
            if (generation.get() == token) attachedSeedTrackId = null
        }
    }

    fun isAttachedSeed(trackId: Long): Boolean = synchronized(lock) {
        attachedSeedTrackId == trackId && radioJob?.isActive == true
    }

    fun hasPendingWaveStart(): Boolean = synchronized(lock) { waveJob?.isActive == true }

    fun registerRefillJob(token: Long, job: Job) {
        val prev: Job?
        val stale = synchronized(lock) {
            if (generation.get() != token) {
                prev = null
                true
            } else {
                prev = refillJob
                refillJob = job
                false
            }
        }
        prev?.cancel()
        if (stale) job.cancel()
    }

    fun registerContinueJob(token: Long, job: Job) {
        val prev: Job?
        val stale = synchronized(lock) {
            if (generation.get() != token) {
                prev = null
                true
            } else {
                prev = continueJob
                continueJob = job
                false
            }
        }
        prev?.cancel()
        if (stale) job.cancel()
    }

    fun cancelRefillAndContinue() {
        val toCancel = ArrayList<Job>(2)
        synchronized(lock) {
            refillJob?.let(toCancel::add)
            refillJob = null
            continueJob?.let(toCancel::add)
            continueJob = null
        }
        toCancel.forEach { it.cancel() }
    }
}

/**
 * Snapshot of already-listened tracks across all services (ListeningHistory + PlayLog + persisted
 * wave/radio heard lists), ordered oldest-first so recent plays can be strictly protected during
 * graceful pool-exhaustion fallback.
 */
internal data class RadioHistorySnapshot(
    val heardIds: List<Long> = emptyList(),
    val heardFingerprints: List<String> = emptyList(),
    val heardIsrcs: List<String> = emptyList(),
    val yandexHeardIds: List<String> = emptyList(),
    val recentIds: Set<Long> = emptySet(),
    val recentFingerprints: Set<String> = emptySet()
)

/**
 * Builds a cross-service [RadioHistorySnapshot] from [listeningHistory] (newest-first),
 * [playLogEntries] (oldest-first), persisted [yandexWaveHeard], [multiWaveHeardIds], and
 * [multiWaveHeardFingerprints], plus optional [isrcLookup] (e.g. Spotify ISRC cache).
 */
internal fun buildRadioHistorySnapshot(
    listeningHistory: List<SoundCloudTrack>,
    playLogEntries: List<Triple<Long, String, String>> = emptyList(),
    yandexWaveHeard: List<String> = emptyList(),
    multiWaveHeardIds: List<Long> = emptyList(),
    multiWaveHeardFingerprints: List<String> = emptyList(),
    isrcLookup: (SoundCloudTrack) -> String? = { null }
): RadioHistorySnapshot {
    val ids = LinkedHashSet<Long>()
    val fps = LinkedHashSet<String>()
    val isrcs = LinkedHashSet<String>()
    val yaIds = LinkedHashSet<String>()

    // 1. Oldest persisted wave/radio memory first
    yaIds.addAll(yandexWaveHeard.filter { it.isNotBlank() })
    yandexWaveHeard.forEach { raw ->
        val base = raw.substringBefore(':')
        if (base.isNotBlank()) ids.add(yandexTrackId(base))
    }
    ids.addAll(multiWaveHeardIds)
    fps.addAll(multiWaveHeardFingerprints.filter { it.isNotBlank() })

    // 2. PlayLog entries (already oldest-first)
    for ((id, title, artist) in playLogEntries) {
        if (id != 0L) ids.add(id)
        wavePlayFingerprint(title, artist)?.let(fps::add)
        // Recover Yandex raw ID from negative yandexTrackId range: -(numericId + 1_000_000_000L).
        if (id in -1_999_999_999L..-1_000_000_001L) {
            val rawYa = (-id - 1_000_000_000L).toString()
            yaIds.removeAll { it.substringBefore(':') == rawYa }
            yaIds.add(rawYa)
        }
    }

    // 3. ListeningHistory (newest-first -> reverse to oldest-first so most recent sit at the tail)
    val historyOldestFirst = listeningHistory.asReversed()
    for (track in historyOldestFirst) {
        ids.remove(track.id)
        ids.add(track.id)
        for (fp in waveTrackFingerprints(track)) {
            fps.remove(fp)
            fps.add(fp)
        }
        isrcLookup(track)?.takeIf { it.isNotBlank() }?.let { code ->
            val norm = code.uppercase(Locale.ROOT)
            isrcs.remove(norm)
            isrcs.add(norm)
        }
        track.urn?.takeIf { it.startsWith("yandex:track:") }?.removePrefix("yandex:track:")?.let { yaId ->
            val rawYa = yaId.substringBefore(':')
            yaIds.removeAll { it.substringBefore(':') == rawYa }
            yaIds.add(yaId)
        }
    }

    // Most recently listened tracks (newest 15 from ListeningHistory + newest 10 from PlayLog)
    val recentIds = LinkedHashSet<Long>()
    val recentFps = LinkedHashSet<String>()
    listeningHistory.take(RECENT_HISTORY_PROTECTED).forEach { track ->
        recentIds.add(track.id)
        recentFps.addAll(waveTrackFingerprints(track))
    }
    playLogEntries.takeLast(10).forEach { (id, title, artist) ->
        if (id != 0L) recentIds.add(id)
        wavePlayFingerprint(title, artist)?.let(recentFps::add)
    }

    return RadioHistorySnapshot(
        heardIds = ids.toList(),
        heardFingerprints = fps.toList(),
        heardIsrcs = isrcs.toList(),
        yandexHeardIds = yaIds.toList(),
        recentIds = recentIds,
        recentFingerprints = recentFps
    )
}

/**
 * Cross-service deduplication filter for Yandex Rotor radio/wave batches, complementing
 * [YandexRotorFilter] with cross-service title+artist fingerprints, track IDs, and session guards.
 */
internal class CrossServiceRadioFilter(
    initialHistoryIds: Collection<Long> = emptyList(),
    initialHistoryFingerprints: Collection<String> = emptyList(),
    initialRecentIds: Collection<Long> = emptyList(),
    initialRecentFingerprints: Collection<String> = emptyList()
) {
    private val historyIds = LinkedHashSet<Long>(initialHistoryIds)
    private val historyFingerprints = LinkedHashSet<String>(initialHistoryFingerprints)
    private val recentIds = HashSet<Long>(initialRecentIds)
    private val recentFingerprints = HashSet<String>(initialRecentFingerprints)
    private val sessionIds = LinkedHashSet<Long>()
    private val sessionFingerprints = LinkedHashSet<String>()

    fun markSessionGiven(tracks: Collection<SoundCloudTrack>) {
        tracks.forEach { track ->
            sessionIds.add(track.id)
            sessionFingerprints.addAll(waveTrackFingerprints(track))
            historyIds.add(track.id)
            historyFingerprints.addAll(waveTrackFingerprints(track))
        }
    }

    fun markListened(track: SoundCloudTrack) {
        val fps = waveTrackFingerprints(track)
        historyIds.add(track.id)
        historyFingerprints.addAll(fps)
        recentIds.add(track.id)
        recentFingerprints.addAll(fps)
    }

    /** Pure predicate check without mutating session state (safe to run before [YandexRotorFilter]). */
    fun wouldAccept(
        track: SoundCloudTrack,
        allowHeardBefore: Boolean = false,
        allowRecentHistory: Boolean = false
    ): Boolean {
        val fps = waveTrackFingerprints(track)
        if (track.id in sessionIds || fps.any { it in sessionFingerprints }) return false
        if (!allowHeardBefore) {
            if (track.id in historyIds || fps.any { it in historyFingerprints }) return false
        } else if (!allowRecentHistory) {
            if (track.id in recentIds || fps.any { it in recentFingerprints }) return false
        }
        return true
    }

    /** Last-resort session wrap matching [YandexRotorFilter.relaxSessionHistory]. */
    fun relaxSessionHistory(keepRecent: Int = 10) {
        val keepIds = sessionIds.toList().takeLast(keepRecent)
        sessionIds.clear()
        sessionIds.addAll(keepIds)
        val keepFps = sessionFingerprints.toList().takeLast(keepRecent * 2)
        sessionFingerprints.clear()
        sessionFingerprints.addAll(keepFps)
    }

    /**
     * Filters [candidates] against already-listened history and current session tracks.
     * - When [allowHeardBefore] is false: excludes ALL session tracks AND ALL previously listened tracks.
     * - When [allowHeardBefore] is true (pool exhaustion fallback): still excludes ALL session tracks
     *   and recently listened tracks unless [allowRecentHistory] is also true.
     */
    fun accept(
        candidates: List<SoundCloudTrack>,
        allowHeardBefore: Boolean = false,
        allowRecentHistory: Boolean = false
    ): List<SoundCloudTrack> {
        val out = ArrayList<SoundCloudTrack>(candidates.size)
        for (track in candidates) {
            if (!wouldAccept(track, allowHeardBefore, allowRecentHistory)) continue
            val fps = waveTrackFingerprints(track)
            sessionIds.add(track.id)
            sessionFingerprints.addAll(fps)
            historyIds.add(track.id)
            historyFingerprints.addAll(fps)
            out.add(track)
        }
        return out
    }
}

/**
 * Multi-Wave v2 adaptive ensemble mixer:
 * - Preserves each service's native relevance rank (`1 / sqrt(rank + 1)`) instead of shuffling
 * - Boosts tracks and artists confirmed independently by 2+ services (cross-service consensus)
 * - Uses a time-decayed PlayLog taste profile for seed selection, artist affinity, and ~20% comfort anchors
 * - Filters noisy uploads (sped up, slowed, nightcore, karaoke, 1h loops, <45s, >9m) unless anchor matches
 * - Adapts service weights in real time via bounded Beta-Binomial Thompson Sampling + smooth stride scheduling
 * - Reacts immediately to early skips (<15s / <15%), suppresses skipped artists, and triggers a Vibe Pivot after 3 rapid skips
 * - Bridges positively received tracks as live cross-service vibe anchors so all enabled services converge
 */
internal class MultiServiceWaveMixer(
    private val random: Random = Random.Default,
    initialSeenIds: Collection<Long> = emptyList(),
    initialSeenFingerprints: Collection<String> = emptyList(),
    initialTasteProfile: WaveTasteProfile = WaveTasteProfile.EMPTY,
    initialSeenIsrcs: Collection<String> = emptyList(),
    initialRecentIds: Collection<Long> = emptyList(),
    initialRecentFingerprints: Collection<String> = emptyList(),
    private val isrcResolver: (SoundCloudTrack) -> String? = { null }
) {
    private val seenIds = LinkedHashSet<Long>().apply { addAll(initialSeenIds) }
    private val seenFingerprints = LinkedHashSet<String>().apply { addAll(initialSeenFingerprints) }
    private val seenIsrcs = LinkedHashSet<String>().apply {
        initialSeenIsrcs.forEach { if (it.isNotBlank()) add(it.uppercase(Locale.ROOT)) }
    }
    // Tracks explicitly queued/played inside THIS session (seed + current queue): never repeated
    // during history fallback unless the entire pool has cycled inside the same long session.
    private val sessionSeenIds = LinkedHashSet<Long>()
    private val sessionSeenFingerprints = LinkedHashSet<String>()
    private val sessionSeenIsrcs = LinkedHashSet<String>()
    // Most recently listened tracks before starting this session: protected during first-tier
    // history relaxation so recently heard songs never pop back up immediately.
    private val recentProtectedIds = LinkedHashSet<Long>().apply { addAll(initialRecentIds) }
    private val recentProtectedFingerprints = LinkedHashSet<String>().apply { addAll(initialRecentFingerprints) }
    private val dislikedArtists = HashSet<String>()
    private val skippedArtists = HashSet<String>()
    private val preferredSeeds = EnumMap<WaveSource, ArrayDeque<SoundCloudTrack>>(WaveSource::class.java)
    private val usedSeedIds = EnumMap<WaveSource, LinkedHashSet<Long>>(WaveSource::class.java)
    private val recentArtists = ArrayDeque<String>()

    private val banditAlpha = EnumMap<WaveSource, Double>(WaveSource::class.java)
    private val banditBeta = EnumMap<WaveSource, Double>(WaveSource::class.java)
    private var hasFeedback = false

    private val pendingCrossBridge = EnumMap<WaveSource, SoundCloudTrack>(WaveSource::class.java)
    private val pivotedAnchorIds = HashSet<Long>()
    private var consecutiveSkips = 0

    var currentAnchor: SoundCloudTrack? = null
        private set

    var tasteProfile: WaveTasteProfile = initialTasteProfile
        private set

    init {
        WaveSource.entries.forEach {
            banditAlpha[it] = PRIOR_ALPHA
            banditBeta[it] = PRIOR_BETA
        }
    }

    fun updateTasteProfile(profile: WaveTasteProfile) {
        tasteProfile = profile
    }

    fun setSessionAnchor(anchor: SoundCloudTrack, activeSources: Collection<WaveSource>) {
        currentAnchor = anchor
        val origin = waveSourceOf(anchor)
        activeSources.forEach { target ->
            if (target != origin) {
                pendingCrossBridge[target] = anchor
            }
        }
    }

    /** Consumes the newest live vibe anchor enjoyed on another service to steer [source]. */
    fun consumeCrossBridgeAnchor(source: WaveSource): SoundCloudTrack? = pendingCrossBridge.remove(source)

    fun markQueued(tracks: Collection<SoundCloudTrack>) {
        tracks.forEach { track ->
            val fps = waveTrackFingerprints(track)
            val isrc = isrcResolver(track)?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT)
            seenIds.add(track.id)
            seenFingerprints.addAll(fps)
            if (isrc != null) seenIsrcs.add(isrc)
            sessionSeenIds.add(track.id)
            sessionSeenFingerprints.addAll(fps)
            if (isrc != null) sessionSeenIsrcs.add(isrc)
            val artist = waveLeadArtistKey(track)
            if (artist.length >= 2) rememberRecentArtist(artist)
        }
        trimHistory()
    }

    /** Records a track heard elsewhere during the session so future refills skip it too. */
    fun markListened(track: SoundCloudTrack) {
        val fps = waveTrackFingerprints(track)
        val isrc = isrcResolver(track)?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT)
        seenIds.add(track.id)
        seenFingerprints.addAll(fps)
        if (isrc != null) seenIsrcs.add(isrc)
        recentProtectedIds.add(track.id)
        recentProtectedFingerprints.addAll(fps)
        trimHistory()
    }

    fun seenIdsSnapshot(limit: Int = MAX_HISTORY_KEPT): List<Long> =
        seenIds.toList().takeLast(limit)

    fun seenFingerprintsSnapshot(limit: Int = MAX_HISTORY_KEPT): List<String> =
        seenFingerprints.toList().takeLast(limit)

    private fun trimHistory() {
        while (seenIds.size > MAX_HISTORY_KEPT) {
            val it = seenIds.iterator()
            if (it.hasNext()) {
                it.next()
                it.remove()
            }
        }
        while (seenFingerprints.size > MAX_HISTORY_KEPT * 2) {
            val it = seenFingerprints.iterator()
            if (it.hasNext()) {
                it.next()
                it.remove()
            }
        }
    }

    private fun rememberRecentArtist(artist: String) {
        recentArtists.remove(artist)
        recentArtists.addLast(artist)
        while (recentArtists.size > RECENT_ARTIST_WINDOW) recentArtists.removeFirst()
    }

    private fun updateBandit(source: WaveSource, positiveDelta: Double, negativeDelta: Double) {
        hasFeedback = true
        var a = (banditAlpha[source] ?: PRIOR_ALPHA) + positiveDelta
        var b = (banditBeta[source] ?: PRIOR_BETA) + negativeDelta
        // Exponential forgetting keeps the wave responsive to mood shifts during long sessions.
        if (a + b > BANDIT_MEMORY_CAP) {
            val scale = BANDIT_MEMORY_CAP / (a + b)
            a = max(1.0, a * scale)
            b = max(1.0, b * scale)
        }
        banditAlpha[source] = a
        banditBeta[source] = b
    }

    /**
     * A track finished (>=65%) or liked in the wave becomes a priority seed for its service,
     * boosts its service's bandit arm, and bridges the enjoyed vibe to every other active service.
     */
    fun recordPositive(
        track: SoundCloudTrack,
        weight: Double = 1.0,
        activeSources: Collection<WaveSource> = WaveSource.entries
    ) {
        if (track.urn?.startsWith("local:") == true) return
        val source = waveSourceOf(track)
        consecutiveSkips = 0
        val artist = waveLeadArtistKey(track)
        if (artist.length >= 2) skippedArtists.remove(artist)

        updateBandit(source, positiveDelta = weight.coerceAtLeast(0.25), negativeDelta = 0.0)

        val queue = preferredSeeds.getOrPut(source) { ArrayDeque() }
        queue.removeAll { it.id == track.id }
        queue.addFirst(track)
        while (queue.size > MAX_PREFERRED_SEEDS) queue.removeLast()

        currentAnchor = track
        activeSources.forEach { target ->
            if (target != source) {
                pendingCrossBridge[target] = track
            }
        }
    }

    /**
     * Evaluates a track departure based on listen duration:
     * - >=65% played -> implicit positive signal
     * - <15s or <15% played -> early skip penalty on service + artist suppression; 3 in a row -> Vibe Pivot
     * - 15%..65% -> neutral (resets rapid skip streak)
     */
    fun recordSkip(
        track: SoundCloudTrack,
        playedMs: Long,
        durationMs: Long,
        activeSources: Collection<WaveSource> = WaveSource.entries
    ): WaveSkipOutcome {
        val ratio = if (durationMs > 0L) playedMs.toDouble() / durationMs.toDouble() else 0.0
        if (durationMs > 0L && ratio >= IMPLICIT_POSITIVE_RATIO) {
            recordPositive(track, weight = 0.85, activeSources = activeSources)
            return WaveSkipOutcome(earlySkip = false, vibePivot = false, purgeArtist = null)
        }
        val early = playedMs < EARLY_SKIP_MS || (durationMs > 0L && ratio < EARLY_SKIP_RATIO)
        if (!early) {
            consecutiveSkips = 0
            return WaveSkipOutcome(earlySkip = false, vibePivot = false, purgeArtist = null)
        }
        val source = waveSourceOf(track)
        updateBandit(source, positiveDelta = 0.0, negativeDelta = 1.25)

        val artist = waveLeadArtistKey(track)
        if (artist.length >= 2) {
            skippedArtists.add(artist)
            preferredSeeds.values.forEach { q ->
                q.removeAll { it.id == track.id || waveLeadArtistKey(it) == artist }
            }
        } else {
            preferredSeeds.values.forEach { q -> q.removeAll { it.id == track.id } }
        }

        consecutiveSkips += 1
        val pivot = consecutiveSkips >= VIBE_PIVOT_SKIPS
        if (pivot) {
            triggerVibePivot()
        }
        return WaveSkipOutcome(
            earlySkip = true,
            vibePivot = pivot,
            purgeArtist = artist.takeIf { it.length >= 2 }
        )
    }

    /** Suppresses the disliked track and its lead artist across every service for this session. */
    fun recordDislike(track: SoundCloudTrack): Boolean {
        seenIds.add(track.id)
        seenFingerprints.addAll(waveTrackFingerprints(track))
        val source = waveSourceOf(track)
        updateBandit(source, positiveDelta = 0.0, negativeDelta = 1.8)

        val artist = waveLeadArtistKey(track)
        if (artist.length >= 2) dislikedArtists.add(artist)
        preferredSeeds.values.forEach { queue ->
            queue.removeAll { it.id == track.id || (artist.length >= 2 && waveLeadArtistKey(it) == artist) }
        }
        pendingCrossBridge.entries.removeAll { (_, anchor) ->
            anchor.id == track.id || (artist.length >= 2 && waveLeadArtistKey(anchor) == artist)
        }
        consecutiveSkips += 1
        val pivot = consecutiveSkips >= VIBE_PIVOT_SKIPS
        if (pivot) triggerVibePivot()
        return pivot
    }

    private fun triggerVibePivot() {
        consecutiveSkips = 0
        currentAnchor?.id?.let { pivotedAnchorIds.add(it) }
        currentAnchor = null
        pendingCrossBridge.clear()
        preferredSeeds.values.forEach { it.clear() }
    }

    /** Picks up to [count] distinct fresh seed tracks for [source]. */
    fun pickSeeds(source: WaveSource, fallbacks: List<SoundCloudTrack>, count: Int): List<SoundCloudTrack> {
        if (count <= 0) return emptyList()
        val picked = ArrayList<SoundCloudTrack>(count)
        repeat(count) {
            val next = pickSeedInternal(source, fallbacks, excludeIds = picked.mapTo(HashSet()) { it.id })
            if (next != null) picked.add(next)
        }
        return picked
    }

    /** Picks a fresh seed track for [source], preferring recently enjoyed tracks before [fallbacks]. */
    fun pickSeed(source: WaveSource, fallbacks: List<SoundCloudTrack>): SoundCloudTrack? =
        pickSeedInternal(source, fallbacks, emptySet())

    /** Picks a weighted taste anchor from [pool], avoiding recently pivoted clusters. */
    fun pickTasteAnchor(pool: List<SoundCloudTrack>): SoundCloudTrack? {
        val eligible = pool.filter { !isSuppressed(it) && it.id !in pivotedAnchorIds }
            .ifEmpty { pool.filter { !isDisliked(it) } }
        if (eligible.isEmpty()) return null
        return weightedChoice(eligible)
    }

    private fun weightedChoice(candidates: List<SoundCloudTrack>): SoundCloudTrack {
        if (candidates.size == 1) return candidates.first()
        var total = 0.0
        val weights = DoubleArray(candidates.size) { i ->
            val w = tasteProfile.seedWeight(candidates[i]).pow(0.9)
            total += w
            w
        }
        if (total <= 0.0) return candidates[random.nextInt(candidates.size)]
        var draw = random.nextDouble() * total
        for (i in candidates.indices) {
            draw -= weights[i]
            if (draw <= 0.0) return candidates[i]
        }
        return candidates.last()
    }

    private fun pickSeedInternal(
        source: WaveSource,
        fallbacks: List<SoundCloudTrack>,
        excludeIds: Set<Long>
    ): SoundCloudTrack? {
        val used = usedSeedIds.getOrPut(source) { LinkedHashSet() }
        val preferred = preferredSeeds[source].orEmpty()
            .filter { it.id !in used && it.id !in excludeIds && !isSuppressed(it) }
        if (preferred.isNotEmpty()) {
            val chosen = preferred.first()
            used.add(chosen.id)
            return chosen
        }
        val freshFallbacks = fallbacks
            .filter { it.id !in used && it.id !in excludeIds && !isSuppressed(it) && it.id !in pivotedAnchorIds }
            .ifEmpty { fallbacks.filter { it.id !in used && it.id !in excludeIds && !isDisliked(it) } }
        if (freshFallbacks.isNotEmpty()) {
            val chosen = weightedChoice(freshFallbacks)
            used.add(chosen.id)
            return chosen
        }
        val pool = (preferredSeeds[source].orEmpty() + fallbacks)
            .filter { it.id !in excludeIds && !isDisliked(it) }
            .distinctBy { it.id }
        if (pool.isEmpty()) return null
        // Keep the most recently used seeds blocked so a small pool doesn't pick the same seed twice in a row.
        val keepRecent = used.toList().takeLast((pool.size / 2).coerceAtMost(8))
        used.clear()
        used.addAll(keepRecent)
        val candidates = pool.filter { it.id !in used }.ifEmpty { pool }
        val chosen = weightedChoice(candidates)
        used.add(chosen.id)
        return chosen
    }

    /**
     * Bounded Thompson Sampling over connected services. Before any user feedback arrives,
     * returns balanced equal shares so cold-start sessions feel harmonious across all sources.
     */
    internal fun serviceTargetShares(activeSources: List<WaveSource>): Map<WaveSource, Double> {
        if (activeSources.isEmpty()) return emptyMap()
        if (activeSources.size == 1) return mapOf(activeSources.first() to 1.0)
        if (!hasFeedback) {
            val equal = 1.0 / activeSources.size
            return activeSources.associateWith { equal }
        }
        val samples = LinkedHashMap<WaveSource, Double>(activeSources.size)
        var sum = 0.0
        for (source in activeSources) {
            val a = banditAlpha[source] ?: PRIOR_ALPHA
            val b = banditBeta[source] ?: PRIOR_BETA
            // Blend 65% empirical posterior mean + 35% Thompson sample for stability without stiffness.
            val mean = a / (a + b)
            val draw = sampleBeta(a, b)
            val v = (0.65 * mean + 0.35 * draw).coerceAtLeast(0.05)
            samples[source] = v
            sum += v
        }
        val minShare = when (activeSources.size) {
            2 -> 0.25
            3 -> 0.18
            else -> 0.15
        }
        val maxShare = when (activeSources.size) {
            2 -> 0.75
            3 -> 0.55
            else -> 0.50
        }
        val clamped = LinkedHashMap<WaveSource, Double>(activeSources.size)
        var cSum = 0.0
        for ((s, v) in samples) {
            val c = (v / sum).coerceIn(minShare, maxShare)
            clamped[s] = c
            cSum += c
        }
        return clamped.mapValues { (_, v) -> v / cSum }
    }

    /** Diagnostic snapshot of current bandit means (`0.0..1.0`) per service. */
    internal fun serviceBanditMeans(sources: Collection<WaveSource>): Map<WaveSource, Double> =
        sources.associateWith { s ->
            val a = banditAlpha[s] ?: PRIOR_ALPHA
            val b = banditBeta[s] ?: PRIOR_BETA
            a / (a + b)
        }

    private fun sampleBeta(alpha: Double, beta: Double): Double {
        val x = sampleGamma(alpha)
        val y = sampleGamma(beta)
        return if (x + y <= 0.0) 0.5 else x / (x + y)
    }

    // Marsaglia & Tsang Gamma(shape, 1) sampler using the mixer's deterministic Random.
    private fun sampleGamma(shape: Double): Double {
        if (shape < 1.0) {
            val u = random.nextDouble().coerceAtLeast(1e-9)
            return sampleGamma(shape + 1.0) * u.pow(1.0 / shape)
        }
        val d = shape - 1.0 / 3.0
        val c = 1.0 / sqrt(9.0 * d)
        repeat(32) {
            val z = nextGaussian()
            val vBase = 1.0 + c * z
            if (vBase > 0.0) {
                val v = vBase * vBase * vBase
                val u = random.nextDouble().coerceAtLeast(1e-9)
                if (u < 1.0 - 0.0331 * (z * z) * (z * z) || ln(u) < 0.5 * z * z + d * (1.0 - v + ln(v))) {
                    return d * v
                }
            }
        }
        return shape
    }

    private fun nextGaussian(): Double {
        val u1 = random.nextDouble().coerceAtLeast(1e-9)
        val u2 = random.nextDouble()
        return sqrt(-2.0 * ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)
    }

    private data class ScoredCandidate(
        val source: WaveSource,
        val track: SoundCloudTrack,
        val score: Double,
        val isComfortFavorite: Boolean,
        val fps: Set<String>,
        val isrc: String?,
        val artistKey: String
    )

    /**
     * Merges ranked candidate lists from connected services into a scored, deduplicated,
     * bandit-weighted batch up to [targetCount] tracks.
     *
     * Note: [byService] lists should preserve each service's native relevance ordering (rank 0 best).
     * [comfortFavoriteIds] are allowed up to ~22% of the batch as familiar anchors instead of
     * being totally excluded.
     */
    fun mix(
        byService: Map<WaveSource, List<SoundCloudTrack>>,
        targetCount: Int,
        excludeIds: Set<Long> = emptySet(),
        comfortFavoriteIds: Set<Long> = tasteProfile.favoriteIds
    ): List<SoundCloudTrack> {
        if (targetCount <= 0 || byService.isEmpty()) return emptyList()

        // Cross-service consensus maps across all raw inputs before filtering.
        val fpSources = HashMap<String, MutableSet<WaveSource>>()
        val artistSources = HashMap<String, MutableSet<WaveSource>>()
        for ((source, list) in byService) {
            for (track in list) {
                val fp = waveTrackFingerprint(track)
                fpSources.getOrPut(fp) { HashSet(2) }.add(source)
                val art = waveLeadArtistKey(track)
                if (art.length >= 2) {
                    artistSources.getOrPut(art) { HashSet(2) }.add(source)
                }
            }
        }

        val anchor = currentAnchor
        val anchorArtist = anchor?.let(::waveLeadArtistKey).orEmpty()
        val maxComfortInBatch = max(1, (targetCount * COMFORT_FAVORITE_SHARE).roundToInt())

        fun collect(
            strictExclude: Boolean,
            historyRelaxTier: Int,
            enforceArtistCap: Boolean,
            enforceHygiene: Boolean
        ): List<SoundCloudTrack> {
            // Tier 0: strict (block all session + all prior history)
            // Tier 1: pool exhausted -> allow older prior history, still blocking ALL session tracks
            //         and the most recent listening history (so recent songs never bounce right back)
            // Tier 2: still exhausted -> allow any prior history, still blocking ALL session tracks
            // Tier 3: last-resort long-session wrap -> keep only the last 10 session tracks blocked
            if (historyRelaxTier >= 3) {
                val keepIds = sessionSeenIds.toList().takeLast(SESSION_WRAP_BLOCKED)
                sessionSeenIds.clear()
                sessionSeenIds.addAll(keepIds)
                val keepFps = sessionSeenFingerprints.toList().takeLast(SESSION_WRAP_BLOCKED * 2)
                sessionSeenFingerprints.clear()
                sessionSeenFingerprints.addAll(keepFps)
                sessionSeenIsrcs.clear()
            }

            // Index prior history recency (oldest -> 0, newest -> higher) so fallback prefers oldest-heard tracks.
            val historyOrder = if (historyRelaxTier in 1..2) {
                seenIds.withIndex().associate { (i, id) -> id to i }
            } else {
                emptyMap()
            }
            val historySize = seenIds.size.coerceAtLeast(1)

            // Score every eligible candidate across all services so deduplication picks the strongest copy.
            val scoredAll = ArrayList<ScoredCandidate>()
            for ((source, list) in byService) {
                list.forEachIndexed { rank, track ->
                    if (isDisliked(track)) return@forEachIndexed
                    if (enforceHygiene && isSkippedArtist(track)) return@forEachIndexed
                    val fps = waveTrackFingerprints(track)
                    val isrc = isrcResolver(track)?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT)
                    if (strictExclude && track.id in excludeIds) return@forEachIndexed

                    // Current session tracks are NEVER repeated in tiers 0..2 (and last 10 blocked in tier 3).
                    if (track.id in sessionSeenIds) return@forEachIndexed
                    if (fps.any { it in sessionSeenFingerprints }) return@forEachIndexed
                    if (isrc != null && isrc in sessionSeenIsrcs) return@forEachIndexed

                    if (historyRelaxTier == 0) {
                        if (track.id in seenIds) return@forEachIndexed
                        if (fps.any { it in seenFingerprints }) return@forEachIndexed
                        if (isrc != null && isrc in seenIsrcs) return@forEachIndexed
                    } else if (historyRelaxTier == 1) {
                        if (track.id in recentProtectedIds) return@forEachIndexed
                        if (fps.any { it in recentProtectedFingerprints }) return@forEachIndexed
                    }

                    val hygienePenalty = waveHygienePenalty(track, anchor)
                    if (enforceHygiene && hygienePenalty >= HARD_HYGIENE_PENALTY) return@forEachIndexed

                    val artist = waveLeadArtistKey(track)
                    if (enforceArtistCap && artist.length >= 2 && artist in recentArtists) return@forEachIndexed

                    val rankScore = 1.0 / sqrt(rank + 1.0)
                    val trackConsensus = if ((fpSources[waveTrackFingerprint(track)]?.size ?: 0) >= 2) 0.42 else 0.0
                    val artistConsensus = if (artist.length >= 2 && (artistSources[artist]?.size ?: 0) >= 2) 0.18 else 0.0
                    val tasteBonus = 0.22 * tasteProfile.artistScore(artist)
                    val skipPenalty = if (artist.length >= 2 && artist in skippedArtists) 0.45 else 0.0
                    val recentPenalty = if (artist.length >= 2 && artist in recentArtists) {
                        val idx = recentArtists.indexOf(artist)
                        0.32 * (idx + 1).toDouble() / recentArtists.size.coerceAtLeast(1)
                    } else 0.0
                    // During pool-exhaustion fallback, strongly prefer oldest-heard over recently-heard tracks.
                    val recencyFallbackPenalty = historyOrder[track.id]?.let { pos ->
                        0.60 * (pos + 1).toDouble() / historySize.toDouble()
                    } ?: 0.0
                    val isComfort = track.id in comfortFavoriteIds
                    val comfortBonus = if (isComfort) 0.08 else 0.0
                    val anchorPenalty = if (anchorArtist.length >= 2 && artist == anchorArtist && enforceArtistCap) 0.20 else 0.0
                    val jitter = random.nextDouble() * 0.09

                    val score = rankScore + trackConsensus + artistConsensus + tasteBonus + comfortBonus -
                        hygienePenalty - skipPenalty - recentPenalty - anchorPenalty - recencyFallbackPenalty + jitter

                    scoredAll.add(
                        ScoredCandidate(
                            source = source,
                            track = track,
                            score = score,
                            isComfortFavorite = isComfort,
                            fps = fps,
                            isrc = isrc,
                            artistKey = artist
                        )
                    )
                }
            }

            if (scoredAll.isEmpty()) return emptyList()

            // Deduplicate globally in descending score order so cross-service consensus winners survive.
            scoredAll.sortByDescending { it.score }
            val batchIds = HashSet<Long>()
            val batchFps = HashSet<String>()
            val batchIsrcs = HashSet<String>()
            val artistCounts = HashMap<String, Int>()
            val queues = EnumMap<WaveSource, ArrayDeque<ScoredCandidate>>(WaveSource::class.java)

            for (cand in scoredAll) {
                if (cand.track.id in batchIds) continue
                if (cand.fps.any { it in batchFps }) continue
                if (cand.isrc != null && cand.isrc in batchIsrcs) continue
                if (enforceArtistCap && cand.artistKey.length >= 2) {
                    val c = artistCounts[cand.artistKey] ?: 0
                    if (c >= MAX_PER_ARTIST_IN_BATCH) continue
                    artistCounts[cand.artistKey] = c + 1
                }
                batchIds.add(cand.track.id)
                batchFps.addAll(cand.fps)
                if (cand.isrc != null) batchIsrcs.add(cand.isrc)
                queues.getOrPut(cand.source) { ArrayDeque() }.addLast(cand)
            }

            val activeSources = queues.keys.toMutableList().apply { shuffle(random) }
            if (activeSources.isEmpty()) return emptyList()

            val shares = serviceTargetShares(activeSources)
            val deficits = EnumMap<WaveSource, Double>(WaveSource::class.java)
            activeSources.forEachIndexed { idx, s ->
                // Small staggered start ensures distinct services lead without deterministic bias.
                deficits[s] = (shares[s] ?: 0.25) - idx * 1e-4
            }

            val out = ArrayList<SoundCloudTrack>(targetCount)
            var comfortUsed = 0
            var lastSource: WaveSource? = null
            var streak = 0

            while (out.size < targetCount && activeSources.isNotEmpty()) {
                for (s in activeSources) {
                    deficits[s] = (deficits[s] ?: 0.0) + (shares[s] ?: (1.0 / activeSources.size))
                }
                // Pick eligible source with highest deficit, capping consecutive streak at 2 when alternatives exist.
                val chosenSource = activeSources
                    .filter { s ->
                        val q = queues[s]
                        q != null && q.isNotEmpty() && (activeSources.size == 1 || s != lastSource || streak < MAX_SERVICE_STREAK)
                    }
                    .ifEmpty { activeSources.filter { queues[it]?.isNotEmpty() == true } }
                    .maxByOrNull { deficits[it] ?: Double.NEGATIVE_INFINITY }
                    ?: break

                val q = queues[chosenSource]!!
                // Enforce ~20% comfort favorite quota when fresher discovery tracks are available in the same queue.
                val picked = if (enforceArtistCap && comfortUsed >= maxComfortInBatch) {
                    val freshIdx = q.indexOfFirst { !it.isComfortFavorite }
                    if (freshIdx >= 0) q.removeAt(freshIdx) else q.removeFirst()
                } else {
                    q.removeFirst()
                }

                out.add(picked.track)
                if (picked.isComfortFavorite) comfortUsed++
                seenIds.add(picked.track.id)
                seenFingerprints.addAll(picked.fps)
                if (picked.isrc != null) seenIsrcs.add(picked.isrc)
                sessionSeenIds.add(picked.track.id)
                sessionSeenFingerprints.addAll(picked.fps)
                if (picked.isrc != null) sessionSeenIsrcs.add(picked.isrc)
                if (picked.artistKey.length >= 2) rememberRecentArtist(picked.artistKey)

                deficits[chosenSource] = (deficits[chosenSource] ?: 0.0) - 1.0
                if (chosenSource == lastSource) streak++ else {
                    lastSource = chosenSource
                    streak = 1
                }
                if (q.isEmpty()) activeSources.remove(chosenSource)
            }

            trimHistory()
            return out
        }

        val first = collect(
            strictExclude = excludeIds.isNotEmpty(),
            historyRelaxTier = 0,
            enforceArtistCap = true,
            enforceHygiene = true
        )
        if (first.size >= targetCount) return first
        val combined = ArrayList(first)
        if (combined.size < targetCount) {
            combined += collect(
                strictExclude = excludeIds.isNotEmpty(),
                historyRelaxTier = 0,
                enforceArtistCap = false,
                enforceHygiene = true
            ).take(targetCount - combined.size)
        }
        if (combined.size < targetCount) {
            combined += collect(
                strictExclude = excludeIds.isNotEmpty(),
                historyRelaxTier = 0,
                enforceArtistCap = false,
                enforceHygiene = false
            ).take(targetCount - combined.size)
        }
        if (excludeIds.isNotEmpty() && combined.size < targetCount) {
            combined += collect(
                strictExclude = false,
                historyRelaxTier = 0,
                enforceArtistCap = false,
                enforceHygiene = false
            ).take(targetCount - combined.size)
        }
        // Graceful fallback ONLY when 100% of candidates were already listened to (combined.isEmpty()):
        // never dilute fresh unheard tracks with already-listened ones!
        if (combined.isEmpty() && byService.values.any { it.isNotEmpty() }) {
            combined += collect(
                strictExclude = false,
                historyRelaxTier = 1,
                enforceArtistCap = false,
                enforceHygiene = false
            ).take(targetCount)
        }
        if (combined.isEmpty() && byService.values.any { it.isNotEmpty() }) {
            combined += collect(
                strictExclude = false,
                historyRelaxTier = 2,
                enforceArtistCap = false,
                enforceHygiene = false
            ).take(targetCount)
        }
        if (combined.isEmpty() && byService.values.any { it.isNotEmpty() }) {
            combined += collect(
                strictExclude = false,
                historyRelaxTier = 3,
                enforceArtistCap = false,
                enforceHygiene = false
            ).take(targetCount)
        }
        return combined
    }

    internal fun isDisliked(track: SoundCloudTrack): Boolean {
        val artist = waveLeadArtistKey(track)
        return artist.length >= 2 && artist in dislikedArtists
    }

    internal fun isSkippedArtist(track: SoundCloudTrack): Boolean {
        val artist = waveLeadArtistKey(track)
        return artist.length >= 2 && artist in skippedArtists
    }

    internal fun isSuppressed(track: SoundCloudTrack): Boolean = isDisliked(track) || isSkippedArtist(track)

    private companion object {
        const val MAX_PREFERRED_SEEDS = 24
        const val SESSION_WRAP_BLOCKED = 10
        const val MAX_HISTORY_KEPT = 600
        const val RECENT_ARTIST_WINDOW = 10
        const val MAX_PER_ARTIST_IN_BATCH = 1
        const val MAX_SERVICE_STREAK = 2

        const val PRIOR_ALPHA = 3.0
        const val PRIOR_BETA = 2.0
        const val BANDIT_MEMORY_CAP = 18.0

        const val EARLY_SKIP_MS = 15_000L
        const val EARLY_SKIP_RATIO = 0.15
        const val IMPLICIT_POSITIVE_RATIO = 0.65
        const val VIBE_PIVOT_SKIPS = 3

        const val COMFORT_FAVORITE_SHARE = 0.22
        const val HARD_HYGIENE_PENALTY = 0.55
    }
}

private const val RECENT_HISTORY_PROTECTED = 15
private const val MIN_HEALTHY_DURATION_MS = 45_000L
private const val MAX_HEALTHY_DURATION_MS = 540_000L
private const val TASTE_DECAY_DAYS = 21.0
