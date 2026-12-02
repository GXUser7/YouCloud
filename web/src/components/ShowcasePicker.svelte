<script lang="ts">
  // Modal picker for setting or clearing a profile's showcase slot (favorite artist, track, or album).
  import { onDestroy } from 'svelte'
  import { tr } from '../lib/i18n.svelte'
  import { artist, artistNames, SERVICES, set as setOf, track as trackOf, type Service } from '../lib/catalog'
  import * as live from '../lib/live'
  import { shapePath } from '../lib/shapes'
  import {
    setShowcase,
    showcaseFromArtist,
    showcaseFromSet,
    showcaseFromTrack,
    socialMessage,
    type ShowcaseItem,
    type ShowcaseSlot,
  } from '../lib/social.svelte'
  import { app, currentTrack } from '../lib/state.svelte'
  import { reason, toast } from '../lib/toast.svelte'
  import Cover from './Cover.svelte'
  import Icon from './Icon.svelte'
  import LoadingIndicator from './LoadingIndicator.svelte'
  import ServiceGlyph from './ServiceGlyph.svelte'

  let {
    slot,
    current,
    onclose,
  }: {
    slot: ShowcaseSlot | null
    current: ShowcaseItem | null | undefined
    onclose: () => void
  } = $props()

  let dialog = $state<HTMLDialogElement>()
  let service = $state<Service>(app.service)
  let query = $state('')
  let loading = $state(false)
  let saving = $state(false)
  let error = $state('')
  let items = $state<{ id: string; title: string; subtitle: string; cover?: string; item: ShowcaseItem }[]>([])
  let timer: ReturnType<typeof setTimeout> | undefined
  let seq = 0

  const playingTrack = $derived(currentTrack())
  const slotTitle = $derived(
    slot === 'fav_artist' ? tr('Любимый артист') : slot === 'fav_album' ? tr('Любимый альбом') : tr('Любимый трек'),
  )

  onDestroy(() => {
    clearTimeout(timer)
    seq++
  })

  $effect(() => {
    const el = dialog
    if (!el) return
    if (slot) {
      service = app.service
      query = ''
      items = []
      error = ''
      loading = false
      if (!el.open) el.showModal()
    } else if (el.open) {
      el.close()
    }
  })

  async function runSearch(q: string, svc: Service, kind: ShowcaseSlot) {
    const clean = q.trim()
    clearTimeout(timer)
    if (!clean) {
      items = []
      loading = false
      error = ''
      return
    }
    const cur = ++seq
    loading = true
    error = ''
    try {
      const res = await live.search(svc, clean)
      if (cur !== seq) return
      if (kind === 'fav_artist') {
        items = res.artists.slice(0, 12).map((id) => {
          const a = artist(id)
          return {
            id,
            title: a.name,
            subtitle: a.followers ?? a.name,
            cover: a.image ?? undefined,
            item: showcaseFromArtist(a),
          }
        })
      } else if (kind === 'fav_album') {
        items = [...res.albums, ...res.playlists].slice(0, 12).map((id) => {
          const s = setOf(id)
          return {
            id,
            title: s.title,
            subtitle: s.artist?.name || s.subtitle || '',
            cover: s.cover ?? undefined,
            item: showcaseFromSet(s),
          }
        })
      } else {
        items = res.tracks.slice(0, 12).map((id) => {
          const t = trackOf(id)
          return {
            id,
            title: t.title,
            subtitle: artistNames(t),
            cover: t.cover ?? undefined,
            item: showcaseFromTrack(t),
          }
        })
      }
    } catch (e) {
      if (cur === seq) error = reason(e)
    } finally {
      if (cur === seq) loading = false
    }
  }

  function schedule() {
    if (!slot) return
    const q = query
    const svc = service
    const s = slot
    clearTimeout(timer)
    if (!q.trim()) {
      items = []
      loading = false
      error = ''
      return
    }
    loading = true
    timer = setTimeout(() => void runSearch(q, svc, s), 260)
  }

  async function pickItem(item: ShowcaseItem | null) {
    if (!slot || saving) return
    saving = true
    try {
      await setShowcase(slot, item)
      toast(item ? tr('Витрина обновлена') : tr('Убрано из витрины'))
      onclose()
    } catch (e) {
      toast(socialMessage(e))
    } finally {
      saving = false
    }
  }
</script>

<dialog
  bind:this={dialog}
  class="glass-overlay picker-dialog"
  aria-label={slotTitle}
  oncancel={(e) => {
    e.preventDefault()
    onclose()
  }}
  onclick={(e) => {
    if (e.target === dialog) onclose()
  }}
