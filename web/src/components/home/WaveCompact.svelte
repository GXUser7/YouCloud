<script lang="ts">
  // «Моя волна» on home (3a): open frameless hero stage with a single sculptural M3E wave shape
  // (no card box, no own colours/auras, no 3 overlapping rings) and the lush native M3 Expressive
  // morphing ribbon floating beneath it.
  import { serviceName, type Service } from '../../lib/catalog'
  import { tr } from '../../lib/i18n.svelte'
  import { waveShapeForServices } from '../../lib/multiWave'
  import { pathFromRadii, waveRadii } from '../../lib/shapes'
  import {
    app,
    connectedWaveSources,
    effectiveWaveSources,
    player,
    resetWave,
    selectAllWaveSources,
    startWave,
    toggle,
    toggleWaveSource,
    tuneWave,
    WAVE,
  } from '../../lib/state.svelte'
  import Icon from '../Icon.svelte'
  import LoadingIndicator from '../LoadingIndicator.svelte'
  import ServiceGlyph from '../ServiceGlyph.svelte'

  let { size = 'hero' }: { size?: 'hero' } = $props()
  let starting = $state(false)

  const multiMode = $derived(app.multiServiceWave)
  const available = $derived(connectedWaveSources())
  const selected = $derived(effectiveWaveSources())
  const isMultiMix = $derived(multiMode && selected.length > 1)
  const allActive = $derived(available.length > 0 && selected.length >= available.length)
  const tuned = $derived(Boolean(app.waveMood || app.waveMode))

  const moodForm = $derived(WAVE.moods.find((m) => m.seed === app.waveMood))
  const form = $derived(
    multiMode
      ? waveShapeForServices(selected)
      : { lobes: moodForm?.lobes ?? 8, depth: moodForm?.depth ?? 0.09 },
  )
  const shape = $derived(pathFromRadii(waveRadii(form.lobes, form.depth)))
  const on = $derived(player.wave && player.playing)

  function shortLabel(svc: Service, total: number): string {
    if (svc === 'ya') return tr('Яндекс')
    if (svc === 'sc') return total >= 4 ? 'SC' : 'SoundCloud'
    if (svc === 'yt') return 'YouTube'
    return 'Spotify'
  }

  async function wave() {
    if (starting) return
    if (player.wave) return toggle()
    starting = true
    try {
      await startWave()
    } finally {
      starting = false
    }
  }
</script>

