// Zero-latency, instrument-separated DSP for «Волна в плеере».
//
// Design goal: the listener's eye must lock onto the exact instruments they hear — kick & bass,
// guitars/vocals, snare backbeat, and cymbals — with 0-frame attack latency and zero false
// "machine-gun" jitter on brickwalled distorted metal.
//
// Pure TypeScript with no DOM/Svelte dependencies so hearing.ts and Node tests run identical DSP.

export const BANDS = 32

export const BAND_EDGES = Array.from({ length: BANDS + 1 }, (_, i) => 40 * Math.pow(14000 / 40, i / BANDS))

export type Levels = {
  /** Instant kick-drum impulse (0..1): peaks on the exact kick frame, decays cleanly in ~115 ms. */
  punch: number
  /** True on the exact frame a kick drum transient fires. */
  kick: boolean
  /** Instant snare / sharp riff-accent impulse (0..1): peaks on the exact snare frame, decays in ~95 ms. */
  snap: number
  /** True on the exact frame a snare / strong percussive hit fires. */
  hit: boolean
  /** Instant cymbal / hi-hat transient spark (0..1). */
  spark: number
  /** Low-end body (35–145 Hz: kick body & bass guitar): 0..1. */
  bass: number
  /** Mid-range body (160–2800 Hz: distorted guitars, vocals, snare body): 0..1. */
  mid: number
  /** High-end air & cymbals (4000–13500 Hz: hi-hat, crash, ride, vocal sibilance): 0..1. */
  high: number
  /** Overall section loudness / intensity relative to the track (quiet verse vs loud chorus): 0..1. */
  drive: number
  /** Smooth harmonic movement in the guitar/vocal range (for subtle organic drift, never jitter): 0..1. */
  flux: number
  /** 32-band live spectrum (40 Hz .. 14 kHz) with instant attack & clean musical release. */
  bands: Float32Array
  /** 1 while playing, easing smoothly to 0 on pause. */
  energy: number
  /** Whether these readings came from live audio, or from calm fallback breathing. */
  heard: boolean
}

type AsymmetricBand = {
  /** Tracks the lower-middle background floor of the current section (falls fast, rises slowly). */
  floorDb: number
  /** Tracks recent peak height above floor so compressed mixes still use full dynamic range. */
  spanDb: number
  /** Previous frame's dBFS for instant 1-frame rise detection. */
  prevDb: number
  /** Instant-attack, clean-release smoothed output level (0..1). */
  level: number
}

type HitDetector = {
  noiseMean: number
  noiseDev: number
  refractory: number
  impulse: number
}

