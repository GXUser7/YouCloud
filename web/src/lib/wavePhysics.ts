// Spring-inertia motion engine for «Волна в плеере» (PlayerWave.svelte).
// Turns multi-band audio levels (hearingCore.ts) into continuous physical motion:
// velocity-driven flow, elastic kick & snare/riff springs, alternating groove sway,
// high-frequency shimmer phase and turbulence that stays vividly alive on dense metal walls
// while remaining serene on quiet verses and pauses.

import type { Levels } from './hearingCore'

export type WavePhysics = {
  /** Primary wave travel phase (accelerates with drive, flux and drum hits). */
  flow: number
  /** Secondary counter-phase for cross-waves and harmonic interference. */
  drift: number
  /** Fast high-frequency shimmer/ripple phase driven by cymbals, hats and distortion fizz. */
  ripple: number
  /** Rotational phase for Shape look (speeds up with drive and kicks forward on impacts). */
  spin: number
  /** Instantaneous phase speed multiplier (exported for testing / diagnostics). */
  flowSpeed: number
  /** Elastic low-end kick spring displacement (0..1.4) and velocity. */
  kick: number
  kickVel: number
  /** Snappy mid-range snare/guitar-chug spring displacement (0..1.3) and velocity. */
  snap: number
  snapVel: number
  /** High-frequency spark/shimmer envelope (0..1.2). */
  shimmer: number
  /** Alternating horizontal groove sway (-1..1) and velocity. */
  sway: number
  swayVel: number
  swayDir: number
  /** Smoothed musical drive/intensity (0..1). */
  drive: number
  /** Smoothed spectral turbulence (0..1) — keeps dense tremolo/blastbeat walls alive. */
  turbulence: number
  /** Smoothed internal bloom/glow intensity (0..1.3). */
  glow: number
  /** Edge/crest flash brightness on snare/cymbal/kick attacks (0..1.2). */
  flash: number
}

const clamp = (v: number, lo = 0, hi = 1) => (v < lo ? lo : v > hi ? hi : v)
const ease = (v: number, to: number, dt: number, up: number, down: number) =>
  v + (to - v) * (1 - Math.exp(-dt * (to > v ? up : down)))

export function createWavePhysics(): WavePhysics {
  return {
    flow: 0,
    drift: 0,
    ripple: 0,
    spin: 0,
    flowSpeed: 0.2,
    kick: 0,
    kickVel: 0,
    snap: 0,
    snapVel: 0,
    shimmer: 0,
    sway: 0,
    swayVel: 0,
    swayDir: 1,
    drive: 0,
    turbulence: 0,
    glow: 0,
    flash: 0,
  }
}

/** Advances one critically-to-underdamped spring toward [target] with bounded step for stability. */
function stepSpring(pos: number, vel: number, target: number, stiffness: number, damping: number, dt: number): [number, number] {
  // Two sub-steps keep high-stiffness springs rock-solid even at 30 fps (dt = 0.033s).
  const half = dt * 0.5
  let p = pos
  let v = vel
  for (let s = 0; s < 2; s++) {
    const acc = (target - p) * stiffness - v * damping
    v += acc * half
    p += v * half
  }
  return [p, v]
}

export function stepWavePhysics(p: WavePhysics, L: Levels, dtRaw: number): WavePhysics {
  const dt = Math.min(0.06, Math.max(0.001, dtRaw))
  const e = L.energy

  // Smooth drive and spectral turbulence so intensity changes feel weighty yet responsive.
  p.drive = ease(p.drive, L.drive * e, dt, 4.5, 1.4)
  p.turbulence = ease(p.turbulence, L.flux * e, dt, 14, 2.2)

  // Elastic kick spring: sharp forward velocity impulse on low-end onset + continuous bass body support.
  if (L.kick && e > 0.15) {
    p.kickVel += (5.4 + 3.2 * L.punch) * e
  }
  const kickTarget = (0.58 * L.punch + 0.24 * L.bass * (0.4 + 0.6 * p.drive)) * e
  ;[p.kick, p.kickVel] = stepSpring(p.kick, p.kickVel, kickTarget, 155, 17, dt)
  p.kick = clamp(p.kick, 0, 1.45)

  // Snappy mid/snare/guitar-riff spring: crisp crack + alternating groove sway.
  if (L.hit && e > 0.15) {
    p.snapVel += (6.2 + 3.4 * L.snap) * e
    p.swayDir = -p.swayDir
    p.swayVel += p.swayDir * (2.6 + 2.2 * L.snap) * e
  } else if (L.kick && e > 0.15) {
    p.swayVel += p.swayDir * (1.2 + 1.1 * L.punch) * e
  }
  const snapTarget = (0.62 * L.snap + 0.28 * L.mid * (0.35 + 0.65 * p.turbulence)) * e
  ;[p.snap, p.snapVel] = stepSpring(p.snap, p.snapVel, snapTarget, 210, 20, dt)
  p.snap = clamp(p.snap, 0, 1.35)

  // Continuous organic sway even during steady riffs (never frozen at center).
  const swayTarget = 0.22 * p.drive * Math.sin(p.drift * 1.4) * e
  ;[p.sway, p.swayVel] = stepSpring(p.sway, p.swayVel, swayTarget, 48, 8.5, dt)
  p.sway = clamp(p.sway, -1.1, 1.1)

  // High-frequency shimmer (cymbals, hi-hats, distorted guitar sizzle).
  const shimmerTarget = clamp((0.68 * L.high + 0.65 * L.spark + 0.25 * L.flux) * e, 0, 1.25)
  p.shimmer = ease(p.shimmer, shimmerTarget, dt, 26, 7.5)

  // Dynamic phase velocity: serene ~0.22 on pause, ~1.0 on calm verses, surging 2.8–3.8 on metal.
  const surge = 0.92 * p.kick + 0.82 * p.snap + 0.75 * p.turbulence
  const speed = 0.22 + e * (0.52 + 1.28 * p.drive + 0.34 * L.mid + surge)
  p.flowSpeed = ease(p.flowSpeed, speed, dt, 12, 3.8)

  p.flow += dt * p.flowSpeed
  p.drift += dt * (0.16 + e * (0.48 + 1.15 * p.drive + 0.7 * p.snap + 0.5 * p.turbulence))
  p.ripple += dt * (0.55 + e * (1.6 + 4.4 * p.shimmer + 3.2 * p.turbulence + 2.2 * p.snap))
  p.spin += dt * (0.18 + e * (0.55 + 2.1 * p.drive + 1.8 * p.kick + 1.4 * p.snap))

  // Wrap phases modulo a large multiple of 2*PI so long sessions never lose float precision.
  const WRAP = Math.PI * 2048
  if (p.flow > WRAP) p.flow -= WRAP
  if (p.drift > WRAP) p.drift -= WRAP
  if (p.ripple > WRAP) p.ripple -= WRAP
  if (p.spin > WRAP) p.spin -= WRAP

  // Internal bloom & crest flash.
  const glowTarget = clamp((0.18 + 0.42 * p.drive + 0.42 * p.kick + 0.28 * p.snap + 0.22 * L.bass) * e, 0, 1.3)
  p.glow = ease(p.glow, glowTarget, dt, 16, 4.2)

  const flashTarget = clamp((0.62 * p.snap + 0.55 * p.shimmer + 0.35 * p.kick) * e, 0, 1.25)
  p.flash = ease(p.flash, flashTarget, dt, 28, 7.5)

  return p
}
