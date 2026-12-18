import assert from 'node:assert/strict'
import {
  analyzeHearingDb,
  BAND_EDGES,
  BANDS,
  createHearingEngine,
  linearToDb,
} from '../src/lib/hearingCore.ts'
import { createWaveMotion, stepWaveMotion } from '../src/lib/wavePhysics.ts'

const SAMPLE_RATE = 48000
const LEVEL_BINS = 1024 // fftSize = 2048
const ONSET_BINS = 512 // fftSize = 1024
const LEVEL_HZ = SAMPLE_RATE / (LEVEL_BINS * 2)
const ONSET_HZ = SAMPLE_RATE / (ONSET_BINS * 2)
const FLOOR_DB = -96

const avg = (xs) => xs.reduce((a, b) => a + b, 0) / Math.max(1, xs.length)

function makeDbFrame(binsCount, hz) {
  const arr = new Float32Array(binsCount)
  arr.fill(FLOOR_DB)
  return { arr, hz }
}

function addBandDb(frame, fromHz, toHz, db) {
  const a = Math.max(1, Math.floor(fromHz / frame.hz))
  const z = Math.min(frame.arr.length - 1, Math.ceil(toHz / frame.hz) - 1)
  for (let i = a; i <= z; i++) {
    if (db > frame.arr[i]) frame.arr[i] = db
  }
}

function makeLinearFrame(binsCount, hz, sub, kick = 0, scale = 1) {
  const values = new Float32Array(binsCount)
  const bin = (f) => Math.round(f / hz)
  for (let i = bin(50); i <= bin(90); i++) values[i] = sub * scale
  for (let i = bin(55); i <= bin(120); i++) values[i] += kick * scale
  values[bin(8000)] = 0.12 * scale
  return linearToDb(values)
}

function toLevels(res, energy = 1) {
  return {
    punch: res.punch,
    kick: res.kick,
    snap: res.snap,
    hit: res.hit,
    spark: res.spark,
    bass: res.bass,
    mid: res.mid,
    high: res.high,
    drive: res.drive,
    flux: res.flux,
    bands: res.bands,
    energy,
    heard: res.heard,
  }
}

function runKickSuite(name, makeFrame, expectedKicks, minimumBass = 0) {
  const engine = createHearingEngine()
  const motion = createWaveMotion()
  const hits = []
  let maxBass = 0
  let zeroLagPeaks = 0
  const pre = makeFrame(-1)
  analyzeHearingDb(engine, pre.level, pre.onset, SAMPLE_RATE, 1 / 60)
  for (let n = 0; n < 240; n++) {
    const f = makeFrame(n)
    const r = analyzeHearingDb(engine, f.level, f.onset, SAMPLE_RATE, 1 / 60)
    stepWaveMotion(motion, toLevels(r, 1), 1 / 60)
    if (r.kick) {
      hits.push(n)
      // Verify 0-frame lag: motion.kick must peak immediately on the exact kick frame.
      if (motion.kick >= 0.6) zeroLagPeaks++
    }
    maxBass = Math.max(maxBass, r.bass)
  }
  console.log(`${name}: hits=${hits.join(',')}, kicks=${hits.length}, zeroLag=${zeroLagPeaks}, maxBass=${maxBass.toFixed(2)}`)
  assert.equal(hits.length, expectedKicks, `${name}: expected ${expectedKicks} kicks, got ${hits.length}`)
  assert.equal(zeroLagPeaks, expectedKicks, `${name}: kick visual peak lagged behind kick frame`)
  assert.ok(maxBass >= minimumBass, `${name}: bass envelope too low (${maxBass.toFixed(2)} < ${minimumBass})`)
  return hits
}

// 1. Classic 4/4 kick, sustained 808, silence, quiet -20 dB kick
const kickAt = (n, scale = 1) => {
  const phase = n < 0 ? 0 : n % 30 // 120 BPM at 60 fps
  const kick = phase === 1 ? 0.9 : phase === 2 ? 0.3 : 0
  return {
    level: makeLinearFrame(LEVEL_BINS, LEVEL_HZ, 0.18, kick, scale),
    onset: makeLinearFrame(ONSET_BINS, ONSET_HZ, 0.18, kick, scale),
  }
}

