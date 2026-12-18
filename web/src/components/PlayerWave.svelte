<script lang="ts">
  // «Волна в плеере»: behind the full player, a matte wave in the cover's colours (the page's
  // palette, which the cover tints), driven by multi-band audio analysis (lib/hearing.ts) and
  // spring-inertia wave physics (lib/wavePhysics.ts). Four looks: dunes low on the screen; the
  // «Моя волна» shape growing from under the cover with impact rings; a living spectrum tide;
  // and a diagonal silk cloth whose folds respond across the whole frequency range.
  //
  // Drawn into a compact offscreen buffer (<= 400 px on the long side), softly blurred there and
  // stretched by the GPU: velvet-matte by design and light on laptops even at 60 fps while playing
  // (20 fps paused, 0 in hidden tabs, still with reduced motion).
  import { onMount } from 'svelte'
  import { waveShapeForServices } from '../lib/multiWave'
  import { app, effectiveWaveSources, player, WAVE } from '../lib/state.svelte'
  import { BANDS, hear, stopHearing, type Levels } from '../lib/hearing'
  import { createWavePhysics, stepWavePhysics, type WavePhysics } from '../lib/wavePhysics'

  let { around, overlay = false }: { around?: HTMLElement; overlay?: boolean } = $props()

  type RGB = [number, number, number]
  type Colors = { bg: RGB; deep: RGB; mid: RGB; light: RGB; accent: RGB }

  // Blur radii in compact buffer pixels — velvety matte without washing out crests, ripples & rings.
  const BLUR = { dunes: 5.2, shape: 4.8, tide: 4.0, silk: 3.4 }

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
   * The page's palette as it is now: theme.ts sets it from the cover, --seed being the cover's own.
   * Dark/black covers (common in metal) can yield a --seed almost as dark as --surface; lift it
   * toward a saturated mid-tone between --primary-container and --primary so waves stay vivid
   * without washing out dark-theme text contrast.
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
    const isDark = bgLuma < 0.5
    const richMidTarget = isDark ? mix(rawDeep, primary, 0.45) : mix(rawDeep, primary, 0.55)
    const midContrast = Math.abs(luma(rawMid) - bgLuma)
    const midLift = midContrast < 0.18 ? Math.min(0.72, (0.18 - midContrast) * 4.2) : 0.12
    const mid = mix(rawMid, richMidTarget, midLift)

    const deepContrast = Math.abs(luma(rawDeep) - bgLuma)
    const deep = deepContrast < 0.08 ? mix(rawDeep, mid, 0.35) : rawDeep

    const accent = mix(tertiary, light, 0.3)
    return { bg, deep, mid, light, accent }
  }

  // Reusable coordinate scratch buffer so wave curves allocate zero arrays per frame.
  let ysBuf = new Float32Array(256)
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

  /**
   * Dunes: five layered swells across the lower half. Low kicks heave the heavy crests and swell
   * the under-glow; guitars and snare drive surging cross-waves and sway the stage light; cymbals
   * and distortion ripple the ridges and ignite their lit edges.
   */
  function dunes(g: CanvasRenderingContext2D, W: number, H: number, L: Levels, P: WavePhysics, C: Colors) {
    const glowX = W * (0.5 + 0.16 * P.sway)
    const glowR = H * (0.76 + 0.22 * P.drive + 0.24 * P.kick + 0.14 * P.snap)
    const glow = g.createRadialGradient(glowX, H * 1.04, 0, glowX, H * 1.04, glowR)
    glow.addColorStop(0, css(mix(C.mid, C.light, 0.22 * P.flash), 0.34 + 0.32 * P.glow + 0.18 * P.kick))
    glow.addColorStop(0.55, css(C.deep, 0.22 + 0.2 * P.drive))
    glow.addColorStop(1, css(C.mid, 0))
    g.fillStyle = glow
    g.fillRect(0, 0, W, H)

    // Secondary accent light counter-swaying behind the horizon on riffs & crashes.
    const accX = W * (0.5 - 0.24 * P.sway + 0.12 * Math.sin(P.drift * 0.7))
    const accGlow = g.createRadialGradient(accX, H * 0.62, 0, accX, H * 0.62, H * (0.48 + 0.24 * P.snap + 0.18 * P.shimmer))
    accGlow.addColorStop(0, css(C.accent, 0.08 + 0.22 * P.snap + 0.16 * P.shimmer))
    accGlow.addColorStop(1, css(C.accent, 0))
    g.fillStyle = accGlow
    g.fillRect(0, 0, W, H)

    const LAYERS = 5
    const step = 2
    for (let i = 0; i < LAYERS; i++) {
      const d = i / (LAYERS - 1) // 0 = far horizon, 1 = foreground
      const lift = (0.045 * P.drive + 0.055 * P.kick + 0.03 * P.snap) * (1.15 - 0.45 * d)
      const base = H * (0.44 + 0.34 * d - lift)

      const bassAmp = H * (0.028 + 0.032 * L.energy + (0.095 - 0.032 * d) * L.bass + (0.14 - 0.03 * d) * P.kick)
      const midAmp = H * ((0.03 + 0.055 * L.mid + 0.07 * P.snap + 0.045 * P.turbulence) * (0.65 + 0.55 * d))
      const hiAmp = H * (0.008 + 0.028 * P.shimmer + 0.018 * L.high * L.energy) * (0.45 + 0.75 * d)

      const k1 = 1.05 + 0.38 * i
      const k2 = 2.35 + 0.62 * i
      const k3 = 5.4 + 1.35 * i
      const s1 = P.flow * (0.65 + 0.22 * i) + i * 1.65 + P.sway * (0.55 + 0.5 * d)
      const s2 = -P.drift * (1.15 + 0.24 * i) + i * 0.9 - P.sway * 0.4
      const s3 = P.ripple * (1.2 + 0.28 * i) + i * 2.1

      let minY = H
      const count = sampleAcross(W, step, (x) => {
        const u = (x / W) * Math.PI * 2
        const y =
          base +
          bassAmp * Math.sin(u * k1 + s1) +
          midAmp * Math.sin(u * k2 + s2) -
          hiAmp * Math.sin(u * k3 + s3)
        if (y < minY) minY = y
        return y
      })

      const crestTint = mix(mix(C.deep, C.mid, 0.22 + 0.62 * d), C.accent, 0.16 * P.flash * d)
      const fill = g.createLinearGradient(0, Math.max(0, minY), 0, H)
      fill.addColorStop(0, css(crestTint, 0.46 + 0.34 * d))
      fill.addColorStop(1, css(C.deep, 0.28 + 0.26 * d))
      fillUnder(g, W, H, count, step, fill)

      if (i >= 2) {
        const edgeColor = i === LAYERS - 1 ? mix(C.light, C.accent, 0.35 * P.snap) : C.light
        const edgeAlpha = (0.14 + 0.22 * P.drive + 0.46 * P.flash) * (0.55 + 0.45 * d)
        strokeCrest(g, count, step, css(edgeColor, edgeAlpha), 1.8 + 1.6 * P.flash * d)
      }
    }
  }

  /** Lobed organic contour with harmonic mid/riff deformation and high-frequency edge ripple. */
  function lobed(
    g: CanvasRenderingContext2D,
    cx: number,
    cy: number,
    r: number,
    n: number,
    depth: number,
    turn: number,
    midWarp: number,
    midPhase: number,
    hiRipple: number,
    hiPhase: number,
  ) {
    const STEPS = 144
    g.beginPath()
    for (let i = 0; i <= STEPS; i++) {
      const a = (i / STEPS) * Math.PI * 2
      const rr =
        r *
        (1 +
          depth * Math.cos(n * (a + turn)) +
          midWarp * Math.sin((n + 2) * a - midPhase) +
          hiRipple * Math.sin((n * 2 + 1) * a + hiPhase))
      const x = cx + rr * Math.cos(a)
      const y = cy + rr * Math.sin(a)
      if (i) g.lineTo(x, y)
      else g.moveTo(x, y)
    }
    g.closePath()
  }

  type Ring = { r: number; speed: number; a: number; turn: number; accent: boolean; width: number }

  /**
   * Shape: «Моя волна» lobes blooming behind the cover — three counter-rotating layers whose
   * petals warp and shimmer with guitars and cymbals, launching shockwave rings on both kicks
   * and sharp snare/riff hits.
   */
  function shape(
    g: CanvasRenderingContext2D,
    W: number,
    H: number,
    L: Levels,
    P: WavePhysics,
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
    const cx = W * (at.x + 0.022 * P.sway)
    const cy = H * (at.y - 0.012 * P.kick)
    const R = H * at.r * 1.32 * (1 + 0.09 * L.bass + 0.17 * P.kick + 0.08 * P.snap + 0.05 * P.drive)

    // Distant ambient glow that breathes opposite the cover.
    const farX = W * (at.x > 0.5 ? 0.18 : 0.84)
    const far = g.createRadialGradient(farX, H * 0.25, 0, farX, H * 0.25, H * (0.82 + 0.2 * P.drive))
    far.addColorStop(0, css(mix(C.deep, C.accent, 0.22 * P.drive), 0.36 + 0.22 * P.glow))
    far.addColorStop(1, css(C.deep, 0))
    g.fillStyle = far
    g.fillRect(0, 0, W, H)

    // Expanding shockwave rings from kick & snare/riff impacts.
    for (let i = rings.length - 1; i >= 0; i--) {
      const ring = rings[i]
      ring.r += dt * H * ring.speed
      ring.a -= dt * (ring.accent ? 0.42 : 0.3)
      if (ring.a <= 0 || ring.r > Math.max(W, H) * 1.25) {
        rings.splice(i, 1)
        continue
      }
      lobed(g, cx, cy, ring.r, n, 0.055 + 0.02 * P.turbulence, ring.turn, 0.018 * P.snap, P.drift, 0, 0)
      g.strokeStyle = css(ring.accent ? C.accent : C.light, ring.a)
      g.lineWidth = H * ring.width
      g.stroke()
    }

    const depth = form.depth * 0.58 + 0.04 * L.energy + 0.065 * L.bass + 0.06 * P.kick + 0.035 * P.drive
    const midWarp = (0.02 + 0.05 * L.mid + 0.055 * P.snap + 0.035 * P.turbulence) * L.energy
    const hiRipple = (0.008 + 0.026 * P.shimmer) * L.energy

    // Outside in: darker outward so title, slider and controls keep crisp contrast, glowing vivid around the cover.
    const layers: [number, RGB, number, number, number, number][] = [
      [1.92 + 0.09 * P.drive, mix(C.bg, C.deep, 0.68), P.spin * 0.18, n + 2, 0.68, 0.85],
      [1.46 + 0.07 * P.snap, mix(C.deep, C.mid, 0.22 + 0.16 * P.drive), -P.spin * 0.3, n, 0.74, 1.0],
      [1.06 + 0.06 * P.kick, mix(C.deep, C.mid, 0.62 + 0.22 * P.flash), P.spin * 0.46, n, 0.84, 1.15],
    ]
    for (const [k, color, turn, lobes, alpha, warpScale] of layers) {
      lobed(g, cx, cy, R * k, lobes, depth, turn, midWarp * warpScale, P.drift * 1.6, hiRipple * warpScale, P.ripple * 1.3)
      g.fillStyle = css(color, alpha)
      g.fill()
    }

    // Highlight rim on the inner shape so rapid vibrations read clearly.
    lobed(g, cx, cy, R * (1.06 + 0.06 * P.kick), n, depth, P.spin * 0.46, midWarp * 1.15, P.drift * 1.6, hiRipple * 1.15, P.ripple * 1.3)
    g.strokeStyle = css(mix(C.light, C.accent, 0.35 * P.snap), 0.18 + 0.42 * P.flash)
    g.lineWidth = Math.max(1.5, H * 0.011)
    g.stroke()

    const core = g.createRadialGradient(cx, cy, 0, cx, cy, R * (1.08 + 0.16 * P.kick))
    core.addColorStop(0, css(mix(C.light, C.accent, 0.25 * P.snap), 0.18 + 0.22 * P.glow + 0.14 * P.kick))
    core.addColorStop(1, css(C.light, 0))
    g.fillStyle = core
    g.fillRect(0, 0, W, H)
  }

  function sampleBand(bands: Float32Array, p: number): number {
    const x = Math.max(0, Math.min(1, p)) * (BANDS - 1)
    const i = Math.floor(x)
    const k = x - i
    const a = bands[Math.min(i, BANDS - 1)]
    const b = bands[Math.min(i + 1, BANDS - 1)]
    return a + (b - a) * (0.5 - 0.5 * Math.cos(k * Math.PI))
  }

  /**
   * Tide: living mirrored spectrum melted along the bottom — sub-bass swelling the center,
   * guitar/snare energy lifting the wings and cymbal sparks dancing at the outer edges, riding
   * atop continuous physical wave motion so dense tracks churn instead of flatlining.
   */
  function tide(
    g: CanvasRenderingContext2D,
    W: number,
    H: number,
    L: Levels,
    P: WavePhysics,
    C: Colors,
    slow: Float32Array,
  ) {
    const sky = g.createLinearGradient(0, 0, 0, H)
    sky.addColorStop(0, css(C.deep, 0.22 + 0.14 * P.drive))
    sky.addColorStop(0.65, css(C.deep, 0))
    g.fillStyle = sky
    g.fillRect(0, 0, W, H)

    const bloomX = W * (0.5 + 0.14 * P.sway)
    const bloom = g.createRadialGradient(bloomX, H * 0.96, 0, bloomX, H * 0.96, H * (0.72 + 0.28 * P.kick + 0.16 * P.drive))
    bloom.addColorStop(0, css(mix(C.mid, C.accent, 0.3 * P.snap), 0.28 + 0.34 * P.glow))
    bloom.addColorStop(1, css(C.mid, 0))
    g.fillStyle = bloom
    g.fillRect(0, 0, W, H)

    const step = 2
    const drawLayer = (
      bands: Float32Array,
      base: number,
      lift: number,
      color: RGB,
      alpha: number,
      swellSpeed: number,
      bassLift: number,
      wingLift: number,
      rippleAmp: number,
    ) => {
      let minY = H
      const count = sampleAcross(W, step, (x) => {
        const nx = x / W
        const dist = Math.abs(nx - 0.5) * 2 // 0 = center (bass), 1 = edges (highs)
        const centerBell = Math.exp(-dist * dist * 4.5)
        const wingBell = Math.exp(-Math.pow((dist - 0.48) / 0.28, 2))
        const edgeBell = Math.pow(dist, 1.8)

        const spec = sampleBand(bands, dist)
        const swell =
          Math.sin(nx * Math.PI * 3 + P.flow * swellSpeed + P.sway * 0.8) * (0.028 + 0.032 * P.drive + 0.025 * P.turbulence) +
          Math.sin(nx * Math.PI * 7 - P.ripple * 1.1) * rippleAmp * (0.35 + 0.65 * edgeBell)

        const y =
          base -
          H * (bassLift * centerBell + wingLift * wingBell + lift * spec + swell)
        if (y < minY) minY = y
        return y
      })
      const fill = g.createLinearGradient(0, Math.max(0, minY), 0, H)
      fill.addColorStop(0, css(color, alpha))
      fill.addColorStop(1, css(C.deep, alpha * 0.55))
      fillUnder(g, W, H, count, step, fill)
      return count
    }

    // Back slow atmospheric wave.
    drawLayer(
      slow,
      H * 0.78,
      0.38,
      mix(C.deep, C.mid, 0.32),
      0.66,
      0.55,
      0.08 * L.bass + 0.07 * P.kick,
      0.06 * L.mid + 0.05 * P.drive,
      0.008 * P.shimmer,
    )

    // Mid accent wave driven by guitars/snare/turbulence.
    drawLayer(
      L.bands,
      H * 0.84,
      0.36,
      mix(C.mid, C.accent, 0.25 + 0.25 * P.snap),
      0.58,
      -0.95,
      0.11 * P.kick + 0.05 * L.bass,
      0.11 * P.snap + 0.06 * L.mid,
      0.018 * P.shimmer,
    )

    // Crisp foreground crest.
    const fgCount = drawLayer(
      L.bands,
      H * 0.9,
      0.34,
      mix(C.mid, C.light, 0.24 * P.flash),
      0.68,
      1.25,
      0.15 * P.kick + 0.05 * L.bass,
      0.09 * P.snap + 0.04 * P.turbulence,
      0.024 * P.shimmer,
    )
    strokeCrest(
      g,
      fgCount,
      step,
      css(mix(C.light, C.accent, 0.35 * P.snap), 0.24 + 0.58 * P.flash),
      2.2 + 1.8 * P.flash,
    )
  }

  /**
   * Silk: diagonal cloth ribbons across the entire stage. Each fold listens to its own slice of
   * the 32-band spectrum while low kicks gather the drapery, snare/guitar hits whip waves along
   * the diagonals and high cymbals flash twin travelling sheens.
   */
  function silk(g: CanvasRenderingContext2D, W: number, H: number, L: Levels, P: WavePhysics, C: Colors) {
    const FOLDS = 12
    const step = 3
    const edge = (k: number, x: number) => {
      const u = (x / W) * Math.PI * 2
      const bandIdx = Math.min(BANDS - 1, Math.floor((k / FOLDS) * BANDS))
      const localBand = L.bands[bandIdx]
      const A =
        H *
        (0.036 +
          0.036 * L.energy +
          (0.08 * L.bass + 0.12 * P.kick + 0.08 * P.snap + 0.06 * localBand) * (0.62 + 0.38 * Math.sin(k * 1.15 + P.drift * 0.4)))
      const ripple = H * (0.008 + 0.024 * P.shimmer) * Math.sin(u * 4.2 + P.ripple * 1.1 + k * 0.8)
      return (
        H * (-0.36 + (1.74 * k) / FOLDS) -
        (x - W / 2) * (0.32 + 0.05 * P.sway) +
        A * Math.sin(u * 0.95 + P.flow * 0.72 + k * 0.48) +
        A * 0.55 * Math.sin(u * 2.15 - P.drift * 1.15 + k * 0.92) +
        ripple
      )
    }

    for (let k = 0; k < FOLDS; k++) {
      g.beginPath()
      for (let x = 0; x <= W; x += step) {
        if (x) g.lineTo(x, edge(k, x))
        else g.moveTo(x, edge(k, x))
      }
      for (let x = W - (W % step); x >= 0; x -= step) g.lineTo(x, edge(k + 1, x) + 1.5)
      g.closePath()

      const bandIdx = Math.min(BANDS - 1, Math.floor((k / FOLDS) * BANDS))
      const bandEnergy = L.bands[bandIdx]
      const sheenA = Math.pow(0.5 + 0.5 * Math.sin(k * 0.78 - P.flow * 1.25), 2.4)
      const sheenB = Math.pow(0.5 + 0.5 * Math.sin(k * 1.35 + P.drift * 1.65), 3.0)
      const shade = Math.min(1.25, 0.16 + 0.46 * sheenA + 0.24 * sheenB * (0.4 + 0.6 * P.drive) + 0.26 * bandEnergy + 0.24 * P.flash)

      const baseC = shade > 0.72 ? mix(C.mid, C.light, Math.min(1, (shade - 0.72) / 0.55)) : mix(C.deep, C.mid, shade / 0.72)
      const c = mix(baseC, C.accent, Math.min(0.45, 0.35 * sheenB * (P.snap + P.shimmer)))

      const fill = g.createLinearGradient(0, H * 0.08, W * 0.35, H)
      fill.addColorStop(0, css(c, 0.9))
      fill.addColorStop(1, css(mix(c, C.deep, 0.48), 0.9))
      g.fillStyle = fill
      g.fill()
    }

    // Keep foreground lyrics and controls crisp over the full-screen folds.
    g.fillStyle = css(C.bg, overlay ? 0.14 : Math.max(0.32, 0.46 - 0.1 * P.glow))
    g.fillRect(0, 0, W, H)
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
    // The blur is the canvas's own where it can (Safari's can't): a CSS one would blur the whole
    // window-sized layer on every frame.
    soft = !('filter' in CanvasRenderingContext2D.prototype)

    let colors = palette()
    let shown: Colors | null = colors && { ...colors }
    const found = spot()
    let at: Spot = found ?? { ...NO_COVER }
    let placed = !!found
    let gliding = false
    const rings: Ring[] = []
    const slow = new Float32Array(BANDS)
    const phys = createWavePhysics()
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
      // Cap the compact buffer at <= 400 px on the long side so 4K windows stay just as cheap as 1080p.
      const scale = Math.max(4, Math.ceil(Math.max(cw, ch) / 400))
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
      // 60 fps while playing so fast metal transients (15–20 ms) are never skipped between frames;
      // 20 fps while paused; every frame while gliding after a moving cover.
      const minStep = still ? 500 : gliding ? 0 : player.playing ? 15 : 50
      if (now - drawn < minStep) return
      const dt = last ? Math.min(0.06, Math.max(0.001, (now - last) / 1000)) : 0.016
      last = drawn = now

      // Re-sample the CSS palette a few times a second (it only changes with tracks or theme).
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
      for (const key of ['bg', 'deep', 'mid', 'light', 'accent'] as const) {
        shown[key] = mix(shown[key], colors[key], still ? 1 : ck)
      }

      const L = still ? REST : hear(now, dt, app.waveHears)
      if (!still) stepWavePhysics(phys, L, dt)
      for (let j = 0; j < BANDS; j++) {
        slow[j] += (L.bands[j] * 1.12 - slow[j]) * (1 - Math.exp(-dt * 2.4))
      }

      // Launch shockwave rings on kicks, snare/riff hits, or gentle breathing pulses when unheard.
      const ringTrigger = L.heard
        ? L.kick || (L.hit && L.snap > 0.58)
        : player.playing && now - ringAt > 1750
      if (!still && ringTrigger && now - ringAt > 110 && L.energy > 0.3 && rings.length < 8) {
        const isAccent = L.heard && !L.kick && L.hit
        rings.push({
          r: H * at.r * 1.44,
          speed: isAccent ? 0.56 + 0.16 * phys.drive : 0.44 + 0.18 * phys.drive,
          a: (0.44 + 0.34 * (isAccent ? L.snap : L.punch)) * L.energy,
          turn: phys.spin * 0.25,
          accent: isAccent,
          width: isAccent ? 0.011 : 0.015,
        })
        ringAt = now
      }

      if (overlay) {
        s.clearRect(0, 0, W, H)
      } else {
        s.fillStyle = css(shown.bg)
        s.fillRect(0, 0, W, H)
      }
      const look = app.waveLook
      if (look === 'shape') shape(s, W, H, L, phys, shown, at, rings, dt)
      else if (look === 'tide') tide(s, W, H, L, phys, shown, slow)
      else if (look === 'silk') silk(s, W, H, L, phys, shown)
      else dunes(s, W, H, L, phys, shown)

      // Blurred onto the visible canvas slightly oversized so blurred edges never darken inward.
      const blur = BLUR[look] ?? 5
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

<div class="wave" class:overlay aria-hidden="true">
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
    opacity: 0.76;
    mix-blend-mode: screen;
  }
  :global(:root[data-theme='light']) .wave.overlay {
    opacity: 0.56;
    mix-blend-mode: multiply;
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
  /* Where the canvas can't blur by itself: the browser does, larger than the window for the edges. */
  canvas.soft {
    filter: blur(24px);
    transform: scale(1.08);
  }
  /* Light, the wave is quieter, so the words on it stay dark enough. */
  :global(:root[data-theme='light']) canvas {
    opacity: 0.84;
  }
  .grain {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    opacity: 0.065;
  }
</style>
