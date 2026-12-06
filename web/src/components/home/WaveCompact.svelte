<script lang="ts">
  // «Моя волна» on home: kinetic wave medallion on the left, Variant A frosted-glass Connected
  // Button Group («Стеклянная лента») on the right.
  // - Multi-Wave OFF: pure Yandex Music Wave with frosted-glass Mood & Familiarity tuning.
  // - Multi-Wave ON: frosted-glass Service Selector choosing which connected services feed Multi-Wave v2.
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
      : { lobes: moodForm?.lobes ?? 8, depth: moodForm?.depth ?? 0.07 },
  )
  const shape = $derived(pathFromRadii(waveRadii(form.lobes, form.depth)))
  const midShape = $derived(pathFromRadii(waveRadii(form.lobes + 2, Math.min(form.depth + 0.05, 0.24))))
  const outerShape = $derived(pathFromRadii(waveRadii(form.lobes, Math.min(form.depth + 0.09, 0.28))))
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

<section class="wave glass rise {size}" class:playing={on} aria-label={tr('Моя волна')}>
  <span class="aura primary" aria-hidden="true"></span>
  <span class="aura secondary" aria-hidden="true"></span>

  <div class="hero-side">
    <div class="medallion">
      <svg class="ring outer" viewBox="0 0 100 100" aria-hidden="true"><path d={outerShape} /></svg>
      <svg class="ring mid" viewBox="0 0 100 100" aria-hidden="true"><path d={midShape} /></svg>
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
              <LoadingIndicator size={44} contained={false} />
            {:else}
              <Icon name={on ? 'pause' : 'play_arrow'} fill size={54} />
            {/if}
          </span>
        </span>
      </button>
      <span class="sr-only" role="status">{starting ? tr('Волна подбирает треки…') : on ? tr('Сейчас играет') : ''}</span>
    </div>

    <div class="copy">
      {#if multiMode && selected.length > 0}
        <div class="kicker">
          {#each selected as svc (svc)}
            <ServiceGlyph service={svc} size={14} />
          {/each}
          <span>{isMultiMix ? tr('Мультиволна') : serviceName(selected[0])}</span>
        </div>
      {:else}
        <div class="kicker">
          <ServiceGlyph service="ya" size={14} />
          <span>{tr('Яндекс Музыка')}</span>
        </div>
      {/if}
      <h2 class="display">{tr('Моя волна')}</h2>
      <p class="about">
        {isMultiMix
          ? tr('Адаптивный микс из выбранных сервисов — подстраивается под лайки и пропуски')
          : tr('Бесконечный поток музыки, который подстраивается под тебя')}
      </p>
    </div>
  </div>

  {#if multiMode}
    {#if available.length > 0}
      <div class="sources-block">
        {#if available.length > 1}
          <div class="sources-head">
            <span class="sources-label">{tr('Источники · %s из %s', selected.length, available.length)}</span>
            {#if !allActive}
              <button type="button" class="select-all" onclick={selectAllWaveSources}>
                {tr('Выбрать все')}
              </button>
            {:else}
              <span class="all-on">{tr('Все активны')}</span>
            {/if}
          </div>
        {/if}

        <div class="ribbon" role="group" aria-label={tr('Сервисы волны')}>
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
              <ServiceGlyph service={svc} size={19} />
              <span class="seg-name">{shortLabel(svc, available.length)}</span>
            </button>
          {/each}
        </div>
      </div>
    {/if}
  {:else}
    <div class="sources-block tuning-block">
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
  .wave {
    position: relative;
    isolation: isolate;
    overflow: clip;
    margin-top: var(--gap);
    border-radius: var(--r-2xl);
    padding: clamp(20px, 2.2cqw, 28px);
    display: grid;
    grid-template-columns: minmax(0, 1.08fr) minmax(300px, 0.92fr);
    align-items: center;
    gap: clamp(18px, 2.2cqw, 28px);
  }

  .aura {
    position: absolute;
    z-index: -1;
    border-radius: 50%;
    pointer-events: none;
    transition: opacity var(--d-slow) var(--ease-emph);
    animation: breathe 9s ease-in-out infinite alternate;
  }
  .aura.primary {
    width: 48%;
    aspect-ratio: 1;
    left: -10%;
    top: 50%;
    translate: 0 -50%;
    background: var(--primary);
    -webkit-mask-image: radial-gradient(closest-side, #000 0%, #0007 42%, transparent 100%);
    mask-image: radial-gradient(closest-side, #000 0%, #0007 42%, transparent 100%);
    opacity: 0.2;
  }
  .aura.secondary {
    width: 44%;
    aspect-ratio: 1;
    right: -12%;
    bottom: -24%;
    background: var(--tertiary);
    -webkit-mask-image: radial-gradient(closest-side, #000 0%, #0006 40%, transparent 100%);
    mask-image: radial-gradient(closest-side, #000 0%, #0006 40%, transparent 100%);
    opacity: 0.14;
    animation-direction: alternate-reverse;
  }
  .playing .aura.primary {
    opacity: 0.32;
  }
  .playing .aura.secondary {
    opacity: 0.22;
  }
  :global(:root[data-theme='light']) .aura.primary {
    opacity: 0.15;
  }
  :global(:root[data-theme='light']) .playing .aura.primary {
    opacity: 0.24;
  }
  @keyframes breathe {
    to {
      transform: scale(1.1);
    }
  }

  /* ---- Left stage: kinetic medallion + headline ---- */
  .hero-side {
    min-width: 0;
    display: flex;
    align-items: center;
    gap: clamp(18px, 2cqw, 26px);
  }
  .medallion {
    position: relative;
    flex: none;
    width: clamp(144px, 12cqw, 174px);
    aspect-ratio: 1;
    display: grid;
    place-items: center;
  }
  .ring {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    pointer-events: none;
    transition: opacity var(--d-slow) var(--ease-emph);
  }
  .ring.outer {
    fill: var(--primary);
    opacity: 0.12;
    animation: wave-turn 58s linear infinite reverse;
  }
  .ring.mid {
    inset: 7%;
    width: 86%;
    height: 86%;
    fill: var(--primary);
    opacity: 0.18;
    animation: wave-turn 42s linear infinite;
  }
  .playing .ring.outer {
    opacity: 0.2;
  }
  .playing .ring.mid {
    opacity: 0.28;
  }
  .ring > path {
    transition: d var(--d-slow) var(--spring);
  }
  .play {
    position: relative;
    width: 70%;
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
    filter: drop-shadow(0 16px 24px color-mix(in oklab, var(--primary) 38%, transparent));
  }
  .play-face > svg {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    fill: var(--primary);
    overflow: visible;
    animation: wave-turn 60s linear infinite;
  }
  .play-face > svg > path {
    transform-origin: 50px 50px;
    transition: rotate var(--d-spatial) var(--spring), d var(--d-slow) var(--spring), fill 220ms var(--ease-emph);
  }
  .play:enabled:hover,
  .play:focus-visible {
    transform: translateY(-2px) scale(1.06);
  }
  .play:enabled:hover .play-face > svg > path,
  .play:focus-visible .play-face > svg > path {
    rotate: 22deg;
    fill: color-mix(in oklab, var(--primary) 88%, var(--on-surface));
  }
  .play:enabled:active {
    transform: scale(0.94);
  }
  .playing .play-face > svg > path {
    rotate: 18deg;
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
    gap: 6px;
  }
  .kicker {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    color: var(--primary);
    font-size: 11.5px;
    font-weight: 750;
    letter-spacing: 0.1em;
    text-transform: uppercase;
  }
  h2 {
    font-size: clamp(28px, 3cqw, 42px);
    line-height: 1.06;
    margin: 0;
    overflow-wrap: anywhere;
  }
  .about {
    max-width: 36ch;
    font-size: 14.5px;
    color: var(--on-surface-variant);
    text-wrap: pretty;
    line-height: 1.45;
  }

  /* ---- Right stage: Variant A («Стеклянная лента») frosted connected button group ---- */
  .sources-block {
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .tuning-block {
    gap: 12px;
  }
  .tuning-group {
    display: flex;
    flex-direction: column;
    gap: 7px;
  }
  .sources-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    min-height: 22px;
    padding: 0 4px;
  }
  .sources-label {
    font-size: 11.5px;
    font-weight: 700;
    letter-spacing: 0.09em;
    text-transform: uppercase;
    color: var(--on-surface-variant);
  }
  .select-all {
    font-size: 12px;
    font-weight: 700;
    color: var(--primary);
    padding: 2px 6px;
    border-radius: var(--r-full);
    transition: background-color 180ms var(--ease-emph), transform var(--d-fast) var(--spring-fast);
  }
  .select-all:hover {
    background: color-mix(in oklab, var(--primary) 14%, transparent);
  }
  .select-all:active {
    transform: scale(0.95);
  }
  .all-on {
    font-size: 12px;
    font-weight: 650;
    color: var(--primary);
  }

  .ribbon {
    display: flex;
    align-items: stretch;
    gap: 4px;
    height: 60px;
  }
  .ribbon.tuning {
    height: 46px;
  }
  .seg-text {
    flex-direction: row;
    padding: 0 10px;
  }
  .seg-title {
    font-size: 13px;
    font-weight: 650;
    line-height: 1;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    max-width: 100%;
  }
  .seg.picked .seg-title {
    font-weight: 750;
  }
  .seg {
    flex: 1 1 0%;
    min-width: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 4px;
    padding: 0 8px;
    border: none;
    border-radius: 10px;
    background: color-mix(in oklab, var(--surface-container-highest) 64%, transparent);
    backdrop-filter: blur(24px) saturate(140%);
    -webkit-backdrop-filter: blur(24px) saturate(140%);
    color: color-mix(in oklab, var(--on-surface) 78%, transparent);
    transition:
      flex-grow 380ms cubic-bezier(0.34, 1.48, 0.64, 1),
      border-radius 360ms cubic-bezier(0.34, 1.42, 0.64, 1),
      background-color 240ms var(--ease-emph),
      color 220ms var(--ease-emph),
      transform var(--d-fast) var(--spring-fast);
  }
  .seg.first {
    border-top-left-radius: 30px;
    border-bottom-left-radius: 30px;
  }
  .seg.last {
    border-top-right-radius: 30px;
    border-bottom-right-radius: 30px;
  }
  .seg:hover {
    background: color-mix(in oklab, var(--surface-container-highest) 80%, transparent);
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
    flex-grow: 1.24;
  }
  .seg.picked:hover {
    background: color-mix(in oklab, var(--primary) 90%, var(--on-surface));
    color: var(--on-primary);
  }
  .seg-name {
    font-size: 11px;
    font-weight: 700;
    line-height: 1;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    max-width: 100%;
  }

  @container page (max-width: 900px) {
    .wave {
      grid-template-columns: minmax(0, 1fr);
    }
    .aura.primary {
      width: 90%;
      left: 5%;
      top: 26%;
    }
  }
  @container page (max-width: 560px) {
    .hero-side {
      flex-direction: column;
      text-align: center;
      gap: 14px;
    }
    .medallion {
      width: 136px;
    }
    .copy {
      align-items: center;
    }
    .ribbon {
      height: 54px;
    }
    .ribbon.tuning {
      height: 42px;
    }
    .seg-title {
      font-size: 12px;
    }
  }
  @media (prefers-reduced-motion: reduce) {
    .ring.outer,
    .ring.mid,
    .play-face > svg,
    .aura {
      animation: none;
    }
    .play,
    .play-face > svg > path,
    .ring > path,
    .seg {
      transition: none;
    }
  }
</style>
