<script lang="ts">
  // Leading service hero (3a): full-width open frameless centered cover carousel — zero card box,
  // zero own colour/tint/aura. Scales across wide screens (up to 7 covers when available) so there
  // are no dead side margins; gentler 20% corner radius keeps YouTube/Spotify cover text unclipped.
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

  const s = $derived(picks.length ? set(picks[current] ?? picks[0]) : null)
  const playingThis = $derived(Boolean(s && player.contextId === s.id))
  const playing = $derived(playingThis && player.playing)
  const trackSummary = $derived(s?.tracks.length ? tracksCount(s.tracks.length) : '')
  const fullSub = $derived([s?.subtitle, trackSummary].filter(Boolean).join(' · '))

  const COVER_REST = roundedSquarePolygon(0.2)
  const COVER_HOVER = roundedSquarePolygon(0.32)
  const COVER_PLAYING = clipPolygon('cookie12')
  const SIDE_SHAPE = roundedSquarePolygon(0.2)

  type SlotRole = 'edge' | 'far' | 'near' | 'center'
  interface Slot {
    idx: number
    id: string
    role: SlotRole
    offset: number
  }

  const slots = $derived.by((): Slot[] => {
    const n = picks.length
    if (n === 0) return []
    const offsets =
      n >= 7 ? [-3, -2, -1, 0, 1, 2, 3]
      : n >= 5 ? [-2, -1, 0, 1, 2]
      : n >= 3 ? [-1, 0, 1]
      : n === 2 ? [0, 1]
      : [0]
    return offsets.map((offset) => {
      const idx = (current + offset + n) % n
      const abs = Math.abs(offset)
      const role: SlotRole = abs === 0 ? 'center' : abs === 1 ? 'near' : abs === 2 ? 'far' : 'edge'
      return { idx, id: picks[idx], role, offset }
    })
  })

  function play() {
    if (!s) return
    if (playingThis) toggle()
    else playSet(s.id)
  }

  function clickSlot(slot: Slot) {
    if (slot.role === 'center') {
      go('set/' + slot.id)
    } else {
      current = slot.idx
    }
  }

  function key(e: KeyboardEvent) {
    if (picks.length <= 1) return
    const step = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? -1 : 0
    if (!step) return
    e.preventDefault()
    current = (current + step + picks.length) % picks.length
  }
</script>

