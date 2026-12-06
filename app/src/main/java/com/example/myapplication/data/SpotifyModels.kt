package com.example.myapplication.data

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.text.Normalizer
import java.util.Locale

const val SPOTIFY_TRACK = "spotify:track:"
const val SPOTIFY_ARTIST = "spotify:artist:"
const val SPOTIFY_ALBUM = "spotify:album:"
const val SPOTIFY_PLAYLIST = "spotify:playlist:"
const val SPOTIFY_LIKED = "spotify:collection:tracks"

private val spotifyId = Regex("[A-Za-z0-9]{22}")
private const val BASE62_ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
private val isrcPattern = Regex("[A-Z]{2}[A-Z0-9]{3}\\d{7}")

internal fun String.isSpotifyId(): Boolean = spotifyId.matches(this)

/** Converts a 22-char Base62 Spotify track ID to its 32-char lowercase hex GID for `spclient/metadata/4/track/<gid>`. */
internal fun spotifyIdToHexGid(id: String): String? {
    if (!id.isSpotifyId()) return null
    var value = java.math.BigInteger.ZERO
    val base = java.math.BigInteger.valueOf(62L)
    for (ch in id) {
        val digit = BASE62_ALPHABET.indexOf(ch)
        if (digit < 0) return null
        value = value.multiply(base).add(java.math.BigInteger.valueOf(digit.toLong()))
    }
    val hex = value.toString(16)
    if (hex.length > 32) return null
    return hex.padStart(32, '0')
}

internal fun normalizeIsrc(raw: String?): String? {
    val clean = raw?.trim()?.uppercase(Locale.ROOT)?.replace("-", "")?.replace(" ", "") ?: return null
    return clean.takeIf { isrcPattern.matches(it) }
}

/** Rich Spotify track metadata retained across `spotify://` MediaItem serialization & persisted on disk. */
internal data class SpotifyTrackMeta(
    val isrc: String? = null,
    val album: String? = null,
    val year: Int? = null,
    val explicit: Boolean? = null,
    val durationMs: Long = 0L
)

/** In-memory + disk registry of Spotify track metadata (ISRC, album, explicit) so matching never loses catalog context. */
internal object SpotifyMetaStore {
    private const val META_FILE = "spotify_meta.json"
    private val map = java.util.concurrent.ConcurrentHashMap<String, SpotifyTrackMeta>()
    @Volatile
    private var loaded = false
    private val gson = com.google.gson.Gson()

    fun ensureLoaded(context: android.content.Context?) {
        if (loaded || context == null) return
        synchronized(map) {
            if (loaded) return
            loaded = true
            runCatching {
                val file = java.io.File(context.applicationContext.filesDir, META_FILE)
                if (file.exists()) {
                    val type = object : com.google.gson.reflect.TypeToken<Map<String, SpotifyTrackMeta>>() {}.type
                    val saved: Map<String, SpotifyTrackMeta>? = gson.fromJson(file.readText(), type)
                    if (saved != null) map.putAll(saved)
                }
            }
        }
    }

    fun get(context: android.content.Context?, spotifyId: String): SpotifyTrackMeta? {
        ensureLoaded(context)
        return map[spotifyId]
    }

    fun rememberCatalogHint(spotifyId: String, album: String?, explicit: Boolean?, durationMs: Long) {
        if (album.isNullOrBlank() && explicit == null && durationMs <= 0L) return
        val prev = map[spotifyId]
        val merged = SpotifyTrackMeta(
            isrc = prev?.isrc,
            album = prev?.album ?: album?.trim()?.takeIf { it.isNotEmpty() },
            year = prev?.year,
            explicit = prev?.explicit ?: explicit,
            durationMs = prev?.durationMs?.takeIf { it > 0L } ?: durationMs
        )
        if (merged != prev) map[spotifyId] = merged
    }

    fun put(context: android.content.Context?, spotifyId: String, meta: SpotifyTrackMeta) {
        ensureLoaded(context)
        val prev = map[spotifyId]
        val merged = SpotifyTrackMeta(
            isrc = meta.isrc ?: prev?.isrc,
            album = meta.album ?: prev?.album,
            year = meta.year ?: prev?.year,
            explicit = meta.explicit ?: prev?.explicit,
            durationMs = meta.durationMs.takeIf { it > 0L } ?: prev?.durationMs ?: 0L
        )
        map[spotifyId] = merged
        val appContext = context?.applicationContext ?: return
        kotlin.concurrent.thread(name = "spotify-meta-save", isDaemon = true) {
            runCatching {
                val snapshot = LinkedHashMap<String, SpotifyTrackMeta>()
                for ((k, v) in map.entries.take(1000)) {
                    if (v.isrc != null || v.album != null) snapshot[k] = v
                }
                java.io.File(appContext.filesDir, META_FILE).writeText(gson.toJson(snapshot))
            }
        }
    }

    fun clear(context: android.content.Context?) {
        map.clear()
        val appContext = context?.applicationContext ?: return
        kotlin.concurrent.thread(name = "spotify-meta-clear", isDaemon = true) {
            runCatching { java.io.File(appContext.filesDir, META_FILE).delete() }
        }
    }
}

/** Stable, service-specific Long key for playback, downloads and saved tracks. */
internal fun spotifyKey(ref: String): Long {
    var hash = -0x340d631b7bdddcdbL
    for (c in ref) hash = (hash xor c.code.toLong()) * 0x100000001b3L
    return -(4_000_000_000_000L + (hash and 0xFF_FFFF_FFFFL))
}

val SoundCloudTrack.spotifyId: String?
    get() = urn.spotifyIdFor(SPOTIFY_TRACK)

internal fun String?.spotifyIdFor(prefix: String): String? =
    this?.takeIf { it.startsWith(prefix) }?.removePrefix(prefix)?.takeIf { it.isSpotifyId() }

internal fun JsonElement?.spotifyObject(): JsonObject? = this?.takeIf { it.isJsonObject }?.asJsonObject
internal fun JsonObject.obj(key: String): JsonObject? = get(key).spotifyObject()
internal fun JsonObject.items(key: String): List<JsonObject> =
    get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { it.spotifyObject() }.orEmpty()

