<script lang="ts">
  // What a service's home leads with: left stage pairs the active set cover (glowing cleanly into
  // frosted glass) with vertically balanced typography and a connected 3-button action bar; on the
  // right, a compact tonal switcher deck lists the rest of the leading picks so there is no dead void.
  import { tr } from '../../lib/i18n.svelte'
  import { set } from '../../lib/catalog'
  import { tracksCount } from '../../lib/format'
  import { go, player, playSet, toggle } from '../../lib/state.svelte'
  import { clipPolygon, roundedSquarePolygon } from '../../lib/shapes'
  import Cover from '../Cover.svelte'
  import EqBars from '../EqBars.svelte'
  import Icon from '../Icon.svelte'

  let { lead, title }: { lead: string[]; title: string } = $props()

  const picks = $derived(lead.slice(0, 7))
  let current = $state(0)
  $effect(() => {
    if (current >= picks.length) current = 0
  })
  const s = $derived(set(picks[current] ?? picks[0]))
  const playingThis = $derived(player.contextId === s.id)
  const playing = $derived(playingThis && player.playing)
  const trackSummary = $derived(s.tracks.length ? tracksCount(s.tracks.length) : '')
  const fullSub = $derived([s.subtitle, trackSummary].filter(Boolean).join(' · '))

  const COVER_REST = roundedSquarePolygon(26 / 130)
  const COVER_HOVER = roundedSquarePolygon(46 / 130)
  const COVER_PLAYING = clipPolygon('cookie12')

  function play() {
    if (playingThis) toggle()
    else playSet(s.id)
  }

  function pickAt(i: number) {
    if (current === i) play()
    else current = i
  }

  function key(e: KeyboardEvent) {
    const step =
      e.key === 'ArrowRight' || e.key === 'ArrowDown' ? 1 : e.key === 'ArrowLeft' || e.key === 'ArrowUp' ? -1 : 0
    if (!step) return
    e.preventDefault()
    current = (current + step + picks.length) % picks.length
    ;(e.currentTarget as HTMLElement).querySelectorAll<HTMLElement>('.pick-row')[current]?.focus()
  }
</script>