const kicks = runKickSuite('4/4 kick over sub-bass', (n) => kickAt(n, 1), 8, 0.55)
assert.ok(kicks.every((v, i) => i === 0 || v - kicks[i - 1] >= 8), '4/4 kick refractory violated')
runKickSuite('sustained 808', () => ({
  level: makeLinearFrame(LEVEL_BINS, LEVEL_HZ, 0.65),
  onset: makeLinearFrame(ONSET_BINS, ONSET_HZ, 0.65),
}), 0, 0.5)
runKickSuite('silence', () => ({
  level: makeLinearFrame(LEVEL_BINS, LEVEL_HZ, 0, 0, 0),
  onset: makeLinearFrame(ONSET_BINS, ONSET_HZ, 0, 0, 0),
}), 0, 0)
runKickSuite('quiet -20 dB kick', (n) => kickAt(n, 0.1), 8, 0.25)

// 2. Anti-epilepsy / anti-jitter test: continuous distorted guitar wall with ±0.9 dB grit, NO drums.
// Must NOT fire false kicks or snare hits!
{
  const engine = createHearingEngine()
  const motion = createWaveMotion()
  let falseKicks = 0
  let falseHits = 0
  for (let n = 0; n < 300; n++) {
    const lv = makeDbFrame(LEVEL_BINS, LEVEL_HZ)
    const on = makeDbFrame(ONSET_BINS, ONSET_HZ)
    const grit = Math.sin(n * 1.7) * 0.65 + Math.cos(n * 2.9) * 0.25
    for (const f of [lv, on]) {
      addBandDb(f, 40, 145, -24 + grit * 0.8)
      addBandDb(f, 150, 360, -21 + grit)
      addBandDb(f, 360, 2400, -19.5 - grit * 0.7)
      addBandDb(f, 2400, 5200, -22 + grit * 0.8)
      addBandDb(f, 5200, 13000, -28 + grit * 0.6)
    }
    const r = analyzeHearingDb(engine, lv.arr, on.arr, SAMPLE_RATE, 1 / 60)
    stepWaveMotion(motion, toLevels(r, 1), 1 / 60)
    if (n >= 45) {
      if (r.kick) falseKicks++
      if (r.hit) falseHits++
    }
  }
  console.log(`distorted guitar wall (no drums): falseKicks=${falseKicks}, falseHits=${falseHits}, speed=${motion.flowSpeed.toFixed(2)}`)
  assert.equal(falseKicks, 0, `distortion grit caused ${falseKicks} false kicks`)
  assert.equal(falseHits, 0, `distortion grit caused ${falseHits} false snare hits`)
}

