/**
 * Pure cross-service audio matching, ISRC conversion, transliteration, and priority scoring helpers
 * for Spotify tracks on YouCloud Web. Kept free of Svelte/network imports so both the app bundle
 * and Node regression tests share the exact same logic (parity with Android SpotifyModels.kt).
 */

export type SpotifyAudioPriority = 'yt' | 'sc'
export type SpotifyMatchMode = 'isrc' | 'strict' | 'loose' | 'popular'

export const TIER_STRICT = 150_000
export const TIER_LOOSE = 80_000
export const BONUS_ISRC = 45_000
export const BONUS_SC_PRIORITY = 36_000
export const BONUS_YT_SONG = 26_000
export const BONUS_YANDEX = 26_000
export const BONUS_YT_VIDEO = 22_000
export const BONUS_YT_WEB = 20_000
export const BONUS_YT_FALLBACK_SONG = 18_000
export const BONUS_YT_FALLBACK_VIDEO = 15_000
export const BONUS_YT_FALLBACK_WEB = 14_000
export const BONUS_SOUNDCLOUD = 0

export interface SpotifyPriorityBonuses {
  preferSoundCloud: boolean
  sc: number
  ytSong: number
  ytVideo: number
  ytWeb: number
  ya: number
}

/** Computes source score bonuses for connected playback services given user preference. */
export function resolveSpotifyPriorityBonuses(
  priority: SpotifyAudioPriority,
  scConnected: boolean,
): SpotifyPriorityBonuses {
  const preferSoundCloud = priority === 'sc' && scConnected
  return {
    preferSoundCloud,
    sc: preferSoundCloud ? BONUS_SC_PRIORITY : BONUS_SOUNDCLOUD,
    ytSong: preferSoundCloud ? BONUS_YT_FALLBACK_SONG : BONUS_YT_SONG,
    ytVideo: preferSoundCloud ? BONUS_YT_FALLBACK_VIDEO : BONUS_YT_VIDEO,
    ytWeb: preferSoundCloud ? BONUS_YT_FALLBACK_WEB : BONUS_YT_WEB,
    ya: preferSoundCloud ? BONUS_YT_FALLBACK_SONG : BONUS_YANDEX,
  }
}

const BASE62 = '0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ'
const SPOTIFY_ID_RE = /^[A-Za-z0-9]{22}$/
const ISRC_RE = /^[A-Z]{2}[A-Z0-9]{3}\d{7}$/

/** Converts a 22-char Base62 Spotify track ID to its 32-char lowercase hex GID for `spclient/metadata/4/track/<gid>`. */
export function spotifyIdToHexGid(id: string): string | null {
  if (!SPOTIFY_ID_RE.test(id)) return null
  let value = 0n
  for (let i = 0; i < id.length; i++) {
    const digit = BASE62.indexOf(id[i])
    if (digit < 0) return null
    value = value * 62n + BigInt(digit)
  }
  const hex = value.toString(16)
  if (hex.length > 32) return null
  return hex.padStart(32, '0')
}

export function normalizeIsrc(raw: string | undefined | null): string | null {
  if (!raw) return null
  const clean = raw.trim().toUpperCase().replace(/[-\s]/g, '')
  return ISRC_RE.test(clean) ? clean : null
}

const CJK_OPEN = /[「『【（〔]/g
const CJK_CLOSE = /[」』】）〕]/g
const BRACKET_NOISE =
  /\s*[\[(](?:(?:feat\.?|ft\.?|featuring|with|prod\.?(?:\s+by)?)\s+[^)\]]+|(?:official\s+)?(?:audio|video|music\s+video|lyric\s+video|lyrics?|visualizer|visualiser|clip|mv)|(?:color\s+coded\s+)?lyrics?(?:\s+[^)\]]*)?|kan\s*[/|\s]\s*rom\s*[/|\s]\s*eng[^)\]]*|rom\s*[/|\s]\s*eng[^)\]]*|eng\s+sub(?:s)?|audio\s+only|original\s+audio|full(?:\s+song|\s+ver(?:sion)?)?|hd|uhd|4k|hq|explicit(?:\s+version|\s+edit)?|clean(?:\s+version|\s+edit)?|video\s+edit|bonus\s+track|(?:single|album|extended|short|radio)\s+version|radio\s+edit|original\s+mix|deluxe(?:\s+edition)?|remaster(?:ed)?(?:\s+\d{4})?|\d{4}\s+remaster(?:ed)?|from\s+["“«].*?["”»])[)\]]/gi
