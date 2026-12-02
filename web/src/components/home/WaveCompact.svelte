<script lang="ts">
  // «Моя волна» on Yandex Music's home: kinetic wave medallion on the left, clean theme-matched
  // mood & familiarity chips on the right — no extra status clutter, no color coding per mood,
  // and no duplicate Play button.
  import { tr } from '../../lib/i18n.svelte'
  import { pathFromRadii, waveRadii } from '../../lib/shapes'
  import { app, player, startWave, toggle, tuneWave, WAVE } from '../../lib/state.svelte'
  import Icon from '../Icon.svelte'
  import LoadingIndicator from '../LoadingIndicator.svelte'

  let { size = 'hero' }: { size?: 'hero' } = $props()
  let starting = $state(false)

  const mood = $derived(WAVE.moods.find((m) => m.seed === app.waveMood))
  const shape = $derived(pathFromRadii(waveRadii(mood?.lobes ?? 9, mood?.depth ?? 0.12)))
  const midShape = $derived(pathFromRadii(waveRadii((mood?.lobes ?? 9) + 2, Math.min((mood?.depth ?? 0.12) + 0.05, 0.24))))
  const outerShape = $derived(pathFromRadii(waveRadii(mood?.lobes ?? 9, Math.min((mood?.depth ?? 0.12) + 0.09, 0.28))))
  const on = $derived(player.wave && player.playing)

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

  // Picking a selected chip again returns that axis to untuned.
  const pick = (key: 'mood' | 'mode', seed: string, current: string | null) => tuneWave(key, current === seed ? null : seed)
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
      <h2 class="display">{tr('Моя волна')}</h2>
      <p class="about">{tr('Бесконечный поток музыки, который подстраивается под тебя')}</p>
    </div>
  </div>

  <div class="tuner">
    <div class="chips" role="radiogroup" aria-label={tr('Настроение')}>
      {#each WAVE.moods as m (m.seed)}
        {@const picked = app.waveMood === m.seed}
        <button
          type="button"
          class="chip mood"
          class:picked
          role="radio"
          aria-checked={picked}
          onclick={() => pick('mood', m.seed, app.waveMood)}
        >
          {#if picked}<span class="check" aria-hidden="true"><Icon name="check" size={16} weight={600} /></span>{/if}
          <span>{m.title}</span>
        </button>
      {/each}
    </div>

    <div class="divider" aria-hidden="true"></div>

    <div class="chips" role="radiogroup" aria-label={tr('Знакомство')}>
      {#each WAVE.modes as m (m.seed)}
        {@const picked = app.waveMode === m.seed}
        <button
          type="button"
          class="chip mode"
          class:picked
          role="radio"
          aria-checked={picked}
          onclick={() => pick('mode', m.seed, app.waveMode)}
        >
          {#if picked}<span class="check" aria-hidden="true"><Icon name="check" size={16} weight={600} /></span>{/if}
          <span>{m.title}</span>
        </button>
      {/each}
    </div>
  </div>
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
    grid-template-columns: minmax(0, 1.1fr) minmax(300px, 0.9fr);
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
    gap: 8px;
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

  /* ---- Right stage: clean theme-matched tuning chips ---- */
  .tuner {
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 12px;
    padding: 16px 18px;
    border-radius: var(--r-xl);
    background: color-mix(in oklab, var(--on-surface) 5.5%, transparent);
  }
  .divider {
    height: 1px;
    background: color-mix(in oklab, var(--on-surface) 7%, transparent);
  }
  .chips {
    display: flex;
    flex-wrap: wrap;
    gap: 7px;
  }
  .chip {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    height: 36px;
    padding: 0 15px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 8.5%, transparent);
    color: var(--on-surface);
    font-size: 13.5px;
    font-weight: 650;
    white-space: nowrap;
    transition:
      background-color 240ms var(--ease-emph),
      color 240ms var(--ease-emph),
      transform var(--d-fast) var(--spring-fast);
  }
  .chip:hover {
    background: color-mix(in oklab, var(--on-surface) 14%, transparent);
  }
  .chip:active {
    transform: scale(0.95);
  }
  .chip.picked {
    padding-left: 11px;
    background: var(--primary-container);
    color: var(--on-primary-container);
    font-weight: 700;
  }
  .chip.mode.picked {
    background: var(--secondary-container);
    color: var(--on-secondary-container);
  }
  .chip.picked:hover {
    filter: brightness(1.06);
  }
  .check {
    display: grid;
    animation: check-in var(--d-fast) var(--spring-fast);
  }
  @keyframes check-in {
    from {
      transform: scale(0.4) rotate(-30deg);
      opacity: 0;
    }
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
    .tuner {
      padding: 14px;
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
    .ring > path {
      transition: none;
    }
  }
</style>