internal fun JsonObject.string(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString?.takeIf { it.isNotBlank() }

internal fun JsonObject.number(key: String): Long? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asLong

private fun JsonObject.flag(key: String): Boolean? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean

private fun JsonObject.spotifyData(): JsonObject = obj("data") ?: this

private fun JsonObject.serviceId(raw: JsonObject, ref: String): String? {
    (string("uri") ?: raw.string("_uri"))?.let { return it.spotifyIdFor(ref) }
    return string("id")?.takeIf(String::isSpotifyId)
}

private fun JsonObject.cover(): String? {
    val images = items("images") + obj("coverArt")?.items("sources").orEmpty() +
        obj("images")?.items("items")?.flatMap { it.items("sources") }.orEmpty() +
        obj("visuals")?.obj("avatarImage")?.items("sources").orEmpty() +
        obj("image")?.items("sources").orEmpty() +
        obj("visualIdentity")?.obj("squareCoverImage")?.obj("image")?.obj("data")?.items("sources").orEmpty()
    return images.firstNotNullOfOrNull { it.string("url")?.takeIf { url -> spotifyHttpsHost(url) != null } }
}

private fun JsonObject.credits(): List<JsonObject> =
    obj("artists")?.items("items")
        ?: (obj("firstArtist")?.items("items").orEmpty() + obj("otherArtists")?.items("items").orEmpty())
            .takeIf { it.isNotEmpty() }
        ?: items("artists")

internal fun spotifyArtist(raw: JsonObject): SoundCloudUser? {
    val data = raw.spotifyData()
    val name = data.obj("profile")?.string("name") ?: data.string("name") ?: return null
    val ref = data.serviceId(raw, SPOTIFY_ARTIST)?.let { SPOTIFY_ARTIST + it }
    return SoundCloudUser(
        id = ref?.let(::spotifyKey),
        username = name,
        avatarUrl = data.cover(),
        followersCount = data.obj("stats")?.number("followers")?.coerceIn(0, Int.MAX_VALUE.toLong())?.toInt(),
        permalinkUrl = ref
    )
}

internal fun spotifyTrack(raw: JsonObject, album: JsonObject? = null): SoundCloudTrack? {
    val data = raw.spotifyData()
    if (data.flag("is_local") == true || data.flag("is_playable") == false || data.obj("restrictions") != null) return null
    if (data.string("__typename")?.let { it != "Track" } == true ||
        data.string("type")?.let { !it.equals("track", ignoreCase = true) } == true) return null
    val id = data.serviceId(raw, SPOTIFY_TRACK) ?: return null
    val title = data.string("name") ?: return null
    val duration = (data.obj("duration")?.number("totalMilliseconds")
        ?: data.obj("trackDuration")?.number("totalMilliseconds")
        ?: data.number("duration_ms"))?.takeIf { it > 0 } ?: return null
    val artists = data.credits().mapNotNull(::spotifyArtist).distinctBy { it.permalinkUrl ?: it.username }
    val albumObj = data.obj("albumOfTrack") ?: data.obj("album") ?: album
    val albumName = albumObj?.string("name")
    val explicit = data.obj("contentRating")?.string("label")?.equals("EXPLICIT", ignoreCase = true)
        ?: data.flag("explicit")
    SpotifyMetaStore.rememberCatalogHint(id, albumName, explicit, duration)
    val ref = SPOTIFY_TRACK + id
    return SoundCloudTrack(
        id = spotifyKey(ref),
        urn = ref,
        kind = "track",
        title = title,
        artworkUrl = albumObj?.cover(),
        permalinkUrl = "https://open.spotify.com/track/$id",
        user = artists.firstOrNull(),
        artists = artists,
        duration = duration,
        streamable = true
    )
}

internal fun spotifySet(raw: JsonObject, isAlbum: Boolean): SoundCloudPlaylist? {
    val data = raw.spotifyData()
    val typename = data.string("__typename")
    if (typename == "NotFound") return null
    val prefix = if (isAlbum) SPOTIFY_ALBUM else SPOTIFY_PLAYLIST
    if (typename in setOf("Track", "Artist", "Episode", "Show")) return null
    val id = data.serviceId(raw, prefix) ?: return null
    val name = data.string("name") ?: return null
    val ref = prefix + id
    val count = if (isAlbum) {
        data.obj("tracksV2")?.number("totalCount") ?: data.number("total_tracks")
    } else {
        data.obj("content")?.number("totalCount") ?: (data.obj("items") ?: data.obj("tracks"))?.number("total")
    }
    return SoundCloudPlaylist(
        id = spotifyKey(ref),
        title = name,
        trackCount = count?.coerceIn(0, Int.MAX_VALUE.toLong())?.toInt() ?: 0,
        artworkUrl = data.cover(),
        permalinkUrl = ref,
        user = if (isAlbum) data.credits().firstNotNullOfOrNull(::spotifyArtist)
        else (data.obj("ownerV2")?.obj("data") ?: data.obj("owner"))?.let {
            SoundCloudUser(username = it.string("name") ?: it.string("display_name") ?: it.string("id"))
        },
        isAlbum = isAlbum,
        setType = data.string("type")?.lowercase(Locale.ROOT) ?: data.string("album_type"),
        releaseDate = data.obj("date")?.string("isoString") ?: data.string("release_date")
    )
}

private class MutableSpotifyShelf(
    val title: String,
    val tracks: MutableList<SoundCloudTrack> = mutableListOf(),
    val sets: MutableList<SoundCloudPlaylist> = mutableListOf(),
    val artists: MutableList<SoundCloudUser> = mutableListOf()
)

internal fun spotifyHomeRows(data: JsonObject): List<YtShelf> {
    // Spotify's home payload frequently emits several adjacent sections under the same heading.
    // Merge them in first-seen order so home shows one combined shelf per heading instead of splits.
    val merged = LinkedHashMap<String, MutableSpotifyShelf>()
    for (section in data.obj("home")?.obj("sectionContainer")?.obj("sections")?.items("items").orEmpty()) {
        val title = section.obj("data")?.obj("title") ?: continue
        val name = (title.string("transformedLabel") ?: title.string("text"))
            ?.replace('\u00a0', ' ')?.trim()?.takeIf { it.isNotEmpty() } ?: continue
        val cards = section.obj("sectionItems")?.items("items").orEmpty().mapNotNull { it.obj("content") }
        val sets = cards.mapNotNull { card -> spotifySet(card, isAlbum = false) ?: spotifySet(card, isAlbum = true) }
        val tracks = cards.mapNotNull(::spotifyTrack)
        val artists = cards.filter { it.spotifyData().serviceId(it, SPOTIFY_ARTIST) != null }.mapNotNull(::spotifyArtist)
        if (tracks.isEmpty() && sets.isEmpty() && artists.isEmpty()) continue
        val bucket = merged.getOrPut(name.lowercase(Locale.ROOT)) { MutableSpotifyShelf(name) }
        bucket.tracks += tracks
        bucket.sets += sets
        bucket.artists += artists
    }
    return merged.values.map { shelf ->
        YtShelf(
            title = shelf.title,
            tracks = shelf.tracks.distinctBy { it.id },
            sets = shelf.sets.distinctBy { it.id },
            artists = shelf.artists.distinctBy { it.permalinkUrl ?: it.id ?: it.username }
        )
    }
}

private val cjkOpenBrackets = Regex("[「『【（〔]")
private val cjkCloseBrackets = Regex("[」』】）〕]")
private val bracketNoise = Regex(
    """\s*[\[(](?:(?:feat\.?|ft\.?|featuring|with|prod\.?(?:\s+by)?)\s+[^)\]]+|(?:official\s+)?(?:audio|video|music\s+video|lyric\s+video|lyrics?|visualizer|visualiser|clip|mv)|(?:color\s+coded\s+)?lyrics?(?:\s+[^)\]]*)?|kan[/\s|]+rom[/\s|]+eng[^)\]]*|rom[/\s|]+eng[^)\]]*|eng\s+sub(?:s)?|audio\s+only|original\s+audio|full(?:\s+song|\s+ver(?:sion)?)?|hd|uhd|4k|hq|explicit(?:\s+version|\s+edit)?|clean(?:\s+version|\s+edit)?|video\s+edit|bonus\s+track|(?:single|album|extended|short|radio)\s+version|radio\s+edit|original\s+mix|deluxe(?:\s+edition)?|remaster(?:ed)?(?:\s+\d{4})?|\d{4}\s+remaster(?:ed)?|from\s+["“«].*?["”»])[)\]]""",
    RegexOption.IGNORE_CASE
)
private val dashNoise = Regex(
    """\s+[-–—]\s+(?:(?:\d{4}\s+)?remaster(?:ed)?(?:\s+\d{4})?|(?:single|album|extended|short|radio)\s+version|(?:radio|video|clean|explicit)\s+edit|explicit|clean|bonus\s+track|original\s+mix|deluxe(?:\s+edition)?|from\s+["“«].*)$""",
    RegexOption.IGNORE_CASE
)
private val trailingFeat = Regex("""\s+(?:feat\.?|ft\.?|featuring)\s+[^-–—]+$""", RegexOption.IGNORE_CASE)
private val trailingLyrics = Regex("""\s+(?:color\s+coded\s+)?(?:lyric\s+video|lyrics?|official\s+audio|official\s+video|official\s+mv)\s*$""", RegexOption.IGNORE_CASE)
private val safeEditionNoise = Regex(
    """\b(?:(?:radio|video|clean|explicit|album|single|short)\s+edit|(?:single|album|extended|short|radio)\s+version|original\s+mix)\b""",
    RegexOption.IGNORE_CASE
)
private val editionWords = Regex(
    """\b(?:live|remix|cover|tribute|karaoke|instrumental|acoustic|unplugged|arrangement|soundfont|jammable|ai\s+cover|ai\s+version|version\s+by|sung\s+by|played\s+by|performed\s+by|originally\s+performed(?:\s+by)?|made\s+famous(?:\s+by)?|in\s+the\s+style\s+of|but\s+(?:in\s+(?:the|a|my|your)|it'?s|every\s+time)|sped[\s-]+up|speed[\s-]+up|slowed|nightcore|8d|mashup|demo|edit|reverb(?:ed)?|bootleg|acapella|a\s+cappella|backing\s+track|minus(?:\s+one)?|off\s+vocal|no\s+vocal(?:s)?|without\s+vocal(?:s)?|vocal(?:s)?\s+only|guitar|piano|bass|drum(?:s)?|violin|cello|flute|saxophone|orchestra(?:l)?|symphonic|trio|quartet|duo|music\s+box|lullaby|city\s+pop|8[\s-]*bit|chiptune|lo[\s-]*fi|lofi|synthesia|tutorial|lesson|tabs?|chords?|midi|ringtone|pitched|pitch[\s-]+shifted|daycore|doomer|dance\s+practice|choreography|behind\s+the\s+scenes|making\s+of|teaser|trailer|reaction|analysis|review|breakdown|interview|commentary|snippet|preview|soviet\s+ver(?:sion)?)\b|(?<![\p{L}\p{N}])(?:минус(?:овка)?|кавер|караоке|инструментал|ремикс|лайв|акустик[аи]?|акустическ(?:ая|ий|ое)|замедленн(?:ая|ый|ое)|ускоренн(?:ая|ый|ое)|спид[\s-]*ап|реверб|трибьют|под\s+гитару|на\s+пианино|на\s+гитаре|без\s+слов|без\s+вокала)(?![\p{L}\p{N}])|[+-]\d+\s*key\b|原曲歌手|カラオケ|カバー|リミックス|翻唱|커버|리믹스|라이브|弾いてみた|歌ってみた|叩いてみた|踊ってみた|吹いてみた|切り抜き|リアクション|ピアノ|ギター""",
    RegexOption.IGNORE_CASE
)
private val suspiciousChannelWords = Regex(
    """\b(?:backing\s+track(?:s)?|minus(?:\s+tracks?|\s+one)?|karaoke|instrumental(?:s)?|covers?|tribute|piano|guitar|violin|drum(?:s)?|bass|trio|quartet|orchestra|music\s+box|lullaby|acapella|a\s+cappella|jammable|soundfont|synthesia|tabs?|tutorial(?:s)?|nightcore|slowed|sped[\s-]+up|speed[\s-]+up|8d\s+audio|gameplay|liveplay|beatmaps?|typing|keyboard|asmr|beat\s+saber|clone\s+hero|geometry\s+dash|montage|fragmovie|valorant|highlights?)\b|(?<![\p{L}\p{N}])(?:минус(?:овка|овки)?|караоке|кавер(?:ы)?|трибьют|прохождение|геймплей|osu(?:![\p{L}]*)?)(?![\p{L}\p{N}])|歌っちゃ王""",
    RegexOption.IGNORE_CASE
)
private val gameplayPatterns = Regex(
    """(?:^\s*\d{6}\s+|(?<![\p{L}\p{N}])osu(?:![\p{L}]*)?(?![\p{L}\p{N}])|\b(?:gameplay|playthrough|liveplay|handcam|beatmap|full\s+combo|all\s+perfect|beat\s+saber|geometry\s+dash|clone\s+hero|guitar\s+hero|rock\s+band|stepmania|etterna|quaver|muse\s+dash|project\s+sekai|proseka|arcaea|cytus|phigros|friday\s+night\s+funkin|fnf|maimai|chunithm|sound\s+voltex|sdvx|typing|keyboard|keycaps|sound\s+test|asmr|speedrun|montage|fragmovie|frag\s+movie|highlights?|valorant|csgo|cs2|fortnite|warzone|apex\s+legends|overwatch|roblox|minecraft|amv|gmv|mmv)\b|(?<![\p{L}\p{N}])(?:прохождение|геймплей)(?![\p{L}\p{N}])|\b(?:hd|hr|dt|nc|ez|fl|ht){2,}\b|\+\s*(?:hd|hr|dt|nc|ez|fl|ht)+\b|\b\d{2,4}\s*pp\b|\b\d{2,3}\.\d{1,2}\s*%|[\[(]\s*(?:fc|ss|choke|nomod|nm|dt|hr)\s*[)\]])""",
    RegexOption.IGNORE_CASE
)
private val yandexCoverVersionGuard = Regex(
    """\b(?:originally\s+performed|made\s+famous|in\s+the\s+style\s+of|tribute|karaoke|version\s+by|sung\s+by|played\s+by|performed\s+by|soundalike)\b|(?<![\p{L}\p{N}])(?:трибьют|караоке|кавер|минус(?:овка)?)(?![\p{L}\p{N}])""",
    RegexOption.IGNORE_CASE
)
private val spacedSingleLetters = Regex("""^(?:[\p{L}\p{N}]\s+){2,}[\p{L}\p{N}]$""")
private val titleSplit = Regex("""\s*[-–—|]\s+|\s+[-–—|:]\s*|:\s+""")
private val bySplit = Regex("""\s+by\s+""", RegexOption.IGNORE_CASE)
private val artistSeparators = Regex("""\s*(?:,|&|\+|/|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b|\bwith\b|\band\b|\bx\b|\bи\b)\s*""", RegexOption.IGNORE_CASE)
private val anyBrackets = Regex("""\s*[\[(][^)\]]*[)\]]""")
private val apostrophes = Regex("""['’`ʼ]""")
private val inlineBang = Regex("""(?<=[\p{L}\p{N}])!(?=[\p{L}\p{N}])""")
private val inlineDollar = Regex("""(?<=[\p{L}\p{N}])\$(?=[\p{L}\p{N}])""")
private val leadingDollar = Regex("""(?<![\p{L}\p{N}])\$(?=[\p{L}])""")
private val marks = Regex("\\p{M}+")
private val separators = Regex("[^\\p{L}\\p{N}]+")
private val symbolSeparators = Regex("[^\\p{L}\\p{N}\\p{S}]+")

private fun normalizeBrackets(text: String): String =
    text.replace(cjkOpenBrackets, " (").replace(cjkCloseBrackets, ") ")

private fun normalized(text: String): String {
    val base = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFKD)
        .replace(marks, "")
        .replace(apostrophes, "")
        .replace(inlineBang, "i")
        .replace(inlineDollar, "s")
        .replace(leadingDollar, "s")
        .replace("&", " and ")
    val clean = base.replace(separators, " ").trim()
    if (clean.isNotEmpty()) return clean
    // Preserve Unicode symbols (e.g. "¥$", "+") when title/artist consists purely of symbols.
    return base.replace(symbolSeparators, " ").trim()
}