export type HearingEngine = {
  initialized: boolean
  trackPeakDb: number
  sub: AsymmetricBand
  snareBody: AsymmetricBand
  guitar: AsymmetricBand
  snareCrack: AsymmetricBand
  high: AsymmetricBand
  kickDet: HitDetector
  snareDet: HitDetector
  cymbalDet: HitDetector
  bandFloorDb: Float32Array
  bandSpanDb: Float32Array
  bandsOut: Float32Array
  prevBandsDb: Float32Array | null
  /** Scratch array reused every frame (zero GC allocations). */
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
const GATE_DB = -78

const clamp = (v: number) => (v <= 0 ? 0 : v >= 1 ? 1 : v)
const ease = (v: number, to: number, dt: number, up: number, down: number) =>
  v + (to - v) * (1 - Math.exp(-dt * (to > v ? up : down)))

function makeBand(): AsymmetricBand {
  return { floorDb: NaN, spanDb: 6, prevDb: NaN, level: 0 }
}

function makeDetector(): HitDetector {
  return { noiseMean: 0, noiseDev: 0, refractory: 1, impulse: 0 }
}

export function createHearingEngine(): HearingEngine {
  const bandsOut = new Float32Array(BANDS)
  return {
    initialized: false,
    trackPeakDb: NaN,
    sub: makeBand(),
    snareBody: makeBand(),
    guitar: makeBand(),
    snareCrack: makeBand(),
    high: makeBand(),
    kickDet: makeDetector(),
    snareDet: makeDetector(),
    cymbalDet: makeDetector(),
    bandFloorDb: new Float32Array(BANDS).fill(NaN),
    bandSpanDb: new Float32Array(BANDS).fill(6),
    bandsOut,
    prevBandsDb: null,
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
  for (const b of [engine.sub, engine.snareBody, engine.guitar, engine.snareCrack, engine.high]) {
    b.floorDb = NaN
    b.spanDb = 6
    b.prevDb = NaN
    b.level = 0
  }
  for (const d of [engine.kickDet, engine.snareDet, engine.cymbalDet]) {
    d.noiseMean = 0
    d.noiseDev = 0
    d.refractory = 1
    d.impulse = 0
  }
  engine.bandFloorDb.fill(NaN)
  engine.bandSpanDb.fill(6)
  engine.bandsOut.fill(0)
  engine.prevBandsDb = null
  const r = engine.result
  r.bass = r.mid = r.high = r.punch = r.snap = r.spark = r.drive = r.flux = 0
  r.kick = r.hit = r.heard = false
}

/** Converts linear FFT magnitudes into dBFS (used by tests/helpers). */
export function linearToDb(linear: Float32Array, out = new Float32Array(linear.length)): Float32Array {
  for (let i = 0; i < linear.length; i++) {
    const v = linear[i]
    out[i] = v > 1e-6 ? Math.max(FLOOR_DB, 20 * Math.log10(v)) : FLOOR_DB
  }
  return out
}

/** Mean band power in dBFS across FFT bins covering [from..to) Hz. */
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
 * Updates one instrument band's asymmetric background floor and returns:
 * - jump: instantaneous positive 1-frame rise in dB
 * - above: height above the section's background bed in dB
 * - level: clean 0..1 envelope (instant attack, musical release, deadzone against distortion grit)
 */
function updateInstrumentBand(
  b: AsymmetricBand,
  db: number,
  trackPeakDb: number,
  macro: number,
  dt: number,
  deadzoneDb: number,
  minSpanDb: number,
  releaseRate: number,
): { jump: number; above: number; level: number } {
  const prev = Number.isFinite(b.prevDb) ? b.prevDb : db
  const jump = Math.max(0, db - prev)
  b.prevDb = db

  if (!Number.isFinite(b.floorDb)) {
    b.floorDb = db
    b.spanDb = minSpanDb + 2
  } else {
    // Asymmetric floor: drops quickly into rests/stop-times (0.35 s), rises slowly over sustained
    // beds (2.6 s) so drum hits sit clearly ABOVE the guitar wall instead of pulling the floor up.
    const tau = db < b.floorDb ? 0.35 : 2.6
    b.floorDb += (db - b.floorDb) * (1 - Math.exp(-dt / tau))
  }

  const above = Math.max(0, db - b.floorDb)
  // Track typical peak excursion above the floor so both dynamic (-14 LUFS) and brickwalled
  // (-5 LUFS) tracks map cleanly to 0..1 without magnifying tiny ±0.8 dB distortion noise.
  if (above > deadzoneDb) {
    const spanRate = above > b.spanDb ? 3.5 : 0.28
    b.spanDb += (Math.max(minSpanDb, Math.min(18, above)) - b.spanDb) * (1 - Math.exp(-dt * spanRate))
  } else {
    b.spanDb = Math.max(minSpanDb, b.spanDb - dt * 0.6)
  }

  let raw = 0
  if (db >= GATE_DB) {
    // Soft noise-gate deadzone: tiny ±0.7 dB distortion ripple stays calm instead of jittering.
    const cleanAbove = Math.max(0, above - deadzoneDb)
    const accent = clamp(cleanAbove / Math.max(minSpanDb, b.spanDb))
    const shapedAccent = Math.pow(accent, 1.15)

    // Honest sustained body (so a sustained 808 bass or held power-chord still holds weight,
    // while quiet verses and outros stay genuinely calm).
    const presence = clamp((db - Math.max(GATE_DB, trackPeakDb - 24)) / 20)
    const body = presence * (0.18 + 0.82 * macro)
    raw = clamp(body * 0.54 + shapedAccent * (0.16 + 0.72 * macro))
  }

  // Zero-latency attack (locks directly onto the exact hit frame) + clean musical release.
  if (raw > b.level) {
    b.level += (raw - b.level) * 0.92
  } else {
    b.level += (raw - b.level) * (1 - Math.exp(-dt * releaseRate))
  }
  return { jump, above, level: b.level }
}

/**
 * Clean percussive onset detector: fires ONLY on genuine musical hits (never on continuous
 * distortion fuzz), reaches peak intensity on the EXACT hit frame (0 ms lag), and decays cleanly.
 */
function updateDetector(
  det: HitDetector,
  score: number,
  bandDb: number,
  gateDb: number,
  hasPrev: boolean,
  dt: number,
  minThresh: number,
  sens: number,
  minRefractory: number,
  decayTau: number,
): boolean {
  const thresh = det.noiseMean + sens * det.noiseDev + minThresh
  const fired = hasPrev && det.refractory >= minRefractory && bandDb > gateDb && score > thresh
  const strength = fired ? clamp((score - thresh) / Math.max(2.6, minThresh * 1.4 + det.noiseDev * 1.8)) : 0

  // Update background noise statistics only from non-hit / capped frames so rapid drumming never
  // blinds the detector, yet continuous distortion texture raises noiseMean cleanly.
  const sample = fired ? Math.min(score, det.noiseMean + Math.max(det.noiseDev * 1.2, minThresh * 0.65)) : score
  det.noiseMean = ease(det.noiseMean, sample, dt, 1.2, 1.8)
  det.noiseDev = ease(det.noiseDev, Math.abs(sample - det.noiseMean), dt, 1.2, 1.8)
  det.refractory = fired ? 0 : det.refractory + dt

  const decayed = det.impulse * Math.exp(-dt / decayTau)
  det.impulse = fired ? Math.max(decayed, 0.62 + 0.38 * strength) : decayed
  return fired
}

/**
 * Analyze one unsmoothed dBFS FFT frame (2048-point at 48 kHz = ~21 ms center latency).
 * [onsetDb] may be the same buffer or a separate 1024-point unsmoothed buffer.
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

  // Instrument-aligned bands with perceptual +3 dB/octave pink-noise tilt compensation so
  // guitars, vocals, synths and cymbals (which naturally sit 10–24 dB below sub-bass in raw FFT)
  // drive the visuals with equal presence across the full 35 Hz – 14 kHz spectrum.
  const tilt = (rawDb: number, boostDb: number) => (rawDb > SILENT_DB ? rawDb + boostDb : FLOOR_DB)

  const subRaw = bandPowerFromDb(levelDb, 35, 120, levelHz)
  const snareBodyRaw = bandPowerFromDb(onsetDb, 150, 360, onsetHz)
  const guitarRaw = bandPowerFromDb(levelDb, 220, 2400, levelHz)
  const snareCrackRaw = bandPowerFromDb(onsetDb, 1700, 5200, onsetHz)
  const highRaw = bandPowerFromDb(levelDb, 4800, 13500, levelHz)

  const heard = subRaw > SILENT_DB || guitarRaw > SILENT_DB || snareCrackRaw > SILENT_DB || highRaw > SILENT_DB
  const res = engine.result

  if (!heard) {
    res.heard = false
    res.kick = false
    res.hit = false
    res.punch *= Math.exp(-dt / 0.11)
    res.snap *= Math.exp(-dt / 0.095)
    res.spark *= Math.exp(-dt / 0.08)
    res.bass = ease(res.bass, 0, dt, 10, 10)
    res.mid = ease(res.mid, 0, dt, 10, 10)
    res.high = ease(res.high, 0, dt, 12, 12)
    res.drive = ease(res.drive, 0, dt, 4, 4)
    res.flux = ease(res.flux, 0, dt, 6, 6)
    for (let j = 0; j < BANDS; j++) engine.bandsOut[j] *= Math.exp(-dt * 10)
    return res
  }

  // Perceptually balanced dB per voice (silence stays at FLOOR_DB so noise never gets boosted).
  const subDb = subRaw
  const snareBodyDb = tilt(snareBodyRaw, 3.5)
  const guitarDb = tilt(guitarRaw, 7)
  const snareCrackDb = tilt(snareCrackRaw, 10)
  const highDb = tilt(highRaw, 12.5)

  // Broadband loudness across the full compensated spectrum (keep high weight modest so sharp
  // isolated hi-hats don't inflate trackPeakDb and duck the bass).
  const framePower =
    0.34 * Math.pow(10, subDb * 0.1) +
    0.36 * Math.pow(10, guitarDb * 0.1) +
    0.22 * Math.pow(10, snareCrackDb * 0.1) +
    0.08 * Math.pow(10, Math.min(highDb, Math.max(subDb, guitarDb) + 3) * 0.1)
  const frameDb = framePower > 1e-12 ? 10 * Math.log10(framePower) : FLOOR_DB

  // Track ceiling with a gentle -28 dB starting anchor (accounts for tilt boost) so quiet verses
  // stay genuinely calm before a drop, yet gently adapts down for quiet tracks or low volume.
  if (!Number.isFinite(engine.trackPeakDb)) {
    engine.trackPeakDb = Math.max(frameDb, -28)
  } else if (frameDb > engine.trackPeakDb) {
    engine.trackPeakDb = ease(engine.trackPeakDb, frameDb, dt, 10, 1)
  } else {
    const targetPeak = Math.max(frameDb, -62)
    engine.trackPeakDb = Math.max(targetPeak, engine.trackPeakDb - dt * 0.85)
  }

  const absLoud = clamp((frameDb - -52) / 30)
  const relLoud = clamp((frameDb - (engine.trackPeakDb - 22)) / 20)
  const quietBoost = engine.trackPeakDb < -36 ? clamp((-36 - engine.trackPeakDb) / 18) : 0
  const linearMacro = clamp((0.56 + 0.34 * quietBoost) * relLoud + (0.44 - 0.34 * quietBoost) * absLoud)
  // Perceptual curve keeps quiet verses and intros calm & low while loud choruses/drops open wide.
  const macro = Math.pow(linearMacro, 1.45)

  const hasPrev = engine.initialized
  const sub = updateInstrumentBand(engine.sub, subDb, engine.trackPeakDb, macro, dt, 1.15, 3.4, 10.5)
  const sBody = updateInstrumentBand(engine.snareBody, snareBodyDb, engine.trackPeakDb, macro, dt, 1.2, 3.4, 12)
  const gtr = updateInstrumentBand(engine.guitar, guitarDb, engine.trackPeakDb, macro, dt, 1.15, 3.6, 9.5)
  const sCrack = updateInstrumentBand(engine.snareCrack, snareCrackDb, engine.trackPeakDb, macro, dt, 1.2, 3.6, 13)
  const hi = updateInstrumentBand(engine.high, highDb, engine.trackPeakDb, macro, dt, 1.2, 3.6, 14)

  const gateDb = Math.max(GATE_DB, engine.trackPeakDb - 36)

  // 1) Kick drum detector: requires a clean rising edge in sub-bass (35–120 Hz) above the section bed.
  const kickScore = sub.jump > 0.65 ? sub.jump + 0.35 * Math.max(0, sub.above - 1.0) : 0
  const kick = updateDetector(engine.kickDet, kickScore, subDb, gateDb, hasPrev, dt, 1.95, 1.6, 0.15, 0.12)

  // 2) Snare / backbeat detector:
  //    Strictly requires cross-band coherence (snare body 150–360 Hz AND snare wire crack 1.7–5.2 kHz
  //    striking together) so rapid guitar 8ths never impersonate snare backbeats.
  const bothJump = Math.min(sBody.jump, sCrack.jump)
  const coherentSnare = bothJump > 0.5 ? bothJump * 2.1 + 0.16 * Math.max(sBody.jump, sCrack.jump) : 0
  const snareAbove = bothJump > 0.5 ? 0.25 * Math.max(0, Math.min(sBody.above, sCrack.above) - 0.9) : 0
  const snareScore = coherentSnare + snareAbove
  const snareBandDb = Math.max(snareBodyDb, snareCrackDb)
  const hit = updateDetector(engine.snareDet, snareScore, snareBandDb, gateDb, hasPrev, dt, 2.35, 1.85, 0.21, 0.1)

  // 3) Cymbal / hi-hat spark detector (4.8–13.5 kHz): crisp flashes strictly on hats & crashes.
  const cymbalScore = hi.jump > 0.6 ? hi.jump + 0.35 * Math.max(0, hi.above - 1.0) : 0
  updateDetector(engine.cymbalDet, cymbalScore, highDb, gateDb, hasPrev, dt, 2.2, 1.75, 0.11, 0.085)

  // — 32-band live spectrum: full-range perceptually tilted (+2.6 dB/oct) with peak/valley contrast —
  const bDb = engine.bandDbScratch
  let sumBandDb = 0
  let activeCount = 0
  let chordMotion = 0
  for (let j = 0; j < BANDS; j++) {
    const raw = bandPowerFromDb(levelDb, BAND_EDGES[j], BAND_EDGES[j + 1], levelHz)
    const centerHz = Math.sqrt(BAND_EDGES[j] * BAND_EDGES[j + 1])
    const octaves = Math.max(0, Math.log2(centerHz / 65))
    const db = raw > GATE_DB ? raw + octaves * 2.6 : FLOOR_DB
    bDb[j] = db
    if (db > GATE_DB) {
      sumBandDb += db
      activeCount++
    }
    if (engine.prevBandsDb && j >= 5 && j <= 24 && db > gateDb) {
      chordMotion += Math.abs(db - engine.prevBandsDb[j])
    }
  }
  const meanSpecDb = activeCount > 0 ? sumBandDb / activeCount : FLOOR_DB

  if (!engine.prevBandsDb) engine.prevBandsDb = new Float32Array(BANDS)
  engine.prevBandsDb.set(bDb)

  for (let j = 0; j < BANDS; j++) {
    const db = bDb[j]
    if (!Number.isFinite(engine.bandFloorDb[j])) {
      engine.bandFloorDb[j] = db
      engine.bandSpanDb[j] = 6
    } else {
      const tau = db < engine.bandFloorDb[j] ? 0.38 : 2.8
      engine.bandFloorDb[j] += (db - engine.bandFloorDb[j]) * (1 - Math.exp(-dt / tau))
    }
    const above = Math.max(0, db - engine.bandFloorDb[j])
    if (above > 0.9) {
      const r = above > engine.bandSpanDb[j] ? 3.5 : 0.28
      engine.bandSpanDb[j] += (Math.max(3.4, Math.min(18, above)) - engine.bandSpanDb[j]) * (1 - Math.exp(-dt * r))
    } else {
      engine.bandSpanDb[j] = Math.max(3.4, engine.bandSpanDb[j] - dt * 0.5)
    }

    let target = 0
    if (db >= GATE_DB) {
      // High-contrast spectral relief around the tilted frame mean: carves clear peaks & valleys
      // across bass, guitars, vocals AND cymbals equally — never starved by loud sub-bass.
      const relRelief = clamp(0.36 + (db - meanSpecDb) / 15)
      const shapedRelief = Math.pow(relRelief, 1.45)
      const localBurst = clamp(Math.max(0, above - 1.05) / Math.max(3.5, engine.bandSpanDb[j]))
      const shapedBurst = Math.pow(localBurst, 1.2)
      const bandPresence = clamp((db - Math.max(GATE_DB, engine.trackPeakDb - 26)) / 20)
      target = clamp(bandPresence * (0.14 + 0.86 * macro) * (0.58 * shapedRelief + 0.64 * shapedBurst))
    }

    // Instant attack (locks tightly to notes/hits), crisp release (~90 ms).
    const cur = engine.bandsOut[j]
    if (target > cur) {
      engine.bandsOut[j] = cur + (target - cur) * 0.92
    } else {
      engine.bandsOut[j] = cur + (target - cur) * (1 - Math.exp(-dt * 11))
    }
  }

  // Smooth harmonic change in guitars/vocals (for subtle drift, never jerky jitter).
  const rawChordMotion = clamp(chordMotion / 20 / 4.5)

  engine.initialized = true
  res.bass = clamp(Math.max(sub.level, engine.kickDet.impulse * 0.92))
  res.mid = clamp(0.68 * gtr.level + 0.32 * Math.max(sBody.level, sCrack.level))
  res.high = clamp(Math.max(hi.level, engine.cymbalDet.impulse * 0.88))
  res.punch = clamp(engine.kickDet.impulse)
  res.kick = kick
  res.snap = clamp(engine.snareDet.impulse)
  res.hit = hit
  res.spark = clamp(engine.cymbalDet.impulse)
  res.drive = macro
  res.flux = rawChordMotion
  res.heard = true
  return res
}

/** Convenience helper for linear-magnitude FFT inputs (used by tests). */
export function analyzeHearingLinear(
  engine: HearingEngine,
  levelLinear: Float32Array,
  onsetLinear: Float32Array,
  sampleRate: number,
  dt: number,
): HearingEngine['result'] {
  return analyzeHearingDb(engine, linearToDb(levelLinear), linearToDb(onsetLinear), sampleRate, dt)
}
