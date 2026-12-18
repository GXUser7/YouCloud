import assert from 'node:assert/strict'
import {
  analyzeHearingDb,
  BAND_EDGES,
  BANDS,
  createHearingEngine,
  linearToDb,
} from '../src/lib/hearingCore.ts'
import { createWavePhysics, stepWavePhysics } from '../src/lib/wavePhysics.ts'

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

function makeLinearOnsetFrame(sub, kick = 0, scale = 1) {
  const values = new Float32Array(ONSET_BINS)
  const bin = (hz) => Math.round(hz / ONSET_HZ)
  for (let i = bin(50); i <= bin(90); i++) values[i] = sub * scale
  for (let i = bin(55); i <= bin(120); i++) values[i] += kick * scale
  values[bin(8000)] = 0.12 * scale
  return linearToDb(values)
}

function makeLinearLevelFrame(sub, kick = 0, scale = 1) {
  const values = new Float32Array(LEVEL_BINS)
  const bin = (hz) => Math.round(hz / LEVEL_HZ)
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
  const hits = []
  let maxBass = 0
  const pre = makeFrame(-1)
  analyzeHearingDb(engine, pre.level, pre.onset, SAMPLE_RATE, 1 / 60)
  for (let n = 0; n < 240; n++) {
    const f = makeFrame(n)
    const r = analyzeHearingDb(engine, f.level, f.onset, SAMPLE_RATE, 1 / 60)
    if (r.kick) hits.push(n)
    maxBass = Math.max(maxBass, r.bass)
  }
  console.log(`${name}: hits=${hits.join(',')}, kicks=${hits.length}, maxBass=${maxBass.toFixed(2)}`)
  assert.equal(hits.length, expectedKicks, `${name}: expected ${expectedKicks} kicks, got ${hits.length}`)
  assert.ok(maxBass >= minimumBass, `${name}: bass envelope too low (${maxBass.toFixed(2)} < ${minimumBass})`)
  return hits
}

// 1. Classic 4/4 kick, sustained 808, silence, quiet -20 dB kick
const kickAt = (n, scale = 1) => {
  const beat = 30 // 120 BPM at 60 fps
  const phase = n < 0 ? 0 : n % beat
  const kick = phase === 1 ? 0.9 : phase === 2 ? 0.3 : 0
  return { level: makeLinearLevelFrame(0.18, kick, scale), onset: makeLinearOnsetFrame(0.18, kick, scale) }
}

const kicks = runKickSuite('4/4 kick over sub-bass', (n) => kickAt(n, 1), 8, 0.55)
assert.ok(kicks.every((v, i) => i === 0 || v - kicks[i - 1] >= 6), '4/4 kick refractory violated')
runKickSuite('sustained 808', () => ({ level: makeLinearLevelFrame(0.65), onset: makeLinearOnsetFrame(0.65) }), 0, 0.65)
runKickSuite('silence', () => ({ level: makeLinearLevelFrame(0, 0, 0), onset: makeLinearOnsetFrame(0, 0, 0) }), 0, 0)
runKickSuite('quiet -20 dB kick', (n) => kickAt(n, 0.1), 8, 0.25)

