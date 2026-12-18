// What the full player's wave hears: zero-latency, instrument-separated levels, kick/snare/cymbal
// transients and a 32-band live spectrum off AnalyserNodes.
//
// The playing <audio> is captured (captureStream), not routed through Web Audio: routed, a stream
// from another origin that doesn't allow it (CORS) would go silent for the listener too, while a
// capture of it is only refused. SoundCloud's and Yandex's streams are asked for in CORS and heard,
// as is whatever plays through hls.js; YouTube's (and Spotify audio via YouTube) are heard where
// the extension (>= 0.8) or Masaki (>= 0.10) adds CORS (media.svelte.ts, readable). Where nothing
// can be heard, the wave breathes calmly on its own while the music plays.

import { player, playingSound } from './state.svelte'
import {
  analyzeHearingDb,
  BANDS,
  createHearingEngine,
  resetHearingEngine,
  type Levels,
} from './hearingCore'

export { BANDS, type Levels } from './hearingCore'

export const levels: Levels = {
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

const ease = (v: number, to: number, dt: number, up: number, down: number) =>
  v + (to - v) * (1 - Math.exp(-dt * (to > v ? up : down)))

const engine = createHearingEngine()
const spectrum = new Float32Array(BANDS)

type Capturable = HTMLAudioElement & { captureStream?: () => MediaStream }

let ctx: AudioContext | null = null
let analyser: AnalyserNode | null = null
let onsetAnalyser: AnalyserNode | null = null
let silentGain: GainNode | null = null
let bins: Float32Array<ArrayBuffer> | null = null
let onsetBins: Float32Array<ArrayBuffer> | null = null
let source: MediaStreamAudioSourceNode | null = null
let captured: HTMLAudioElement | null = null
let capturedSrc = ''
let stream: MediaStream | null = null
let onAddTrack: ((e: MediaStreamTrackEvent) => void) | null = null
let trackId = ''
let triedAt = -Infinity
let resumedAt = -Infinity
let silentSince = -Infinity
let recapturedForSrc = ''
let unlockBound = false

function tryResume(now: number) {
  if (!ctx || ctx.state !== 'suspended') return
  if (now - resumedAt < 400) return
  resumedAt = now
  void ctx.resume().catch(() => {})
}

function bindUnlock() {
  if (unlockBound || typeof window === 'undefined') return
  unlockBound = true
  const wake = () => {
    if (ctx && ctx.state === 'suspended') void ctx.resume().catch(() => {})
  }
  window.addEventListener('pointerdown', wake, { passive: true, capture: true })
  window.addEventListener('keydown', wake, { passive: true, capture: true })
}

function resetState() {
  resetHearingEngine(engine)
  silentSince = -Infinity
}

function release() {
  source?.disconnect()
  source = null
  if (stream && onAddTrack) {
    stream.removeEventListener('addtrack', onAddTrack)
    onAddTrack = null
  }
  stream?.getTracks().forEach((t) => t.stop())
  stream = null
  trackId = ''
  resetState()
}

function attach(track: MediaStreamTrack) {
  ctx ??= new AudioContext()
  bindUnlock()
  if (ctx.state === 'suspended') void ctx.resume().catch(() => {})
  if (!analyser) {
    analyser = ctx.createAnalyser()
    analyser.fftSize = 2048
    // Zero internal Web Audio smoothing: hearingCore handles instant-attack / clean-release
    // envelopes directly so hits lock 1-to-1 to the ear with minimal latency (~21 ms window).
    analyser.smoothingTimeConstant = 0
    bins = new Float32Array(analyser.frequencyBinCount)
  }
  if (!onsetAnalyser) {
    onsetAnalyser = ctx.createAnalyser()
    onsetAnalyser.fftSize = 1024
    onsetAnalyser.smoothingTimeConstant = 0
    onsetBins = new Float32Array(onsetAnalyser.frequencyBinCount)
  }
  if (!silentGain) {
    // Zero-gain sink keeps Chromium's Web Audio pull graph ticking reliably for MediaStream sources
    // without outputting any duplicate audio to the speakers.
    silentGain = ctx.createGain()
    silentGain.gain.value = 0
    analyser.connect(silentGain)
    onsetAnalyser.connect(silentGain)
    silentGain.connect(ctx.destination)
  }
  source?.disconnect()
  source = ctx.createMediaStreamSource(new MediaStream([track]))
  source.connect(analyser)
  source.connect(onsetAnalyser)
  trackId = track.id
  resetState()
}

function liveAudioTrack(s: MediaStream | null): MediaStreamTrack | undefined {
  return s?.getAudioTracks().find((t) => t.readyState === 'live')
}

/** The playing <audio>'s sound into the analysers. False when the browser cannot let the wave hear it. */
function connect(now: number, forceRecapture = false): boolean {
  const el = playingSound() as Capturable
  if (!el.captureStream || typeof AudioContext === 'undefined') return false

  const srcNow = el.currentSrc || el.src || ''
  if (el === captured && srcNow !== capturedSrc) {
    capturedSrc = srcNow
    recapturedForSrc = ''
    // Chromium can leave an existing captureStream silent after <audio>.src changes on the same
    // element — recapture immediately so the new track is heard from the very first frame.
    forceRecapture = true
  }

  const track = liveAudioTrack(stream)
  if (!forceRecapture && el === captured && track) {
    if (track.id !== trackId) attach(track)
    tryResume(now)
    return true
  }

  if (!forceRecapture && el === captured && now - triedAt < 900) {
    return false
  }

  triedAt = now
  release()
  captured = el
  capturedSrc = srcNow

  try {
    stream = el.captureStream()
  } catch {
    return false
  }

  const first = liveAudioTrack(stream)
  if (first) {
    attach(first)
    return true
  }

  const currentStream = stream
  onAddTrack = (e: MediaStreamTrackEvent) => {
    if (stream !== currentStream || e.track.kind !== 'audio' || e.track.readyState !== 'live') return
    attach(e.track)
  }
  currentStream.addEventListener('addtrack', onAddTrack)
  return false
}

/** Calm, gentle fallback breathing when audio cannot be read (CORS / waveHears off). */
function fillBreathing(now: number) {
  const t = now / 1000
  const bass = 0.22 + 0.1 * Math.sin(t * 0.85)
  const mid = 0.28 + 0.1 * Math.sin(t * 0.55 + 1.1)
  const high = 0.1 + 0.05 * Math.sin(t * 1.4 + 0.4)
  const drive = 0.24 + 0.08 * Math.sin(t * 0.4)
  for (let j = 0; j < BANDS; j++) {
    const u = j / (BANDS - 1)
    const lowW = Math.pow(1 - u, 2)
    const midW = Math.exp(-Math.pow((u - 0.45) / 0.24, 2))
    const hiW = Math.pow(u, 1.5)
    const wave = 0.82 + 0.18 * Math.sin(t * (0.65 + (j % 4) * 0.18) + j * 0.9)
    spectrum[j] = Math.min(1, (bass * lowW + 0.8 * mid * midW + 0.5 * high * hiW) * wave)
  }
  return { bass, mid, high, drive, flux: 0.08 }
}

/** Where the wave stands now, [dt] seconds after it was asked last. [listen] keeps the setting «Под музыку». */
export function hear(now: number, dtRaw: number, listen: boolean): Levels {
  const dt = Math.min(0.1, Math.max(0.001, dtRaw))
  const playing = player.playing && !player.loading
  let heard = false
  let bass = 0
  let mid = 0
  let high = 0
  let punch = 0
  let snap = 0
  let spark = 0
  let drive = 0
  let flux = 0
  let kick = false
  let hit = false
  spectrum.fill(0)

  if (listen && playing && connect(now) && analyser && onsetAnalyser && bins && onsetBins && ctx) {
    if (ctx.state === 'running') {
      analyser.getFloatFrequencyData(bins)
      onsetAnalyser.getFloatFrequencyData(onsetBins)
      const frame = analyzeHearingDb(engine, bins, onsetBins, ctx.sampleRate, dt)
      heard = frame.heard
      if (heard) {
        silentSince = -Infinity
        bass = frame.bass
        mid = frame.mid
        high = frame.high
        punch = frame.punch
        kick = frame.kick
        snap = frame.snap
        hit = frame.hit
        spark = frame.spark
        drive = frame.drive
        flux = frame.flux
        spectrum.set(frame.bands)
      } else {
        const el = playingSound()
        const shouldBeAudible = !el.paused && el.readyState >= 2 && el.currentTime > 0.35 && !el.muted && el.volume > 0.01
        if (shouldBeAudible) {
          if (!Number.isFinite(silentSince)) silentSince = now
          const srcKey = el.currentSrc || el.src || 'live'
          if (now - silentSince > 1600 && recapturedForSrc !== srcKey) {
            recapturedForSrc = srcKey
            silentSince = -Infinity
            connect(now, true)
          }
        } else {
          silentSince = -Infinity
        }
      }
    } else {
      tryResume(now)
    }
  }

  if (!heard && playing) {
    const b = fillBreathing(now)
    bass = b.bass
    mid = b.mid
    high = b.high
    drive = b.drive
    flux = b.flux
  }

  levels.heard = heard
  levels.kick = kick
  levels.hit = hit
  levels.energy = ease(levels.energy, playing ? 1 : 0, dt, 3.2, 1.4)

  if (heard) {
    // Pass hearingCore's zero-latency envelopes straight through with no second lag stage!
    levels.punch = punch
    levels.snap = snap
    levels.spark = spark
    levels.bass = bass
    levels.mid = mid
    levels.high = high
    levels.drive = ease(levels.drive, drive, dt, 4.5, 2.2)
    levels.flux = ease(levels.flux, flux, dt, 6, 3.5)
    levels.bands.set(spectrum)
  } else {
    levels.punch = ease(levels.punch, 0, dt, 8, 8)
    levels.snap = ease(levels.snap, 0, dt, 8, 8)
    levels.spark = ease(levels.spark, 0, dt, 8, 8)
    levels.bass = ease(levels.bass, bass, dt, 2.5, 2.0)
    levels.mid = ease(levels.mid, mid, dt, 2.5, 2.0)
    levels.high = ease(levels.high, high, dt, 2.8, 2.0)
    levels.drive = ease(levels.drive, drive, dt, 2.0, 1.5)
    levels.flux = ease(levels.flux, flux, dt, 2.5, 2.0)
    for (let j = 0; j < BANDS; j++) {
      levels.bands[j] = ease(levels.bands[j], spectrum[j], dt, 3.0, 2.2)
    }
  }

  return levels
}

/** The full player is closed: the capture is let go, and the audio context rests until it opens. */
export function stopHearing() {
  release()
  captured = null
  capturedSrc = ''
  recapturedForSrc = ''
  triedAt = -Infinity
  void ctx?.suspend().catch(() => {})
}
