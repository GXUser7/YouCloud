// Multi-band audio analysis for «Волна в плеере»: designed to stay alive and musical across
// every genre — from sparse acoustic intros and 4/4 electronic drops to brickwalled -5 LUFS
// metal walls of sound, double-kick passages and blastbeats, regardless of player volume.
//
// Pure TypeScript with no DOM/Svelte dependencies so both hearing.ts and Node tests execute the
// exact same DSP code.

export const BANDS = 32

export const BAND_EDGES = Array.from({ length: BANDS + 1 }, (_, i) => 40 * Math.pow(14000 / 40, i / BANDS))

export type Levels = {
  /** Low-end impact (kick / 808 attack / floor tom): 0..1 with fast rise and punchy decay. */
  punch: number
  /** True on frames where a fresh low-end transient fired. */
  kick: boolean
  /** Mid/upper-mid attack (snare crack / guitar chug / kick beater click / riff accent): 0..1. */
  snap: number
  /** True on frames where a fresh snare/riff transient fired. */
  hit: boolean
  /** High-frequency burst (crash / hi-hat / china / distortion fizz): 0..1. */
  spark: number
  /** Low body (32–155 Hz): 0..1. */
  bass: number
  /** Guitars, snare body, vocals and upper-mid presence (155–3400 Hz): 0..1. */
  mid: number
  /** Cymbals, hats and air (3400–14000 Hz): 0..1. */
  high: number
  /** Overall musical intensity/density (loudness + spectral fill + activity): 0..1. */
  drive: number
  /** Continuous broadband spectral change rate (keeps fast riffs & blastbeats visibly alive): 0..1. */
  flux: number
  /** 32-band relief + local-impulse spectrum from 40 Hz to 14 kHz. */
  bands: Float32Array
  /** 1 while playing, easing toward 0 on pause. */
  energy: number
  /** Whether these readings came from live audio, or from organic fallback breathing. */
  heard: boolean
}

export type AnalyzedFrame = {
  bass: number
  mid: number
  high: number
  punch: number
  kick: boolean
  snap: number
  hit: boolean
  spark: boolean | number
  drive: number
  flux: number
  bands: Float32Array
  heard: boolean
}

type BandTracker = {
  meanDb: number
  spreadDb: number
}

type FluxChannel = {
  base: number
  dev: number
  refractory: number
  impulse: number
}

export type HearingEngine = {
  initialized: boolean
  trackPeakDb: number
  fluxActivity: number
  sub: BandTracker
  body: BandTracker
  presence: BandTracker
  high: BandTracker
  slowBands: Float32Array
  bandSpread: Float32Array
  prevOnset1: Float32Array | null
  prevOnset2: Float32Array | null
  lowCh: FluxChannel
  midCh: FluxChannel
  highCh: FluxChannel
  /** Reusable output buffers (zero GC churn per frame). */
  bandsOut: Float32Array
  bandDbScratch: Float32Array
  result: {
    bass: number
    mid: number
    high: number
    punch: number
    kick: boolean
    snap: number
    hit: boolean
    spark: number
    drive: number
    flux: number
    bands: Float32Array
    heard: boolean
  }
}

const FLOOR_DB = -96
const SILENT_DB = -86
const BAND_GATE_DB = -78

const clamp = (v: number) => (v <= 0 ? 0 : v >= 1 ? 1 : v)
const ease = (v: number, to: number, dt: number, up: number, down: number) =>
  v + (to - v) * (1 - Math.exp(-dt * (to > v ? up : down)))

function makeBandTracker(): BandTracker {
  return { meanDb: NaN, spreadDb: 3.2 }
}

function makeFluxChannel(): FluxChannel {
  return { base: 0, dev: 0, refractory: 1, impulse: 0 }
}

export function createHearingEngine(): HearingEngine {
  const bandsOut = new Float32Array(BANDS)
  return {
    initialized: false,
    trackPeakDb: NaN,
    fluxActivity: 0,
    sub: makeBandTracker(),
    body: makeBandTracker(),
    presence: makeBandTracker(),
    high: makeBandTracker(),
    slowBands: new Float32Array(BANDS).fill(NaN),
    bandSpread: new Float32Array(BANDS).fill(3),
    prevOnset1: null,
    prevOnset2: null,
    lowCh: makeFluxChannel(),
    midCh: makeFluxChannel(),
    highCh: makeFluxChannel(),
    bandsOut,
    bandDbScratch: new Float32Array(BANDS),
    result: {
      bass: 0,
      mid: 0,
      high: 0,
      punch: 0,
      kick: false,
      snap: 0,
      hit: false,
      spark: 0,
      drive: 0,
      flux: 0,
      bands: bandsOut,
      heard: false,
    },
  }
}

