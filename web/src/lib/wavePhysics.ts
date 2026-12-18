// Zero-lag motion state for «Волна в плеере» (PlayerWave.svelte).
//
// Deliberately avoids velocity-integrated springs (which delay peaks by ~100 ms and break
// audio-visual sync) and avoids jittery phase-jerks or strobe flashes. Every instrument envelope
// peaks on the exact frame of the sound and settles cleanly, while ambient drift stays serene.

import type { Levels } from './hearingCore'

export type WaveMotion = {
  /** Calm, steady ambient drift phase (never jerks on hits; slow when quiet, moderately flowing when loud). */
  flow: number
  /** Slow hypnotic rotation phase for Shape look (~40–75 s per full turn). */
  spin: number
  /** Current flow speed (rad/s). */
  flowSpeed: number
  /** Zero-lag kick envelope (0..1): snaps immediately on kick, decays cleanly in ~130 ms. */
  kick: number
  /** Zero-lag snare envelope (0..1): snaps immediately on snare/backbeat, decays in ~115 ms. */
  snap: number
  /** Zero-lag cymbal / hi-hat crest shimmer (0..1). */
  spark: number
  /** Smoothed section intensity (0..1): keeps quiet verses genuinely calm and choruses full. */
  drive: number
  /** Warm low-end under-glow tied directly to kick & bass (never strobes). */
  glow: number
}

const clamp = (v: number) => (v <= 0 ? 0 : v >= 1 ? 1 : v)
const ease = (v: number, to: number, dt: number, up: number, down: number) =>
  v + (to - v) * (1 - Math.exp(-dt * (to > v ? up : down)))

export function createWaveMotion(): WaveMotion {
  return {
    flow: 0,
    spin: 0,
    flowSpeed: 0.15,
    kick: 0,
    snap: 0,
    spark: 0,
    drive: 0,
    glow: 0,
  }
}

export function stepWaveMotion(m: WaveMotion, L: Levels, dtRaw: number): WaveMotion {
  const dt = Math.min(0.06, Math.max(0.001, dtRaw))
  const e = L.energy

  // Section intensity rises smoothly into choruses and settles calmly in quiet verses/pauses.
  m.drive = ease(m.drive, L.drive * e, dt, 3.2, 1.8)

  // Instant-attack, clean-release instrument impulses (0-frame lag to the ear!).
  const kickTarget = clamp(L.punch * e)
  m.kick = kickTarget >= m.kick ? kickTarget : m.kick * Math.exp(-dt / 0.13)

  const snapTarget = clamp(L.snap * e)
  m.snap = snapTarget >= m.snap ? snapTarget : m.snap * Math.exp(-dt / 0.115)

  const sparkTarget = clamp((0.6 * L.spark + 0.45 * L.high) * e)
  m.spark = sparkTarget >= m.spark ? m.spark + (sparkTarget - m.spark) * 0.88 : m.spark * Math.exp(-dt / 0.095)

  // Calm, continuous ambient flow: serene on pause/verses (0.14–0.32), gently flowing on loud parts (0.7–1.05).
  // Never accelerates abruptly on individual hits so the eye reads real instruments instead of racing sine waves.
  const targetSpeed = 0.14 + e * (0.18 + 0.68 * m.drive)
  m.flowSpeed = ease(m.flowSpeed, targetSpeed, dt, 2.5, 1.8)
  m.flow += dt * m.flowSpeed

  // Slow meditative turn for Shape: ~0.06..0.18 rad/s (one full turn in 35–100 seconds — never frantic!).
  m.spin += dt * (0.04 + e * (0.05 + 0.1 * m.drive))

  const WRAP = Math.PI * 2048
  if (m.flow > WRAP) m.flow -= WRAP
  if (m.spin > WRAP) m.spin -= WRAP

  // Grounded low-end glow follows bass & kick smoothly without strobing.
  const glowTarget = clamp((0.14 * m.drive + 0.48 * L.bass + 0.42 * m.kick) * e)
  m.glow = glowTarget > m.glow ? m.glow + (glowTarget - m.glow) * 0.8 : ease(m.glow, glowTarget, dt, 10, 5.5)

  return m
}