// 3. Dynamic track: calm quiet verse -> loud drop with hats -> fading outro
// Quiet verse must stay genuinely calm and slow!
{
  const engine = createHearingEngine()
  const motion = createWaveMotion()
  const makeTrack = (n) => {
    const lv = makeDbFrame(LEVEL_BINS, LEVEL_HZ)
    const on = makeDbFrame(ONSET_BINS, ONSET_HZ)
    for (const f of [lv, on]) {
      if (n < 120) {
        addBandDb(f, 35, 145, -45)
        addBandDb(f, 250, 2200, -48)
        addBandDb(f, 4800, 12500, -56)
      } else if (n < 480) {
        addBandDb(f, 35, 145, -24)
        addBandDb(f, 250, 2200, -28)
        addBandDb(f, 4800, 12500, -40)
        if (n % 15 < 2) addBandDb(f, 7500, 13500, -22)
      } else {
        addBandDb(f, 35, 145, -60)
        addBandDb(f, 250, 2200, -62)
        addBandDb(f, 4800, 12500, -64)
      }
    }
    return { lv: lv.arr, on: on.arr }
  }

  let hatBand = 0
  for (let j = 0; j < BANDS; j++) {
    if (BAND_EDGES[j + 1] > 10500) {
      hatBand = j
      break
    }
  }

  const pre = makeTrack(-1)
  analyzeHearingDb(engine, pre.lv, pre.on, SAMPLE_RATE, 1 / 30)
  const verseBass = []
  const verseSpeed = []
  const dropBass = []
  const hatHighs = []
  const padHighs = []
  let outroBassMax = 0
  let outroHighMax = 0
  let hatBarAt
  let bassBarAt

  for (let n = 0; n < 600; n++) {
    const { lv, on } = makeTrack(n)
    const r = analyzeHearingDb(engine, lv, on, SAMPLE_RATE, 1 / 30)
    stepWaveMotion(motion, toLevels(r, 1), 1 / 30)
    assert.ok(r.heard, `dynamic track: frame ${n} not heard`)
    if (n >= 30 && n < 120) {
      verseBass.push(r.bass)
      verseSpeed.push(motion.flowSpeed)
    }
    if (n >= 360 && n < 480) {
      dropBass.push(r.bass)
      if (n % 15 < 2) {
        hatHighs.push(r.high)
        if (hatBarAt === undefined) {
          hatBarAt = r.bands[hatBand]
          bassBarAt = r.bands[0]
        }
      } else {
        padHighs.push(r.high)
      }
    }
    if (n >= 520) {
      outroBassMax = Math.max(outroBassMax, r.bass)
      outroHighMax = Math.max(outroHighMax, r.high)
    }
  }

  const verseAvg = avg(verseBass)
  const verseSpdAvg = avg(verseSpeed)
  const dropAvg = avg(dropBass)
  const hatAvg = avg(hatHighs)
  const padAvg = avg(padHighs)
  console.log(
    `dynamic track: verse=(bass:${verseAvg.toFixed(2)}, speed:${verseSpdAvg.toFixed(2)}), drop bass=${dropAvg.toFixed(2)}, high hat=${hatAvg.toFixed(2)} pad=${padAvg.toFixed(2)}, outro=(${outroBassMax.toFixed(2)},${outroHighMax.toFixed(2)})`,
  )
  assert.ok(verseAvg <= 0.25, `quiet verse too active (bass=${verseAvg.toFixed(2)})`)
  assert.ok(verseSpdAvg <= 0.55, `quiet verse flow too fast (${verseSpdAvg.toFixed(2)})`)
  assert.ok(dropAvg >= verseAvg + 0.3, `drop did not lift bass (${verseAvg.toFixed(2)} -> ${dropAvg.toFixed(2)})`)
  assert.ok(hatAvg >= 0.65, `hats did not lift highs (${hatAvg.toFixed(2)})`)
  assert.ok(padAvg <= hatAvg - 0.3, `pad too close to hats (${padAvg.toFixed(2)} vs ${hatAvg.toFixed(2)})`)
  assert.ok(hatBarAt > bassBarAt * 0.85, `hat band did not stand out (${hatBarAt.toFixed(2)} vs ${bassBarAt.toFixed(2)})`)
  assert.ok(outroBassMax < 0.2 && outroHighMax < 0.2, `outro did not quiet down (${outroBassMax.toFixed(2)}, ${outroHighMax.toFixed(2)})`)
}

