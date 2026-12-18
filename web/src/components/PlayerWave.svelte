<script lang="ts">
  // «Волна в плеере»: behind the full player, a crisp velvety-matte wave in the cover's colours,
  // driven by zero-latency, instrument-separated audio analysis (lib/hearing.ts, lib/wavePhysics.ts).
  //
  // Every layer separates cleanly through light-to-shadow shading (lit crest fading into deep
  // valley shadow) and restrained optical blur so silhouettes stay unmistakably legible even
  // during full-tilt metal choruses, while staying calm and low on quiet verses.
  import { onMount } from 'svelte'
  import { waveShapeForServices } from '../lib/multiWave'
  import { app, effectiveWaveSources, player, WAVE } from '../lib/state.svelte'
  import { BANDS, hear, stopHearing, type Levels } from '../lib/hearing'
  import { createWaveMotion, stepWaveMotion, type WaveMotion } from '../lib/wavePhysics'

  let { around, overlay = false, backdropLuma = null }: { around?: HTMLElement; overlay?: boolean; backdropLuma?: number | null } = $props()

  const baseOverlayOpacity = $derived(Math.max(0.15, Math.min(1, app.waveVideoOpacity / 100)))
  const effectiveVideoLuma = $derived(backdropLuma ?? 0.55)
  const autoBrightBoost = $derived(
    overlay && app.waveVideoAuto ? Math.max(0, Math.min(1, (effectiveVideoLuma - 0.34) / 0.36)) : 0,
  )
  const overlayOpacity = $derived.by(() => {
    if (!overlay) return 1
    if (!app.waveVideoAuto) return baseOverlayOpacity
    if (effectiveVideoLuma < 0.32) return Math.max(0.18, Math.min(1, baseOverlayOpacity * 0.9))
    return Math.min(1, baseOverlayOpacity + autoBrightBoost * 0.22)
  })
  // `screen` vanishes over bright/white videos; only use it when live video sampling confirms a dark scene.
  const overlayBlend = $derived(
    !overlay ? 'normal' : app.waveVideoAuto && backdropLuma !== null && backdropLuma < 0.32 ? 'screen' : 'normal',
  )

  type RGB = [number, number, number]
  type Colors = { bg: RGB; shadow: RGB; deep: RGB; mid: RGB; light: RGB; accent: RGB; dark: boolean }

  // Restrained optical blur in buffer pixels (<= 520 px buffer -> ~7–9 px soft edge on 1080p):
  // keeps velvet softness without dissolving wave crests, petals or silk folds into flat mud.
  const BLUR = { dunes: 2.6, shape: 2.8, tide: 2.2, silk: 2.4 }

  const REST: Levels = {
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

  let canvas: HTMLCanvasElement
  let soft = $state(false)

  const calm = matchMedia('(prefers-reduced-motion: reduce)')

  function parse(value: string): RGB | null {
    const v = value.trim()
    if (/^#[0-9a-f]{6}$/i.test(v)) {
      const n = parseInt(v.slice(1), 16)
      return [n >> 16, (n >> 8) & 255, n & 255]
    }
    const m = /rgba?\(\s*([\d.]+)[\s,]+([\d.]+)[\s,]+([\d.]+)/.exec(v)
    return m ? [+m[1], +m[2], +m[3]] : null
  }

  const luma = (c: RGB) => (0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]) / 255
  const css = (c: RGB, a = 1) =>
    `rgba(${Math.round(c[0])},${Math.round(c[1])},${Math.round(c[2])},${Math.max(0, Math.min(1, a)).toFixed(3)})`
  const mix = (a: RGB, b: RGB, t: number): RGB => [
    a[0] + (b[0] - a[0]) * t,
    a[1] + (b[1] - a[1]) * t,
    a[2] + (b[2] - a[2]) * t,
  ]

  /**
   * Calibrated tonal ladder from the cover's theme:
   * shadow < bg < deep < mid < light, so every wave layer can show a lit ridge dropping into a
   * deep valley shadow — crystal-clear form contrast with high text legibility.
   */
  function palette(): Colors | null {
    const style = getComputedStyle(document.documentElement)
    const get = (name: string) => parse(style.getPropertyValue(name))
    const bg = get('--surface')
    const rawDeep = get('--primary-container')
    const primary = get('--primary')
    if (!bg || !rawDeep || !primary) return null

    const rawMid = get('--seed') ?? primary
    const light = get('--primary-fixed-dim') ?? primary
    const tertiary = get('--tertiary') ?? light

    const bgLuma = luma(bg)
    const dark = bgLuma < 0.5
    const shadow: RGB = dark ? mix(bg, [0, 0, 0], 0.45) : mix(bg, rawDeep, 0.22)

    const richMidTarget = dark ? mix(rawDeep, primary, 0.52) : mix(rawDeep, primary, 0.48)
    const midContrast = Math.abs(luma(rawMid) - bgLuma)
    const midLift = midContrast < 0.22 ? Math.min(0.76, (0.22 - midContrast) * 3.8) : 0.2
    const mid = mix(rawMid, richMidTarget, midLift)

    const deepContrast = Math.abs(luma(rawDeep) - bgLuma)
    const deep = deepContrast < 0.09 ? mix(rawDeep, mid, 0.36) : rawDeep

    const accent = mix(tertiary, light, 0.35)
    return { bg, shadow, deep, mid, light, accent, dark }
  }

  // Reusable scratch buffer so wave curves allocate zero arrays per frame.
  let ysBuf = new Float32Array(320)
  function sampleAcross(W: number, step: number, y: (x: number) => number): number {
    const count = Math.floor(W / step) + 1
    if (ysBuf.length < count) ysBuf = new Float32Array(count)
    for (let j = 0; j < count; j++) ysBuf[j] = y(j * step)
    return count
  }

  function fillUnder(g: CanvasRenderingContext2D, W: number, H: number, count: number, step: number, fill: string | CanvasGradient) {
    g.beginPath()
    g.moveTo(0, H)
    for (let j = 0; j < count; j++) g.lineTo(j * step, ysBuf[j])
    g.lineTo(W, H)
    g.closePath()
    g.fillStyle = fill
    g.fill()
  }

  function strokeCrest(g: CanvasRenderingContext2D, count: number, step: number, color: string, width: number) {
    g.beginPath()
    for (let j = 0; j < count; j++) {
      if (j) g.lineTo(j * step, ysBuf[j])
      else g.moveTo(0, ysBuf[j])
    }
    g.strokeStyle = color
    g.lineWidth = width
    g.stroke()
  }

  /** Smoothly samples a sub-range [from..to] of the 32-band spectrum with a 3-tap kernel so
   *  real instrument peaks carve readable hills while keeping organic curves. */
  function sampleRange(bands: Float32Array, from: number, to: number, t: number): number {
    const pos = from + Math.max(0, Math.min(1, t)) * (to - from)
    const i = Math.floor(pos)
    const f = pos - i
    const at = (idx: number) => bands[Math.max(from, Math.min(to, idx))]
    const smoothAt = (idx: number) => 0.2 * at(idx - 1) + 0.6 * at(idx) + 0.2 * at(idx + 1)
    const a = smoothAt(i)
    const b = smoothAt(i + 1)
    return a + (b - a) * (0.5 - 0.5 * Math.cos(f * Math.PI))
  }

  /**
   * Dunes: three crisp, light-and-shadow sculpted waves driven directly by separate instruments:
   * - Back dune  (2.2–14 kHz): vocals, lead & cymbals
   * - Mid dune   (160–2800 Hz): guitars, chords & snare backbeat
   * - Front dune (35–160 Hz)  : kick drum & bass guitar
   * Each dune has a lit upper ridge dropping quickly into deep valley shadow so overlapping layers
   * stay unmistakably legible even during dense metal choruses.
   */
  function dunes(g: CanvasRenderingContext2D, W: number, H: number, L: Levels, M: WaveMotion, C: Colors) {
    // Deep horizon vignette keeps upper lyrics/title crisp while letting wave crests glow below.
    const glowR = H * (0.58 + 0.2 * L.bass + 0.16 * M.kick)
    const glow = g.createRadialGradient(W * 0.5, H * 1.04, 0, W * 0.5, H * 1.04, glowR)
    glow.addColorStop(0, css(C.mid, 0.24 + 0.34 * M.glow))
    glow.addColorStop(0.6, css(C.deep, 0.14 + 0.14 * M.drive))
    glow.addColorStop(1, css(C.mid, 0))
    g.fillStyle = glow
    g.fillRect(0, 0, W, H)

    const step = 2
    const e = L.energy

    // Layer 0 (far): Vocals, synths, solo & cymbals (bands 18..31) — visible above guitars on upper stage.
    {
      const base = H * (0.56 - 0.04 * M.drive)
      let minY = H
      const count = sampleAcross(W, step, (x) => {
        const nx = x / W
        const arch = 0.52 + 0.48 * Math.sin(nx * Math.PI)
        const spec = sampleRange(L.bands, 18, 31, Math.abs(nx - 0.5) * 2)
        const drift = H * 0.014 * Math.sin(nx * Math.PI * 2.2 + M.flow * 0.55)
        const y = base - H * (0.28 * spec * arch + (0.06 * L.high + 0.07 * M.spark) * arch) * e - drift
        if (y < minY) minY = y
        return y
      })
      const fill = g.createLinearGradient(0, Math.max(0, minY), 0, Math.min(H, minY + H * 0.34))
      fill.addColorStop(0, css(mix(C.deep, C.mid, 0.55 + 0.2 * M.spark), 0.82))
      fill.addColorStop(0.45, css(C.deep, 0.68))
      fill.addColorStop(1, css(C.shadow, 0.9))
      fillUnder(g, W, H, count, step, fill)
      strokeCrest(g, count, step, css(mix(C.light, C.accent, 0.45), 0.18 + 0.52 * Math.max(L.high * e, M.spark)), 2.0)
    }

    // Layer 1 (mid): Guitars, chords, main vocals & snare (bands 6..19)
    {
      const base = H * (0.73 - 0.04 * M.drive)
      let minY = H
      const count = sampleAcross(W, step, (x) => {
        const nx = x / W
        const arch = 0.48 + 0.52 * Math.sin(nx * Math.PI)
        const spec = sampleRange(L.bands, 6, 19, nx)
        const snareBell = Math.exp(-Math.pow((nx - 0.5) / 0.34, 2))
        const drift = H * 0.016 * Math.sin(nx * Math.PI * 3 - M.flow * 0.7 + 1.2)
        const y = base - H * (0.31 * spec * arch + 0.11 * M.snap * snareBell) * e - drift
        if (y < minY) minY = y
        return y
      })
      const fill = g.createLinearGradient(0, Math.max(0, minY), 0, Math.min(H, minY + H * 0.3))
      fill.addColorStop(0, css(mix(C.mid, C.light, 0.24 + 0.26 * M.snap), 0.9))
      fill.addColorStop(0.42, css(C.deep, 0.88))
      fill.addColorStop(1, css(C.shadow, 0.96))
      fillUnder(g, W, H, count, step, fill)
      strokeCrest(g, count, step, css(C.light, 0.18 + 0.36 * L.mid * e + 0.36 * M.snap), 2.1)
    }

    // Layer 2 (front): Kick drum & bass guitar (bands 0..6) — stays grounded at the bottom so it never hides mids/highs.
    {
      const base = H * (0.87 - 0.02 * M.drive)
      let minY = H
      const count = sampleAcross(W, step, (x) => {
        const nx = x / W
        const center = Math.exp(-Math.pow((nx - 0.5) / 0.4, 2))
        const spec = sampleRange(L.bands, 0, 6, Math.abs(nx - 0.5) * 2)
        const drift = H * 0.012 * Math.sin(nx * Math.PI * 2 + M.flow * 0.45 + 2.4)
        const y = base - H * (0.14 * spec * (0.4 + 0.6 * center) + (0.09 * L.bass + 0.14 * M.kick) * (0.32 + 0.68 * center)) * e - drift
        if (y < minY) minY = y
        return y
      })
      const fill = g.createLinearGradient(0, Math.max(0, minY), 0, H)
      fill.addColorStop(0, css(mix(C.mid, C.light, 0.32 + 0.28 * M.kick), 0.94))
      fill.addColorStop(0.38, css(mix(C.deep, C.mid, 0.35), 0.92))
      fill.addColorStop(1, css(C.shadow, 0.96))
      fillUnder(g, W, H, count, step, fill)
      strokeCrest(g, count, step, css(C.light, 0.22 + 0.38 * M.kick + 0.22 * M.spark), 2.3)
    }
  }

  /** Clean, smooth M3 Expressive lobed contour. */
  function lobed(g: CanvasRenderingContext2D, cx: number, cy: number, r: number, n: number, depth: number, turn: number) {
    const STEPS = 160
    g.beginPath()
    for (let i = 0; i <= STEPS; i++) {
      const a = (i / STEPS) * Math.PI * 2
      const rr = r * (1 + depth * Math.cos(n * (a + turn)))
      const x = cx + rr * Math.cos(a)
      const y = cy + rr * Math.sin(a)
      if (i) g.lineTo(x, y)
      else g.moveTo(x, y)
    }
    g.closePath()
  }

  type Ring = { r: number; a: number; turn: number; accent: boolean }

  /**
   * Shape: calm, sculptural «Моя волна» lobes anchored steadily behind the cover, with clear
   * rim lighting and radial shading so each rotating layer reads distinctly instead of blending
   * into one flat blob.
   */
  function shape(
    g: CanvasRenderingContext2D,
    W: number,
    H: number,
    L: Levels,
    M: WaveMotion,
    C: Colors,
    at: Spot,
    rings: Ring[],
    dt: number,
  ) {
    const mood = WAVE.moods.find((m) => m.seed === app.waveMood)
    const form = app.multiServiceWave
      ? waveShapeForServices(effectiveWaveSources())
      : { lobes: mood?.lobes ?? 8, depth: mood?.depth ?? 0.07 }
    const n = form.lobes
    const cx = W * at.x
    const cy = H * at.y
    const baseR = H * at.r * 1.24
    const e = L.energy

    // Subtle dark-to-deep radial stage backdrop.
    const farX = W * (at.x > 0.5 ? 0.16 : 0.84)
    const far = g.createRadialGradient(farX, H * 0.26, 0, farX, H * 0.26, H * 0.78)
    far.addColorStop(0, css(C.deep, 0.28 + 0.12 * M.drive))
    far.addColorStop(1, css(C.deep, 0))
    g.fillStyle = far
    g.fillRect(0, 0, W, H)

    // Smooth, unhurried beat rings.
    for (let i = rings.length - 1; i >= 0; i--) {
      const ring = rings[i]
      ring.r += dt * H * 0.34
      ring.a -= dt * 0.26
      if (ring.a <= 0 || ring.r > Math.max(W, H) * 1.15) {
        rings.splice(i, 1)
        continue
      }
      lobed(g, cx, cy, ring.r, n, 0.055, ring.turn)
      g.strokeStyle = css(ring.accent ? C.accent : C.light, ring.a)
      g.lineWidth = Math.max(1.8, H * 0.009)
      g.stroke()
    }

    const baseDepth = Math.max(0.065, form.depth * 0.75) + 0.02 * e

    const drawLayer = (
      radius: number,
      lobes: number,
      depth: number,
      turn: number,
      innerCol: RGB,
      edgeCol: RGB,
      rimAlpha: number,
      fillAlpha: number,
    ) => {
      lobed(g, cx, cy, radius, lobes, depth, turn)
      const grad = g.createRadialGradient(cx, cy, radius * 0.25, cx, cy, radius * 1.1)
      grad.addColorStop(0, css(innerCol, fillAlpha))
      grad.addColorStop(0.72, css(edgeCol, fillAlpha))
      grad.addColorStop(1, css(C.shadow, fillAlpha * 0.92))
      g.fillStyle = grad
      g.fill()
      if (rimAlpha > 0.02) {
        g.strokeStyle = css(C.light, rimAlpha)
        g.lineWidth = 1.6
        g.stroke()
      }
    }

    // Layer 0 (outer): vocals, synths & cymbals (high + spark) open and light the outer petals.
    drawLayer(
      baseR * (1.66 + (0.18 * L.high + 0.14 * M.spark + 0.06 * M.drive) * e),
      n + 2,
      baseDepth + (0.04 * L.high + 0.03 * M.spark) * e,
      M.spin * 0.55,
      mix(C.bg, C.deep, 0.78),
      C.deep,
      0.14 + 0.34 * Math.max(L.high * e, M.spark),
      0.86,
    )

    // Layer 1 (middle): guitars, main vocals & snare (mid + snap) swell and carve the middle petals.
    drawLayer(
      baseR * (1.3 + (0.17 * L.mid + 0.15 * M.snap) * e),
      n,
      baseDepth + (0.04 * L.mid + 0.035 * M.snap) * e,
      -M.spin * 0.8,
      mix(C.deep, C.mid, 0.52 + 0.24 * M.snap),
      mix(C.deep, C.mid, 0.28),
      0.18 + 0.32 * Math.max(L.mid * e, M.snap),
      0.9,
    )

    // Layer 2 (inner): subwoofer core locked 1-to-1 to bass & kick drum directly behind the cover.
    drawLayer(
      baseR * (1.02 + (0.12 * L.bass + 0.16 * M.kick) * e),
      n,
      baseDepth + (0.03 * L.bass + 0.035 * M.kick) * e,
      M.spin * 1.05,
      mix(C.mid, C.light, 0.26 + 0.22 * M.kick),
      C.mid,
      0.24 + 0.34 * M.kick,
      0.92,
    )

    // Gentle core halo behind the cover (never washes out contrast over the text side).
    const core = g.createRadialGradient(cx, cy, 0, cx, cy, baseR * (1.04 + 0.12 * M.kick * e))
    core.addColorStop(0, css(C.light, 0.14 + 0.18 * M.glow + 0.1 * M.snap))
    core.addColorStop(1, css(C.light, 0))
    g.fillStyle = core
    g.fillRect(0, 0, W, H)
  }

  /**
   * Tide: pure, high-contrast mirrored live spectrum along the bottom.
   * Center = kick & sub-bass, middle wings = guitars / vocals / snare, edges = cymbals.
   */
  function tide(
    g: CanvasRenderingContext2D,
    W: number,
    H: number,
    L: Levels,
    M: WaveMotion,
    C: Colors,
    slow: Float32Array,
  ) {
    const bloom = g.createRadialGradient(W * 0.5, H * 1.02, 0, W * 0.5, H * 1.02, H * (0.58 + 0.22 * M.kick + 0.14 * L.bass))
    bloom.addColorStop(0, css(C.mid, 0.22 + 0.34 * M.glow))
    bloom.addColorStop(1, css(C.mid, 0))
    g.fillStyle = bloom
    g.fillRect(0, 0, W, H)

    const step = 2
    const e = L.energy
    const drawSpectrum = (
      bands: Float32Array,
      base: number,
      lift: number,
      topColor: RGB,
      midColor: RGB,
      alpha: number,
      kickBoost: number,
      snareBoost: number,
      driftScale: number,
    ) => {
      let minY = H
      const count = sampleAcross(W, step, (x) => {
        const nx = x / W
        const dist = Math.abs(nx - 0.5) * 2
        const centerBell = Math.exp(-dist * dist * 5)
        const wingBell = Math.exp(-Math.pow((dist - 0.46) / 0.22, 2))
        const spec = sampleRange(bands, 0, BANDS - 1, dist)
        const calmDrift = Math.sin(nx * Math.PI * 2.5 + M.flow * driftScale) * 0.008
        const y = base - H * ((lift * spec + kickBoost * centerBell + snareBoost * wingBell) * e + calmDrift)
        if (y < minY) minY = y
        return y
      })
      const fill = g.createLinearGradient(0, Math.max(0, minY), 0, H)
      fill.addColorStop(0, css(topColor, alpha))
      fill.addColorStop(0.45, css(midColor, alpha * 0.88))
      fill.addColorStop(1, css(C.shadow, alpha * 0.96))
      fillUnder(g, W, H, count, step, fill)
      return count
    }

    // Soft trailing echo behind the live spectrum.
    drawSpectrum(slow, H * 0.82, 0.4, mix(C.deep, C.mid, 0.45), C.deep, 0.8, 0.06 * L.bass, 0.04 * L.mid, 0.5)

    // Instant live foreground spectrum with clear light-to-shadow depth.
    const fg = drawSpectrum(
      L.bands,
      H * 0.9,
      0.42,
      mix(C.mid, C.light, 0.26 + 0.22 * M.snap),
      C.deep,
      0.92,
      0.13 * M.kick,
      0.09 * M.snap,
      -0.6,
    )
    strokeCrest(g, fg, step, css(mix(C.light, C.accent, 0.35 * M.spark), 0.24 + 0.44 * M.spark + 0.28 * M.snap), 2.3)
  }

  /**
   * Silk: eight monumental diagonal cloth folds across the full window.
   * No muddy global veil on top — instead, each ribbon carries its own deep trough shadow
   * rising to a crisp lit fold edge driven by its frequency band (bass low -> guitars mid ->
   * cymbals high), so the drapery stays unmistakably 3D and legible while keeping text readable.
   */
  function silk(g: CanvasRenderingContext2D, W: number, H: number, L: Levels, M: WaveMotion, C: Colors) {
    const FOLDS = 8
    const step = 3
    const e = L.energy

    const bandForFold = (k: number) => {
      const clampedK = Math.max(0, Math.min(FOLDS - 1, k))
      // Bottom folds listen to low-end / bass, middle to guitars/vocals, top to cymbals.
      const frac = 1 - clampedK / (FOLDS - 1)
      const idx = Math.min(BANDS - 1, Math.floor(frac * (BANDS - 1)))
      return L.bands[idx] * e
    }

    const edge = (k: number, x: number) => {
      const nx = x / W
      const u = nx * Math.PI * 2
      const local = bandForFold(k)
      const isLow = k >= FOLDS - 3
      const isMid = k >= 2 && k < FOLDS - 2
      const A = H * (0.032 + 0.02 * e + 0.1 * local + (isLow ? 0.09 * M.kick * e : isMid ? 0.065 * M.snap * e : 0.04 * M.spark * e))
      return (
        H * (-0.28 + (1.64 * k) / FOLDS) -
        (x - W / 2) * 0.32 +
        A * Math.sin(u * 0.85 + M.flow * 0.55 + k * 0.62) +
        A * 0.36 * Math.sin(u * 1.9 - M.flow * 0.72 + k * 1.1)
      )
    }

    for (let k = 0; k < FOLDS; k++) {
      let topMin = H
      let botMax = 0
      g.beginPath()
      for (let x = 0; x <= W; x += step) {
        const y = edge(k, x)
        if (y < topMin) topMin = y
        if (x) g.lineTo(x, y)
        else g.moveTo(x, y)
      }
      for (let x = W - (W % step); x >= 0; x -= step) {
        const y = edge(k + 1, x) + 2
        if (y > botMax) botMax = y
        g.lineTo(x, y)
      }
      g.closePath()

      const bandVal = bandForFold(k)
      const isLow = k >= FOLDS - 3
      const isMid = k >= 2 && k < FOLDS - 2
      const hitBoost = isLow ? M.kick * 0.32 : isMid ? M.snap * 0.32 : M.spark * 0.32
      const sheen = Math.pow(0.5 + 0.5 * Math.sin(k * 0.85 - M.flow * 0.9), 2.2)
      const litStrength = Math.min(1, 0.24 + 0.34 * sheen + 0.44 * bandVal + hitBoost)

      const ridgeColor = mix(C.deep, mix(C.mid, C.light, 0.38 * litStrength), litStrength)
      const bodyColor = mix(C.shadow, C.deep, 0.52 + 0.28 * bandVal)

      // Transverse light-to-shadow gradient across each fold creates unmistakable 3D silk pleats
      // while keeping the overall backdrop dark enough for white lyrics/headlines.
      const y0 = Math.max(0, topMin)
      const y1 = Math.min(H, Math.max(y0 + 12, botMax))
      const fill = g.createLinearGradient(0, y0, 0, y1)
      fill.addColorStop(0, css(ridgeColor, 0.95))
      fill.addColorStop(0.28, css(bodyColor, 0.95))
      fill.addColorStop(0.82, css(C.shadow, 0.96))
      fill.addColorStop(1, css(C.shadow, 0.98))
      g.fillStyle = fill
      g.fill()

      // Crisp specular highlight along the upper edge of the fold so each band's wave is readable.
      g.beginPath()
      for (let x = 0; x <= W; x += step) {
        const y = edge(k, x)
        if (x) g.lineTo(x, y)
        else g.moveTo(x, y)
      }
      g.strokeStyle = css(mix(C.light, C.accent, 0.25 * sheen), 0.1 + 0.32 * litStrength)
      g.lineWidth = 1.6 + 1.1 * litStrength
      g.stroke()
    }

    // Light touch only in overlay mode or gentle vignette — never a muddy 46% wash!
    if (!overlay && C.dark) {
      const vig = g.createRadialGradient(W * 0.5, H * 0.5, H * 0.25, W * 0.5, H * 0.5, Math.max(W, H) * 0.78)
      vig.addColorStop(0, css(C.bg, 0.1))
      vig.addColorStop(1, css(C.shadow, 0.34))
      g.fillStyle = vig
      g.fillRect(0, 0, W, H)
    }
  }

  /** Where the cover is, as shares of the picture: the shape grows from under it. */
  type Spot = { x: number; y: number; r: number }

  /** Narrow, with the lyrics or the queue in the cover's place: left of the middle. */
  const NO_COVER: Spot = { x: 0.3, y: 0.52, r: 0.22 }

  function spot(): Spot | null {
    const box = canvas.getBoundingClientRect()
    const art = around?.getBoundingClientRect()
    if (!art?.width || !box.width) return null
    return {
      x: (art.left + art.width / 2 - box.left) / box.width,
      y: (art.top + art.height / 2 - box.top) / box.height,
      r: art.width / 2 / box.height,
    }
  }

  onMount(() => {
    const g = canvas.getContext('2d')!
    const scene = document.createElement('canvas')
    const s = scene.getContext('2d')!
    soft = !('filter' in CanvasRenderingContext2D.prototype)

    let colors = palette()
    let shown: Colors | null = colors && { ...colors }
    const found = spot()
    let at: Spot = found ?? { ...NO_COVER }
    let placed = !!found
    let gliding = false
    const rings: Ring[] = []
    const slow = new Float32Array(BANDS)
    const motion = createWaveMotion()
    let ringAt = 0
    let last = 0
    let drawn = 0
    let lookedAt = 0
    let raf = 0

    let W = 2
    let H = 2
    const sized = new ResizeObserver(() => {
      const cw = Math.max(8, canvas.clientWidth)
      const ch = Math.max(8, canvas.clientHeight)
      // Cap long edge at <= 520 px (sharp silhouettes, still ultra-cheap on GPU even at 4K).
      const scale = Math.max(3, Math.ceil(Math.max(cw, ch) / 520))
      W = Math.max(2, Math.round(cw / scale))
      H = Math.max(2, Math.round(ch / scale))
      canvas.width = scene.width = W
      canvas.height = scene.height = H
      drawn = 0
    })
    sized.observe(canvas)

    const frame = (now: number) => {
      raf = requestAnimationFrame(frame)
      if (document.hidden) {
        last = now
        return
      }
      const still = calm.matches
      const minStep = still ? 500 : gliding ? 0 : player.playing ? 15 : 50
      if (now - drawn < minStep) return
      const dt = last ? Math.min(0.06, Math.max(0.001, (now - last) / 1000)) : 0.016
      last = drawn = now

      if (now - lookedAt > 240) {
        lookedAt = now
        colors = palette() ?? colors
      }

      gliding = false
      if (app.waveLook === 'shape') {
        const to = spot()
        if (to && !placed) {
          at = to
          placed = true
        }
        const target = to ?? NO_COVER
        const k = still ? 1 : 1 - Math.exp(-dt / 0.08)
        at = { x: at.x + (target.x - at.x) * k, y: at.y + (target.y - at.y) * k, r: at.r + (target.r - at.r) * k }
        gliding = Math.abs(target.x - at.x) + Math.abs(target.y - at.y) + Math.abs(target.r - at.r) > 0.001
      }
      if (!colors) return
      shown ??= { ...colors }
      const ck = 1 - Math.exp(-dt * 3.5)
      for (const key of ['bg', 'shadow', 'deep', 'mid', 'light', 'accent'] as const) {
        shown[key] = mix(shown[key], colors[key], still ? 1 : ck)
      }
      shown.dark = colors.dark

      const L = still ? REST : hear(now, dt, app.waveHears)
      if (!still) stepWaveMotion(motion, L, dt)
      for (let j = 0; j < BANDS; j++) {
        slow[j] += (L.bands[j] * 1.08 - slow[j]) * (1 - Math.exp(-dt * 2.6))
      }

      // Launch at most one calm ring per major beat (>= 360 ms apart, max 3 active) — zero strobe.
      const strongBeat = L.heard
        ? (L.kick && L.punch > 0.65) || (L.hit && L.snap > 0.72)
        : player.playing && now - ringAt > 2600
      if (!still && app.waveLook === 'shape' && strongBeat && now - ringAt > 360 && L.energy > 0.4 && rings.length < 3) {
        const isSnare = L.heard && !L.kick && L.hit
        rings.push({
          r: H * at.r * 1.38,
          a: (0.28 + 0.18 * (isSnare ? L.snap : L.punch)) * L.energy,
          turn: motion.spin * 0.5,
          accent: isSnare,
        })
        ringAt = now
      }

      if (overlay) {
        s.clearRect(0, 0, W, H)
      } else {
        s.fillStyle = css(shown.bg)
        s.fillRect(0, 0, W, H)
      }
      // Over bright background video frames, deepen the wave tones so silhouettes cut crisply
      // across white/pastel scenes instead of washing out.
      const bright = autoBrightBoost
      const drawColors: Colors =
        overlay && bright > 0.05
          ? {
              ...shown,
              deep: mix(shown.deep, shown.shadow, 0.36 * bright),
              mid: mix(shown.mid, shown.deep, 0.34 * bright),
              light: mix(shown.light, shown.mid, 0.28 * bright),
            }
          : shown

      const look = app.waveLook
      if (look === 'shape') shape(s, W, H, L, motion, drawColors, at, rings, dt)
      else if (look === 'tide') tide(s, W, H, L, motion, drawColors, slow)
      else if (look === 'silk') silk(s, W, H, L, motion, drawColors)
      else dunes(s, W, H, L, motion, drawColors)

      const blur = BLUR[look] ?? 2.6
      const m = soft ? 0 : blur * 2
      if (overlay) {
        g.clearRect(0, 0, W, H)
      } else {
        g.fillStyle = css(shown.bg)
        g.fillRect(0, 0, W, H)
      }
      if (!soft) g.filter = `blur(${blur}px)`
      g.drawImage(scene, -m, -m, W + m * 2, H + m * 2)
      g.filter = 'none'
    }
    raf = requestAnimationFrame(frame)

    return () => {
      cancelAnimationFrame(raf)
      sized.disconnect()
      stopHearing()
    }
  })
</script>

<div
  class="wave"
  class:overlay
  style:opacity={overlay ? overlayOpacity : undefined}
  style:mix-blend-mode={overlay ? overlayBlend : undefined}
  aria-hidden="true"
>
  <canvas bind:this={canvas} class:soft></canvas>
  <svg class="grain">
    <filter id="wave-grain" x="0" y="0" width="100%" height="100%">
      <feTurbulence type="fractalNoise" baseFrequency=".9" numOctaves="2" stitchTiles="stitch" />
      <feColorMatrix values="0 0 0 0 1  0 0 0 0 1  0 0 0 0 1  0 0 0 .55 0" />
    </filter>
    <rect width="100%" height="100%" filter="url(#wave-grain)" />
  </svg>
</div>

<style>
  .wave {
    position: absolute;
    inset: 0;
    overflow: hidden;
    pointer-events: none;
    background: var(--surface);
    animation: wave-in 900ms var(--ease-in-place);
  }
  .wave.overlay {
    background: transparent;
    transition: opacity 420ms var(--ease-emph);
  }
  @keyframes wave-in {
    from {
      opacity: 0;
    }
  }
  canvas {
    display: block;
    width: 100%;
    height: 100%;
  }
  canvas.soft {
    filter: blur(12px);
    transform: scale(1.04);
  }
  :global(:root[data-theme='light']) canvas {
    opacity: 0.84;
  }
  .grain {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    opacity: 0.06;
  }
</style>