export function resetHearingEngine(engine: HearingEngine) {
  engine.initialized = false
  engine.trackPeakDb = NaN
  engine.fluxActivity = 0
  for (const t of [engine.sub, engine.body, engine.presence, engine.high]) {
    t.meanDb = NaN
    t.spreadDb = 3.2
  }
  engine.slowBands.fill(NaN)
  engine.bandSpread.fill(3)
  engine.prevOnset1 = null
  engine.prevOnset2 = null
  for (const ch of [engine.lowCh, engine.midCh, engine.highCh]) {
    ch.base = 0
    ch.dev = 0
    ch.refractory = 1
    ch.impulse = 0
  }
  engine.bandsOut.fill(0)
  const r = engine.result
  r.bass = r.mid = r.high = r.punch = r.snap = r.spark = r.drive = r.flux = 0
  r.kick = r.hit = r.heard = false
}

/** Converts linear FFT magnitudes into dBFS in-place (or into [out]) for tests/helpers. */
export function linearToDb(linear: Float32Array, out = new Float32Array(linear.length)): Float32Array {
  for (let i = 0; i < linear.length; i++) {
    const v = linear[i]
    out[i] = v > 1e-6 ? Math.max(FLOOR_DB, 20 * Math.log10(v)) : FLOOR_DB
  }
  return out
}

/** Mean band power in dBFS across bins covering [from..to) Hz; [dbBins] are dBFS per bin. */
function bandPowerFromDb(dbBins: Float32Array, from: number, to: number, hz: number): number {
  const a = Math.max(1, Math.floor(from / hz))
  const z = Math.max(a, Math.min(dbBins.length - 1, Math.ceil(to / hz) - 1))
  let powerSum = 0
  for (let i = a; i <= z; i++) {
    const db = dbBins[i]
    if (Number.isFinite(db) && db > FLOOR_DB) powerSum += Math.pow(10, db * 0.1)
  }
  const mean = powerSum / (z - a + 1)
  return mean > 1e-12 ? 10 * Math.log10(mean) : FLOOR_DB
}

/**
 * Positive log-spectral flux in dB for [from..to) Hz.
 * Uses a hybrid of mean positive rise and L2 (RMS) positive rise so a sharp snare crack,
 * kick click or guitar chug standing on a few bins cuts cleanly through a dense wall of guitars.
 */
function rangeLogFlux(
  curDb: Float32Array,
  prev1: Float32Array,
  prev2: Float32Array | null,
  from: number,
  to: number,
  hz: number,
  gateDb: number,
  prev2Weight: number,
): number {
  const a = Math.max(1, Math.floor(from / hz))
  const z = Math.max(a, Math.min(curDb.length - 1, Math.ceil(to / hz) - 1))
  const count = z - a + 1
  let sum = 0
  let sq = 0
  let peak = 0
  for (let i = a; i <= z; i++) {
    const c = Number.isFinite(curDb[i]) ? Math.max(FLOOR_DB, curDb[i]) : FLOOR_DB
    if (c <= gateDb) continue
    const p1 = prev1[i]
    const ref = prev2 && prev2Weight > 0 ? p1 * (1 - prev2Weight) + Math.max(p1, prev2[i]) * prev2Weight : p1
    // Clamp baseline below gateDb so silence-to-signal jumps stay bounded instead of spiking to +90 dB.
    const d = c - Math.max(gateDb - 6, ref)
    if (d > 0) {
      sum += d
      sq += d * d
      if (d > peak) peak = d
    }
  }
  const mean = sum / count
  const rms = Math.sqrt(sq / count)
  return 0.45 * mean + 0.45 * rms + 0.1 * peak
}