<section class="wave-stage rise {size}" class:playing={on} aria-label={tr('Моя волна')}>
  <div class="wave-center">
    <button
      type="button"
      class="play"
      onclick={wave}
      disabled={starting}
      aria-busy={starting}
      aria-label={on ? tr('Пауза') : tr('Включить волну')}
    >
      <span class="play-face">
        <svg viewBox="0 0 100 100" aria-hidden="true"><path d={shape} /></svg>
        <span class="glyph">
          {#if starting}
            <LoadingIndicator size={48} contained={false} />
          {:else}
            <Icon name={on ? 'pause' : 'play_arrow'} fill size={58} />
          {/if}
        </span>
      </span>
    </button>

    <div class="copy">
      <span class="kicker">
        {#if multiMode && selected.length > 0}
          {isMultiMix ? tr('Мультиволна') : serviceName(selected[0])}
        {:else}
          {tr('Персональный поток')}
        {/if}
      </span>
      <h2 class="display">{tr('Моя волна')}</h2>
      <p class="about">
        {isMultiMix
          ? tr('Адаптивный микс из выбранных сервисов — подстраивается под лайки и пропуски')
          : tr('Бесконечный поток музыки, который подстраивается под тебя')}
      </p>
    </div>

    <span class="sr-only" role="status">{starting ? tr('Волна подбирает треки…') : on ? tr('Сейчас играет') : ''}</span>
  </div>

  {#if multiMode}
    {#if available.length > 0}
      <div class="controls-float">
        {#if available.length > 1}
          <div class="sources-head">
            <span class="sources-label">{tr('Источники · %s из %s', selected.length, available.length)}</span>
            {#if !allActive}
              <button type="button" class="select-all" onclick={selectAllWaveSources}>
                {tr('Выбрать все')}
              </button>
            {/if}
          </div>
        {/if}

        <div class="ribbon row" role="group" aria-label={tr('Сервисы волны')}>
          {#each available as svc, idx (svc)}
            {@const picked = selected.includes(svc)}
            <button
              type="button"
              class="seg"
              class:picked
              class:first={idx === 0}
              class:last={idx === available.length - 1}
              class:multi={available.length > 1}
              aria-pressed={picked}
              title={serviceName(svc)}
              onclick={() => toggleWaveSource(svc)}
            >
              <ServiceGlyph service={svc} size={18} />
              <span class="seg-name">{shortLabel(svc, available.length)}</span>
            </button>
          {/each}
        </div>
      </div>
    {/if}
  {:else}
    <div class="controls-float tuning-block">
      <div class="tuning-group">
        <div class="sources-head">
          <span class="sources-label">{tr('Настроение')}</span>
          {#if tuned}
            <button type="button" class="select-all" onclick={resetWave}>
              {tr('Сбросить')}
            </button>
          {/if}
        </div>
        <div class="ribbon tuning" role="group" aria-label={tr('Настроение')}>
          {#each WAVE.moods as mood, idx (mood.seed)}
            {@const picked = app.waveMood === mood.seed}
            <button
              type="button"
              class="seg seg-text"
              class:picked
              class:first={idx === 0}
              class:last={idx === WAVE.moods.length - 1}
              class:multi={true}
              aria-pressed={picked}
              onclick={() => tuneWave('mood', mood.seed)}
            >
              <span class="seg-title">{mood.title}</span>
            </button>
          {/each}
        </div>
      </div>

      <div class="tuning-group">
        <div class="sources-head">
          <span class="sources-label">{tr('Знакомство')}</span>
        </div>
        <div class="ribbon tuning" role="group" aria-label={tr('Знакомство')}>
          {#each WAVE.modes as mode, idx (mode.seed)}
            {@const picked = app.waveMode === mode.seed}
            <button
              type="button"
              class="seg seg-text"
              class:picked
              class:first={idx === 0}
              class:last={idx === WAVE.modes.length - 1}
              class:multi={true}
              aria-pressed={picked}
              onclick={() => tuneWave('mode', mode.seed)}
            >
              <span class="seg-title">{mode.title}</span>
            </button>
          {/each}
        </div>
      </div>
    </div>
  {/if}
</section>

<style>
  .wave-stage {
    padding: clamp(24px, 3cqw, 36px) 0 clamp(10px, 1.4cqw, 18px);
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: clamp(22px, 2.4cqw, 28px);
  }

  .wave-center {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: clamp(22px, 2.8cqw, 34px);
    max-width: 100%;
  }

  .play {
    position: relative;
    flex: none;
    width: clamp(134px, 12.5cqw, 168px);
    aspect-ratio: 1;
    display: grid;
    place-items: center;
    color: var(--on-primary);
    transition: transform var(--d-spatial) var(--spring);
  }
  .play-face {
    position: relative;
    display: grid;
    place-items: center;
    width: 100%;
    height: 100%;
    pointer-events: none;
    filter: drop-shadow(0 22px 34px color-mix(in oklab, #000 36%, transparent));
  }
  .play-face > svg {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    fill: var(--primary);
    overflow: visible;
    animation: wave-turn 64s linear infinite;
  }
  .play-face > svg > path {
    transform-origin: 50px 50px;
    transition: rotate var(--d-spatial) var(--spring), d var(--d-slow) var(--spring), fill 220ms var(--ease-emph);
  }
  .play:enabled:hover,
  .play:focus-visible {
    transform: translateY(-2px) scale(1.05);
  }
  .play:enabled:hover .play-face > svg > path,
  .play:focus-visible .play-face > svg > path {
    rotate: 18deg;
    fill: color-mix(in oklab, var(--primary) 90%, var(--on-surface));
  }
  .play:enabled:active {
    transform: scale(0.94);
  }
  .playing .play-face > svg > path {
    rotate: 14deg;
  }
  .glyph {
    position: relative;
    display: grid;
    place-items: center;
  }
  .sr-only {
    position: absolute;
    width: 1px;
    height: 1px;
    padding: 0;
    overflow: hidden;
    clip-path: inset(50%);
    white-space: nowrap;
  }
  @keyframes wave-turn {
    to {
      transform: rotate(1turn);
    }
  }

  .copy {
    min-width: 0;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
  }
  .kicker {
    font-size: 12px;
    font-weight: 700;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--on-surface-variant);
  }
  h2 {
    font-size: clamp(34px, 4.1cqw, 54px);
    line-height: 1.04;
    margin: 0;
    overflow-wrap: anywhere;
  }
  .about {
    max-width: 40ch;
    font-size: 15px;
    color: var(--on-surface-variant);
    text-wrap: pretty;
    line-height: 1.45;
  }

  /* ---- Floating M3 Expressive Morphing Ribbon ---- */
  .controls-float {
    width: min(100%, 700px);
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .tuning-block {
    gap: 12px;
  }
  .tuning-group {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }
  .sources-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    min-height: 20px;
    padding: 0 4px;
  }
  .sources-label {
    font-size: 11.5px;
    font-weight: 700;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--on-surface-variant);
    font-variant-numeric: tabular-nums;
  }
  .select-all {
    font-size: 12.5px;
    font-weight: 700;
    color: var(--primary);
    padding: 2px 8px;
    border-radius: 10px;
    transition: background-color 180ms var(--ease-emph), transform var(--d-fast) var(--spring-fast);
  }
  .select-all:hover {
    background: color-mix(in oklab, var(--primary) 14%, transparent);
  }
  .select-all:active {
    transform: scale(0.95);
  }

  .ribbon {
    display: flex;
    align-items: stretch;
    gap: 5px;
    height: 50px;
  }
  .ribbon.tuning {
    height: 46px;
  }
  .seg {
    flex: 1 1 0%;
    min-width: 0;
    display: flex;
    flex-direction: row;
    align-items: center;
    justify-content: center;
    gap: 8px;
    padding: 0 12px;
    border: none;
    border-radius: 12px;
    background: color-mix(in oklab, var(--surface-container-highest) 64%, transparent);
    backdrop-filter: blur(24px) saturate(135%);
    -webkit-backdrop-filter: blur(24px) saturate(135%);
    color: color-mix(in oklab, var(--on-surface) 80%, transparent);
    transition:
      flex-grow 380ms cubic-bezier(0.34, 1.48, 0.64, 1),
      border-radius 360ms cubic-bezier(0.34, 1.42, 0.64, 1),
      background-color 240ms var(--ease-emph),
      color 220ms var(--ease-emph),
      transform var(--d-fast) var(--spring-fast);
  }
  .seg.first {
    border-top-left-radius: 28px;
    border-bottom-left-radius: 28px;
  }
  .seg.last {
    border-top-right-radius: 28px;
    border-bottom-right-radius: 28px;
  }
  .seg:hover {
    background: color-mix(in oklab, var(--surface-container-highest) 82%, transparent);
    color: var(--on-surface);
  }
  .seg:active {
    transform: scale(0.96);
  }
  .seg.picked {
    border-radius: 999px;
    background: var(--primary);
    color: var(--on-primary);
  }
  .seg.picked.multi {
    flex-grow: 1.22;
  }
  .seg.picked:hover {
    background: color-mix(in oklab, var(--primary) 90%, var(--on-surface));
    color: var(--on-primary);
  }
  .seg-name,
  .seg-title {
    font-size: 13.5px;
    font-weight: 700;
    line-height: 1;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    max-width: 100%;
  }
  .seg-text .seg-title {
    font-weight: 650;
  }
  .seg.picked .seg-title {
    font-weight: 750;
  }

  @container page (max-width: 640px) {
    .wave-center {
      flex-direction: column;
      text-align: center;
      gap: 16px;
    }
    .copy {
      align-items: center;
    }
    .ribbon {
      height: 52px;
      gap: 4px;
    }
    .ribbon.row .seg {
      flex-direction: column;
      gap: 3px;
      padding: 0 6px;
    }
    .ribbon.row .seg-name {
      font-size: 11px;
    }
    .ribbon.tuning {
      height: 42px;
    }
    .seg-title {
      font-size: 12px;
    }
  }
  @media (prefers-reduced-motion: reduce) {
    .play-face > svg {
      animation: none;
    }
    .play,
    .play-face > svg > path,
    .seg {
      transition: none;
    }
  }
</style>