private fun canonicalEditionTag(raw: String): String {
    val norm = raw.lowercase(Locale.ROOT).replace(Regex("""[\s-]+"""), " ").trim()
    return when (norm) {
        "speed up", "sped up", "спидап", "спид ап", "ускоренная", "ускоренный", "ускоренное" -> "sped up"
        "slowed", "замедленная", "замедленный", "замедленное" -> "slowed"
        "reverb", "reverbed", "реверб" -> "reverb"
        "acoustic", "unplugged", "акустика", "акустическая", "акустический", "акустическое" -> "acoustic"
        "remix", "ремикс", "リミックス", "리믹스" -> "remix"
        "live", "лайв", "라이브" -> "live"
        "cover", "кавер", "カバー", "翻唱", "커버", "tribute", "трибьют",
        "originally performed", "originally performed by", "made famous", "made famous by",
        "in the style of", "version by", "sung by", "played by", "performed by" -> "cover"
        "karaoke", "караоке", "カラオケ" -> "karaoke"
        "instrumental", "инструментал", "минус", "минусовка", "backing track", "minus", "minus one",
        "off vocal", "no vocal", "no vocals", "without vocal", "without vocals" -> "instrumental"
        else -> norm
    }
}

private fun hasNonLatinLetters(text: String): Boolean = text.any { ch -> ch.code > 127 && ch.isLetter() }
private fun isPureLatinAscii(text: String): Boolean =
    text.lowercase(Locale.ROOT).let { s -> s.any { it in 'a'..'z' } && s.none { it.code > 127 && it.isLetter() } }