function updateBandLevel(
  db: number,
  tracker: BandTracker,
  trackPeakDb: number,
  macro: number,
  dt: number,
  fastTau = 1.65,
  spreadTau = 2.4,
): number {
  if (!Number.isFinite(tracker.meanDb)) {
    tracker.meanDb = db
    tracker.spreadDb = 3.2
  } else {
    tracker.meanDb += (db - tracker.meanDb) * (1 - Math.exp(-dt / fastTau))
    const absDelta = Math.abs(db - tracker.meanDb)
    tracker.spreadDb += (absDelta - tracker.spreadDb) * (1 - Math.exp(-dt / spreadTau))
  }
  if (db < BAND_GATE_DB) return 0

  // Auto-spread: on a brickwalled -5 LUFS metal mix where a band only swings ±2 dB,
  // effectiveSpread tightens to ~1.7 dB so every riff accent and drum hit still swings widely.
  const effectiveSpread = Math.max(1.65, Math.min(9.0, tracker.spreadDb))
  const z = (db - tracker.meanDb) / (effectiveSpread * 1.65)
  const local = clamp(0.46 + z * 0.46)

  // Honest macro presence relative to the track's own ceiling so intros/outros stay calm and drops lift.
  const refFloor = Math.max(BAND_GATE_DB, trackPeakDb - 28)
  const presence = clamp((db - refFloor) / 24)
  const base = presence * (0.34 + 0.66 * macro)
  return clamp(base * (0.34 + 0.88 * local) + 0.16 * Math.max(0, local - 0.52) * macro)
}

function updateFluxChannel(
  ch: FluxChannel,
  flux: number,
  bandDb: number,
  gateDb: number,
  hasPrev: boolean,
  dt: number,
  minJumpDb: number,
  minRefractory: number,
  decayTau: number,
  sens: number,
): boolean {
  const thresh = ch.base + sens * ch.dev + minJumpDb
  const fired = hasPrev && ch.refractory >= minRefractory && flux > thresh && bandDb > gateDb
  const strength = fired ? clamp((flux - thresh) / Math.max(2.2, minJumpDb * 1.8 + ch.dev * 2.2)) : 0

  // Cap outliers before updating the rolling floor so machine-gun double-kick or snare rolls
  // never inflate the threshold and blind the detector on subsequent hits.
  const capped = Math.min(flux, ch.base + Math.max(ch.dev * 1.8, minJumpDb * 1.15))
  ch.base = ease(ch.base, capped, dt, 1 / 0.9, 1 / 0.55)
  ch.dev = ease(ch.dev, Math.abs(capped - ch.base), dt, 1 / 1.0, 1 / 0.55)
  ch.refractory = fired ? 0 : ch.refractory + dt

  const decayed = ch.impulse * Math.exp(-dt / decayTau)
  if (fired) {
    ch.impulse = Math.max(decayed, 0.7 + 0.3 * strength)
  } else {
    // Continuous sub-threshold micro-pulse: even in a 240 BPM blastbeat between refractory windows,
    // energetic spectral surges still gently feed the impulse envelope instead of flatlining.
    const subPulse = bandDb > gateDb && flux > ch.base + minJumpDb * 0.55
      ? 0.42 * clamp((flux - ch.base) / Math.max(2.5, minJumpDb * 2.4))
      : 0
    ch.impulse = Math.max(decayed, subPulse)
  }
  return fired
}

/**
 * Analyze one pair of dBFS FFT frames:
 * - [levelDb]: slightly smoothed 2048-FFT spectrum for stable musical band levels & 32-band relief
 * - [onsetDb]: unsmoothed 1024-FFT spectrum for razor-sharp kick/snare/riff/cymbal transients
 */
