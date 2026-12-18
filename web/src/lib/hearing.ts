// What the full player's wave hears: multi-band levels, kick/snare/riff/cymbal transients,
// musical drive and a 32-band live spectrum off two AnalyserNodes.
//
// The playing <audio> is captured (captureStream), not routed through Web Audio: routed, a stream
// from another origin that doesn't allow it (CORS) would go silent for the listener too, while a
// capture of it is only refused. SoundCloud's and Yandex's streams are asked for in CORS and heard,
// as is whatever plays through hls.js; YouTube's are where the extension or Masaki let the page
// read them (media.svelte.ts, readable). Where nothing can be heard — that refusal, a browser
// without the capture (Firefox's own mutes the element, Safari has none), a stand-in track with
// no sound — the wave breathes organically on its own while the music plays.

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
    // Lower smoothing than 0.5 so fast metal riffs and 16th-note kicks stay crisp and agile.
    analyser.smoothingTimeConstant = 0.25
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
    resetState()
  }

  const track = liveAudioTrack(stream)
  if (!forceRecapture && el === captured && track) {
    if (track.id !== trackId) attach(track)
    tryResume(now)
    return true
  }

  // Reconnect immediately when the underlying <audio> element swapped (takeOver); only throttle
  // retries against the exact same element.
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

  // Chromium sometimes returns a MediaStream whose audio track appears a few dozen milliseconds
  // later once decoding begins — attach immediately when addtrack fires instead of waiting 1 s.
  const currentStream = stream
  onAddTrack = (e: MediaStreamTrackEvent) => {
    if (stream !== currentStream || e.track.kind !== 'audio' || e.track.readyState !== 'live') return
    attach(e.track)
  }
  currentStream.addEventListener('addtrack', onAddTrack)
  return false
}

/** Organic, non-metronomic fallback breathing when audio cannot be heard (CORS / waveHears off). */
function fillBreathing(now: number) {
  const t = now / 1000
  const swell = 0.5 + 0.5 * Math.sin(t * 0.42)
  const bass = 0.34 + 0.22 * Math.sin(t * 1.15) + 0.08 * Math.sin(t * 2.35 + 0.7)
  const mid = 0.44 + 0.2 * Math.sin(t * 0.78 + 1.1) + 0.1 * Math.cos(t * 1.9 - 0.4)
  const high = 0.2 + 0.14 * Math.sin(t * 2.1 + 0.3) + 0.07 * Math.sin(t * 3.7)
  const drive = 0.38 + 0.24 * swell + 0.1 * Math.sin(t * 1.4 + 2.0)
  const flux = 0.18 + 0.14 * (0.5 + 0.5 * Math.sin(t * 1.7 + 0.6))
  for (let j = 0; j < BANDS; j++) {
    const u = j / (BANDS - 1)
    const lowW = Math.pow(1 - u, 1.8)
    const midW = Math.exp(-Math.pow((u - 0.45) / 0.25, 2))
    const hiW = Math.pow(u, 1.3)
    const wave = 0.72 + 0.28 * Math.sin(t * (1.05 + (j % 5) * 0.28) + j * 1.15)
    spectrum[j] = Math.min(1, (bass * lowW + 0.85 * mid * midW + 0.65 * high * hiW) * wave)
  }
  return { bass, mid, high, drive, flux }
}

/** Where the wave stands now, [dt] seconds after it was asked last. [listen] keeps the setting «Под музыку». */
export function hear(now: number, dtRaw: number, listen: boolean): Levels {
  const dt = Math.min(0.1, Math.max(0.001, dtRaw))
  const playing = player.playing && !player.loading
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
  let heard = false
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
        // If the element is actively playing audible sound yet the capture outputs digital silence
        // for > 1.6 s (can happen in Chromium after src reuse), recapture once for this src.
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
  levels.punch = heard ? punch : 0
  levels.snap = heard ? snap : 0
  levels.spark = heard ? spark : 0
  // Snappy rise & agile decay when hearing real music so fast metal passages stay crisp, not mushy.
  levels.bass = ease(levels.bass, bass, dt, heard ? 26 : 3.5, heard ? 8.5 : 2.2)
  levels.mid = ease(levels.mid, mid, dt, heard ? 22 : 3.5, heard ? 7.5 : 2.2)
  levels.high = ease(levels.high, high, dt, heard ? 36 : 4, heard ? 11 : 2.8)
  levels.drive = ease(levels.drive, drive, dt, heard ? 5.5 : 2, heard ? 1.8 : 1.2)
  levels.flux = ease(levels.flux, flux, dt, heard ? 18 : 3, heard ? 6.5 : 2)
  levels.energy = ease(levels.energy, playing ? 1 : 0, dt, 2.6, 1.1)
  for (let j = 0; j < BANDS; j++) {
    levels.bands[j] = ease(levels.bands[j], spectrum[j], dt, heard ? 28 : 4, heard ? 8.5 : 2.5)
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