>
  <div class="head">
    <div class="badge" aria-hidden="true">
      <svg viewBox="0 0 100 100"><path d={shapePath('cookie9')} /></svg>
      <span class="badge-ic"><Icon name="star" fill size={24} /></span>
    </div>
    <div class="titles">
      <span class="overline">{tr('Витрина профиля')}</span>
      <h2 class="headline">{slotTitle}</h2>
    </div>
    <button type="button" class="icon-btn glassy" onclick={onclose} aria-label={tr('Закрыть')}>
      <Icon name="close" />
    </button>
  </div>

  <div class="svcs" role="radiogroup" aria-label={tr('Сервис')}>
    {#each SERVICES as s (s.id)}
      <button
        type="button"
        class="chip svc-chip"
        class:on={service === s.id}
        role="radio"
        aria-checked={service === s.id}
        onclick={() => {
          service = s.id
          schedule()
        }}
      >
        <ServiceGlyph service={s.id} size={16} />
        <span>{s.short}</span>
      </button>
    {/each}
  </div>

  <label class="tonal-field search-field">
    <Icon name="search" size={20} />
    <input
      bind:value={query}
      oninput={schedule}
      placeholder={tr('Найти для витрины…')}
      spellcheck="false"
      autocomplete="off"
    />
    {#if query}
      <button type="button" class="icon-btn s" onclick={() => ((query = ''), schedule())} aria-label={tr('Очистить')}>
        <Icon name="close" size={18} />
      </button>
    {/if}
  </label>

  {#if slot === 'fav_track' && playingTrack}
    <button type="button" class="now-pick" disabled={saving} onclick={() => pickItem(showcaseFromTrack(playingTrack))}>
      <span class="now-art"><Cover seed={playingTrack.id} color={playingTrack.color} src={playingTrack.cover} /></span>
      <span class="now-meta">
        <span class="overline tiny">{tr('Сейчас играет')}</span>
        <span class="ellipsis now-title">{playingTrack.title}</span>
        <span class="ellipsis muted now-sub">{artistNames(playingTrack)}</span>
      </span>
      <span class="btn tonal small">{tr('Выбрать')}</span>
    </button>
  {/if}

  <div class="results">
    {#if loading}
      <div class="state"><LoadingIndicator size={40} /></div>
    {:else if error}
      <p class="muted state-text">{error}</p>
    {:else if !query.trim()}
      <p class="muted state-text">{tr('Введи название — выберем из поиска')}</p>
    {:else if !items.length}
      <p class="muted state-text">{tr('Ничего не нашлось')}</p>
    {:else}
      <div class="seg-list compact">
        {#each items as entry (entry.id)}
          <button type="button" class="seg-item res-row" disabled={saving} onclick={() => pickItem(entry.item)}>
            <span class="res-art" class:round={slot === 'fav_artist'}>
              <Cover seed={entry.id} color="#8a8a8a" src={entry.cover} kind={slot === 'fav_artist' ? 'artist' : 'album'} />
            </span>
            <span class="res-meta">
              <span class="ellipsis res-title">{entry.title}</span>
              {#if entry.subtitle}<span class="ellipsis muted res-sub">{entry.subtitle}</span>{/if}
            </span>
            <span class="res-pick"><Icon name="star" size={18} /></span>
          </button>
        {/each}
      </div>
    {/if}
  </div>

  {#if current}
    <div class="foot">
      <button type="button" class="btn glassy small" disabled={saving} onclick={() => pickItem(null)}>
        <Icon name="delete" size={18} />{tr('Убрать из витрины')}
      </button>
    </div>
  {/if}
</dialog>

<style>
  .picker-dialog {
    width: min(520px, calc(100vw - 24px));
    max-height: min(680px, calc(100dvh - 32px));
    margin: auto;
    padding: 22px;
    border-radius: var(--r-2xl);
    color: var(--on-surface);
    display: none;
    flex-direction: column;
    gap: 14px;
    overflow: hidden;
  }
  .picker-dialog[open] {
    display: flex;
  }
  .picker-dialog::backdrop {
    background: #0008;
    backdrop-filter: blur(10px);
  }
  .head {
    display: flex;
    align-items: center;
    gap: 14px;
  }
  .badge {
    position: relative;
    width: 48px;
    height: 48px;
    flex: none;
    display: grid;
    place-items: center;
  }
  .badge svg {
    width: 100%;
    height: 100%;
    fill: var(--primary-container);
  }
  .badge-ic {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    color: var(--on-primary-container);
  }
  .titles {
    flex: 1;
    min-width: 0;
  }
  .titles h2 {
    font-size: 22px;
    line-height: 1.1;
  }
  .svcs {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .svc-chip {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    height: 34px;
    padding: 0 13px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 8%, transparent);
    font-size: 13px;
    font-weight: 650;
  }
  .svc-chip.on {
    background: var(--primary-container);
    color: var(--on-primary-container);
  }
  .now-pick {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 10px 12px;
    border-radius: var(--r-xl);
    background: color-mix(in oklab, var(--primary) 12%, transparent);
    text-align: left;
    transition: background-color 180ms var(--ease-emph);
  }
  .now-pick:hover {
    background: color-mix(in oklab, var(--primary) 18%, transparent);
  }
  .now-art {
    width: 44px;
    height: 44px;
    flex: none;
    overflow: hidden;
    clip-path: var(--shape-row);
  }
  .now-meta {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
  }
  .tiny {
    font-size: 10px;
  }
  .now-title {
    font-weight: 700;
    font-size: 14px;
  }
  .now-sub {
    font-size: 12.5px;
  }
  .results {
    flex: 1;
    min-height: 160px;
    overflow-y: auto;
    scrollbar-width: none;
  }
  .results::-webkit-scrollbar {
    display: none;
  }
  .state,
  .state-text {
    display: grid;
    place-items: center;
    min-height: 140px;
    text-align: center;
    font-size: 14px;
  }
  .res-row {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 8px 12px 8px 8px;
    background: color-mix(in oklab, var(--on-surface) 5.5%, transparent);
    text-align: left;
    transition: background-color 160ms var(--ease-emph);
  }
  .res-row:hover {
    background: color-mix(in oklab, var(--on-surface) 11%, transparent);
  }
  .res-art {
    width: 42px;
    height: 42px;
    flex: none;
    overflow: hidden;
    clip-path: var(--shape-row);
  }
  .res-art.round {
    clip-path: var(--shape-circle);
  }
  .res-meta {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
  }
  .res-title {
    font-weight: 700;
    font-size: 14px;
  }
  .res-sub {
    font-size: 12.5px;
  }
  .res-pick {
    color: var(--on-surface-variant);
    display: grid;
    place-items: center;
  }
  .res-row:hover .res-pick {
    color: var(--primary);
  }
  .foot {
    display: flex;
    justify-content: flex-end;
    padding-top: 4px;
  }
</style>