export function analyzeHearingDb(
  engine: HearingEngine,
  levelDb: Float32Array,
  onsetDb: Float32Array,
  sampleRate: number,
  dtRaw: number,
): HearingEngine['result'] {
  const dt = Math.min(0.1, Math.max(0.001, dtRaw))
  const levelHz = sampleRate / Math.max(2, levelDb.length * 2)
  const onsetHz = sampleRate / Math.max(2, onsetDb.length * 2)

  // 4 contiguous bands with no dead gap (155–550 Hz captures snare body & metal guitar palm-mutes!).
  const subDb = bandPowerFromDb(levelDb, 32, 155, levelHz)
  const bodyDb = bandPowerFromDb(levelDb, 155, 550, levelHz)
  const presDb = bandPowerFromDb(levelDb, 550, 3400, levelHz)
  const highDb = bandPowerFromDb(levelDb, 3400, 14000, levelHz)

  const heard = subDb > SILENT_DB || bodyDb > SILENT_DB || presDb > SILENT_DB || highDb > SILENT_DB
  const res = engine.result

  if (!heard) {
    res.heard = false
    res.kick = false
    res.hit = false
    res.punch *= Math.exp(-dt / 0.16)
    res.snap *= Math.exp(-dt / 0.14)
    res.spark *= Math.exp(-dt / 0.11)
    res.bass = res.mid = res.high = res.drive = res.flux = 0
    engine.bandsOut.fill(0)
    return res
  }

  // Broadband musical frame power in dBFS.
  const framePower =
    0.32 * Math.pow(10, subDb * 0.1) +
    0.28 * Math.pow(10, bodyDb * 0.1) +
    0.26 * Math.pow(10, presDb * 0.1) +
    0.14 * Math.pow(10, highDb * 0.1)
  const frameDb = framePower > 1e-12 ? 10 * Math.log10(framePower) : FLOOR_DB

  // Track-level loudness ceiling: starts with a gentle floor anchor (-32 dB) so a quiet opening
  // verse reads calm before the drop, yet slowly relaxes downward for genuinely quiet tracks.
  if (!Number.isFinite(engine.trackPeakDb)) {
    engine.trackPeakDb = Math.max(frameDb, -32)
  } else if (frameDb > engine.trackPeakDb) {
    engine.trackPeakDb = ease(engine.trackPeakDb, frameDb, dt, 7, 1)
  } else {
    const targetPeak = Math.max(frameDb, -62)
    engine.trackPeakDb = Math.max(targetPeak, engine.trackPeakDb - dt * 0.9)
  }

  const absLoud = clamp((frameDb - -62) / 34)
  const relLoud = clamp((frameDb - (engine.trackPeakDb - 24)) / 22)
  // For genuinely quiet tracks whose ceiling already settled low, keep relative responsiveness alive.
  const quietBoost = engine.trackPeakDb < -40 ? clamp((-40 - engine.trackPeakDb) / 18) : 0
  const macro = clamp((0.52 + 0.33 * quietBoost) * relLoud + (0.48 - 0.33 * quietBoost) * absLoud)

  const bass = updateBandLevel(subDb, engine.sub, engine.trackPeakDb, macro, dt, 1.5, 2.2)
  const body = updateBandLevel(bodyDb, engine.body, engine.trackPeakDb, macro, dt, 1.6, 2.3)
  const pres = updateBandLevel(presDb, engine.presence, engine.trackPeakDb, macro, dt, 1.5, 2.2)
  const high = updateBandLevel(highDb, engine.high, engine.trackPeakDb, macro, dt, 1.4, 2.0)
  // Mid responds immediately to whichever is alive right now: heavy palm-mute chugs (body) or
  // screaming guitars/vocals/snare crack (presence).
  const mid = clamp(0.55 * Math.max(body, pres) + 0.45 * (0.5 * body + 0.5 * pres))

  // — 32-band live spectrum (relief + psychoacoustic tilt + local burst) —
  const bDb = engine.bandDbScratch
  let sumBandDb = 0
  let activeCount = 0
  let filledBands = 0
  for (let j = 0; j < BANDS; j++) {
    const db = bandPowerFromDb(levelDb, BAND_EDGES[j], BAND_EDGES[j + 1], levelHz)
    bDb[j] = db
    if (db > BAND_GATE_DB) {
      sumBandDb += db
      activeCount++
      if (db > frameDb - 20) filledBands++
    }
  }
  const meanSpecDb = activeCount > 0 ? sumBandDb / activeCount : FLOOR_DB
  const spectralDensity = filledBands / BANDS

  for (let j = 0; j < BANDS; j++) {
    const db = bDb[j]
    if (!Number.isFinite(engine.slowBands[j])) {
      engine.slowBands[j] = db
      engine.bandSpread[j] = 3
    } else {
      engine.slowBands[j] += (db - engine.slowBands[j]) * (1 - Math.exp(-dt / 2.2))
      engine.bandSpread[j] += (Math.abs(db - engine.slowBands[j]) - engine.bandSpread[j]) * (1 - Math.exp(-dt / 2.6))
    }
    if (db < BAND_GATE_DB) {
      engine.bandsOut[j] = 0
      continue
    }
    const u = j / (BANDS - 1)
    // Gentle upward pink-noise tilt (+9 dB across the spectrum) so guitars and cymbals stand tall
    // beside sub-bass instead of getting buried at the bottom of Tide.
    const tiltedDb = db + u * 9
    const relief = clamp(0.5 + (tiltedDb - (meanSpecDb + 3.5)) / 24)
    const spread = Math.max(1.8, Math.min(8.5, engine.bandSpread[j]))
    const burst = clamp(0.45 + (db - engine.slowBands[j]) / (spread * 1.85) * 0.48)
    const bandPresence = clamp((db - Math.max(BAND_GATE_DB, engine.trackPeakDb - 32)) / 26)
    engine.bandsOut[j] = clamp(bandPresence * (0.28 + 0.72 * macro) * (0.48 * relief + 0.68 * burst))
  }

  // — Multi-band log-spectral SuperFlux onset detection —
  const onsetLen = onsetDb.length
  const hasPrev = engine.prevOnset1 !== null && engine.prevOnset1.length === onsetLen
  const gateDb = Math.max(BAND_GATE_DB, engine.trackPeakDb - 40)

  let lowFlux = 0
  let midFlux = 0
  let highFlux = 0
  let kick = false
  let hit = false

  if (hasPrev) {
    lowFlux = rangeLogFlux(onsetDb, engine.prevOnset1!, null, 35, 160, onsetHz, gateDb, 0)
    midFlux = rangeLogFlux(onsetDb, engine.prevOnset1!, engine.prevOnset2, 160, 3600, onsetHz, gateDb, 0.3)
    highFlux = rangeLogFlux(onsetDb, engine.prevOnset1!, engine.prevOnset2, 3600, 14000, onsetHz, gateDb, 0.3)

    // Kick: 95 ms refractory catches double-bass metal up to ~315 BPM 8ths / ~158 BPM 16ths.
    kick = updateFluxChannel(engine.lowCh, lowFlux, subDb, gateDb, true, dt, 1.35, 0.095, 0.17, 1.55)
    // Snare / guitar chug / kick click: 85 ms refractory catches fast metal fills and riffs.
    const midBandDb = Math.max(bodyDb, presDb)
    hit = updateFluxChannel(engine.midCh, midFlux, midBandDb, gateDb, true, dt, 1.05, 0.085, 0.14, 1.45)
    // Cymbals / hats / crashes.
    updateFluxChannel(engine.highCh, highFlux, highDb, gateDb, true, dt, 1.15, 0.075, 0.11, 1.4)
  } else {
    // Decay impulses cleanly on first frame after reset.
    engine.lowCh.impulse *= Math.exp(-dt / 0.17)
    engine.midCh.impulse *= Math.exp(-dt / 0.14)
    engine.highCh.impulse *= Math.exp(-dt / 0.11)
  }

  // Store 2-frame history (clamped finite dB) for SuperFlux.
  if (!engine.prevOnset1 || engine.prevOnset1.length !== onsetLen) {
    engine.prevOnset1 = new Float32Array(onsetLen)
    engine.prevOnset2 = new Float32Array(onsetLen)
    for (let i = 0; i < onsetLen; i++) {
      const v = Number.isFinite(onsetDb[i]) ? Math.max(FLOOR_DB, onsetDb[i]) : FLOOR_DB
      engine.prevOnset1[i] = v
      engine.prevOnset2[i] = v
    }
  } else {
    engine.prevOnset2!.set(engine.prevOnset1)
    for (let i = 0; i < onsetLen; i++) {
      engine.prevOnset1[i] = Number.isFinite(onsetDb[i]) ? Math.max(FLOOR_DB, onsetDb[i]) : FLOOR_DB
    }
  }

  // Continuous spectral turbulence & overall musical drive.
  const rawFlux = clamp((0.34 * lowFlux + 0.46 * midFlux + 0.2 * highFlux) / 3.8)
  engine.fluxActivity = ease(engine.fluxActivity, rawFlux, dt, 5.5, 1.1)
  const drive = clamp(macro * (0.42 + 0.4 * spectralDensity + 0.36 * engine.fluxActivity))

  // In brickwalled metal where sub-bass is saturated by guitars/bass, a sharp mid-range snare/click
  // hit can also give a subtle secondary nudge to punch so heavy breakdowns feel weighty.
  const punch = clamp(Math.max(engine.lowCh.impulse, engine.midCh.impulse * 0.28 * bass))
  const snap = clamp(engine.midCh.impulse)
  const spark = clamp(engine.highCh.impulse)

  engine.initialized = true
  res.bass = bass
  res.mid = mid
  res.high = high
  res.punch = punch
  res.kick = kick
  res.snap = snap
  res.hit = hit
  res.spark = spark
  res.drive = drive
  res.flux = rawFlux
  res.heard = true
  return res
}

/** Convenience helper for linear-magnitude FFT inputs (used by tests and offline tools). */
export function analyzeHearingLinear(
  engine: HearingEngine,
  levelLinear: Float32Array,
  onsetLinear: Float32Array,
  sampleRate: number,
  dt: number,
): HearingEngine['result'] {
  return analyzeHearingDb(engine, linearToDb(levelLinear), linearToDb(onsetLinear), sampleRate, dt)
}