/** Lightweight Cyrillic & Japanese Kana -> ASCII Latin transliteration (zero dependencies). */
internal fun transliterateToLatin(text: String): String {
    if (!hasNonLatinLetters(text)) return text
    val sb = StringBuilder(text.length * 2)
    val lower = text.lowercase(Locale.ROOT)
    var i = 0
    while (i < lower.length) {
        val ch = lower[i]
        // Convert Katakana (30A1..30F6) to Hiragana (3041..3096) for shared table lookup.
        val h = if (ch in '\u30A1'..'\u30F6') (ch.code - 0x60).toChar() else ch
        val nextRaw = if (i + 1 < lower.length) lower[i + 1] else '\u0000'
        val nextH = if (nextRaw in '\u30A1'..'\u30F6') (nextRaw.code - 0x60).toChar() else nextRaw
        // Small tsu (gemination)
        if (h == '\u3063' && nextH != '\u0000') {
            val nextRom = KANA_ROMAJI[nextH]
            if (!nextRom.isNullOrEmpty()) sb.append(nextRom[0])
            i++
            continue
        }
        // Kana digraphs (きゃ, しゅ, ちょ, etc.)
        if (nextH == '\u3083' || nextH == '\u3085' || nextH == '\u3087') {
            val dig = KANA_DIGRAPHS["$h$nextH"]
            if (dig != null) {
                sb.append(dig)
                i += 2
                continue
            }
        }
        val mapped = CYRILLIC_LATIN[ch] ?: KANA_ROMAJI[h]
        if (mapped != null) {
            sb.append(mapped)
        } else if (ch != '\u30FC') {
            sb.append(ch)
        }
        i++
    }
    return sb.toString()
}

private val CYRILLIC_LATIN = mapOf(
    'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "e",
    'ж' to "zh", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m",
    'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u",
    'ф' to "f", 'х' to "kh", 'ц' to "ts", 'ч' to "ch", 'ш' to "sh", 'щ' to "shch",
    'ъ' to "", 'ы' to "y", 'ь' to "", 'э' to "e", 'ю' to "yu", 'я' to "ya",
    'є' to "ye", 'і' to "i", 'ї' to "yi", 'ґ' to "g"
)

private val KANA_DIGRAPHS = mapOf(
    "きゃ" to "kya", "きゅ" to "kyu", "きょ" to "kyo",
    "ぎゃ" to "gya", "ぎゅ" to "gyu", "ぎょ" to "gyo",
    "しゃ" to "sha", "しゅ" to "shu", "しょ" to "sho",
    "じゃ" to "ja", "じゅ" to "ju", "じょ" to "jo",
    "ちゃ" to "cha", "ちゅ" to "chu", "ちょ" to "cho",
    "にゃ" to "nya", "にゅ" to "nyu", "にょ" to "nyo",
    "ひゃ" to "hya", "ひゅ" to "hyu", "ひょ" to "hyo",
    "びゃ" to "bya", "びゅ" to "byu", "びょ" to "byo",
    "ぴゃ" to "pya", "ぴゅ" to "pyu", "ぴょ" to "pyo",
    "みゃ" to "mya", "みゅ" to "myu", "みょ" to "myo",
    "りゃ" to "rya", "りゅ" to "ryu", "りょ" to "ryo"
)

private val KANA_ROMAJI = mapOf(
    'あ' to "a", 'い' to "i", 'う' to "u", 'え' to "e", 'お' to "o",
    'ぁ' to "a", 'ぃ' to "i", 'ぅ' to "u", 'ぇ' to "e", 'ぉ' to "o",
    'か' to "ka", 'き' to "ki", 'く' to "ku", 'け' to "ke", 'こ' to "ko",
    'が' to "ga", 'ぎ' to "gi", 'ぐ' to "gu", 'げ' to "ge", 'ご' to "go",
    'さ' to "sa", 'し' to "shi", 'す' to "su", 'せ' to "se", 'そ' to "so",
    'ざ' to "za", 'じ' to "ji", 'ず' to "zu", 'ぜ' to "ze", 'ぞ' to "zo",
    'た' to "ta", 'ち' to "chi", 'つ' to "tsu", 'て' to "te", 'と' to "to",
    'だ' to "da", 'ぢ' to "ji", 'づ' to "zu", 'で' to "de", 'ど' to "do",
    'な' to "na", 'に' to "ni", 'ぬ' to "nu", 'ね' to "ne", 'の' to "no",
    'は' to "ha", 'ひ' to "hi", 'ふ' to "fu", 'へ' to "he", 'ほ' to "ho",
    'ば' to "ba", 'び' to "bi", 'ぶ' to "bu", 'べ' to "be", 'ぼ' to "bo",
    'ぱ' to "pa", 'ぴ' to "pi", 'ぷ' to "pu", 'ぺ' to "pe", 'ぽ' to "po",
    'ま' to "ma", 'み' to "mi", 'む' to "mu", 'め' to "me", 'も' to "mo",
    'や' to "ya", 'ゆ' to "yu", 'よ' to "yo", 'ゃ' to "ya", 'ゅ' to "yu", 'ょ' to "yo",
    'ら' to "ra", 'り' to "ri", 'る' to "ru", 'れ' to "re", 'ろ' to "ro",
    'わ' to "wa", 'ゐ' to "wi", 'ゑ' to "we", 'を' to "wo", 'ん' to "n",
    'ゔ' to "vu"
)

