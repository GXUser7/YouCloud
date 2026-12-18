<script lang="ts">
  // Full-player backdrop: pairs a track's music video / Yandex videoshot (muted, synced to audio,
  // with configurable blur) with the reactive PlayerWave — either layered together or independently.
  import Hls from 'hls.js'
  import { untrack } from 'svelte'
  import { BridgeLoader } from '../lib/hlsBridge'
  import { readable } from '../lib/media.svelte'
  import { app, currentTrack, player, playingSound } from '../lib/state.svelte'
  import { resolveTrackVideo, videoPositionFor, type TrackVideo } from '../lib/trackVideo'
  import PlayerWave from './PlayerWave.svelte'

  let { around, onvideo }: { around?: HTMLElement; onvideo?: (active: boolean) => void } = $props()

  let video = $state<TrackVideo | null>(null)
  let ready = $state(false)
  let videoLuma = $state<number | null>(null)
  let videoEl = $state<HTMLVideoElement>()
  let hls: Hls | null = null
  let resolveSeq = 0

  $effect(() => {
    onvideo?.(ready)
  })

  // Look up the track's video whenever the track or video preferences change.
  $effect(() => {
    const t = currentTrack()
    const enabled = app.playerVideo
    const yandex = app.videoYandex
    const youtube = app.videoYouTube
    const seq = ++resolveSeq
    ready = false
    video = null
    if (!t || !enabled || (!yandex && !youtube)) return

    void resolveTrackVideo(t, { yandex, youtube }, (partial) => {
      if (seq !== resolveSeq) return
      video = partial
    }).then((found) => {
      if (seq !== resolveSeq) return
      video = found
    })

    return () => {
      resolveSeq++
    }
  })

  function cleanupHls() {
    hls?.destroy()
    hls = null
  }

  // Bind the resolved stream to the <video> element.
  $effect(() => {
    const v = video
    const el = videoEl
    cleanupHls()
    ready = false
    if (!el || !v) return

    el.muted = true
    el.defaultMuted = true
    el.playsInline = true
    el.loop = v.loop
    videoLuma = null

    let triedCors = false
    const onCorsFallback = () => {
      if (!triedCors) return
      triedCors = false
      el.crossOrigin = null
      el.src = v.url
      el.load()
    }

    if (v.hls && (v.bridge || !el.canPlayType('application/vnd.apple.mpegurl')) && Hls.isSupported()) {
      el.crossOrigin = null
      const instance = new Hls({
        enableWorker: true,
        startPosition: -1,
        liveDurationInfinity: true,
        ...(v.bridge ? { loader: BridgeLoader } : {}),
      })
      instance.on(Hls.Events.ERROR, (_ev, data) => {
        if (data.fatal) ready = false
      })
      instance.on(Hls.Events.MANIFEST_PARSED, () => {
        // Keep backdrop streams smooth (<= 720p).
        const sized = instance.levels.map((l, i) => [l.height, i] as const).filter(([h]) => h > 0 && h <= 720)
        if (sized.length && sized.length < instance.levels.length) {
          instance.autoLevelCapping = sized.sort((a, b) => b[0] - a[0])[0][1]
        }
      })
      instance.loadSource(v.url)
      instance.attachMedia(el)
      hls = instance
    } else {
      // Request CORS where the host allows it (e.g. YouTube via extension/Masaki) so PlayerWave
      // can sample real-time video brightness for auto contrast; fall back cleanly if refused.
      triedCors = readable(v.url)
      el.crossOrigin = triedCors ? 'anonymous' : null
      el.addEventListener('error', onCorsFallback, { once: true })
      el.src = v.url
    }

    return () => {
      el.removeEventListener('error', onCorsFallback)
      cleanupHls()
      el.pause()
      el.crossOrigin = null
      el.removeAttribute('src')
      el.load()
      videoLuma = null
    }
  })

  // Keep video synced with audio playback, seeking and page visibility.
  $effect(() => {
    const v = video
    const el = videoEl
    if (!v || !el) return

    let lastSeekAt = 0
    let initialAligned = false

    const sync = () => {
      if (!el || !v) return
      const shouldPlay = player.playing && !document.hidden
      if (!shouldPlay) {
        if (!el.paused) el.pause()
        return
      }
      if (el.paused && el.readyState >= 2) {
        void el.play().catch(() => {})
      }
      const sound = playingSound()
      const audioPos = Number.isFinite(sound?.currentTime) && sound.currentTime > 0 ? sound.currentTime : untrack(() => player.position)

      if (v.loop) {
        if (!initialAligned && !v.hls && Number.isFinite(el.duration) && el.duration > 15 && audioPos > 0) {
          initialAligned = true
          try {
            el.currentTime = audioPos % el.duration
          } catch {
            // ignore before seekable
          }
        }
        if (el.playbackRate !== 1) el.playbackRate = 1
        return
      }

      if (el.readyState < 2) return
      const target = videoPositionFor(v, audioPos)
      if (Number.isFinite(el.duration) && el.duration > 0 && target >= el.duration) return
      const drift = target - el.currentTime
      const now = performance.now()
      if (Math.abs(drift) > 1.2 && now - lastSeekAt > 1500) {
        lastSeekAt = now
        try {
          el.currentTime = target
          el.playbackRate = 1
        } catch {
          // ignore if unseekable yet
        }
      } else if (Math.abs(drift) > 0.05) {
        el.playbackRate = Math.max(0.75, Math.min(1.25, 1 + drift * 0.5))
      } else if (el.playbackRate !== 1) {
        el.playbackRate = 1
      }
    }

    const onLoaded = () => {
      ready = true
      sync()
    }
    const onError = () => {
      ready = false
    }
    const onAudioSeek = () => {
      lastSeekAt = 0
      sync()
    }
    const onVis = () => sync()

    el.addEventListener('loadeddata', onLoaded)
    el.addEventListener('playing', onLoaded)
    el.addEventListener('error', onError)
    const sound = playingSound()
    sound.addEventListener('seeked', onAudioSeek)
    sound.addEventListener('play', onVis)
    sound.addEventListener('pause', onVis)
    document.addEventListener('visibilitychange', onVis)
    const timer = setInterval(sync, 150)

    if (el.readyState >= 2) onLoaded()

    return () => {
      clearInterval(timer)
      el.removeEventListener('loadeddata', onLoaded)
      el.removeEventListener('playing', onLoaded)
      el.removeEventListener('error', onError)
      sound.removeEventListener('seeked', onAudioSeek)
      sound.removeEventListener('play', onVis)
      sound.removeEventListener('pause', onVis)
      document.removeEventListener('visibilitychange', onVis)
    }
  })

  // React instantly to play/pause flips.
  $effect(() => {
    void player.playing
    const el = videoEl
    if (!el || !video) return
    if (player.playing && !document.hidden) {
      if (el.readyState >= 2) void el.play().catch(() => {})
    } else if (!el.paused) {
      el.pause()
    }
  })

  // Sample the live video frame brightness ~3x/sec into a tiny 16x9 canvas so PlayerWave can
  // automatically boost contrast over bright videos (like white flags) and stay airy over dark clips.
  $effect(() => {
    const el = videoEl
    if (!ready || !el || !app.playerWave || !app.waveVideoAuto) {
      videoLuma = null
      return
    }
    const probe = document.createElement('canvas')
    probe.width = 16
    probe.height = 9
    const pctx = probe.getContext('2d', { willReadFrequently: true })
    if (!pctx) return

    let tainted = false
    const sample = () => {
      if (tainted || document.hidden || el.readyState < 2 || !el.videoWidth) return
      try {
        pctx.drawImage(el, 0, 0, 16, 9)
        const data = pctx.getImageData(0, 0, 16, 9).data
        let sum = 0
        for (let i = 0; i < data.length; i += 4) {
          sum += (0.2126 * data[i] + 0.7152 * data[i + 1] + 0.0722 * data[i + 2]) / 255
        }
        videoLuma = sum / (data.length / 4)
      } catch {
        // Cross-origin video without CORS: stop probing and let PlayerWave use its smart fallback.
        tainted = true
        videoLuma = null
      }
    }
    sample()
    const timer = setInterval(sample, 340)
    return () => clearInterval(timer)
  })

  const blurPx = $derived(Math.max(0, Math.min(48, Math.round(app.playerVideoBlur))))
  const scale = $derived(1 + blurPx * 0.0045)
  const lowBlur = $derived(blurPx < 10)