// 2. Dynamic track: quiet verse -> drop with hats -> fading outro
{
  const engine = createHearingEngine()
  const makeTrack = (n) => {
    const lv = makeDbFrame(LEVEL_BINS, LEVEL_HZ)
    const on = makeDbFrame(ONSET_BINS, ONSET_HZ)
    for (const f of [lv, on]) {
      if (n < 120) {
        addBandDb(f, 32, 155, -45)
        addBandDb(f, 300, 2000, -50)
        addBandDb(f, 4000, 12000, -58)
      } else if (n < 480) {
        addBandDb(f, 32, 155, -24)
        addBandDb(f, 300, 2000, -30)
        addBandDb(f, 4000, 12000, -40)
        if (n % 15 < 2) addBandDb(f, 8000, 14000, -22)
      } else {
        addBandDb(f, 32, 155, -60)
        addBandDb(f, 300, 2000, -62)
        addBandDb(f, 4000, 12000, -64)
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
    assert.ok(r.heard, `dynamic track: frame ${n} was not heard`)
    if (n >= 30 && n < 120) verseBass.push(r.bass)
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
  const dropAvg = avg(dropBass)
  const hatAvg = avg(hatHighs)
  const padAvg = avg(padHighs)
  console.log(
    `dynamic track: bass verse=${verseAvg.toFixed(2)} drop=${dropAvg.toFixed(2)}, high hat=${hatAvg.toFixed(2)} pad=${padAvg.toFixed(2)}, outro=(${outroBassMax.toFixed(2)},${outroHighMax.toFixed(2)})`,
  )
  assert.ok(dropAvg >= verseAvg + 0.25, `dynamic: drop did not lift bass (${verseAvg.toFixed(2)} -> ${dropAvg.toFixed(2)})`)
  assert.ok(hatAvg >= 0.62, `dynamic: hats did not lift highs (${hatAvg.toFixed(2)})`)
  assert.ok(padAvg <= hatAvg - 0.25, `dynamic: pad too close to hats (${padAvg.toFixed(2)} vs ${hatAvg.toFixed(2)})`)
  assert.ok(hatBarAt > bassBarAt * 0.85, `dynamic: hat band did not stand out (${hatBarAt.toFixed(2)} vs ${bassBarAt.toFixed(2)})`)
  assert.ok(outroBassMax < 0.25 && outroHighMax < 0.25, `dynamic: outro did not quiet down (${outroBassMax.toFixed(2)}, ${outroHighMax.toFixed(2)})`)
}

// 3. Brickwalled Metal Wall-of-Sound (-5 LUFS): distorted Drop-B guitars + 180 BPM double-kick +
// snare on backbeats + chug accents + crash cymbals. Small ±3..5 dB swings on top of a dense wall.
function simulateMetal(name, gainOffsetDb = 0) {
  const engine = createHearingEngine()
  const phys = createWavePhysics()
  const fps = 60
  const dt = 1 / fps
  const totalFrames = 360 // 6 seconds

  let kickCount = 0
  let hitCount = 0
  const drives = []
  const basses = []
  const mids = []
  const highs = []
  const flowSpeeds = []
  const kickSprings = []
  const snapSprings = []
  const sways = []
  let maxBandSpread = 0

  for (let n = 0; n < totalFrames; n++) {
    const lv = makeDbFrame(LEVEL_BINS, LEVEL_HZ)
    const on = makeDbFrame(ONSET_BINS, ONSET_HZ)
    // 180 BPM: double-kick 8th notes every 10 frames (166 ms), snare every 20 frames (333 ms),
    // palm-mute chugs every 15 frames, crash every 40 frames.
    const isKick = n % 10 === 1
    const isKickTail = n % 10 === 2
    const isSnare = n % 20 === 11
    const isChug = n % 15 === 4
    const isCrash = n % 40 === 1
    const ripple = Math.sin(n * 0.55) * 0.9

    for (const f of [lv, on]) {
      // Constant heavy distorted guitar + bass wall across the entire spectrum
      addBandDb(f, 35, 155, -24 + ripple * 0.5 + gainOffsetDb)
      addBandDb(f, 155, 550, -21 + ripple + gainOffsetDb)
      addBandDb(f, 550, 3400, -20 - ripple * 0.7 + gainOffsetDb)
      addBandDb(f, 3400, 13000, -27 + ripple * 0.6 + gainOffsetDb)

      // Modest brickwalled transients (+4..5.5 dB over the dense wall)
      if (isKick) {
        addBandDb(f, 50, 120, -19 + gainOffsetDb)
        addBandDb(f, 2200, 4200, -16.5 + gainOffsetDb) // metal kick beater click
      } else if (isKickTail) {
        addBandDb(f, 50, 120, -21.5 + gainOffsetDb)
      }
      if (isSnare) {
        addBandDb(f, 185, 320, -16.5 + gainOffsetDb)
        addBandDb(f, 1500, 3500, -15.5 + gainOffsetDb)
        addBandDb(f, 5000, 10000, -21 + gainOffsetDb)
      }
      if (isChug) {
        addBandDb(f, 160, 420, -17.5 + gainOffsetDb)
      }
      if (isCrash) {
        addBandDb(f, 4500, 13500, -19.5 + gainOffsetDb)
      }
    }

    const r = analyzeHearingDb(engine, lv.arr, on.arr, SAMPLE_RATE, dt)
    stepWavePhysics(phys, toLevels(r, 1), dt)

    if (n >= 60) {
      if (r.kick) kickCount++
      if (r.hit) hitCount++
      drives.push(r.drive)
      basses.push(r.bass)
      mids.push(r.mid)
      highs.push(r.high)
      flowSpeeds.push(phys.flowSpeed)
      kickSprings.push(phys.kick)
      snapSprings.push(phys.snap)
      sways.push(phys.sway)
      let lo = 1
      let hi = 0
      for (let j = 0; j < BANDS; j++) {
        if (r.bands[j] < lo) lo = r.bands[j]
        if (r.bands[j] > hi) hi = r.bands[j]
      }
      maxBandSpread = Math.max(maxBandSpread, hi - lo)
    }
  }

  const bassSwing = Math.max(...basses) - Math.min(...basses)
  const midSwing = Math.max(...mids) - Math.min(...mids)
  const highSwing = Math.max(...highs) - Math.min(...highs)
  const swaySpan = Math.max(...sways) - Math.min(...sways)
  const meanDrive = avg(drives)
  const meanSpeed = avg(flowSpeeds)
  const maxKickSpring = Math.max(...kickSprings)
  const maxSnapSpring = Math.max(...snapSprings)

  console.log(
    `${name}: kicks=${kickCount}, hits=${hitCount}, drive=${meanDrive.toFixed(2)}, speed=${meanSpeed.toFixed(2)}, swing=(b:${bassSwing.toFixed(2)} m:${midSwing.toFixed(2)} h:${highSwing.toFixed(2)}), springs=(k:${maxKickSpring.toFixed(2)} s:${maxSnapSpring.toFixed(2)}), sway=${swaySpan.toFixed(2)}, bandRelief=${maxBandSpread.toFixed(2)}`,
  )

  assert.ok(kickCount >= 18, `${name}: missed double-kick hits (${kickCount})`)
  assert.ok(hitCount >= 12, `${name}: missed snare/chug hits (${hitCount})`)
  assert.ok(meanDrive >= 0.72, `${name}: drive too low for metal (${meanDrive.toFixed(2)})`)
  assert.ok(meanSpeed >= 2.6, `${name}: wave flow too sluggish on metal (${meanSpeed.toFixed(2)})`)
  assert.ok(bassSwing >= 0.3, `${name}: bass flatlined (${bassSwing.toFixed(2)})`)
  assert.ok(midSwing >= 0.25, `${name}: mid flatlined (${midSwing.toFixed(2)})`)
  assert.ok(highSwing >= 0.28, `${name}: high flatlined (${highSwing.toFixed(2)})`)
  assert.ok(maxKickSpring >= 0.55 && maxSnapSpring >= 0.55, `${name}: springs weak (${maxKickSpring.toFixed(2)}, ${maxSnapSpring.toFixed(2)})`)
  assert.ok(swaySpan >= 0.3, `${name}: no groove sway (${swaySpan.toFixed(2)})`)
  assert.ok(maxBandSpread >= 0.35, `${name}: 32-band spectrum looked flat (${maxBandSpread.toFixed(2)})`)
}

simulateMetal('metal wall-of-sound (-5 LUFS)', 0)
simulateMetal('metal at low player volume (-18 dB)', -18)

// 4. Ultra-dense 220 BPM blastbeat / tremolo riff (continuous turbulence, tiny 2.5 dB jitter)
{
  const engine = createHearingEngine()
  const phys = createWavePhysics()
  const dt = 1 / 60
  const drives = []
  const speeds = []
  const turbulences = []

  for (let n = 0; n < 300; n++) {
    const lv = makeDbFrame(LEVEL_BINS, LEVEL_HZ)
    const on = makeDbFrame(ONSET_BINS, ONSET_HZ)
    const blastKick = n % 5 === 0 ? 2.8 : 0
    const blastSnare = n % 5 === 2 ? 2.6 : 0
    const tremolo = Math.sin(n * 1.45) * 1.6
    for (const f of [lv, on]) {
      addBandDb(f, 40, 150, -23 + blastKick)
      addBandDb(f, 160, 550, -21 + blastSnare + tremolo)
      addBandDb(f, 550, 3400, -19.5 - tremolo + blastSnare * 0.7)
      addBandDb(f, 3500, 13000, -25 + (n % 4 === 0 ? 2.4 : 0))
    }
    const r = analyzeHearingDb(engine, lv.arr, on.arr, SAMPLE_RATE, dt)
    stepWavePhysics(phys, toLevels(r, 1), dt)
    if (n >= 60) {
      drives.push(r.drive)
      speeds.push(phys.flowSpeed)
      turbulences.push(phys.turbulence)
    }
  }
  const dAvg = avg(drives)
  const sAvg = avg(speeds)
  const tAvg = avg(turbulences)
  console.log(`metal blastbeat 220 BPM: drive=${dAvg.toFixed(2)}, speed=${sAvg.toFixed(2)}, turbulence=${tAvg.toFixed(2)}`)
  assert.ok(dAvg >= 0.72, `blastbeat: drive dropped (${dAvg.toFixed(2)})`)
  assert.ok(sAvg >= 2.5, `blastbeat: flow slowed down (${sAvg.toFixed(2)})`)
  assert.ok(tAvg >= 0.22, `blastbeat: turbulence died (${tAvg.toFixed(2)})`)
}

// 5. Pause settles calmly with no NaN / oscillation runaway
{
  const phys = createWavePhysics()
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
  phys.kick = 1.1
  phys.snap = 1.0
  phys.flowSpeed = 4.2
  for (let n = 0; n < 240; n++) stepWavePhysics(phys, idle, 1 / 60)
  console.log(`pause settle: speed=${phys.flowSpeed.toFixed(2)}, kick=${phys.kick.toFixed(3)}, snap=${phys.snap.toFixed(3)}`)
  assert.ok(Number.isFinite(phys.flow) && phys.flowSpeed < 0.35, `pause did not settle (${phys.flowSpeed})`)
  assert.ok(phys.kick < 0.01 && phys.snap < 0.01, `springs did not rest on pause`)
}

console.log('hearing & wave physics test passed')