// 4. Tight Instrument Sync on Metal (-5 LUFS): 180 BPM double-kick (every 10 frames = 166 ms) +
// snare strictly on beats 2 & 4 (every 20 frames, offset 11) + brief breakdown stop-time rest!
function testMetalSync(name, gainOffsetDb = 0) {
  const engine = createHearingEngine()
  const motion = createWaveMotion()
  const dt = 1 / 60
  let totalKicks = 0
  let syncedKicks = 0
  let totalHits = 0
  let syncedHits = 0
  const speeds = []
  const kickVals = []
  const snapVals = []
  let restMinBass = 1
  let activeMaxBass = 0

  for (let n = 0; n < 360; n++) {
    const lv = makeDbFrame(LEVEL_BINS, LEVEL_HZ)
    const on = makeDbFrame(ONSET_BINS, ONSET_HZ)
    const isRest = n >= 240 && n < 260 // 333 ms breakdown stop-time silence
    const isKick = !isRest && n % 10 === 1
    const isKickTail = !isRest && n % 10 === 2
    const isSnare = !isRest && n % 20 === 11
    const isCrash = !isRest && n % 40 === 1
    const grit = Math.sin(n * 1.1) * 0.55

    for (const f of [lv, on]) {
      if (isRest) {
        addBandDb(f, 40, 145, -52 + gainOffsetDb)
        addBandDb(f, 150, 3400, -54 + gainOffsetDb)
        addBandDb(f, 4800, 13000, -58 + gainOffsetDb)
      } else {
        addBandDb(f, 40, 145, -24 + grit * 0.5 + gainOffsetDb)
        addBandDb(f, 150, 360, -21.5 + grit + gainOffsetDb)
        addBandDb(f, 360, 2400, -20 - grit * 0.6 + gainOffsetDb)
        addBandDb(f, 2400, 5200, -22 + grit * 0.5 + gainOffsetDb)
        addBandDb(f, 5200, 13000, -27 + grit * 0.5 + gainOffsetDb)

        if (isKick) {
          addBandDb(f, 50, 120, -18.5 + gainOffsetDb)
        } else if (isKickTail) {
          addBandDb(f, 50, 120, -21 + gainOffsetDb)
        }
        if (isSnare) {
          addBandDb(f, 175, 330, -16.5 + gainOffsetDb)
          addBandDb(f, 1800, 4400, -16 + gainOffsetDb)
          addBandDb(f, 5200, 11000, -21 + gainOffsetDb)
        }
        if (isCrash) {
          addBandDb(f, 5000, 13000, -19 + gainOffsetDb)
        }
      }
    }

    const r = analyzeHearingDb(engine, lv.arr, on.arr, SAMPLE_RATE, dt)
    stepWaveMotion(motion, toLevels(r, 1), dt)

    if (n >= 60) {
      if (r.kick) {
        totalKicks++
        if (n % 10 === 1 || n % 10 === 2) syncedKicks++
      }
      if (r.hit) {
        totalHits++
        if (n % 20 === 11 || n % 20 === 12) syncedHits++
      }
      if (n >= 248 && n < 260) restMinBass = Math.min(restMinBass, r.bass)
      if (!isRest) {
        activeMaxBass = Math.max(activeMaxBass, r.bass)
        speeds.push(motion.flowSpeed)
        kickVals.push(motion.kick)
        snapVals.push(motion.snap)
      }
    }
  }

  const kickPrecision = totalKicks ? syncedKicks / totalKicks : 0
  const hitPrecision = totalHits ? syncedHits / totalHits : 0
  const meanSpeed = avg(speeds)
  const kickSpan = Math.max(...kickVals) - Math.min(...kickVals)
  const snapSpan = Math.max(...snapVals) - Math.min(...snapVals)

  console.log(
    `${name}: kicks=${syncedKicks}/${totalKicks} (${(kickPrecision * 100).toFixed(0)}%), snares=${syncedHits}/${totalHits} (${(hitPrecision * 100).toFixed(0)}%), speed=${meanSpeed.toFixed(2)}, span=(k:${kickSpan.toFixed(2)}, s:${snapSpan.toFixed(2)}), restBass=${restMinBass.toFixed(2)} vs active=${activeMaxBass.toFixed(2)}`,
  )

  assert.ok(syncedKicks >= 20, `${name}: missed real kicks (${syncedKicks})`)
  assert.ok(kickPrecision >= 0.9, `${name}: false kicks broke sync (${syncedKicks}/${totalKicks})`)
  assert.ok(syncedHits >= 10, `${name}: missed real snares (${syncedHits})`)
  assert.ok(hitPrecision >= 0.9, `${name}: false snares broke sync (${syncedHits}/${totalHits})`)
  assert.ok(meanSpeed >= 0.55 && meanSpeed <= 1.2, `${name}: flowSpeed out of calm-expressive band (${meanSpeed.toFixed(2)})`)
  assert.ok(kickSpan >= 0.45 && snapSpan >= 0.45, `${name}: kick/snare visual contrast too flat`)
  assert.ok(restMinBass < activeMaxBass - 0.35, `${name}: stop-time rest did not drop (${restMinBass.toFixed(2)} vs ${activeMaxBass.toFixed(2)})`)
}