</script>

<div class="backdrop-stage" class:has-video={ready} aria-hidden="true">
  {#if video && app.playerVideo}
    <div class="video-layer" class:ready>
      <video
        bind:this={videoEl}
        class:portrait={video.vertical}
        muted
        playsinline
        preload="auto"
        style:filter="blur({blurPx}px)"
        style:transform="scale({scale})"
      ></video>
    </div>
    {#if ready}
      <div class="scrim" class:strong={lowBlur}></div>
    {/if}
  {/if}
  {#if app.playerWave}
    <PlayerWave {around} overlay={ready} backdropLuma={videoLuma} />
  {/if}
</div>

<style>
  .backdrop-stage {
    position: absolute;
    inset: 0;
    overflow: hidden;
    pointer-events: none;
    isolation: isolate;
  }
  .video-layer {
    position: absolute;
    inset: 0;
    opacity: 0;
    transition: opacity 520ms var(--ease-emph);
    will-change: opacity;
  }
  .video-layer.ready {
    opacity: 1;
  }
  video {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
    transform-origin: center;
    transition: filter 120ms var(--ease-emph), transform 120ms var(--ease-emph);
  }
  .scrim {
    position: absolute;
    inset: 0;
    background: linear-gradient(
      180deg,
      color-mix(in oklab, var(--surface) 44%, transparent),
      color-mix(in oklab, var(--surface) 58%, transparent)
    );
    transition: background-color 280ms var(--ease-emph);
  }
  .scrim.strong {
    background: linear-gradient(
      180deg,
      color-mix(in oklab, var(--surface) 54%, transparent),
      color-mix(in oklab, var(--surface) 66%, transparent)
    );
  }
  :global(:root[data-theme='light']) .scrim {
    background: linear-gradient(
      180deg,
      color-mix(in oklab, var(--surface) 54%, transparent),
      color-mix(in oklab, var(--surface) 68%, transparent)
    );
  }
  :global(:root[data-theme='light']) .scrim.strong {
    background: linear-gradient(
      180deg,
      color-mix(in oklab, var(--surface) 66%, transparent),
      color-mix(in oklab, var(--surface) 76%, transparent)
    );
  }
  @media (prefers-reduced-motion: reduce) {
    .video-layer,
    video {
      transition: none;
    }
  }
</style>