const DASH_NOISE =
  /\s+[-–—]\s+(?:\d{4}\s+)?(?:remaster(?:ed)?(?:\s+\d{4})?|(?:single|album|extended|short|radio)\s+version|(?:radio|video|clean|explicit)\s+edit|original\s+version|original\s+mix|deluxe(?:\s+edition)?|bonus\s+track|explicit|clean(?:\s+version)?|from\s+["“«].*)$/gi
const TRAILING_FEAT = /\s+(?:feat\.?|ft\.?|featuring)\s+[^-–—]+$/i
const TRAILING_LYRICS = /\s+(?:color\s+coded\s+)?(?:lyric\s+video|lyrics?|official\s+audio|official\s+video|official\s+mv)\s*$/i
const SAFE_EDITION_NOISE =
  /\b(?:(?:radio|video|clean|explicit|album|single|short)\s+edit|(?:single|album|extended|short|radio)\s+version|original\s+mix)\b|[\[(]\s*hd\s*[)\]]/gi

const EDITION_WORDS =
  /\b(?:live|remix|cover|tribute|karaoke|instrumental|acoustic|unplugged|arrangement|soundfont|jammable|ai\s+cover|ai\s+version|version\s+by|sung\s+by|played\s+by|performed\s+by|originally\s+performed(?:\s+by)?|made\s+famous(?:\s+by)?|in\s+the\s+style\s+of|but\s+(?:in\s+(?:the|a|my|your)|it'?s|every\s+time)|sped[\s-]+up|speed[\s-]+up|slowed|nightcore|8d|mashup|demo|edit|reverb(?:ed)?|bootleg|acapella|a\s+cappella|backing\s+track|minus(?:\s+one)?|off\s+vocal|no\s+vocal(?:s)?|without\s+vocal(?:s)?|vocal(?:s)?\s+only|guitar|piano|bass|drum(?:s)?|violin|cello|flute|saxophone|orchestra(?:l)?|symphonic|trio|quartet|duo|music\s+box|lullaby|city\s+pop|8[\s-]*bit|chiptune|lo[\s-]*fi|lofi|synthesia|tutorial|lesson|tabs?|chords?|midi|ringtone|pitched|pitch[\s-]+shifted|daycore|doomer|dance\s+practice|choreography|behind\s+the\s+scenes|making\s+of|teaser|trailer|reaction|analysis|review|breakdown|interview|commentary|snippet|preview|soviet\s+ver(?:sion)?)\b|(?<![\p{L}\p{N}])(?:минус(?:овка)?|кавер|караоке|инструментал|ремикс|лайв|акустик[аи]?|акустическ(?:ая|ий|ое)|замедленн(?:ая|ый|ое)|ускоренн(?:ая|ый|ое)|спид[\s-]*ап|реверб|трибьют|под\s+гитару|на\s+пианино|на\s+гитаре|без\s+слов|без\s+вокала)(?![\p{L}\p{N}])|[+-]\d+\s*key\b|原曲歌手|カラオケ|カバー|リミックス|翻唱|커버|리믹스|라이브|弾いてみた|歌ってみた|叩いてみた|踊ってみた|吹いてみた|切り抜き|リアクション|ピアノ|ギター/giu
const SUSPICIOUS_CHANNEL_WORDS =
  /\b(?:backing\s+track(?:s)?|minus(?:\s+tracks?|\s+one)?|karaoke|instrumental(?:s)?|covers?|tribute|piano|guitar|violin|drum(?:s)?|bass|trio|quartet|orchestra|music\s+box|lullaby|acapella|a\s+cappella|jammable|soundfont|synthesia|tabs?|tutorial(?:s)?|nightcore|slowed|sped[\s-]+up|speed[\s-]+up|8d\s+audio|gameplay|liveplay|beatmaps?|typing|keyboard|asmr|beat\s+saber|clone\s+hero|geometry\s+dash|montage(?:s)?|fragmovie(?:s)?|highlights?|valorant|csgo|cs2|fortnite|warzone|apex\s+legends|overwatch|roblox|minecraft|amv|gmv|mmv)\b|(?<![\p{L}\p{N}])(?:минус(?:овка|овки)?|караоке|кавер(?:ы)?|трибьют|прохождение|геймплей|osu(?:![\p{L}]*)?)(?![\p{L}\p{N}])|歌っちゃ王/giu
const GAMEPLAY_PATTERNS =
  /(?:^\s*\d{6}\s+|(?<![\p{L}\p{N}])osu(?:![\p{L}]*)?(?![\p{L}\p{N}])|\b(?:gameplay|playthrough|liveplay|handcam|beatmap|full\s+combo|all\s+perfect|beat\s+saber|geometry\s+dash|clone\s+hero|guitar\s+hero|rock\s+band|stepmania|etterna|quaver|muse\s+dash|project\s+sekai|proseka|arcaea|cytus|phigros|friday\s+night\s+funkin|fnf|maimai|chunithm|sound\s+voltex|sdvx|typing|keyboard|keycaps|sound\s+test|asmr|speedrun|montage(?:s)?|fragmovie(?:s)?|frag\s+movie|highlights?|valorant|csgo|cs2|fortnite|warzone|apex\s+legends|overwatch|roblox|minecraft|amv|gmv|mmv)\b|(?<![\p{L}\p{N}])(?:прохождение|геймплей)(?![\p{L}\p{N}])|\b(?:hd|hr|dt|nc|ez|fl|ht){2,}\b|\+\s*(?:hd|hr|dt|nc|ez|fl|ht)+\b|\b\d{2,4}\s*pp\b|\b\d{2,3}\.\d{1,2}\s*%|[\[(]\s*(?:fc|ss|choke|nomod|nm|dt|hr)\s*[)\]])/giu
const YANDEX_COVER_VERSION_GUARD =
  /\b(?:originally\s+performed|made\s+famous|in\s+the\s+style\s+of|tribute|karaoke|version\s+by|sung\s+by|played\s+by|performed\s+by|soundalike)\b|(?<![\p{L}\p{N}])(?:трибьют|караоке|кавер|минус(?:овка)?)(?![\p{L}\p{N}])/iu

const SPACED_LETTERS = /^(?:[\p{L}\p{N}]\s+){2,}[\p{L}\p{N}]$/u
const TITLE_SPLIT = /\s*[-–—|]\s+|\s+[-–—|:]\s*|:\s+/
const BY_SPLIT = /\s+by\s+/i
const ARTIST_SEPARATORS = /\s*(?:,|&|\+|\/|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b|\bwith\b|\band\b|\bx\b|\bи\b)\s*/i
const ANY_BRACKETS = /\s*[\[(][^)\]]*[)\]]/g

function normalizeBrackets(text: string): string {
  return text.replace(CJK_OPEN, ' (').replace(CJK_CLOSE, ') ')
}

function normalized(text: string): string {
  const base = text
    .toLowerCase()
    .normalize('NFKD')
    .replace(/\p{M}+/gu, '')
    .replace(/['’`ʼ]/g, '')
    .replace(/(?<=[\p{L}\p{N}])!(?=[\p{L}\p{N}])/gu, 'i')
    .replace(/(?<=[\p{L}\p{N}])\$(?=[\p{L}\p{N}])/gu, 's')
    .replace(/(?<![\p{L}\p{N}])\$(?=[\p{L}])/gu, 's')
    .replace(/&/g, ' and ')
  const clean = base.replace(/[^\p{L}\p{N}]+/gu, ' ').trim()
  if (clean) return clean
  return base.replace(/[^\p{L}\p{N}\p{S}]+/gu, ' ').trim()
}

function canonicalEditionTag(raw: string): string {
  const norm = raw.toLowerCase().replace(/[\s-]+/g, ' ').trim()
  switch (norm) {
    case 'speed up':
    case 'sped up':
    case 'спидап':
    case 'спид ап':
    case 'ускоренная':
    case 'ускоренный':
    case 'ускоренное':
      return 'sped up'
    case 'slowed':
    case 'замедленная':
    case 'замедленный':
    case 'замедленное':
      return 'slowed'
    case 'reverb':
    case 'reverbed':
    case 'реверб':
      return 'reverb'
    case 'acoustic':
    case 'unplugged':
    case 'акустика':
    case 'акустическая':
    case 'акустический':
    case 'акустическое':
      return 'acoustic'
    case 'remix':
    case 'ремикс':
    case 'リミックス':
    case '리믹스':
      return 'remix'
    case 'live':
    case 'лайв':
    case '라이브':
      return 'live'
    case 'cover':
    case 'кавер':
    case 'カバー':
    case '翻唱':
    case '커버':
    case 'tribute':
    case 'трибьют':
    case 'originally performed':
    case 'originally performed by':
    case 'made famous':
    case 'made famous by':
    case 'in the style of':
    case 'version by':
    case 'sung by':
    case 'played by':
    case 'performed by':
      return 'cover'
    case 'karaoke':
    case 'караоке':
    case 'カラオケ':
      return 'karaoke'
    case 'instrumental':
    case 'инструментал':
    case 'минус':
    case 'минусовка':
    case 'backing track':
    case 'minus':
    case 'minus one':
    case 'off vocal':
    case 'no vocal':
    case 'no vocals':
    case 'without vocal':
    case 'without vocals':
      return 'instrumental'
    default:
      return norm
  }
}

const CYRILLIC_LATIN: Record<string, string> = {
  а: 'a', б: 'b', в: 'v', г: 'g', д: 'd', е: 'e', ё: 'e', ж: 'zh', з: 'z', и: 'i', й: 'y',
  к: 'k', л: 'l', м: 'm', н: 'n', о: 'o', п: 'p', р: 'r', с: 's', т: 't', у: 'u', ф: 'f',
  х: 'kh', ц: 'ts', ч: 'ch', ш: 'sh', щ: 'shch', ъ: '', ы: 'y', ь: '', э: 'e', ю: 'yu', я: 'ya',
  є: 'ye', і: 'i', ї: 'yi', ґ: 'g',
}

const KANA_DIGRAPHS: Record<string, string> = {
  きゃ: 'kya', きゅ: 'kyu', きょ: 'kyo', ぎゃ: 'gya', ぎゅ: 'gyu', ぎょ: 'gyo',
  しゃ: 'sha', しゅ: 'shu', しょ: 'sho', じゃ: 'ja', じゅ: 'ju', じょ: 'jo',
  ちゃ: 'cha', ちゅ: 'chu', ちょ: 'cho', にゃ: 'nya', にゅ: 'nyu', にょ: 'nyo',
  ひゃ: 'hya', ひゅ: 'hyu', ひょ: 'hyo', びゃ: 'bya', びゅ: 'byu', びょ: 'byo',
  ぴゃ: 'pya', ぴゅ: 'pyu', ぴょ: 'pyo', みゃ: 'mya', みゅ: 'myu', みょ: 'myo',
  りゃ: 'rya', りゅ: 'ryu', りょ: 'ryo',
}

const KANA_ROMAJI: Record<string, string> = {
  あ: 'a', い: 'i', う: 'u', え: 'e', お: 'o', ぁ: 'a', ぃ: 'i', ぅ: 'u', ぇ: 'e', ぉ: 'o',
  か: 'ka', き: 'ki', く: 'ku', け: 'ke', こ: 'ko', が: 'ga', ぎ: 'gi', ぐ: 'gu', げ: 'ge', ご: 'go',
  さ: 'sa', し: 'shi', す: 'su', せ: 'se', そ: 'so', ざ: 'za', じ: 'ji', ず: 'zu', ぜ: 'ze', ぞ: 'zo',
  た: 'ta', ち: 'chi', つ: 'tsu', て: 'te', と: 'to', だ: 'da', ぢ: 'ji', づ: 'zu', で: 'de', ど: 'do',
  な: 'na', に: 'ni', ぬ: 'nu', ね: 'ne', の: 'no', は: 'ha', ひ: 'hi', ふ: 'fu', へ: 'he', ほ: 'ho',
  ば: 'ba', び: 'bi', ぶ: 'bu', べ: 'be', ぼ: 'bo', ぱ: 'pa', ぴ: 'pi', ぷ: 'pu', ぺ: 'pe', ぽ: 'po',
  ま: 'ma', み: 'mi', む: 'mu', め: 'me', も: 'mo', や: 'ya', ゆ: 'yu', よ: 'yo', ゃ: 'ya', ゅ: 'yu', ょ: 'yo',
  ら: 'ra', り: 'ri', る: 'ru', れ: 're', ろ: 'ro', わ: 'wa', ゐ: 'wi', ゑ: 'we', を: 'wo', ん: 'n', ゔ: 'vu',
}

function hasNonLatinLetters(text: string): boolean {
  return /\p{L}/u.test(text) && /[^\x00-\x7f]/.test(text) && [...text].some((c) => c.charCodeAt(0) > 127 && /\p{L}/u.test(c))
}

function isPureLatinAscii(text: string): boolean {
  return /[a-z]/i.test(text) && !hasNonLatinLetters(text)
}

/** Lightweight Cyrillic & Japanese Kana -> ASCII Latin transliteration. */
export function transliterateToLatin(text: string): string {
  if (!hasNonLatinLetters(text)) return text
  const lower = text.toLowerCase()
  let out = ''
  for (let i = 0; i < lower.length; i++) {
    const ch = lower[i]
    const code = ch.charCodeAt(0)
    const h = code >= 0x30a1 && code <= 0x30f6 ? String.fromCharCode(code - 0x60) : ch
    const nextRaw = i + 1 < lower.length ? lower[i + 1] : ''
    const nextCode = nextRaw ? nextRaw.charCodeAt(0) : 0
    const nextH = nextCode >= 0x30a1 && nextCode <= 0x30f6 ? String.fromCharCode(nextCode - 0x60) : nextRaw
    if (h === '\u3063' && nextH) {
      const rom = KANA_ROMAJI[nextH]
      if (rom) out += rom[0]
      continue
    }
    if (nextH === '\u3083' || nextH === '\u3085' || nextH === '\u3087') {
      const dig = KANA_DIGRAPHS[h + nextH]
      if (dig) {
        out += dig
        i++
        continue
      }
    }
    const mapped = CYRILLIC_LATIN[ch] ?? KANA_ROMAJI[h]
    if (mapped !== undefined) out += mapped
    else if (ch !== '\u30fc') out += ch
  }
  return out
}

function levenshteinRatio(a: string, b: string): number {
  if (a === b) return 1
  const maxLen = Math.max(a.length, b.length)
  if (!maxLen) return 1
  if (Math.abs(a.length - b.length) / maxLen > 0.35) return 0
  let prev = new Array<number>(b.length + 1)
  let curr = new Array<number>(b.length + 1)
  for (let j = 0; j <= b.length; j++) prev[j] = j
  for (let i = 1; i <= a.length; i++) {
    curr[0] = i
    const ca = a[i - 1]
    for (let j = 1; j <= b.length; j++) {
      const cost = ca === b[j - 1] ? 0 : 1
      curr[j] = Math.min(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
    }
    const tmp = prev
    prev = curr
    curr = tmp
  }
  return 1 - prev[b.length] / maxLen
}

/** Strips non-musical parenthetical noise from track titles before query building and scoring. */
export function cleanAudioTitle(raw: string): string {
  let result = normalizeBrackets(raw).trim()
  for (let i = 0; i < 3; i++) {
    const next = result
      .replace(BRACKET_NOISE, '')
      .replace(DASH_NOISE, '')
      .replace(TRAILING_FEAT, '')
      .replace(TRAILING_LYRICS, '')
      .trim()
    if (next === result) break
    result = next
  }
  return result || raw.trim()
}

export function cleanArtistForQuery(raw: string | undefined | null): string {
  const trimmed = raw?.trim() ?? ''
  if (!trimmed) return ''
  return SPACED_LETTERS.test(trimmed) ? trimmed.replace(/\s+/g, '') : trimmed
}

export function buildSpotifyAudioQuery(title: string, leadArtist: string): string {
  const a = cleanArtistForQuery(leadArtist)
  const t = cleanAudioTitle(title)
  return a && t ? `${a} ${t}` : a || t
}

export function buildSpotifyFallbackQuery(title: string, leadArtist: string): string | null {
  const primary = buildSpotifyAudioQuery(title, leadArtist)
  const simplified = cleanAudioTitle(title)
    .replace(ANY_BRACKETS, ' ')
    .replace(/\s+[-–—]\s+.*$/, '')
    .trim()
  const a = cleanArtistForQuery(leadArtist)
  const fallback = [a, simplified || cleanAudioTitle(title)].filter(Boolean).join(' ').trim()
  return fallback && fallback.toLowerCase() !== primary.toLowerCase() ? fallback : null
}

function durationToleranceSec(targetDurSec: number): number {
  return Math.max(12, Math.min(25, Math.floor(targetDurSec / 8)))
}

function officialMvToleranceSec(targetDurSec: number): number {
  return Math.max(durationToleranceSec(targetDurSec), Math.min(60, Math.floor(targetDurSec / 3)))
}

export function editionTags(title: string): Set<string> {
  const cleaned = normalizeBrackets(title).replace(SAFE_EDITION_NOISE, ' ')
  const out = new Set<string>()
  for (const m of cleaned.matchAll(EDITION_WORDS)) {
    out.add(canonicalEditionTag(m[0]))
  }
  for (const m of cleaned.matchAll(GAMEPLAY_PATTERNS)) {
    out.add('game:' + m[0].toLowerCase().replace(/[\s-]+/g, ' ').trim())
  }
  return out
}

/** Yandex Music anti-cover guard: rejects unavailable tracks and karaoke/tribute `Originally Performed` versions. */
export function isYandexTrackRejected(
  targetTitle: string,
  cand: { available?: boolean; version?: string | null },
): boolean {
  if (cand.available === false) return true
  const version = cand.version?.trim() ?? ''
  if (!version) return false
  const targetEditions = editionTags(targetTitle)
  if (YANDEX_COVER_VERSION_GUARD.test(version) && !targetEditions.has('cover') && !targetEditions.has('karaoke')) {
    return true
  }
  for (const tag of editionTags(version)) {
    if (!targetEditions.has(tag)) return true
  }
  return false
}

/** Validates a persisted mapping so legacy `popular` or mismatched cache entries self-heal. */
export function isPlausibleCachedMatch(
  targetTitle: string,
  targetDurSec: number,
  stored: { label?: string; title?: string; durationSec?: number; matchMode?: SpotifyMatchMode; isManualOverride?: boolean },
): boolean {
  if (stored.isManualOverride) return true
  if (stored.matchMode === 'popular') return false
  if (targetDurSec > 0 && stored.durationSec && stored.durationSec > 0) {
    const diff = Math.abs(targetDurSec - stored.durationSec)
    const ratio = stored.durationSec / targetDurSec
    if (diff > 25 && (ratio < 0.5 || ratio > 1.55)) return false
  }
  if (stored.matchMode === 'isrc') return true
  const rawTitle = stored.title ?? stored.label ?? ''
  const tNorm = normalized(cleanAudioTitle(targetTitle))
  const cNorm = normalized(cleanAudioTitle(rawTitle))
  if (!tNorm || !cNorm) return true
  if (tNorm === cNorm || cNorm.includes(tNorm) || tNorm.includes(cNorm)) return true
  const tWords = new Set(tNorm.split(' ').filter((w) => w.length >= 2))
  const cWords = new Set(cNorm.split(' ').filter((w) => w.length >= 2))
  for (const w of tWords) if (cWords.has(w)) return true
  const tLat = normalized(transliterateToLatin(tNorm)).replace(/\s+/g, '')
  const cLat = normalized(transliterateToLatin(cNorm)).replace(/\s+/g, '')
  return levenshteinRatio(tLat, cLat) >= 0.72
}

function channelVariantTags(rawArtist: string): Set<string> {
  const out = new Set<string>()
  for (const m of rawArtist.matchAll(SUSPICIOUS_CHANNEL_WORDS)) {
    out.add(canonicalEditionTag(m[0]))
  }
  return out
}

function sameSet(a: Set<string>, b: Set<string>): boolean {
  if (a.size !== b.size) return false
  for (const x of a) if (!b.has(x)) return false
  return true
}

function addArtistVariants(out: Set<string>, raw: string) {
  const cleaned = normalized(raw)
    .replace(/\s*(?:-\s*)?topic$/, '')
    .replace(/\s*vevo$/, '')
    .replace(/\s*official$/, '')
    .trim()
  if (!cleaned) return
  out.add(cleaned)
  if (SPACED_LETTERS.test(cleaned)) out.add(cleaned.replace(/\s+/g, ''))
  const lat = normalized(transliterateToLatin(cleaned))
  if (lat.length >= 2 && lat !== cleaned) out.add(lat)
  const words = cleaned.split(' ').filter(Boolean)
  const latin = words.filter((w) => /[a-z]/.test(w) && ![...w].some((c) => c.charCodeAt(0) > 127))
  const nonLatin = words.filter((w) => [...w].some((c) => c.charCodeAt(0) > 127))
  if (latin.length && nonLatin.length) {
    const l = latin.join(' ')
    const nl = nonLatin.join(' ')
    if (l.length >= 2) out.add(l)
    if (nl.length >= 2) out.add(nl)
  }
}

function splitArtistCredits(names: string[]): string[] {
  const out = new Set<string>()
  for (const raw of names) {
    if (!raw?.trim()) continue
    addArtistVariants(out, raw)
    for (const part of raw.split(ARTIST_SEPARATORS)) {
      addArtistVariants(out, part)
    }
  }
  return [...out]
}

function artistPartVariants(part: string): string[] {
  const out = new Set<string>()
  addArtistVariants(out, part)
  for (const sub of part.split(ARTIST_SEPARATORS)) {
    addArtistVariants(out, sub)
  }
  return [...out].filter((x) => x.length >= 2)
}

function artistMatchBonus(targetArtists: string[], candArtists: string[], leadTarget: string): number | null {
  if (!targetArtists.length || !candArtists.length) return null
  if (candArtists.includes(leadTarget)) return 2_000
  if (targetArtists.some((a) => candArtists.includes(a))) return 1_400
  const compactLead = leadTarget.replace(/\s+/g, '')
  if (compactLead.length >= 3 && candArtists.some((c) => c.replace(/\s+/g, '') === compactLead)) return 1_800
  if (compactLead.length >= 5 && candArtists.some((c) => levenshteinRatio(compactLead, c.replace(/\s+/g, '')) >= 0.88)) return 1_400
  return null
}

function titleSimilarityScore(targetTitle: string, candidateTitle: string): number | null {
  if (!targetTitle || !candidateTitle) return null
  if (targetTitle === candidateTitle) return 10_000
  const tCompact = targetTitle.replace(/\s+/g, '')
  const cCompact = candidateTitle.replace(/\s+/g, '')
  if (tCompact === cCompact) return 9_500

  const tLat = normalized(transliterateToLatin(targetTitle))
  const cLat = normalized(transliterateToLatin(candidateTitle))
  if (tLat && cLat && (tLat !== targetTitle || cLat !== candidateTitle)) {
    if (tLat === cLat) return 9_600
    if (tLat.replace(/\s+/g, '') === cLat.replace(/\s+/g, '')) return 9_200
  }

  const tWords = targetTitle.split(' ').filter(Boolean)
  const cWords = candidateTitle.split(' ').filter(Boolean)
  if (!tWords.length || !cWords.length) return null
  if (tWords.length === 1) {
    if (cWords.length === 1) {
      if (tWords[0] === cWords[0]) return 10_000
      if (tWords[0].length >= 5 && levenshteinRatio(tWords[0], cWords[0]) >= 0.85) return 8_600
      if (tLat.length >= 4 && cLat.length >= 4 && levenshteinRatio(tLat, cLat) >= 0.86) return 8_400
    }
    return null
  }
  const cSet = new Set(cWords)
  const tSet = new Set(tWords)
  let intersection = 0
  for (const w of tSet) if (cSet.has(w)) intersection++
  const union = new Set([...tSet, ...cSet]).size
  const jaccard = intersection / union
  const extraWords = Math.abs(cWords.length - tWords.length)
  const targetContained = ` ${candidateTitle} `.includes(` ${targetTitle} `) && extraWords <= 3
  const candContained = ` ${targetTitle} `.includes(` ${candidateTitle} `) && extraWords <= 2
  if (targetContained || candContained || jaccard >= 0.72) {
    const bonus = targetContained || candContained ? 1_000 : 0
    return 6_000 + Math.round(jaccard * 2_500) + bonus
  }
  const fuzzy = Math.max(
    tCompact.length >= 4 && cCompact.length >= 4 ? levenshteinRatio(tCompact, cCompact) : 0,
    tLat.length >= 4 && cLat.length >= 4 ? levenshteinRatio(tLat.replace(/\s+/g, ''), cLat.replace(/\s+/g, '')) : 0,
  )
  if (fuzzy >= 0.86 && extraWords <= 2) {
    return 6_200 + Math.round((fuzzy - 0.8) * 12_000)
  }
  return null
}

export interface MatchExtraOptions {
  targetAlbum?: string
  candAlbum?: string
  targetExplicit?: boolean
  candExplicit?: boolean
  isYandex?: boolean
}

/**
 * Scores a candidate track against Spotify metadata.
 * Mirrors Android `spotifyMatchScoreInternal` with transliteration, fuzzy typos, cross-script rule,
 * album/explicit signals, and strict Yandex artist/duration guards.
 */
export function matchCandidateScore(
  targetTitle: string,
  targetArtistsRaw: string[],
  targetDurSec: number,
  candTitle: string,
  candArtistRaw: string,
  candDurSec: number | undefined,
  candViews: number | undefined,
  looseDuration: boolean,
  allowArtistMismatch = false,
  opts?: MatchExtraOptions,
): number | null {
  if (!candDurSec || candDurSec <= 0 || targetDurSec <= 0) return null
  const isYandex = !!opts?.isYandex

  const targetEditions = editionTags(targetTitle)
  if (!sameSet(targetEditions, editionTags(candTitle))) return null

  const candChannelVariants = channelVariantTags(candArtistRaw)
  if (candChannelVariants.size) {
    const allowed = new Set([...channelVariantTags(targetArtistsRaw.join(' ')), ...targetEditions])
    for (const v of candChannelVariants) if (!allowed.has(v)) return null
  }

  const targetArtists = splitArtistCredits(targetArtistsRaw)
  const leadTarget = targetArtists[0]
  if (!leadTarget) return null
  const cleanTarget = normalized(cleanAudioTitle(targetTitle))
  if (!cleanTarget) return null

  const candCredits = splitArtistCredits([candArtistRaw])
  const channelArtistBonus = artistMatchBonus(targetArtists, candCredits, leadTarget)

  const diffSec = Math.abs(targetDurSec - candDurSec)
  const baseStrictTol = durationToleranceSec(targetDurSec)
  const strictTol = isYandex ? Math.min(baseStrictTol, 6) : baseStrictTol
  const isOfficialMvOverrun =
    !looseDuration &&
    !isYandex &&
    channelArtistBonus !== null &&
    candDurSec > targetDurSec &&
    diffSec > strictTol &&
    diffSec <= officialMvToleranceSec(targetDurSec)

  if (looseDuration) {
    if (candDurSec < 50) return null
    const ratio = candDurSec / targetDurSec
    if (ratio < 0.55 || ratio > 1.45) return null
  } else if (!isOfficialMvOverrun && diffSec > strictTol) {
    return null
  }

  const cleanCand = normalized(cleanAudioTitle(candTitle))
  let bestTitleScore = titleSimilarityScore(cleanTarget, cleanCand)
  let bestArtistBonus = channelArtistBonus

  if (!isYandex) {
    const considerSplit = (artistPart: string, titlePart: string) => {
      const partArtists = artistPartVariants(artistPart)
      const partArtistBonus = artistMatchBonus(targetArtists, partArtists, leadTarget)
      const partTitleScore = titleSimilarityScore(cleanTarget, normalized(cleanAudioTitle(titlePart)))
      if (partTitleScore !== null && (partArtistBonus !== null || bestArtistBonus !== null)) {
        const combined = Math.max(partArtistBonus ?? 0, bestArtistBonus ?? 0)
        if (bestTitleScore === null || bestArtistBonus === null || partTitleScore > bestTitleScore) {
          bestTitleScore = partTitleScore
          bestArtistBonus = combined
        }
      }
    }

    const allParts = candTitle.split(TITLE_SPLIT).map((p) => p.trim()).filter(Boolean)
    if (allParts.length >= 2) {
      considerSplit(allParts[0], allParts.slice(1).join(' - '))
      considerSplit(allParts[allParts.length - 1], allParts.slice(0, -1).join(' - '))
      for (let i = 0; i < allParts.length - 1; i++) {
        considerSplit(allParts[i], allParts[i + 1])
        considerSplit(allParts[i + 1], allParts[i])
      }
    }
    const byIdx = candTitle.search(BY_SPLIT)
    let byParts: string[] = []
    if (byIdx > 0) {
      byParts = candTitle.split(BY_SPLIT)
      if (byParts.length >= 2) considerSplit(byParts.slice(1).join(' '), byParts[0])
    }

    if (allowArtistMismatch && bestArtistBonus === null && (bestTitleScore === null || bestTitleScore < 9_500)) {
      for (const part of allParts) {
        const partTitleScore = titleSimilarityScore(cleanTarget, normalized(cleanAudioTitle(part)))
        if (partTitleScore !== null && (bestTitleScore === null || partTitleScore > bestTitleScore)) {
          bestTitleScore = partTitleScore
        }
      }
      if (byParts.length >= 2) {
        const partTitleScore = titleSimilarityScore(cleanTarget, normalized(cleanAudioTitle(byParts[0])))
        if (partTitleScore !== null && (bestTitleScore === null || partTitleScore > bestTitleScore)) {
          bestTitleScore = partTitleScore
        }
      }
    }
  }

  if (bestTitleScore === null) return null

  const rawTargetArtistStr = targetArtistsRaw.join(' ')
  const crossScriptArtistMatch =
    !looseDuration &&
    bestArtistBonus === null &&
    bestTitleScore >= 9_500 &&
    diffSec <= 2.5 &&
    ((isPureLatinAscii(rawTargetArtistStr) && hasNonLatinLetters(candArtistRaw)) ||
      (hasNonLatinLetters(rawTargetArtistStr) && isPureLatinAscii(candArtistRaw)))

  let artistScore: number
  if (bestArtistBonus !== null) {
    artistScore = bestArtistBonus
  } else if (crossScriptArtistMatch) {
    artistScore = 1_000
  } else if (allowArtistMismatch) {
    const paddedCand = ` ${cleanCand} `
    const hasArtistInTitle = targetArtists.some((a) => a.length >= 2 && paddedCand.includes(` ${a} `))
    if (hasArtistInTitle) artistScore = 800
    else if (!looseDuration && bestTitleScore >= 9_500 && diffSec <= 4) artistScore = 0
    else return null
  } else {
    return null
  }
  if ((looseDuration || isOfficialMvOverrun) && (bestTitleScore < 9_500 || (!allowArtistMismatch && artistScore < 2_000))) {
    return null
  }

  const officialChannelBonus = channelArtistBonus !== null ? 2_500 : 0
  let albumBonus = 0
  if (opts?.targetAlbum && opts?.candAlbum) {
    const ta = normalized(cleanAudioTitle(opts.targetAlbum))
    const ca = normalized(cleanAudioTitle(opts.candAlbum))
    if (ta.length >= 2 && ca.length >= 2 && (ta === ca || ca.includes(ta) || ta.includes(ca))) {
      albumBonus = 1_200
    }
  }
  let explicitAdj = 0
  if (opts?.targetExplicit !== undefined && opts?.candExplicit !== undefined) {
    if (opts.targetExplicit === opts.candExplicit) explicitAdj = 300
    else if (opts.targetExplicit && !opts.candExplicit) explicitAdj = -1_200
    else explicitAdj = -400
  }

  let viewsAdjustment = 0
  if (candViews !== undefined) {
    if (channelArtistBonus !== null) {
      if (candViews >= 1_000) viewsAdjustment = Math.min(1_500, Math.round((Math.log10(candViews) - 2) * 250))
    } else if (candViews < 500) {
      viewsAdjustment = -3_000
    } else if (candViews < 2_000) {
      viewsAdjustment = -1_000
    } else if (candViews >= 10_000) {
      viewsAdjustment = Math.min(1_200, Math.round((Math.log10(candViews) - 3) * 300))
    }
  }

  const diffMs = diffSec * 1000
  const durationAdj =
    diffMs <= 2_500
      ? 400
      : isOfficialMvOverrun
        ? -Math.min(2_500, Math.floor(diffMs / 10))
        : -Math.floor((diffMs - 2_000) / 8)

  return Math.max(1, bestTitleScore + artistScore + officialChannelBonus + albumBonus + explicitAdj + viewsAdjustment + durationAdj)
}

const POPULAR_BLOCKED_EDITIONS = new Set([
  'cover', 'live', 'remix', 'acoustic', 'slowed', 'sped up', 'nightcore', 'instrumental',
  '8d', 'reverb', 'ai cover', 'ai version', 'karaoke', 'backing track', 'minus', 'minus one',
  'off vocal', 'no vocal', 'no vocals', 'without vocal', 'without vocals', 'tutorial', 'lesson',
  'tab', 'tabs', 'chord', 'chords', 'synthesia', 'midi', 'ringtone', 'reaction', 'analysis',
  'review', 'breakdown', 'interview', 'commentary', 'teaser', 'trailer', 'snippet', 'preview',
  'под гитару', 'на пианино', 'на гитаре', 'без слов', 'без вокала', 'прохождение', 'геймплей',
  '原曲歌手', 'リアクション', '切り抜き',
])

/**
 * Fallback ranking for YouTube candidates when strict and loose matching return nothing.
 * Strictly rejects zero-overlap videos and covers/remixes/karaoke so Spotify exclusives
 * never silently play unrelated uploads.
 */
export function popularYouTubeFallbackScore(
  targetTitle: string,
  targetArtistsRaw: string[],
  targetDurSec: number,
  candTitle: string,
  candArtistRaw: string,
  candDurSec: number | undefined,
  candViews: number | undefined,
): number | null {
  const minDur = targetDurSec >= 15 && targetDurSec <= 45 ? Math.max(12, Math.floor(targetDurSec / 2)) : 30
  const maxDur = targetDurSec > 450 ? targetDurSec * 2 : 900
  if (!candTitle.trim() || (candDurSec && (candDurSec < minDur || candDurSec > maxDur))) return null

  const targetEditions = editionTags(targetTitle)
  for (const tag of editionTags(candTitle)) {
    if (!targetEditions.has(tag) && (tag.startsWith('game:') || POPULAR_BLOCKED_EDITIONS.has(tag))) return null
  }
  const allowedChannel = new Set([...channelVariantTags(targetArtistsRaw.join(' ')), ...targetEditions])
  for (const v of channelVariantTags(candArtistRaw)) {
    if (!allowedChannel.has(v)) return null
  }

  const targetTitleWords = normalized(cleanAudioTitle(targetTitle)).split(' ').filter((w) => w.length >= 2)
  const targetArtists = splitArtistCredits(targetArtistsRaw)
  const targetArtistWords = targetArtists.flatMap((a) => a.split(' ')).filter((w) => w.length >= 2)
  const candCredits = splitArtistCredits([candArtistRaw])
  const candTitleNorm = normalized(candTitle)
  const candTitleLatWords = normalized(transliterateToLatin(candTitleNorm)).split(' ').filter((w) => w.length >= 2)
  const candWords = new Set(
    [...candTitleNorm.split(' '), ...candTitleLatWords, ...candCredits.flatMap((a) => a.split(' '))].filter(
      (w) => w.length >= 2,
    ),
  )

  const exactTitleHits = targetTitleWords.filter((w) => candWords.has(w)).length
  const fuzzyTitleHits = targetTitleWords.filter((w) => {
    if (candWords.has(w)) return false
    const wLat = normalized(transliterateToLatin(w))
    return wLat.length >= 5 && candTitleLatWords.some((cw) => cw.length >= 4 && levenshteinRatio(wLat, cw) >= 0.85)
  }).length
  const totalTitleHits = exactTitleHits + fuzzyTitleHits
  const artistHits = targetArtistWords.filter((w) => candWords.has(w)).length
  const leadTarget = targetArtists[0]
  const officialBonus = leadTarget && artistMatchBonus(targetArtists, candCredits, leadTarget) !== null ? 5_000 : 0
  if (totalTitleHits === 0) return null
  const diffSec = targetDurSec > 0 && candDurSec ? Math.abs(targetDurSec - candDurSec) : Infinity
  if (artistHits === 0 && officialBonus === 0) {
    const fullDistinctTitle =
      targetTitleWords.length > 0 &&
      totalTitleHits >= targetTitleWords.length &&
      (targetTitleWords.length >= 2 || targetTitleWords[0].length >= 6)
    if (!fullDistinctTitle || diffSec > 15) return null
  }
  const views = Math.max(0, candViews ?? 0)
  const viewsScore = views > 0 ? Math.round(Math.log10(views + 1) * 2_000) : 0
  const durPenalty = Number.isFinite(diffSec) ? Math.min(6_000, Math.floor((diffSec * 1000) / 50)) : 0
  return Math.max(
    1,
    15_000 + viewsScore + officialBonus + exactTitleHits * 3_500 + fuzzyTitleHits * 800 + artistHits * 600 - durPenalty,
  )
}
