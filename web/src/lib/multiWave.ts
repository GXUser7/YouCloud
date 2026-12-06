// Multi-Wave v2 adaptive ensemble engine for YouCloud Web (mirrors Android MultiServiceWave.kt):
// - Preserves each service's native relevance rank (1 / sqrt(rank + 1)) instead of shuffling
// - Boosts tracks and artists confirmed independently by 2+ services (cross-service consensus)
// - Uses time-decayed local PlayLog taste profile for seed selection, affinity, and ~22% comfort anchors
// - Filters noisy variants (sped up, slowed, nightcore, karaoke, 1h loops, <45s, >9m) unless anchor matches
// - Adapts service weights in real time via bounded Beta-Binomial Thompson Sampling + stride scheduling
// - Reacts to early skips (<15s / <15%) with artist cooldown & triggers a Vibe Pivot after 3 rapid skips
// - Bridges liked/finished tracks as live cross-service vibe anchors so all enabled services converge

import type { Service, Track } from './catalog'

export const WAVE_SERVICE_ORDER: Service[] = ['ya', 'sc', 'yt', 'sp']

export interface WavePlaySample {
  id: string
  artist: string
  at: number
  sec: number
}

export interface WaveTasteProfile {
  artistAffinity: Map<string, number>
  trackWeights: Map<string, number>
  favoriteIds: Set<string>
}

export interface WaveSkipOutcome {
  earlySkip: boolean
  vibePivot: boolean
  purgeArtist: string | null
}

const BRACKET_NOISE =
  /\s*[\[(](?:(?:feat\.?|ft\.?|featuring|with|prod\.?\s+by)\s+[^)\]]+|(?:official\s+)?(?:audio|video|music\s+video|lyric\s+video|lyrics?|visualizer|clip|mv)|audio\s+only|original\s+audio|full\s+song|hd|uhd|4k|hq|explicit(?:\s+version|\s+edit)?|clean(?:\s+version|\s+edit)?|video\s+edit|bonus\s+track|(?:single|album|extended|short|radio)\s+version|radio\s+edit|original\s+mix|deluxe(?:\s+edition)?|remaster(?:ed)?(?:\s+\d{4})?|\d{4}\s+remaster(?:ed)?|sped\s+up(?:\s+version)?|slowed(?:\s*(?:\+|&|and)\s*reverb)?|nightcore|daycore)[)\]]/gi
const DASH_NOISE =
  /\s+[-–—]\s+(?:(?:\d{4}\s+)?remaster(?:ed)?(?:\s+\d{4})?|(?:single|album|extended|short|radio)\s+version|(?:radio|video|clean|explicit)\s+edit|explicit|clean|bonus\s+track|original\s+mix|deluxe(?:\s+edition)?|sped\s+up(?:\s+version)?|slowed(?:\s*(?:\+|&|and)\s*reverb)?|nightcore|daycore)$/i
const EDITION_ONLY =
  /^(?:(?:\d{4}\s+)?remaster(?:ed)?(?:\s+\d{4})?|(?:single|album|extended|short|radio|solo|acoustic|live|instrumental)\s+(?:version|ver\.?|edit|mix)|(?:radio|video|clean|explicit)\s+edit|sped\s+up|slowed(?:\s*(?:\+|&|and)\s*reverb)?|nightcore|daycore|ost|op\d*|ed\d*)$/i
const TRAILING_FEAT = /\s+(?:feat\.?|ft\.?|featuring)\s+[^-–—]+$/i
const TITLE_SPLIT = /\s*[-–—|]\s+|\s+[-–—|:]\s*/
const ARTIST_SEP = /\s*(?:,|&|\+|\/|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b|\bwith\b|\bx\b|\bи\b)\s*/i

const TAG_SPED_UP = /\b(?:sped\s*up|speed\s*up|tiktok\s*(?:version|edit)|тик\s*ток)\b/i
const TAG_SLOWED = /\b(?:slowed(?:\s*(?:\+|&|and|\s)\s*reverb)?|reverb\s*version|chopped\s*and\s*screwed|8d\s*audio|bass\s*boosted)\b/i
const TAG_NIGHTCORE = /\b(?:nightcore|daycore|anti[-\s]?nightcore|pitch\s*shifted)\b/i
const TAG_INSTRUMENTAL = /\b(?:karaoke|instrumental|acapella|a\s*cappella|minus\s*one|минус|караоке)\b/i
const TAG_LONG_LOOP = /\b(?:\d+\s*(?:hour|hours|hr|hrs|час|часа|часов)|1h\s*loop|extended\s*loop|seamless\s*loop)\b/i
const TAG_PODCAST = /\b(?:podcast|подкаст|interview|интервью|audiobook|аудиокнига)\b/i
const TAG_LIVE = /(?:[\[(]\s*live(?:\s+at|\s+from|\s+session|\s+version)?[^)\]]*[\])]|\blive\s+(?:at|from|session|performance|in\s+concert)\b|\bконцерт\b)/i