{#if picks.length}
  <section
    class="spotlight glass rise"
    class:single={picks.length === 1}
    style:--rest={COVER_REST}
    style:--hover={COVER_HOVER}
    style:--playing-shape={COVER_PLAYING}
    style:--spot-tint={s.color || 'var(--primary)'}
    aria-label={title}
  >
    {#key s.id}
      <div class="ambient" aria-hidden="true">
        {#if s.cover}
          <img class="ambient-img" src={s.cover} alt="" decoding="async" />
        {/if}
        <span class="ambient-tint"></span>
      </div>
    {/key}

    <div class="stage">
      <button type="button" class="cover" class:active={playing} onclick={() => go('set/' + s.id)} aria-label={s.title}>
        {#key s.id}
          <span class="cover-art">
            <Cover seed={s.id} color={s.color} src={s.cover} kind={s.kind} label={s.label} />
          </span>
        {/key}
      </button>

      <div class="info">
        <div class="meta-row">
          {#if title}<span class="pill">{title}</span>{/if}
          {#if picks.length > 1}
            <span class="pill count">{current + 1} / {picks.length}</span>
          {/if}
          {#if playing}
            <span class="pill live"><EqBars size={12} />{tr('Сейчас играет')}</span>
          {/if}
        </div>

        {#key s.id}
          <div class="words">
            <h2 class="display">{s.title}</h2>
            {#if fullSub}<p class="sub">{fullSub}</p>{/if}
          </div>
        {/key}

        <div class="actions">
          <button type="button" class="btn filled large play-btn" class:playing onclick={play}>
            {#key playing}<span class="ic"><Icon name={playing ? 'pause' : 'play_arrow'} fill size={24} /></span>{/key}
            {playing ? tr('Пауза') : tr('Слушать')}
          </button>
          <button type="button" class="icon-btn tonal l act-mid" onclick={() => playSet(s.id, true)} aria-label={tr('Перемешать')} title={tr('Перемешать')}>
            <Icon name="shuffle" size={22} />
          </button>
          <button type="button" class="icon-btn glassy l act-end" onclick={() => go('set/' + s.id)} aria-label={tr('Открыть')} title={tr('Открыть')}>
            <Icon name="arrow_forward" size={22} />
          </button>
        </div>
      </div>
    </div>

    {#if picks.length > 1}
      <div class="deck" role="tablist" aria-label={title} tabindex="-1" onkeydown={key}>
        <div class="seg-list compact picks-list">
          {#each picks as id, i (id)}
            {@const item = set(id)}
            {@const isNow = player.contextId === id && player.playing}
            <button
              type="button"
              class="seg-item pick-row"
              class:on={i === current}
              class:now={isNow}
              role="tab"
              aria-selected={i === current}
              tabindex={i === current ? 0 : -1}
              onclick={() => pickAt(i)}
              aria-label={item.title}
              title={item.title}
            >
              <span class="pick-art">
                <Cover seed={item.id} color={item.color} src={item.cover} kind={item.kind} label={item.label} />
              </span>
              <span class="pick-meta">
                <span class="ellipsis pick-title">{item.title}</span>
                {#if item.subtitle}<span class="ellipsis pick-sub">{item.subtitle}</span>{/if}
              </span>
              <span class="pick-ind" aria-hidden="true">
                {#if isNow}
                  <EqBars size={14} />
                {:else if i === current}
                  <Icon name="play_arrow" fill size={18} />
                {/if}
              </span>
            </button>
          {/each}
        </div>
      </div>
    {/if}
  </section>
{/if}

<style>
  .spotlight {
    position: relative;
    isolation: isolate;
    overflow: clip;
    margin-top: var(--gap);
    border-radius: var(--r-2xl);
    padding: clamp(18px, 2cqw, 24px);
    display: grid;
    grid-template-columns: minmax(0, 1.38fr) minmax(270px, 0.86fr);
    align-items: center;
    gap: clamp(18px, 2cqw, 26px);
  }
  .spotlight.single {
    grid-template-columns: minmax(0, 1fr);
  }

  /* Ambient tinted bloom matching the featured mix's cover art. */
  .ambient {
    position: absolute;
    inset: 0;
    z-index: -1;
    overflow: hidden;
    pointer-events: none;
    animation: ambient-in 480ms var(--ease-emph);
  }
  .ambient-img {
    position: absolute;
    inset: -24px;
    width: calc(100% + 48px);
    height: calc(100% + 48px);
    object-fit: cover;
    filter: blur(56px) saturate(1.45);
    opacity: 0.24;
    transform: scale(1.06);
  }
  .ambient-tint {
    position: absolute;
    inset: 0;
    background:
      radial-gradient(58% 95% at 14% 48%, color-mix(in oklab, var(--spot-tint) 36%, transparent), transparent 72%),
      radial-gradient(50% 80% at 88% 85%, color-mix(in oklab, var(--primary) 20%, transparent), transparent 76%);
  }
  :global(:root[data-theme='light']) .ambient-img {
    opacity: 0.14;
  }
  :global(:root[data-theme='light']) .ambient-tint {
    background:
      radial-gradient(58% 95% at 14% 48%, color-mix(in oklab, var(--spot-tint) 20%, transparent), transparent 72%),
      radial-gradient(50% 80% at 88% 85%, color-mix(in oklab, var(--primary) 12%, transparent), transparent 76%);
  }
  @keyframes ambient-in {
    from {
      opacity: 0;
    }
  }

  /* ---- Left hero stage ---- */
  .stage {
    min-width: 0;
    display: flex;
    align-items: center;
    gap: clamp(18px, 2.2cqw, 28px);
  }
  .cover {
    flex: none;
    width: clamp(182px, 15cqw, 224px);
    aspect-ratio: 1;
    filter: drop-shadow(0 20px 28px color-mix(in oklab, #000 44%, transparent));
    transition: transform var(--d-spatial) var(--spring);
  }
  .cover-art {
    display: block;
    width: 100%;
    height: 100%;
    clip-path: var(--rest);
    transition: clip-path var(--d-slow) var(--spring);
    animation: cover-in var(--d-slow) var(--spring) backwards;
  }
  .cover:hover {
    transform: translateY(-4px) rotate(-1.5deg);
  }
  .cover:hover .cover-art {
    clip-path: var(--hover);
  }
  .cover.active .cover-art {
    clip-path: var(--playing-shape);
  }
  .cover:active {
    transform: scale(0.96);
    transition-duration: var(--d-fast);
  }
  @keyframes cover-in {
    from {
      opacity: 0;
      transform: scale(0.88) rotate(-3deg);
    }
  }

  .info {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    justify-content: center;
    gap: 11px;
  }
  .meta-row {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 6px;
  }
  .pill {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    height: 26px;
    padding: 0 11px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 9%, transparent);
    color: var(--on-surface-variant);
    font-size: 11.5px;
    font-weight: 800;
    letter-spacing: 0.06em;
    text-transform: uppercase;
  }
  .pill.count {
    font-variant-numeric: tabular-nums;
    letter-spacing: 0.02em;
  }
  .pill.live {
    background: var(--primary-container);
    color: var(--on-primary-container);
    text-transform: none;
    letter-spacing: 0.01em;
    font-size: 12px;
  }
  .words {
    min-width: 0;
    max-width: 100%;
    display: flex;
    flex-direction: column;
    gap: 6px;
    animation: words-in var(--d-spatial) var(--ease-in-place) backwards;
  }
  h2 {
    font-size: clamp(24px, 2.55cqw, 36px);
    line-height: 1.08;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    overflow-wrap: anywhere;
    padding-bottom: 0.04em;
  }
  .sub {
    font-size: 14.5px;
    line-height: 1.4;
    color: var(--on-surface-variant);
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }
  @keyframes words-in {
    from {
      opacity: 0;
      transform: translateY(8px);
    }
  }
  .actions {
    display: flex;
    align-items: center;
    gap: 3px;
    margin-top: 4px;
  }
  .play-btn {
    --r: 28px 10px 10px 28px;
  }
  .act-mid {
    --r: 10px;
  }
  .act-end {
    --r: 10px 28px 28px 10px;
  }
  .play-btn .ic {
    display: grid;
    animation: xb-swap 260ms var(--ease-in-place);
  }
  .play-btn.playing {
    --r: 18px 10px 10px 18px;
  }

  /* ---- Right vertical mix selector deck ---- */
  .deck {
    min-width: 0;
    padding: 8px;
    border-radius: 22px;
    background: color-mix(in oklab, var(--on-surface) 5.5%, transparent);
  }
  .picks-list {
    max-height: 298px;
    overflow-y: auto;
    scrollbar-width: none;
  }
  .picks-list::-webkit-scrollbar {
    display: none;
  }
  .pick-row {
    display: flex;
    align-items: center;
    gap: 11px;
    padding: 7px 10px 7px 7px;
    background: color-mix(in oklab, var(--on-surface) 4.5%, transparent);
    text-align: left;
    transition: background-color 200ms var(--ease-emph), transform var(--d-fast) var(--spring-fast);
  }
  .pick-row:hover {
    background: color-mix(in oklab, var(--on-surface) 10%, transparent);
  }
  .pick-row:active {
    transform: scale(0.985);
  }
  .pick-row.on {
    background: color-mix(in oklab, var(--primary) 18%, color-mix(in oklab, var(--on-surface) 5%, transparent));
  }
  .pick-art {
    width: 42px;
    height: 42px;
    flex: none;
    overflow: hidden;
    clip-path: var(--shape-row);
    transition: clip-path var(--d-slow) var(--spring);
  }
  .pick-row.on .pick-art,
  .pick-row:hover .pick-art {
    clip-path: var(--shape-cookie9);
  }
  .pick-meta {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 1px;
  }
  .pick-title {
    font-size: 13.5px;
    font-weight: 700;
    color: var(--on-surface);
  }
  .pick-row.on .pick-title {
    color: var(--primary);
  }
  .pick-sub {
    font-size: 12px;
    color: var(--on-surface-variant);
  }
  .pick-ind {
    flex: none;
    width: 24px;
    height: 24px;
    display: grid;
    place-items: center;
    color: var(--primary);
  }

  @container page (max-width: 940px) {
    .spotlight {
      grid-template-columns: minmax(0, 1fr);
    }
    .deck {
      padding: 6px;
      border-radius: 20px;
    }
    .picks-list {
      flex-direction: row;
      max-height: none;
      overflow-x: auto;
      overflow-y: hidden;
      gap: 6px;
    }
    .pick-row {
      flex: 0 0 auto;
      min-width: 196px;
      max-width: 240px;
      border-radius: 14px !important;
    }
  }
  @container page (max-width: 580px) {
    .stage {
      flex-direction: column;
      align-items: center;
      text-align: center;
    }
    .cover {
      width: min(210px, 64cqw);
    }
    .info {
      align-items: center;
    }
    .meta-row {
      justify-content: center;
    }
  }
  @media (prefers-reduced-motion: reduce) {
    .cover-art,
    .words,
    .ambient {
      animation: none;
    }
  }
</style>