{#if picks.length && s}
  <section
    class="carousel-stage rise"
    style:--rest={COVER_REST}
    style:--hover={COVER_HOVER}
    style:--playing-shape={COVER_PLAYING}
    style:--side-shape={SIDE_SHAPE}
    aria-label={title}
  >
    <div
      class="carousel-track"
      role="listbox"
      aria-label={title}
      tabindex="0"
      onkeydown={key}
    >
      {#each slots as slot (`${slot.offset}:${slot.id}`)}
        {@const item = set(slot.id)}
        {@const isCenter = slot.role === 'center'}
        <button
          type="button"
          class="car-item {slot.role}"
          class:playing={isCenter && playing}
          role="option"
          aria-selected={isCenter}
          onclick={() => clickSlot(slot)}
          aria-label={item.title}
          title={item.title}
        >
          <span class="car-frame">
            <span class="car-art">
              <Cover seed={item.id} color={item.color} src={item.cover} kind={item.kind} label={item.label} />
            </span>
          </span>
          {#if !isCenter}
            <span class="car-cap">{item.title}</span>
          {/if}
        </button>
      {/each}
    </div>

    <div class="carousel-meta">
      <span class="kicker">
        {#if playing}<EqBars size={12} />{/if}
        {#if title}<span>{title}</span>{/if}
        {#if picks.length > 1}
          {#if title}<span aria-hidden="true">·</span>{/if}
          <span class="tabular">{tr('%s из %s', current + 1, picks.length)}</span>
        {/if}
      </span>

      {#key s.id}
        <div class="words">
          <h2 class="display">{s.title}</h2>
          {#if fullSub}<p class="sub ellipsis">{fullSub}</p>{/if}
        </div>
      {/key}

      <div class="actions">
        <button type="button" class="btn filled large play-btn" class:playing onclick={play}>
          {#key playing}
            <span class="ic"><Icon name={playing ? 'pause' : 'play_arrow'} fill size={24} /></span>
          {/key}
          {playing ? tr('Пауза') : tr('Слушать')}
        </button>
        <button
          type="button"
          class="sq-btn"
          onclick={() => playSet(s.id, true)}
          aria-label={tr('Перемешать')}
          title={tr('Перемешать')}
        >
          <Icon name="shuffle" size={21} />
        </button>
        <button
          type="button"
          class="sq-btn"
          onclick={() => go('set/' + s.id)}
          aria-label={tr('Открыть')}
          title={tr('Открыть')}
        >
          <Icon name="arrow_forward" size={21} />
        </button>
      </div>
    </div>
  </section>
{/if}

<style>
  .carousel-stage {
    padding: clamp(10px, 1.4cqw, 18px) 0 clamp(4px, 0.8cqw, 10px);
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: clamp(14px, 1.6cqw, 20px);
  }

  .carousel-track {
    width: 100%;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: clamp(14px, 1.7cqw, 24px);
    min-height: clamp(210px, 22cqw, 294px);
    outline: none;
  }

  .car-item {
    position: relative;
    flex: none;
    display: grid;
    place-items: center;
    transition:
      transform var(--d-spatial) var(--spring),
      opacity 260ms var(--ease-emph),
      filter 260ms var(--ease-emph);
  }
  .car-item.center {
    width: clamp(200px, 21.5cqw, 286px);
    aspect-ratio: 1;
    z-index: 3;
    filter: drop-shadow(0 28px 42px color-mix(in oklab, #000 50%, transparent));
  }
  .car-item.near {
    width: clamp(140px, 15.5cqw, 212px);
    aspect-ratio: 1;
    z-index: 2;
    opacity: 0.78;
    filter: drop-shadow(0 18px 28px color-mix(in oklab, #000 34%, transparent));
  }
  .car-item.far {
    width: clamp(102px, 11.4cqw, 158px);
    aspect-ratio: 1;
    z-index: 1;
    opacity: 0.48;
    transform: scale(0.96);
    filter: drop-shadow(0 14px 22px color-mix(in oklab, #000 28%, transparent));
  }
  .car-item.edge {
    width: clamp(82px, 8.2cqw, 116px);
    aspect-ratio: 1;
    opacity: 0.24;
    transform: scale(0.92);
  }

  .car-item.near:hover,
  .car-item.far:hover,
  .car-item.edge:hover,
  .car-item.near:focus-visible,
  .car-item.far:focus-visible,
  .car-item.edge:focus-visible {
    opacity: 0.96;
    transform: translateY(-4px) scale(1.04);
  }
  .car-item.center:hover,
  .car-item.center:focus-visible {
    transform: translateY(-4px) scale(1.02);
  }
  .car-item:active {
    transform: scale(0.96) !important;
  }

  .car-frame {
    display: block;
    width: 100%;
    height: 100%;
    clip-path: var(--side-shape);
    transition: clip-path var(--d-slow) var(--spring);
  }
  .car-item.center .car-frame {
    clip-path: var(--rest);
  }
  .car-item.center:hover .car-frame,
  .car-item.center:focus-visible .car-frame {
    clip-path: var(--hover);
  }
  .car-item.center.playing .car-frame {
    clip-path: var(--playing-shape);
  }

  .car-art {
    display: block;
    width: 100%;
    height: 100%;
    animation: cover-in 360ms var(--ease-in-place);
    transition: transform var(--d-slow) var(--spring);
  }
  .car-item:hover .car-art {
    transform: scale(1.05);
  }
  @keyframes cover-in {
    from {
      opacity: 0.55;
      transform: scale(0.96);
    }
  }

  .car-cap {
    position: absolute;
    left: 50%;
    bottom: -24px;
    transform: translateX(-50%);
    font-size: 12px;
    font-weight: 650;
    color: var(--on-surface-variant);
    white-space: nowrap;
    max-width: 160px;
    overflow: hidden;
    text-overflow: ellipsis;
    opacity: 0;
    transition: opacity 180ms var(--ease-emph);
    pointer-events: none;
  }
  .car-item.near:hover .car-cap,
  .car-item.far:hover .car-cap,
  .car-item.edge:hover .car-cap,
  .car-item.near:focus-visible .car-cap,
  .car-item.far:focus-visible .car-cap {
    opacity: 1;
  }

  /* ---- Centered meta & M3E actions ---- */
  .carousel-meta {
    display: flex;
    flex-direction: column;
    align-items: center;
    text-align: center;
    gap: 7px;
    max-width: min(100%, 720px);
  }
  .kicker {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    font-size: 12px;
    font-weight: 700;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--on-surface-variant);
  }
  .tabular {
    font-variant-numeric: tabular-nums;
  }
  .words {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 5px;
    max-width: 100%;
    animation: words-in 300ms var(--ease-in-place);
  }
  @keyframes words-in {
    from {
      opacity: 0;
      transform: translateY(6px);
    }
  }
  h2 {
    font-size: clamp(26px, 3cqw, 38px);
    line-height: 1.06;
    overflow-wrap: anywhere;
  }
  .sub {
    max-width: min(100%, 60ch);
    font-size: 14.5px;
    color: var(--on-surface-variant);
  }

  .actions {
    margin-top: 6px;
    display: inline-flex;
    align-items: center;
    gap: 5px;
  }
  .play-btn {
    height: 48px;
    padding: 0 26px;
    border-radius: var(--r-full);
    font-size: 15px;
    font-weight: 750;
  }
  .play-btn .ic {
    display: grid;
    place-items: center;
    animation: ic-pop 280ms var(--spring-fast);
  }
  @keyframes ic-pop {
    from {
      transform: scale(0.7);
      opacity: 0.5;
    }
  }
  .sq-btn {
    width: 48px;
    height: 48px;
    border-radius: 16px;
    display: inline-grid;
    place-items: center;
    background: color-mix(in oklab, var(--on-surface) 9%, transparent);
    color: var(--on-surface);
    transition:
      background-color 180ms var(--ease-emph),
      transform var(--d-fast) var(--spring-fast);
  }
  .sq-btn:hover {
    background: color-mix(in oklab, var(--on-surface) 15%, transparent);
  }
  .sq-btn:active {
    transform: scale(0.94);
    border-radius: 10px;
  }

  @container page (max-width: 1240px) {
    .car-item.edge {
      display: none;
    }
  }
  @container page (max-width: 820px) {
    .car-item.far {
      display: none;
    }
  }
  @container page (max-width: 540px) {
    .carousel-track {
      gap: 12px;
      min-height: 186px;
    }
    .car-item.center {
      width: 176px;
    }
    .car-item.near {
      width: 104px;
    }
    .car-cap {
      display: none;
    }
  }
  @media (prefers-reduced-motion: reduce) {
    .car-item,
    .car-frame,
    .car-art,
    .words,
    .play-btn .ic,
    .sq-btn {
      animation: none;
      transition: none;
    }
  }
</style>