const MIN_HEALTHY_SEC = 45
const MAX_HEALTHY_SEC = 540
const TASTE_DECAY_DAYS = 21

export type WaveVariantTag = 'sped_up' | 'slowed' | 'nightcore' | 'instrumental' | 'long_loop' | 'podcast' | 'live'

export function waveShapeForServices(selected: Service[]): { lobes: number; depth: number } {
  if (selected.length === 0) return { lobes: 9, depth: 0.11 }
  if (selected.length === 1) {
    switch (selected[0]) {
      case 'ya':
        return { lobes: 8, depth: 0.1 }
      case 'sc':
        return { lobes: 10, depth: 0.125 }
      case 'yt':
        return { lobes: 6, depth: 0.15 }
      case 'sp':
        return { lobes: 7, depth: 0.11 }
    }
  }
  if (selected.length === 2) return { lobes: 9, depth: 0.125 }
  if (selected.length === 3) return { lobes: 11, depth: 0.135 }
  return { lobes: 12, depth: 0.145 }
}

function normalize(text: string): string {
  return text
    .toLowerCase()
    .normalize('NFKD')
    .replace(/\p{M}+/gu, '')
    .replace(/['’`ʼ]/g, '')
    .replace(/[^\p{L}\p{N}]+/gu, ' ')
    .trim()
}

export function cleanWaveTitle(raw: string): string {
  let cur = (raw ?? '').trim()
  for (let i = 0; i < 3; i++) {
    const cleaned = cur.replace(BRACKET_NOISE, '').replace(DASH_NOISE, '').replace(TRAILING_FEAT, '').trim()
    if (cleaned === cur) break
    cur = cleaned
  }
  return cur
}

export function waveLeadArtistKey(track: Pick<Track, 'artists'>): string {
  const raw = track.artists?.[0]?.name ?? ''
  if (!raw) return ''
  const first = raw.split(ARTIST_SEP)[0] ?? ''
  return normalize(first)
    .replace(/\s+(?:topic|vevo|official)$/i, '')
    .trim()
}

export function waveTrackFingerprint(track: Pick<Track, 'id' | 'service' | 'title' | 'artists'>): string {
  const artist = waveLeadArtistKey(track)
  let rawTitle = cleanWaveTitle(track.title ?? '')
  const parts = rawTitle.split(TITLE_SPLIT)
  if (parts.length >= 2) {
    const left = parts[0]
    const right = rawTitle.slice(left.length).replace(/^[\s\-–—|:]+/, '')
    const leftNorm = normalize(left)
    const rightClean = cleanWaveTitle(right)
    const rightNorm = normalize(rightClean)
    if (artist && leftNorm.includes(artist) && rightNorm) {
      rawTitle = rightClean
    } else if (track.service === 'sc' && leftNorm.length >= 2 && leftNorm.length <= 36 && rightNorm.length >= 2 && !EDITION_ONLY.test(rightClean)) {
      const embeddedArtist = normalize(left.split(ARTIST_SEP)[0] ?? '')
      if (embeddedArtist.length >= 2) return `${embeddedArtist}::${rightNorm}`
    }
  }
  const title = normalize(cleanWaveTitle(rawTitle))
  return artist && title ? `${artist}::${title}` : `id:${track.id}`
}

export function waveTrackFingerprints(track: Pick<Track, 'id' | 'service' | 'title' | 'artists'>): Set<string> {
  const out = new Set<string>()
  out.add(waveTrackFingerprint(track))
  const artist = waveLeadArtistKey(track)
  const cleaned = cleanWaveTitle(track.title ?? '')
  const normFull = normalize(cleaned)
  if (artist && normFull) out.add(`${artist}::${normFull}`)
  const parts = cleaned.split(TITLE_SPLIT)
  if (parts.length >= 2) {
    const left = parts[0]
    const right = cleaned.slice(left.length).replace(/^[\s\-–—|:]+/, '')
    const embeddedArtist = normalize(left.split(ARTIST_SEP)[0] ?? '')
    const rightNorm = normalize(cleanWaveTitle(right))
    if (embeddedArtist.length >= 2 && rightNorm.length >= 2 && !EDITION_ONLY.test(right.trim())) {
      out.add(`${embeddedArtist}::${rightNorm}`)
      if (artist) out.add(`${artist}::${rightNorm}`)
    }
  }
  return out
}

export function waveVariantTags(track: Pick<Track, 'title'>): Set<WaveVariantTag> {
  const title = track.title ?? ''
  const tags = new Set<WaveVariantTag>()
  if (!title) return tags
  if (TAG_SPED_UP.test(title)) tags.add('sped_up')
  if (TAG_SLOWED.test(title)) tags.add('slowed')
  if (TAG_NIGHTCORE.test(title)) tags.add('nightcore')
  if (TAG_INSTRUMENTAL.test(title)) tags.add('instrumental')
  if (TAG_LONG_LOOP.test(title)) tags.add('long_loop')
  if (TAG_PODCAST.test(title)) tags.add('podcast')
  if (TAG_LIVE.test(title)) tags.add('live')
  return tags
}

export function isWaveDurationHealthy(durationSec: number, anchorDurationSec = 0): boolean {
  if (!Number.isFinite(durationSec) || durationSec <= 0) return true
  if (durationSec < MIN_HEALTHY_SEC) return false
  if (durationSec > MAX_HEALTHY_SEC && anchorDurationSec <= MAX_HEALTHY_SEC) return false
  return true
}

export function waveHygienePenalty(track: Pick<Track, 'title' | 'duration'>, anchor?: Pick<Track, 'title' | 'duration'> | null): number {
  let penalty = 0
  if (!isWaveDurationHealthy(track.duration, anchor?.duration ?? 0)) {
    penalty = Math.max(penalty, 0.7)
  }
  const anchorTags = anchor ? waveVariantTags(anchor) : new Set<WaveVariantTag>()
  const unsolicited = [...waveVariantTags(track)].filter((t) => !anchorTags.has(t))
  if (unsolicited.some((t) => t !== 'live')) {
    penalty = Math.max(penalty, 0.65)
  } else if (unsolicited.includes('live')) {
    penalty = Math.max(penalty, 0.22)
  }
  return penalty
}

export function interleaveByRank<T>(lists: T[][]): T[] {
  const maxLen = lists.reduce((m, l) => Math.max(m, l.length), 0)
  const out: T[] = []
  const seen = new Set<T>()
  for (let rank = 0; rank < maxLen; rank++) {
    for (const list of lists) {
      if (rank < list.length) {
        const item = list[rank]
        if (!seen.has(item)) {
          seen.add(item)
          out.push(item)
        }
      }
    }
  }
  return out
}

export function trackBridgeQuery(track: Pick<Track, 'title' | 'artists'>): string | null {
  const artist = (track.artists?.[0]?.name ?? '').trim()
  const title = cleanWaveTitle(track.title ?? '')
  const q = artist && !title.toLowerCase().includes(artist.toLowerCase()) ? `${artist} ${title}`.trim() : (title || track.title || '').trim()
  return q.length >= 2 ? q : null
}

export const EMPTY_TASTE_PROFILE: WaveTasteProfile = {
  artistAffinity: new Map(),
  trackWeights: new Map(),
  favoriteIds: new Set(),
}

export function buildWaveTasteProfile(
  plays: WavePlaySample[],
  favorites: Pick<Track, 'id' | 'artists'>[],
  recentIds: Pick<Track, 'id' | 'artists'>[] = [],
  nowMs = Date.now(),
): WaveTasteProfile {
  const rawArtist = new Map<string, number>()
  const rawTrack = new Map<string, number>()
  const favoriteIds = new Set<string>()

  for (const play of plays) {
    const ageDays = Math.max(0, nowMs - play.at) / 86_400_000
    const decay = Math.exp(-ageDays / TASTE_DECAY_DAYS)
    const listenFactor = Math.min(2.5, Math.max(0.35, play.sec / 180))
    const weight = decay * listenFactor
    if (weight <= 0.01) continue
    rawTrack.set(play.id, (rawTrack.get(play.id) ?? 0) + weight)
    const artKey = normalize((play.artist ?? '').split(ARTIST_SEP)[0] ?? '')
      .replace(/\s+(?:topic|vevo|official)$/i, '')
      .trim()
    if (artKey.length >= 2) {
      rawArtist.set(artKey, (rawArtist.get(artKey) ?? 0) + weight)
    }
  }

  for (const fav of favorites) {
    favoriteIds.add(fav.id)
    rawTrack.set(fav.id, (rawTrack.get(fav.id) ?? 0) + 0.85)
    const artKey = waveLeadArtistKey(fav)
    if (artKey.length >= 2) rawArtist.set(artKey, (rawArtist.get(artKey) ?? 0) + 0.45)
  }

  recentIds.slice(0, 80).forEach((track, idx) => {
    const recency = 0.45 * Math.exp(-idx / 25)
    rawTrack.set(track.id, (rawTrack.get(track.id) ?? 0) + recency)
    const artKey = waveLeadArtistKey(track)
    if (artKey.length >= 2) rawArtist.set(artKey, (rawArtist.get(artKey) ?? 0) + recency * 0.5)
  })

  let maxArtist = 0
  for (const v of rawArtist.values()) if (v > maxArtist) maxArtist = v
  const artistAffinity = new Map<string, number>()
  if (maxArtist > 0) {
    for (const [k, v] of rawArtist) artistAffinity.set(k, Math.min(1, Math.max(0, v / maxArtist)))
  }

  let maxTrack = 0
  for (const v of rawTrack.values()) if (v > maxTrack) maxTrack = v
  const trackWeights = new Map<string, number>()
  if (maxTrack > 0) {
    for (const [k, v] of rawTrack) trackWeights.set(k, Math.min(3, Math.max(0, (v / maxTrack) * 3)))
  }

  return { artistAffinity, trackWeights, favoriteIds }
}

function seedWeight(profile: WaveTasteProfile, track: Pick<Track, 'id' | 'artists'>): number {
  const tw = profile.trackWeights.get(track.id) ?? 0
  const art = waveLeadArtistKey(track)
  const aw = art.length >= 2 ? (profile.artistAffinity.get(art) ?? 0) : 0
  return Math.min(6, Math.max(0.2, 0.25 + tw + aw * 0.85))
}

interface ScoredCandidate {
  service: Service
  track: Track
  score: number
  isComfortFavorite: boolean
  fps: Set<string>
  artistKey: string
}

export class MultiWaveEngine {
  private readonly rand: () => number
  private readonly seenIds = new Set<string>()
  private readonly seenFingerprints = new Set<string>()
  private readonly dislikedArtists = new Set<string>()
  private readonly skippedArtists = new Set<string>()
  private readonly preferredSeeds = new Map<Service, Track[]>()
  private readonly usedSeedIds = new Map<Service, Set<string>>()
  private readonly recentArtists: string[] = []

  private readonly banditAlpha = new Map<Service, number>()
  private readonly banditBeta = new Map<Service, number>()
  private hasFeedback = false

  private readonly pendingCrossBridge = new Map<Service, Track>()
  private readonly pivotedAnchorIds = new Set<string>()
  private consecutiveSkips = 0

  currentAnchor: Track | null = null
  tasteProfile: WaveTasteProfile = EMPTY_TASTE_PROFILE

  private static readonly MAX_PREFERRED_SEEDS = 24
  private static readonly RECENT_BLOCKED = 200
  private static readonly MAX_HISTORY_KEPT = 600
  private static readonly RECENT_ARTIST_WINDOW = 10
  private static readonly MAX_SERVICE_STREAK = 2
  private static readonly PRIOR_ALPHA = 3.0
  private static readonly PRIOR_BETA = 2.0
  private static readonly BANDIT_MEMORY_CAP = 18.0
  private static readonly EARLY_SKIP_SEC = 15
  private static readonly EARLY_SKIP_RATIO = 0.15
  private static readonly IMPLICIT_POSITIVE_RATIO = 0.65
  private static readonly VIBE_PIVOT_SKIPS = 3
  private static readonly COMFORT_FAVORITE_SHARE = 0.22
  private static readonly HARD_HYGIENE_PENALTY = 0.55

  constructor(opts?: {
    random?: () => number
    initialSeenIds?: Iterable<string>
    initialSeenFingerprints?: Iterable<string>
    tasteProfile?: WaveTasteProfile
  }) {
    this.rand = opts?.random ?? Math.random
    if (opts?.initialSeenIds) for (const id of opts.initialSeenIds) this.seenIds.add(id)
    if (opts?.initialSeenFingerprints) for (const fp of opts.initialSeenFingerprints) this.seenFingerprints.add(fp)
    if (opts?.tasteProfile) this.tasteProfile = opts.tasteProfile
    for (const s of WAVE_SERVICE_ORDER) {
      this.banditAlpha.set(s, MultiWaveEngine.PRIOR_ALPHA)
      this.banditBeta.set(s, MultiWaveEngine.PRIOR_BETA)
    }
  }

  updateTasteProfile(profile: WaveTasteProfile) {
    this.tasteProfile = profile
  }

  setSessionAnchor(anchor: Track, activeSources: Service[]) {
    this.currentAnchor = anchor
    for (const target of activeSources) {
      if (target !== anchor.service) this.pendingCrossBridge.set(target, anchor)
    }
  }

  consumeCrossBridgeAnchor(source: Service): Track | null {
    const a = this.pendingCrossBridge.get(source) ?? null
    if (a) this.pendingCrossBridge.delete(source)
    return a
  }

  markQueued(tracks: Track[]) {
    for (const t of tracks) {
      this.seenIds.add(t.id)
      for (const fp of waveTrackFingerprints(t)) this.seenFingerprints.add(fp)
      const art = waveLeadArtistKey(t)
      if (art.length >= 2) this.rememberRecentArtist(art)
    }
    this.trimHistory()
  }

  seenFingerprintsSnapshot(limit = MultiWaveEngine.MAX_HISTORY_KEPT): string[] {
    return [...this.seenFingerprints].slice(-limit)
  }

  private trimHistory() {
    if (this.seenIds.size > MultiWaveEngine.MAX_HISTORY_KEPT) {
      const keep = [...this.seenIds].slice(-MultiWaveEngine.MAX_HISTORY_KEPT)
      this.seenIds.clear()
      for (const id of keep) this.seenIds.add(id)
    }
    if (this.seenFingerprints.size > MultiWaveEngine.MAX_HISTORY_KEPT * 2) {
      const keep = [...this.seenFingerprints].slice(-MultiWaveEngine.MAX_HISTORY_KEPT * 2)
      this.seenFingerprints.clear()
      for (const fp of keep) this.seenFingerprints.add(fp)
    }
  }

  private rememberRecentArtist(artist: string) {
    const idx = this.recentArtists.indexOf(artist)
    if (idx >= 0) this.recentArtists.splice(idx, 1)
    this.recentArtists.push(artist)
    while (this.recentArtists.length > MultiWaveEngine.RECENT_ARTIST_WINDOW) this.recentArtists.shift()
  }

  private updateBandit(source: Service, pos: number, neg: number) {
    this.hasFeedback = true
    let a = (this.banditAlpha.get(source) ?? MultiWaveEngine.PRIOR_ALPHA) + pos
    let b = (this.banditBeta.get(source) ?? MultiWaveEngine.PRIOR_BETA) + neg
    if (a + b > MultiWaveEngine.BANDIT_MEMORY_CAP) {
      const scale = MultiWaveEngine.BANDIT_MEMORY_CAP / (a + b)
      a = Math.max(1.0, a * scale)
      b = Math.max(1.0, b * scale)
    }
    this.banditAlpha.set(source, a)
    this.banditBeta.set(source, b)
  }

  recordPositive(track: Track, weight = 1.0, activeSources: Service[] = WAVE_SERVICE_ORDER) {
    this.consecutiveSkips = 0
    const art = waveLeadArtistKey(track)
    if (art.length >= 2) this.skippedArtists.delete(art)
    this.updateBandit(track.service, Math.max(0.25, weight), 0)

    const list = this.preferredSeeds.get(track.service) ?? []
    const next = [track, ...list.filter((x) => x.id !== track.id)].slice(0, MultiWaveEngine.MAX_PREFERRED_SEEDS)
    this.preferredSeeds.set(track.service, next)

    this.currentAnchor = track
    for (const target of activeSources) {
      if (target !== track.service) this.pendingCrossBridge.set(target, track)
    }
  }

  recordSkip(track: Track, playedSec: number, durationSec: number, activeSources: Service[] = WAVE_SERVICE_ORDER): WaveSkipOutcome {
    const ratio = durationSec > 0 ? playedSec / durationSec : 0
    if (durationSec > 0 && ratio >= MultiWaveEngine.IMPLICIT_POSITIVE_RATIO) {
      this.recordPositive(track, 0.85, activeSources)
      return { earlySkip: false, vibePivot: false, purgeArtist: null }
    }
    const early = playedSec < MultiWaveEngine.EARLY_SKIP_SEC || (durationSec > 0 && ratio < MultiWaveEngine.EARLY_SKIP_RATIO)
    if (!early) {
      this.consecutiveSkips = 0
      return { earlySkip: false, vibePivot: false, purgeArtist: null }
    }

    this.updateBandit(track.service, 0, 1.25)
    const art = waveLeadArtistKey(track)
    if (art.length >= 2) {
      this.skippedArtists.add(art)
      for (const [svc, q] of this.preferredSeeds) {
        this.preferredSeeds.set(
          svc,
          q.filter((x) => x.id !== track.id && waveLeadArtistKey(x) !== art),
        )
      }
    }

    this.consecutiveSkips += 1
    const pivot = this.consecutiveSkips >= MultiWaveEngine.VIBE_PIVOT_SKIPS
    if (pivot) this.triggerVibePivot()
    return { earlySkip: true, vibePivot: pivot, purgeArtist: art.length >= 2 ? art : null }
  }

  recordDislike(track: Track): boolean {
    this.seenIds.add(track.id)
    for (const fp of waveTrackFingerprints(track)) this.seenFingerprints.add(fp)
    this.updateBandit(track.service, 0, 1.8)
    const art = waveLeadArtistKey(track)
    if (art.length >= 2) this.dislikedArtists.add(art)
    for (const [svc, q] of this.preferredSeeds) {
      this.preferredSeeds.set(
        svc,
        q.filter((x) => x.id !== track.id && (art.length < 2 || waveLeadArtistKey(x) !== art)),
      )
    }
    for (const [svc, anchor] of [...this.pendingCrossBridge]) {
      if (anchor.id === track.id || (art.length >= 2 && waveLeadArtistKey(anchor) === art)) {
        this.pendingCrossBridge.delete(svc)
      }
    }
    this.consecutiveSkips += 1
    const pivot = this.consecutiveSkips >= MultiWaveEngine.VIBE_PIVOT_SKIPS
    if (pivot) this.triggerVibePivot()
    return pivot
  }

  private triggerVibePivot() {
    this.consecutiveSkips = 0
    if (this.currentAnchor) this.pivotedAnchorIds.add(this.currentAnchor.id)
    this.currentAnchor = null
    this.pendingCrossBridge.clear()
    this.preferredSeeds.clear()
  }

  isDisliked(track: Pick<Track, 'artists'>): boolean {
    const art = waveLeadArtistKey(track)
    return art.length >= 2 && this.dislikedArtists.has(art)
  }

  isSkippedArtist(track: Pick<Track, 'artists'>): boolean {
    const art = waveLeadArtistKey(track)
    return art.length >= 2 && this.skippedArtists.has(art)
  }

  isSuppressed(track: Pick<Track, 'artists'>): boolean {
    return this.isDisliked(track) || this.isSkippedArtist(track)
  }

  pickTasteAnchor(pool: Track[]): Track | null {
    const eligible = pool.filter((t) => !this.isSuppressed(t) && !this.pivotedAnchorIds.has(t.id))
    const list = eligible.length ? eligible : pool.filter((t) => !this.isDisliked(t))
    if (!list.length) return null
    return this.weightedChoice(list)
  }

  pickSeeds(source: Service, fallbacks: Track[], count: number): Track[] {
    const picked: Track[] = []
    const pickedIds = new Set<string>()
    for (let i = 0; i < count; i++) {
      const next = this.pickSeedInternal(source, fallbacks, pickedIds)
      if (!next) break
      picked.push(next)
      pickedIds.add(next.id)
    }
    return picked
  }

  private pickSeedInternal(source: Service, fallbacks: Track[], excludeIds: Set<string>): Track | null {
    let used = this.usedSeedIds.get(source)
    if (!used) {
      used = new Set()
      this.usedSeedIds.set(source, used)
    }
    const pref = (this.preferredSeeds.get(source) ?? []).filter((t) => !used!.has(t.id) && !excludeIds.has(t.id) && !this.isSuppressed(t))
    if (pref.length) {
      used.add(pref[0].id)
      return pref[0]
    }
    const freshStrict = fallbacks.filter((t) => !used!.has(t.id) && !excludeIds.has(t.id) && !this.isSuppressed(t) && !this.pivotedAnchorIds.has(t.id))
    const fresh = freshStrict.length ? freshStrict : fallbacks.filter((t) => !used!.has(t.id) && !excludeIds.has(t.id) && !this.isDisliked(t))
    if (fresh.length) {
      const chosen = this.weightedChoice(fresh)
      used.add(chosen.id)
      return chosen
    }
    const poolMap = new Map<string, Track>()
    for (const t of [...(this.preferredSeeds.get(source) ?? []), ...fallbacks]) {
      if (!excludeIds.has(t.id) && !this.isDisliked(t)) poolMap.set(t.id, t)
    }
    const pool = [...poolMap.values()]
    if (!pool.length) return null
    const keep = [...used].slice(-Math.min(8, Math.floor(pool.length / 2)))
    used.clear()
    for (const id of keep) used.add(id)
    const cands = pool.filter((t) => !used!.has(t.id))
    const chosen = this.weightedChoice(cands.length ? cands : pool)
    used.add(chosen.id)
    return chosen
  }

  private weightedChoice(candidates: Track[]): Track {
    if (candidates.length === 1) return candidates[0]
    let total = 0
    const weights = candidates.map((c) => {
      const w = Math.pow(seedWeight(this.tasteProfile, c), 0.9)
      total += w
      return w
    })
    if (total <= 0) return candidates[Math.floor(this.rand() * candidates.length)]
    let draw = this.rand() * total
    for (let i = 0; i < candidates.length; i++) {
      draw -= weights[i]
      if (draw <= 0) return candidates[i]
    }
    return candidates[candidates.length - 1]
  }

  serviceBanditMeans(sources: Service[]): Record<string, number> {
    const out: Record<string, number> = {}
    for (const s of sources) {
      const a = this.banditAlpha.get(s) ?? MultiWaveEngine.PRIOR_ALPHA
      const b = this.banditBeta.get(s) ?? MultiWaveEngine.PRIOR_BETA
      out[s] = a / (a + b)
    }
    return out
  }

  serviceTargetShares(activeSources: Service[]): Map<Service, number> {
    const out = new Map<Service, number>()
    if (!activeSources.length) return out
    if (activeSources.length === 1) {
      out.set(activeSources[0], 1)
      return out
    }
    if (!this.hasFeedback) {
      const eq = 1 / activeSources.length
      for (const s of activeSources) out.set(s, eq)
      return out
    }
    const raw = new Map<Service, number>()
    let sum = 0
    for (const s of activeSources) {
      const a = this.banditAlpha.get(s) ?? MultiWaveEngine.PRIOR_ALPHA
      const b = this.banditBeta.get(s) ?? MultiWaveEngine.PRIOR_BETA
      const mean = a / (a + b)
      const draw = this.sampleBeta(a, b)
      const v = Math.max(0.05, 0.65 * mean + 0.35 * draw)
      raw.set(s, v)
      sum += v
    }
    const minShare = activeSources.length === 2 ? 0.25 : activeSources.length === 3 ? 0.18 : 0.15
    const maxShare = activeSources.length === 2 ? 0.75 : activeSources.length === 3 ? 0.55 : 0.5
    let cSum = 0
    const clamped = new Map<Service, number>()
    for (const [s, v] of raw) {
      const c = Math.min(maxShare, Math.max(minShare, v / sum))
      clamped.set(s, c)
      cSum += c
    }
    for (const [s, v] of clamped) out.set(s, v / cSum)
    return out
  }

  private sampleBeta(alpha: number, beta: number): number {
    const x = this.sampleGamma(alpha)
    const y = this.sampleGamma(beta)
    return x + y <= 0 ? 0.5 : x / (x + y)
  }

  private sampleGamma(shape: number): number {
    if (shape < 1) {
      const u = Math.max(1e-9, this.rand())
      return this.sampleGamma(shape + 1) * Math.pow(u, 1 / shape)
    }
    const d = shape - 1 / 3
    const c = 1 / Math.sqrt(9 * d)
    for (let i = 0; i < 32; i++) {
      const u1 = Math.max(1e-9, this.rand())
      const u2 = this.rand()
      const z = Math.sqrt(-2 * Math.log(u1)) * Math.cos(2 * Math.PI * u2)
      const vBase = 1 + c * z
      if (vBase > 0) {
        const v = vBase * vBase * vBase
        const u = Math.max(1e-9, this.rand())
        if (u < 1 - 0.0331 * z * z * z * z || Math.log(u) < 0.5 * z * z + d * (1 - v + Math.log(v))) {
          return d * v
        }
      }
    }
    return shape
  }

  mix(
    byService: Map<Service, Track[]>,
    targetCount: number,
    comfortFavoriteIds: Set<string> = this.tasteProfile.favoriteIds,
  ): Track[] {
    if (targetCount <= 0 || byService.size === 0) return []

    const fpSources = new Map<string, Set<Service>>()
    const artistSources = new Map<string, Set<Service>>()
    for (const [svc, list] of byService) {
      for (const track of list) {
        const fp = waveTrackFingerprint(track)
        let fSet = fpSources.get(fp)
        if (!fSet) {
          fSet = new Set()
          fpSources.set(fp, fSet)
        }
        fSet.add(svc)
        const art = waveLeadArtistKey(track)
        if (art.length >= 2) {
          let aSet = artistSources.get(art)
          if (!aSet) {
            aSet = new Set()
            artistSources.set(art, aSet)
          }
          aSet.add(svc)
        }
      }
    }

    const anchor = this.currentAnchor
    const anchorArtist = anchor ? waveLeadArtistKey(anchor) : ''
    const maxComfort = Math.max(1, Math.round(targetCount * MultiWaveEngine.COMFORT_FAVORITE_SHARE))

    const collect = (relaxHistory: boolean, enforceArtistCap: boolean, enforceHygiene: boolean): Track[] => {
      if (relaxHistory) {
        const keepIds = [...this.seenIds].slice(-MultiWaveEngine.RECENT_BLOCKED)
        this.seenIds.clear()
        for (const id of keepIds) this.seenIds.add(id)
        const keepFps = [...this.seenFingerprints].slice(-MultiWaveEngine.RECENT_BLOCKED * 2)
        this.seenFingerprints.clear()
        for (const fp of keepFps) this.seenFingerprints.add(fp)
      }

      const scoredAll: ScoredCandidate[] = []
      for (const [svc, list] of byService) {
        list.forEach((track, rank) => {
          if (this.isDisliked(track)) return
          if (enforceHygiene && this.isSkippedArtist(track)) return
          if (this.seenIds.has(track.id)) return
          const fps = waveTrackFingerprints(track)
          for (const fp of fps) if (this.seenFingerprints.has(fp)) return

          const hygienePenalty = waveHygienePenalty(track, anchor)
          if (enforceHygiene && hygienePenalty >= MultiWaveEngine.HARD_HYGIENE_PENALTY) return

          const artist = waveLeadArtistKey(track)
          if (enforceArtistCap && artist.length >= 2 && this.recentArtists.includes(artist)) return

          const rankScore = 1 / Math.sqrt(rank + 1)
          const trackConsensus = (fpSources.get(waveTrackFingerprint(track))?.size ?? 0) >= 2 ? 0.42 : 0
          const artistConsensus = artist.length >= 2 && (artistSources.get(artist)?.size ?? 0) >= 2 ? 0.18 : 0
          const tasteBonus = 0.22 * (artist.length >= 2 ? (this.tasteProfile.artistAffinity.get(artist) ?? 0) : 0)
          const skipPenalty = artist.length >= 2 && this.skippedArtists.has(artist) ? 0.45 : 0
          const rIdx = artist.length >= 2 ? this.recentArtists.indexOf(artist) : -1
          const recentPenalty = rIdx >= 0 ? (0.32 * (rIdx + 1)) / Math.max(1, this.recentArtists.length) : 0
          const isComfort = comfortFavoriteIds.has(track.id)
          const comfortBonus = isComfort ? 0.08 : 0
          const anchorPenalty = anchorArtist.length >= 2 && artist === anchorArtist && enforceArtistCap ? 0.2 : 0
          const jitter = this.rand() * 0.09

          const score =
            rankScore + trackConsensus + artistConsensus + tasteBonus + comfortBonus - hygienePenalty - skipPenalty - recentPenalty - anchorPenalty + jitter

          scoredAll.push({ service: svc, track, score, isComfortFavorite: isComfort, fps, artistKey: artist })
        })
      }

      if (!scoredAll.length) return []
      scoredAll.sort((a, b) => b.score - a.score)

      const batchIds = new Set<string>()
      const batchFps = new Set<string>()
      const artistCounts = new Map<string, number>()
      const queues = new Map<Service, ScoredCandidate[]>()

      for (const cand of scoredAll) {
        if (batchIds.has(cand.track.id)) continue
        let dup = false
        for (const fp of cand.fps) {
          if (batchFps.has(fp)) {
            dup = true
            break
          }
        }
        if (dup) continue
        if (enforceArtistCap && cand.artistKey.length >= 2) {
          const c = artistCounts.get(cand.artistKey) ?? 0
          if (c >= 1) continue
          artistCounts.set(cand.artistKey, c + 1)
        }
        batchIds.add(cand.track.id)
        for (const fp of cand.fps) batchFps.add(fp)
        let q = queues.get(cand.service)
        if (!q) {
          q = []
          queues.set(cand.service, q)
        }
        q.push(cand)
      }

      const activeSources = [...queues.keys()]
      for (let i = activeSources.length - 1; i > 0; i--) {
        const j = Math.floor(this.rand() * (i + 1))
        ;[activeSources[i], activeSources[j]] = [activeSources[j], activeSources[i]]
      }
      if (!activeSources.length) return []

      const shares = this.serviceTargetShares(activeSources)
      const deficits = new Map<Service, number>()
      activeSources.forEach((s, idx) => deficits.set(s, (shares.get(s) ?? 0.25) - idx * 1e-4))

      const out: Track[] = []
      let comfortUsed = 0
      let lastSource: Service | null = null
      let streak = 0

      while (out.length < targetCount && activeSources.length > 0) {
        for (const s of activeSources) {
          deficits.set(s, (deficits.get(s) ?? 0) + (shares.get(s) ?? 1 / activeSources.length))
        }
        const eligible = activeSources.filter((s) => {
          const q = queues.get(s)
          return q && q.length > 0 && (activeSources.length === 1 || s !== lastSource || streak < MultiWaveEngine.MAX_SERVICE_STREAK)
        })
        const pool = eligible.length ? eligible : activeSources.filter((s) => (queues.get(s)?.length ?? 0) > 0)
        if (!pool.length) break
        let chosenSource = pool[0]
        let bestDef = deficits.get(chosenSource) ?? -Infinity
        for (let i = 1; i < pool.length; i++) {
          const d = deficits.get(pool[i]) ?? -Infinity
          if (d > bestDef) {
            bestDef = d
            chosenSource = pool[i]
          }
        }

        const q = queues.get(chosenSource)!
        let picked: ScoredCandidate
        if (enforceArtistCap && comfortUsed >= maxComfort) {
          const freshIdx = q.findIndex((c) => !c.isComfortFavorite)
          picked = freshIdx >= 0 ? q.splice(freshIdx, 1)[0] : q.shift()!
        } else {
          picked = q.shift()!
        }

        out.push(picked.track)
        if (picked.isComfortFavorite) comfortUsed++
        this.seenIds.add(picked.track.id)
        for (const fp of picked.fps) this.seenFingerprints.add(fp)
        if (picked.artistKey.length >= 2) this.rememberRecentArtist(picked.artistKey)

        deficits.set(chosenSource, (deficits.get(chosenSource) ?? 0) - 1)
        if (chosenSource === lastSource) streak++
        else {
          lastSource = chosenSource
          streak = 1
        }
        if (q.length === 0) {
          const idx = activeSources.indexOf(chosenSource)
          if (idx >= 0) activeSources.splice(idx, 1)
        }
      }

      this.trimHistory()
      return out
    }

    const first = collect(false, true, true)
    if (first.length >= targetCount) return first
    const combined = [...first]
    if (combined.length < targetCount) {
      combined.push(...collect(false, false, true).slice(0, targetCount - combined.length))
    }
    if (combined.length < targetCount) {
      combined.push(...collect(false, false, false).slice(0, targetCount - combined.length))
    }
    if (combined.length === 0) {
      combined.push(...collect(true, false, false).slice(0, targetCount))
    }
    return combined
  }
}