testMetalSync('metal tight beat-sync (-5 LUFS)', 0)
testMetalSync('metal tight beat-sync at low volume (-18 dB)', -18)

// 5. Full-range coverage test (real pink-noise sloped mix: loud -14 dB sub-bass alongside -24 dB
// guitars/vocals and -32 dB cymbals/hats — highs and mids must NOT be starved by the bass!)
{
  const engine = createHearingEngine()
  const dt = 1 / 60
  const mids = []
  const highs = []
  const upperBandPeaks = []
  for (let n = 0; n < 240; n++) {
    const lv = makeDbFrame(LEVEL_BINS, LEVEL_HZ)
    const on = makeDbFrame(ONSET_BINS, ONSET_HZ)
    const vocalPulse = n % 16 < 8 ? 4.5 : 0
    const cymbalHit = n % 12 === 2 ? 5.5 : 0
    for (const f of [lv, on]) {
      addBandDb(f, 38, 115, -14) // loud 808 / metal bass
      addBandDb(f, 300, 2200, -25 + vocalPulse) // guitars + vocal (11 dB below bass)
      addBandDb(f, 5200, 12500, -33 + cymbalHit) // cymbals / vocal air (19 dB below bass)
    }
    const r = analyzeHearingDb(engine, lv.arr, on.arr, SAMPLE_RATE, dt)
    if (n >= 60) {
      mids.push(r.mid)
      highs.push(r.high)
      let hiBandMax = 0
      for (let j = 20; j < BANDS; j++) hiBandMax = Math.max(hiBandMax, r.bands[j])
      upperBandPeaks.push(hiBandMax)
    }
  }
  const midMax = Math.max(...mids)
  const highMax = Math.max(...highs)
  const upperBandMax = Math.max(...upperBandPeaks)
  console.log(`full-range pink-sloped mix: midMax=${midMax.toFixed(2)}, highMax=${highMax.toFixed(2)}, upperBandMax=${upperBandMax.toFixed(2)}`)
  assert.ok(midMax >= 0.55, `mids starved by bass (${midMax.toFixed(2)})`)
  assert.ok(highMax >= 0.55, `highs starved by bass (${highMax.toFixed(2)})`)
  assert.ok(upperBandMax >= 0.5, `upper spectrum bands starved by bass (${upperBandMax.toFixed(2)})`)
}

// 6. Pause settles calmly
{
  const motion = createWaveMotion()
  const idle = {
    punch: 0,
    kick: false,
    snap: 0,
    hit: false,
    spark: 0,
    bass: 0,
    mid: 0,
    high: 0,
    drive: 0,
    flux: 0,
    bands: new Float32Array(BANDS),
    energy: 0,
    heard: false,
  }
  motion.kick = 1
  motion.snap = 1
  motion.flowSpeed = 1.0
  for (let n = 0; n < 240; n++) stepWaveMotion(motion, idle, 1 / 60)
  console.log(`pause settle: speed=${motion.flowSpeed.toFixed(2)}, kick=${motion.kick.toFixed(3)}, snap=${motion.snap.toFixed(3)}`)
  assert.ok(Number.isFinite(motion.flow) && motion.flowSpeed < 0.25, `pause did not settle (${motion.flowSpeed})`)
  assert.ok(motion.kick < 0.01 && motion.snap < 0.01, `impulses did not rest on pause`)
}

console.log('hearing & beat-sync test passed')