private fun levenshteinRatio(a: String, b: String): Double {
    if (a == b) return 1.0
    val maxLen = maxOf(a.length, b.length)
    if (maxLen == 0) return 1.0
    if (kotlin.math.abs(a.length - b.length).toDouble() / maxLen > 0.35) return 0.0
    var prev = IntArray(b.length + 1) { it }
    var curr = IntArray(b.length + 1)
    for (i in 1..a.length) {
        curr[0] = i
        val ca = a[i - 1]
        for (j in 1..b.length) {
            val cost = if (ca == b[j - 1]) 0 else 1
            curr[j] = minOf(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
        }
        val tmp = prev
        prev = curr
        curr = tmp
    }
    return 1.0 - prev[b.length].toDouble() / maxLen
}

internal fun cleanAudioTitle(raw: String): String {
    var result = normalizeBrackets(raw).trim()
    repeat(3) {
        val next = result
            .replace(bracketNoise, "")
            .replace(dashNoise, "")
            .replace(trailingFeat, "")
            .replace(trailingLyrics, "")
            .trim()
        if (next == result) return@repeat
        result = next
    }
    return result.ifEmpty { raw.trim() }
}

private fun cleanArtistForQuery(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return if (spacedSingleLetters.matches(trimmed)) trimmed.replace(Regex("\\s+"), "") else trimmed
}

internal fun spotifyAudioQuery(track: SoundCloudTrack): String {
    val artist = cleanArtistForQuery(track.artists?.firstOrNull()?.username ?: track.user?.username)
    val title = cleanAudioTitle(track.title.orEmpty())
    return listOfNotNull(artist, title.takeIf { it.isNotBlank() }).joinToString(" ")
}

internal fun spotifyAudioFallbackQuery(track: SoundCloudTrack): String? {
    val artist = cleanArtistForQuery(track.artists?.firstOrNull()?.username ?: track.user?.username)
    val rawTitle = track.title.orEmpty()
    val simplified = cleanAudioTitle(rawTitle)
        .replace(anyBrackets, " ")
        .replace(Regex("""\s+[-–—]\s+.*$"""), "")
        .trim()
        .ifBlank { cleanAudioTitle(rawTitle) }
    val primary = spotifyAudioQuery(track)
    val fallback = listOfNotNull(artist, simplified.takeIf { it.isNotBlank() }).joinToString(" ").trim()
    return fallback.takeIf { it.isNotBlank() && !it.equals(primary, ignoreCase = true) }
}

/**
 * Yandex Music anti-cover guard: after 2022 major-label withdrawals, Yandex search often surfaces
 * karaoke/tribute soundalikes with `version = "Originally Performed by ..."` at #1.
 */
internal fun spotifyYandexTrackRejected(target: SoundCloudTrack, yaTrack: YandexTrack): Boolean {
    if (yaTrack.available == false) return true
    val version = yaTrack.version?.trim().orEmpty()
    if (version.isEmpty()) return false
    val targetEditions = editionTags(target.title.orEmpty())
    if (yandexCoverVersionGuard.containsMatchIn(version) && "cover" !in targetEditions && "karaoke" !in targetEditions) {
        return true
    }
    val versionEditions = editionTags(version)
    if (versionEditions.any { it !in targetEditions }) return true
    return false
}

/** Validates a previously cached mapping so legacy bad `popular` or mismatched cache entries self-heal. */
internal fun isPlausibleCachedVariant(target: SoundCloudTrack, variant: SpotifyAudio.ResolvedVariant): Boolean {
    if (variant.isManualOverride) return true
    if (variant.candidateKey.isBlank()) return false
    if (variant.matchMode == "popular") return false
    if (target.duration > 0L && variant.durationMs > 0L) {
        val diff = kotlin.math.abs(target.duration - variant.durationMs)
        val ratio = variant.durationMs.toDouble() / target.duration.toDouble()
        if (diff > 25_000L && ratio !in 0.50..1.55) return false
    }
    if (variant.matchMode == "isrc") return true
    val tTitle = normalized(cleanAudioTitle(target.title.orEmpty()))
    val vTitle = normalized(cleanAudioTitle(variant.title))
    if (tTitle.isEmpty() || vTitle.isEmpty()) return true
    if (tTitle == vTitle || vTitle.contains(tTitle) || tTitle.contains(vTitle)) return true
    val tWords = tTitle.split(' ').filter { it.length >= 2 }.toSet()
    val vWords = vTitle.split(' ').filter { it.length >= 2 }.toSet()
    if (tWords.isNotEmpty() && tWords.any { it in vWords }) return true
    val tLat = normalized(transliterateToLatin(tTitle))
    val vLat = normalized(transliterateToLatin(vTitle))
    return levenshteinRatio(tLat.replace(" ", ""), vLat.replace(" ", "")) >= 0.72
}

internal fun spotifyTrackDurationTolerance(targetDurationMs: Long): Long =
    maxOf(12_000L, minOf(25_000L, targetDurationMs / 8))

/** Official artist channel music videos often carry a 25–60s intro/outro or credits. */
internal fun spotifyOfficialMvDurationTolerance(targetDurationMs: Long): Long =
    maxOf(spotifyTrackDurationTolerance(targetDurationMs), minOf(60_000L, targetDurationMs / 3))

internal fun spotifyHasOfficialChannel(target: SoundCloudTrack, candidate: SoundCloudTrack): Boolean {
    val targetArtists = splitArtistCredits(target)
    val leadTarget = targetArtists.firstOrNull() ?: return false
    return artistMatchBonus(targetArtists, splitArtistCredits(candidate), leadTarget) != null
}

/**
 * Post-extraction YouTube metadata filter: rejects third-party gameplay/rhythm-game replays
 * (e.g. a 47-view osu! replay titled "Kenshi Yonezu - KICK BACK" in category "Gaming") while
 * never touching official artist/Topic channels or regular Music/People & Blogs uploads.
 */
internal fun spotifyYouTubeMetadataRejected(
    target: SoundCloudTrack,
    isOfficialChannel: Boolean,
    category: String?,
    tags: List<String>,
    viewCount: Long?
): Boolean {
    if (isOfficialChannel) return false
    val targetGameTags = gameplayPatterns.findAll(target.title.orEmpty()).map { it.value.lowercase(Locale.ROOT) }.toSet()
    if (tags.isNotEmpty()) {
        val joinedTags = tags.joinToString(" ")
        val hasExtraGameplayTag = gameplayPatterns.findAll(joinedTags)
            .any { it.value.lowercase(Locale.ROOT) !in targetGameTags }
        if (hasExtraGameplayTag) return true
    }
    if (category.equals("Gaming", ignoreCase = true)) {
        if (viewCount == null || viewCount < 50_000L) return true
    }
    return false
}

private val popularFallbackBlockedEditions = setOf(
    "cover", "live", "remix", "acoustic", "slowed", "sped up", "nightcore", "instrumental",
    "8d", "reverb", "ai cover", "ai version", "karaoke", "backing track", "minus", "minus one",
    "off vocal", "no vocal", "no vocals", "without vocal", "without vocals", "tutorial", "lesson",
    "tab", "tabs", "chord", "chords", "synthesia", "midi", "ringtone", "reaction", "analysis",
    "review", "breakdown", "interview", "commentary", "teaser", "trailer", "snippet", "preview",
    "под гитару", "на пианино", "на гитаре", "без слов", "без вокала", "прохождение", "геймплей",
    "原曲歌手", "リアクション", "切り抜き"
)

/**
 * Last-resort fallback used ONLY when both strict matching and loose-duration matching found zero
 * candidates across all services. Strictly rejects zero-overlap videos and covers/remixes/karaoke
 * so Spotify-exclusive tracks never silently play unrelated uploads.
 */
internal fun spotifyPopularYouTubeFallbackScore(target: SoundCloudTrack, candidate: SoundCloudTrack): Long? {
    val minDuration = if (target.duration in 15_000L..45_000L) maxOf(12_000L, target.duration / 2) else 30_000L
    val maxDuration = if (target.duration > 450_000L) target.duration * 2 else 900_000L
    if (candidate.duration > 0L && candidate.duration !in minDuration..maxDuration) return null
    val rawCandidateTitle = candidate.title.orEmpty()
    if (rawCandidateTitle.isBlank()) return null

    val targetEditions = editionTags(target.title.orEmpty())
    val extraEditions = editionTags(rawCandidateTitle) - targetEditions
    if (extraEditions.any { it.startsWith("game:") || it in popularFallbackBlockedEditions }) return null

    val extraChannelVariants = channelVariantTags(candidate) - channelVariantTags(target) - targetEditions
    if (extraChannelVariants.isNotEmpty()) return null

    val targetTitleWords = normalized(cleanAudioTitle(target.title.orEmpty())).split(' ').filter { it.length >= 2 }
    val targetArtistWords = splitArtistCredits(target).flatMap { it.split(' ') }.filter { it.length >= 2 }
    val candTitleNorm = normalized(rawCandidateTitle)
    val candTitleLatWords = normalized(transliterateToLatin(candTitleNorm)).split(' ').filter { it.length >= 2 }
    val candWords = (
        candTitleNorm.split(' ') +
            candTitleLatWords +
            splitArtistCredits(candidate).flatMap { it.split(' ') }
        ).filter { it.length >= 2 }.toSet()

    val exactTitleHits = targetTitleWords.count { it in candWords }
    val fuzzyTitleHits = targetTitleWords.count { tw ->
        tw !in candWords && run {
            val twLat = normalized(transliterateToLatin(tw))
            twLat.length >= 5 && candTitleLatWords.any { cw -> cw.length >= 4 && levenshteinRatio(twLat, cw) >= 0.85 }
        }
    }
    val totalTitleHits = exactTitleHits + fuzzyTitleHits
    val artistHits = targetArtistWords.count { it in candWords }
    val officialBonus = if (spotifyHasOfficialChannel(target, candidate)) 5_000L else 0L
    // Strictly require meaningful title overlap — NEVER accept 0-overlap junk for Spotify-exclusive tracks.
    // Without an artist match, require 100% of title words to match (2+ words, or a distinctive >= 6 char title)
    // AND tight duration (<= 15s) to allow cross-script / anime reuploads while rejecting random hits.
    if (totalTitleHits == 0) return null
    val durationDiff = if (target.duration > 0L && candidate.duration > 0L) {
        kotlin.math.abs(target.duration - candidate.duration)
    } else Long.MAX_VALUE
    if (artistHits == 0 && officialBonus == 0L) {
        val fullDistinctTitle = targetTitleWords.isNotEmpty() &&
            totalTitleHits >= targetTitleWords.size &&
            (targetTitleWords.size >= 2 || targetTitleWords[0].length >= 6)
        if (!fullDistinctTitle || durationDiff > 15_000L) return null
    }
    val views = (candidate.playbackCount ?: 0L).coerceAtLeast(0L)
    val viewsScore = if (views > 0L) (kotlin.math.log10(views.toDouble() + 1.0) * 2_000.0).toLong() else 0L
    val durationPenalty = if (durationDiff != Long.MAX_VALUE) minOf(6_000L, durationDiff / 50L) else 0L
    return maxOf(
        1L,
        15_000L + viewsScore + officialBonus + exactTitleHits * 3_500L + fuzzyTitleHits * 800L + artistHits * 600L - durationPenalty
    )
}

internal fun editionTags(title: String): Set<String> {
    val cleaned = normalizeBrackets(title).replace(safeEditionNoise, " ")
    val editions = editionWords.findAll(cleaned).map { canonicalEditionTag(it.value) }
    val gameplay = gameplayPatterns.findAll(cleaned)
        .map { "game:" + it.value.lowercase(Locale.ROOT).replace(Regex("""[\s-]+"""), " ").trim() }
    return (editions + gameplay).toSet()
}

private fun channelVariantTags(track: SoundCloudTrack): Set<String> {
    val raw = (track.artists.orEmpty() + listOfNotNull(track.user))
        .mapNotNull { it.username?.trim()?.takeIf(String::isNotEmpty) }
        .joinToString(" ")
    if (raw.isEmpty()) return emptySet()
    return suspiciousChannelWords.findAll(raw).map { canonicalEditionTag(it.value) }.toSet()
}

private fun addArtistNameVariants(out: MutableSet<String>, raw: String) {
    val cleaned = normalized(raw)
        .removeSuffix(" - topic")
        .removeSuffix(" topic")
        .removeSuffix(" vevo")
        .removeSuffix(" official")
        .trim()
    if (cleaned.isEmpty()) return
    out += cleaned
    if (spacedSingleLetters.matches(cleaned)) {
        out += cleaned.replace(" ", "")
    }
    val latinized = normalized(transliterateToLatin(cleaned))
    if (latinized.length >= 2 && latinized != cleaned) {
        out += latinized
    }
    val words = cleaned.split(' ').filter { it.isNotEmpty() }
    val latinWords = words.filter { w -> w.any { it in 'a'..'z' } && w.none { it.code > 127 } }
    val nonLatinWords = words.filter { w -> w.any { it.code > 127 } }
    if (latinWords.isNotEmpty() && nonLatinWords.isNotEmpty()) {
        val latinPart = latinWords.joinToString(" ")
        val nonLatinPart = nonLatinWords.joinToString(" ")
        if (latinPart.length >= 2) out += latinPart
        if (nonLatinPart.length >= 2) out += nonLatinPart
    }
}

private fun splitArtistCredits(track: SoundCloudTrack): List<String> {
    val rawNames = (track.artists.orEmpty() + listOfNotNull(track.user))
        .mapNotNull { it.username?.trim()?.takeIf(String::isNotEmpty) }
    val out = LinkedHashSet<String>()
    for (raw in rawNames) {
        addArtistNameVariants(out, raw)
        for (part in raw.split(artistSeparators)) {
            addArtistNameVariants(out, part)
        }
    }
    return out.toList()
}

private fun artistPartVariants(part: String): List<String> {
    val out = LinkedHashSet<String>()
    addArtistNameVariants(out, part)
    for (sub in part.split(artistSeparators)) {
        addArtistNameVariants(out, sub)
    }
    return out.filter { it.length >= 2 }
}

private fun artistMatchBonus(targetArtists: List<String>, candArtists: List<String>, leadTarget: String): Long? {
    if (targetArtists.isEmpty() || candArtists.isEmpty()) return null
    if (leadTarget in candArtists) return 2_000L
    if (targetArtists.any { it in candArtists }) return 1_400L
    val compactLead = leadTarget.replace(" ", "")
    if (compactLead.length >= 3 && candArtists.any { it.replace(" ", "") == compactLead }) return 1_800L
    if (compactLead.length >= 5 && candArtists.any { levenshteinRatio(compactLead, it.replace(" ", "")) >= 0.88 }) return 1_400L
    return null
}

private fun titleSimilarityScore(targetTitle: String, candidateTitle: String): Long? {
    if (targetTitle.isEmpty() || candidateTitle.isEmpty()) return null
    if (targetTitle == candidateTitle) return 10_000L
    val tCompact = targetTitle.replace(" ", "")
    val cCompact = candidateTitle.replace(" ", "")
    if (tCompact == cCompact) return 9_500L

    // Cross-script transliteration check (Cyrillic / Kana <-> Latin).
    val tLat = normalized(transliterateToLatin(targetTitle))
    val cLat = normalized(transliterateToLatin(candidateTitle))
    if (tLat.isNotEmpty() && cLat.isNotEmpty() && (tLat != targetTitle || cLat != candidateTitle)) {
        if (tLat == cLat) return 9_600L
        if (tLat.replace(" ", "") == cLat.replace(" ", "")) return 9_200L
    }

    val tWords = targetTitle.split(' ').filter { it.isNotEmpty() }
    val cWords = candidateTitle.split(' ').filter { it.isNotEmpty() }
    if (tWords.isEmpty() || cWords.isEmpty()) return null
    // Single-word titles are prone to false matches like "Love" vs "Love Story": require exact or 1-edit typo on long words.
    if (tWords.size == 1) {
        if (cWords.size == 1) {
            if (tWords[0] == cWords[0]) return 10_000L
            if (tWords[0].length >= 5 && levenshteinRatio(tWords[0], cWords[0]) >= 0.85) return 8_600L
            if (tLat.length >= 4 && cLat.length >= 4 && levenshteinRatio(tLat, cLat) >= 0.86) return 8_400L
        }
        return null
    }
    val cSet = cWords.toSet()
    val tSet = tWords.toSet()
    val intersection = tSet.count { it in cSet }
    val union = (tSet + cSet).size
    val jaccard = intersection.toDouble() / union
    val extraWords = kotlin.math.abs(cWords.size - tWords.size)
    val targetContained = (" $candidateTitle ").contains(" $targetTitle ") && extraWords <= 3
    val candContained = (" $targetTitle ").contains(" $candidateTitle ") && extraWords <= 2
    if (targetContained || candContained || jaccard >= 0.72) {
        val bonus = if (targetContained || candContained) 1_000L else 0L
        return 6_000L + (jaccard * 2_500.0).toLong() + bonus
    }
    // Fuzzy fallback for spelling differences ("Color"/"Colour", "Pt 2"/"Part 2", transliteration drift).
    val fuzzy = maxOf(
        if (tCompact.length >= 4 && cCompact.length >= 4) levenshteinRatio(tCompact, cCompact) else 0.0,
        if (tLat.length >= 4 && cLat.length >= 4) levenshteinRatio(tLat.replace(" ", ""), cLat.replace(" ", "")) else 0.0
    )
    if (fuzzy >= 0.86 && extraWords <= 2) {
        return 6_200L + ((fuzzy - 0.80) * 12_000.0).toLong()
    }
    return null
}

/** A download or play must have the same recording, not merely a similar title. */
internal fun spotifyMatchScore(
    target: SoundCloudTrack,
    candidate: SoundCloudTrack,
    allowArtistMismatch: Boolean = false,
    targetMeta: SpotifyTrackMeta? = null,
    candidateAlbum: String? = null,
    candidateExplicit: Boolean? = null,
    isYandex: Boolean = false
): Long? = spotifyMatchScoreInternal(
    target = target,
    candidate = candidate,
    looseDuration = false,
    allowArtistMismatch = allowArtistMismatch,
    targetMeta = targetMeta,
    candidateAlbum = candidateAlbum,
    candidateExplicit = candidateExplicit,
    isYandex = isYandex
)

/**
 * Fallback used only when strict matching found zero candidates across all services: allows a
 * wider duration window (at least 50s and 55–145% of Spotify's length) ONLY for exact title +
 * lead-artist matches with clean edition and channel tags.
 */
internal fun spotifyLooseDurationMatchScore(
    target: SoundCloudTrack,
    candidate: SoundCloudTrack,
    allowArtistMismatch: Boolean = false,
    targetMeta: SpotifyTrackMeta? = null,
    candidateAlbum: String? = null,
    candidateExplicit: Boolean? = null,
    isYandex: Boolean = false
): Long? = spotifyMatchScoreInternal(
    target = target,
    candidate = candidate,
    looseDuration = true,
    allowArtistMismatch = allowArtistMismatch,
    targetMeta = targetMeta,
    candidateAlbum = candidateAlbum,
    candidateExplicit = candidateExplicit,
    isYandex = isYandex
)

private fun spotifyMatchScoreInternal(
    target: SoundCloudTrack,
    candidate: SoundCloudTrack,
    looseDuration: Boolean,
    allowArtistMismatch: Boolean,
    targetMeta: SpotifyTrackMeta?,
    candidateAlbum: String?,
    candidateExplicit: Boolean?,
    isYandex: Boolean
): Long? {
    if (candidate.duration <= 0 || target.duration <= 0) return null

    val rawTargetTitle = target.title.orEmpty()
    val rawCandidateTitle = candidate.title.orEmpty()
    val targetEditions = editionTags(rawTargetTitle)
    if (targetEditions != editionTags(rawCandidateTitle)) return null

    val candChannelVariants = channelVariantTags(candidate)
    if (candChannelVariants.isNotEmpty()) {
        val allowed = channelVariantTags(target) + targetEditions
        if (candChannelVariants.any { it !in allowed }) return null
    }

    val targetArtists = splitArtistCredits(target)
    val leadTarget = targetArtists.firstOrNull() ?: return null
    val cleanTarget = normalized(cleanAudioTitle(rawTargetTitle))
    if (cleanTarget.isEmpty()) return null

    val candCredits = splitArtistCredits(candidate)
    val channelArtistBonus = artistMatchBonus(targetArtists, candCredits, leadTarget)

    val difference = kotlin.math.abs(target.duration - candidate.duration)
    val baseStrictTol = spotifyTrackDurationTolerance(target.duration)
    // Yandex catalog durations are accurate to ~10ms, so tighten strict tolerance to keep out radio edits/covers.
    val strictTol = if (isYandex) minOf(baseStrictTol, 6_000L) else baseStrictTol
    val isOfficialMvOverrun = !looseDuration &&
        !isYandex &&
        channelArtistBonus != null &&
        candidate.duration > target.duration &&
        difference > strictTol &&
        difference <= spotifyOfficialMvDurationTolerance(target.duration)
    if (looseDuration) {
        if (candidate.duration < 50_000L) return null
        val ratio = candidate.duration.toDouble() / target.duration.toDouble()
        if (ratio !in 0.55..1.45) return null
    } else if (!isOfficialMvOverrun && difference > strictTol) {
        return null
    }

    val cleanCand = normalized(cleanAudioTitle(rawCandidateTitle))
    var bestTitleScore = titleSimilarityScore(cleanTarget, cleanCand)
    var bestArtistBonus = channelArtistBonus

    // SoundCloud & YouTube uploads often put "Artist - Title", "Title - Artist", "Prefix: Artist - Title"
    // or "Title by Artist" into the title. For Yandex tracks, artist credits MUST come from `artists[]` only!
    if (!isYandex) {
        fun considerSplit(artistPart: String, titlePart: String) {
            val partArtists = artistPartVariants(artistPart)
            val partArtistBonus = artistMatchBonus(targetArtists, partArtists, leadTarget)
            val partTitleScore = titleSimilarityScore(cleanTarget, normalized(cleanAudioTitle(titlePart)))
            if (partTitleScore != null && (partArtistBonus != null || bestArtistBonus != null)) {
                val combinedBonus = maxOf(partArtistBonus ?: 0L, bestArtistBonus ?: 0L)
                if (bestTitleScore == null || bestArtistBonus == null || partTitleScore > bestTitleScore!!) {
                    bestTitleScore = partTitleScore
                    bestArtistBonus = combinedBonus
                }
            }
        }

        val allParts = titleSplit.split(rawCandidateTitle).map { it.trim() }.filter { it.isNotEmpty() }
        if (allParts.size >= 2) {
            considerSplit(artistPart = allParts[0], titlePart = allParts.drop(1).joinToString(" - "))
            considerSplit(artistPart = allParts.last(), titlePart = allParts.dropLast(1).joinToString(" - "))
            for (i in 0 until allParts.lastIndex) {
                considerSplit(artistPart = allParts[i], titlePart = allParts[i + 1])
                considerSplit(artistPart = allParts[i + 1], titlePart = allParts[i])
            }
        }
        val byParts = bySplit.split(rawCandidateTitle, limit = 2)
        if (byParts.size == 2) {
            considerSplit(artistPart = byParts[1], titlePart = byParts[0])
        }

        if (allowArtistMismatch && bestArtistBonus == null && (bestTitleScore == null || bestTitleScore!! < 9_500L)) {
            for (part in allParts) {
                val partTitleScore = titleSimilarityScore(cleanTarget, normalized(cleanAudioTitle(part)))
                if (partTitleScore != null && (bestTitleScore == null || partTitleScore > bestTitleScore!!)) {
                    bestTitleScore = partTitleScore
                }
            }
            if (byParts.size == 2) {
                val partTitleScore = titleSimilarityScore(cleanTarget, normalized(cleanAudioTitle(byParts[0])))
                if (partTitleScore != null && (bestTitleScore == null || partTitleScore > bestTitleScore!!)) {
                    bestTitleScore = partTitleScore
                }
            }
        }
    }

    val titleScore = bestTitleScore ?: return null
    val rawTargetArtistStr = (target.artists.orEmpty() + listOfNotNull(target.user))
        .mapNotNull { it.username?.trim()?.takeIf(String::isNotEmpty) }
        .joinToString(" ")
    val rawCandArtistStr = (candidate.artists.orEmpty() + listOfNotNull(candidate.user))
        .mapNotNull { it.username?.trim()?.takeIf(String::isNotEmpty) }
        .joinToString(" ")
    val crossScriptArtistMatch = !looseDuration &&
        bestArtistBonus == null &&
        titleScore >= 9_500L &&
        difference <= 2_500L &&
        ((isPureLatinAscii(rawTargetArtistStr) && hasNonLatinLetters(rawCandArtistStr)) ||
            (hasNonLatinLetters(rawTargetArtistStr) && isPureLatinAscii(rawCandArtistStr)))

    val artistScore = bestArtistBonus ?: when {
        crossScriptArtistMatch -> 1_000L
        allowArtistMismatch -> {
            val paddedCand = " $cleanCand "
            val hasArtistInTitle = targetArtists.any { it.length >= 2 && paddedCand.contains(" $it ") }
            if (hasArtistInTitle) 800L else if (!looseDuration && titleScore >= 9_500L && difference <= 4_000L) 0L else return null
        }
        else -> return null
    }
    if ((looseDuration || isOfficialMvOverrun) && (titleScore < 9_500L || (!allowArtistMismatch && artistScore < 2_000L))) {
        return null
    }

    val officialChannelBonus = if (channelArtistBonus != null) 2_500L else 0L
    val albumBonus = run {
        val ta = targetMeta?.album?.let { normalized(cleanAudioTitle(it)) }?.takeIf { it.length >= 2 }
        val ca = candidateAlbum?.let { normalized(cleanAudioTitle(it)) }?.takeIf { it.length >= 2 }
        if (ta != null && ca != null && (ta == ca || ca.contains(ta) || ta.contains(ca))) 1_200L else 0L
    }
    val explicitAdjustment = when {
        targetMeta?.explicit == null || candidateExplicit == null -> 0L
        targetMeta.explicit == candidateExplicit -> 300L
        targetMeta.explicit && !candidateExplicit -> -1_200L
        else -> -400L
    }
    val views = candidate.playbackCount
    val viewsAdjustment = when {
        views == null -> 0L
        channelArtistBonus != null -> if (views >= 1_000L) minOf(1_500L, ((kotlin.math.log10(views.toDouble()) - 2.0) * 250.0).toLong()) else 0L
        views < 500L -> -3_000L
        views < 2_000L -> -1_000L
        views >= 10_000L -> minOf(1_200L, ((kotlin.math.log10(views.toDouble()) - 3.0) * 300.0).toLong())
        else -> 0L
    }
    // Smooth duration reward/penalty: exact match (<= 2.5s) gets a small boost instead of linear decay.
    val durationAdjustment = when {
        difference <= 2_500L -> 400L
        isOfficialMvOverrun -> -minOf(2_500L, difference / 10L)
        else -> -(difference - 2_000L) / 8L
    }
    return maxOf(1L, titleScore + artistScore + officialChannelBonus + albumBonus + explicitAdjustment + viewsAdjustment + durationAdjustment)
}

internal fun spotifyMatchRejectReason(
    target: SoundCloudTrack,
    candidate: SoundCloudTrack,
    allowArtistMismatch: Boolean = false
): String {
    if (candidate.duration <= 0) return "no_duration"
    val diff = kotlin.math.abs(target.duration - candidate.duration)
    val tol = spotifyTrackDurationTolerance(target.duration)
    val officialChannel = spotifyHasOfficialChannel(target, candidate)
    val allowedTol = if (officialChannel && candidate.duration > target.duration) {
        spotifyOfficialMvDurationTolerance(target.duration)
    } else tol
    if (diff > allowedTol) return "duration(cand=${candidate.duration / 1000}s, target=${target.duration / 1000}s, tol=${allowedTol / 1000}s)"
    val te = editionTags(target.title.orEmpty())
    val ce = editionTags(candidate.title.orEmpty())
    if (te != ce) return "edition(target=$te, cand=$ce)"
    val candChannelVariants = channelVariantTags(candidate)
    if (candChannelVariants.isNotEmpty()) {
        val allowed = channelVariantTags(target) + te
        val extra = candChannelVariants.filterNot { it in allowed }
        if (extra.isNotEmpty()) return "channel_variant($extra)"
    }
    if (!allowArtistMismatch) {
        val tArtists = splitArtistCredits(target)
        val cArtists = splitArtistCredits(candidate)
        val lead = tArtists.firstOrNull() ?: return "no_target_artist"
        if (artistMatchBonus(tArtists, cArtists, lead) == null) {
            fun partHits(part: String) = artistMatchBonus(tArtists, artistPartVariants(part), lead) != null
            val rawCand = candidate.title.orEmpty()
            val allParts = titleSplit.split(rawCand).map { it.trim() }.filter { it.isNotEmpty() }
            val byParts = bySplit.split(rawCand, limit = 2)
            val titleArtistHit = (allParts.size >= 2 && allParts.any(::partHits)) ||
                (byParts.size == 2 && partHits(byParts[1]))
            if (!titleArtistHit) return "artist(target=${tArtists.take(3)}, cand=${cArtists.take(3)})"
        }
    }
    return "title(target='${cleanAudioTitle(target.title.orEmpty())}', cand='${cleanAudioTitle(candidate.title.orEmpty())}')"
}
