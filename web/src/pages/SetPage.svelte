<script lang="ts">
  import { tick } from 'svelte'
  import { tr } from '../lib/i18n.svelte'
  import { artistNames, serviceName, sets, track, type TrackSet } from '../lib/catalog'
  import { openShareDialog, sharePayloadFromSet } from '../lib/chat.svelte'
  import { totalMinutes, tracksCount } from '../lib/format'
  import { getCachedSet } from '../lib/pageCache'
  import { portal } from '../lib/portal'
  import * as live from '../lib/live'
  import { setShowcase, showcaseFromSet, social, socialMessage } from '../lib/social.svelte'
  import { app, go, likedContext, player, shuffledTracks, playQueue, playSet, toggle } from '../lib/state.svelte'
  import { reason, toast } from '../lib/toast.svelte'
  import Cover from '../components/Cover.svelte'
  import Icon from '../components/Icon.svelte'
  import LikedArt from '../components/LikedArt.svelte'
  import Loading from '../components/Loading.svelte'
  import PlaybackActions from '../components/PlaybackActions.svelte'
  import Problem from '../components/Problem.svelte'
  import ServiceGlyph from '../components/ServiceGlyph.svelte'
  import TrackRow from '../components/TrackRow.svelte'

  let { id }: { id: string } = $props()

  const kindName: Record<string, string> = {
    album: tr('Альбом'),
    single: tr('Сингл'),
    playlist: tr('Плейлист'),
    mix: tr('Микс'),
    station: tr('Станция'),
    genre: tr('Чарт'),
    liked: tr('Плейлист'),
    personal: tr('Собрано для тебя'),
  }

  let data = $derived(live.loadSet(id))
  const cached = $derived(getCachedSet(id)?.set ?? null)
  // What the card that led here already knew, shown while the tracks load.
  const known = $derived(cached ?? sets.get(id))

  let filterText = $state('')
  let menuOpen = $state(false)
  let menuBtn = $state<HTMLButtonElement>()
  let menuEl = $state<HTMLDivElement>()
  let menuAt = $state({ top: 0, left: 0, ready: false })

  $effect(() => {
    void id
    filterText = ''
    menuOpen = false
  })

  function closeSetMenu(focus = false) {
    menuOpen = false
    if (focus) menuBtn?.focus()
  }

  async function toggleSetMenu(e: MouseEvent) {
    e.stopPropagation()
    if (menuOpen) return closeSetMenu()
    menuAt = { top: 0, left: 0, ready: false }
    menuOpen = true
    await tick()
    if (!menuEl || !menuOpen || !menuBtn) return
    const r = menuBtn.getBoundingClientRect()
    const m = menuEl.getBoundingClientRect()
    const below = r.bottom + 8
    const top = below + m.height <= innerHeight - 12 ? below : r.top - m.height - 8
    menuAt = {
      top: Math.max(12, Math.min(top, innerHeight - m.height - 12)),
      left: Math.max(12, Math.min(r.right - m.width, innerWidth - m.width - 12)),
      ready: true,
    }
    await tick()
    menuEl.querySelector<HTMLElement>('[role="menuitem"]')?.focus({ preventScroll: true })
  }

  async function copySetLink(link: string) {
    try {
      await navigator.clipboard.writeText(link)
      toast(tr('Ссылка скопирована'))
    } catch {
      toast(tr('Не получилось скопировать ссылку'))
    }
  }

  async function pinFavAlbum(s: TrackSet) {
    try {
      await setShowcase('fav_album', showcaseFromSet(s))
      toast(tr('Альбом добавлен в витрину профиля'))
    } catch (e) {
      toast(socialMessage(e))
    }
  }

  function filterTracks(ids: string[]) {
    const q = filterText.trim().toLowerCase()
    if (!q) return ids
    return ids.filter((tid) => {
      const t = track(tid)
      return t.title.toLowerCase().includes(q) || artistNames(t).toLowerCase().includes(q)
    })
  }

  const isCountOnlySubtitle = (sub: string | undefined) => !!sub && /^\d+\s+(?:трек|track)/i.test(sub.trim())
</script>

{#await data}
  {#if cached}
    {@const shown = cached.kind === 'liked' && !app.showLiveInLiked ? cached.tracks.filter((tid) => !track(tid).live) : cached.tracks}
    {@const filtered = filterTracks(shown)}
    {@const contextId = cached.kind === 'liked' ? likedContext(cached.id) : cached.id}
    {@render head(cached, shown)}
    {@render listBox(filtered, shown, cached, contextId)}
  {:else}
    {#if known}
      {@render head(known, null)}
    {/if}
    <Loading text={tr('Загружаю треки…')} tall={!known} />
  {/if}
{:then s}
  {@const shown = s.kind === 'liked' && !app.showLiveInLiked ? s.tracks.filter((tid) => !track(tid).live) : s.tracks}
  {@const filtered = filterTracks(shown)}
  {@const contextId = s.kind === 'liked' ? likedContext(s.id) : s.id}
  {@render head(s, shown)}
  {@render listBox(filtered, shown, s, contextId)}
{:catch e}
  <Problem message={reason(e)} onretry={() => (data = live.loadSet(id))} />
{/await}

{#snippet head(s: import('../lib/catalog').TrackSet, ids: string[] | null)}
  {@const contextId = s.kind === 'liked' ? likedContext(s.id) : s.id}
  {@const duration = ids ? ids.reduce((sum, tid) => sum + track(tid).duration, 0) : 0}
  {@const showSub = !!s.subtitle && (!ids || !isCountOnlySubtitle(s.subtitle))}
  {@const shareable = sharePayloadFromSet(s)}
  {@const canPinAlbum = !!social.me && (s.kind === 'album' || s.kind === 'single')}

  <section class="hero glass rise">
    <div class="ambient" aria-hidden="true">
      {#if s.kind === 'liked' && !s.cover}
        <LikedArt ids={ids ?? s.tracks} seed={s.id} color={s.color} />
      {:else}
        <Cover seed={s.id} color={s.color} src={s.cover} kind={s.kind} />
      {/if}
    </div>
    <div class="art" class:station={s.kind === 'station'}>
      {#if s.kind === 'liked' && !s.cover}
        <LikedArt ids={ids ?? s.tracks} seed={s.id} color={s.color} />
      {:else}
        <Cover seed={s.id} color={s.color} src={s.cover} kind={s.kind} label={s.label} title={s.kind === 'genre' || s.kind === 'personal' ? s.title : ''} grain />
      {/if}
    </div>
    <div class="info">
      <span class="overline kind"><ServiceGlyph service={s.service} size={16} />{kindName[s.kind]}{s.year ? ` · ${s.year}` : ''} · {serviceName(s.service)}</span>
      <h1 class="display">{s.title}</h1>
      <div class="by">
        {#if s.artist}
          <button class="chip" onclick={() => go('artist/' + s.artist!.id)}>{s.artist.name}</button>
        {:else if showSub}
          <span class="muted sub">{s.subtitle}</span>
        {/if}
      </div>
      {#if ids}
        <p class="muted meta">{tracksCount(ids.length)}{duration ? ` · ${totalMinutes(duration)}` : ''}</p>
      {/if}
      <div class="bar">
        <PlaybackActions
          playing={player.contextId === contextId && player.playing}
          disabled={ids !== null && !ids.length}
          onplay={() => (player.contextId === contextId ? toggle() : ids ? playQueue(ids, 0, s.title, contextId) : playSet(s.id))}
          onshuffle={() => (ids ? playQueue(shuffledTracks(ids), 0, s.title, contextId) : playSet(s.id, true))}
        />
        {#if shareable || canPinAlbum || s.link}
          <button
            class="icon-btn glassy more-set"
            bind:this={menuBtn}
            onclick={toggleSetMenu}
            aria-label={tr('Ещё')}
            aria-haspopup="menu"
            aria-expanded={menuOpen}
          >
            <Icon name="more_horiz" size={24} />
          </button>
          {#if menuOpen}
            <button use:portal class="menu-scrim" aria-label={tr('Закрыть меню')} onclick={() => closeSetMenu()}></button>
            <div
              use:portal
              bind:this={menuEl}
              class="set-menu glass-overlay glass-overlay-menu"
              style:top="{menuAt.top}px"
              style:left="{menuAt.left}px"
              style:visibility={menuAt.ready ? 'visible' : 'hidden'}
              role="menu"
              aria-label={s.title}
            >
              <div class="seg-list compact">
                {#if shareable}
                  <button
                    class="seg-item menu-btn"
                    role="menuitem"
                    onclick={() => {
                      closeSetMenu()
                      openShareDialog(shareable)
                    }}
                  >
                    <Icon name="send" size={20} /><span>{tr('Отправить другу')}</span>
                  </button>
                {/if}
                {#if canPinAlbum}
                  <button
                    class="seg-item menu-btn"
                    role="menuitem"
                    onclick={() => {
                      closeSetMenu()
                      void pinFavAlbum(s)
                    }}
                  >
                    <Icon name="star" size={20} /><span>{tr('В витрину: любимый альбом')}</span>
                  </button>
                {/if}
                {#if s.link}
                  <button
                    class="seg-item menu-btn"
                    role="menuitem"
                    onclick={() => {
                      closeSetMenu()
                      void copySetLink(s.link!)
                    }}
                  >
                    <Icon name="link" size={20} /><span>{tr('Скопировать ссылку')}</span>
                  </button>
                  <a class="seg-item menu-btn" role="menuitem" href={s.link} target="_blank" rel="noreferrer" onclick={() => closeSetMenu()}>
                    <Icon name="open_in_new" size={20} /><span>{tr('Открыть в %s', serviceName(s.service))}</span>
                  </a>
                {/if}
              </div>
            </div>
          {/if}
        {/if}
      </div>
    </div>
  </section>
{/snippet}

{#snippet listBox(filtered: string[], all: string[], s: import('../lib/catalog').TrackSet, contextId: string)}
  {#if all.length >= 12}
    <div class="filter-bar rise">
      <label class="tonal-field glass filter-input">
        <Icon name="search" size={20} />
        <input bind:value={filterText} placeholder={tr('Фильтр по трекам')} spellcheck="false" />
        {#if filterText}
          <button class="icon-btn s" onclick={() => (filterText = '')} aria-label={tr('Очистить')}>
            <Icon name="close" size={18} />
          </button>
        {/if}
      </label>
    </div>
  {/if}
  <section class="list track-list glass rise">
    {#each filtered as tid, i (tid + ':' + i)}
      <TrackRow id={tid} list={filtered} context={s.title} contextId={contextId} number={i + 1} showAlbum={s.kind !== 'album' && s.kind !== 'single'} />
    {:else}
      <p class="muted empty">{filterText.trim() ? tr('Ничего не нашлось по фильтру') : tr('Здесь пока пусто.')}</p>
    {/each}
  </section>
{/snippet}

<style>
  .hero {
    position: relative;
    isolation: isolate;
    overflow: clip;
    display: flex;
    align-items: flex-end;
    gap: 28px;
    padding: var(--pad);
    margin: 8px 0 24px;
    border-radius: var(--r-2xl);
  }
  .ambient {
    position: absolute;
    inset: -40px;
    z-index: -1;
    opacity: 0.26;
    filter: blur(66px) saturate(1.2);
    pointer-events: none;
  }
  .art {
    width: clamp(180px, 18vw, 250px);
    aspect-ratio: 1;
    border-radius: var(--r-xl);
    overflow: hidden;
    flex: none;
    box-shadow: var(--shadow);
  }
  .art.station {
    border-radius: 0;
    box-shadow: none;
    clip-path: var(--shape-cookie12);
    filter: drop-shadow(0 18px 28px color-mix(in oklab, #000 40%, transparent));
  }
  .info {
    flex: 1;
    min-width: 0;
  }
  .kind {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
  }
  h1 {
    font-size: clamp(32px, 4.2vw, 60px);
    margin: 10px 0 12px;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    overflow-wrap: anywhere;
  }
  .by {
    min-width: 0;
  }
  .sub {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    max-width: 70ch;
  }
  .meta {
    margin-top: 10px;
    font-size: 14px;
    font-variant-numeric: tabular-nums;
  }
  .bar {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
    margin-top: 20px;
  }
  .more-set {
    --s: 60px;
  }
  .menu-scrim {
    position: fixed;
    inset: 0;
    z-index: 99;
  }
  .set-menu {
    position: fixed;
    z-index: 100;
    min-width: 240px;
    max-width: min(300px, calc(100vw - 24px));
    padding: 8px;
    border-radius: var(--r-2xl);
  }
  .menu-btn {
    display: flex;
    align-items: center;
    gap: 12px;
    min-height: 44px;
    padding: 10px 12px;
    background: color-mix(in oklab, var(--on-surface) 5%, transparent);
    font-size: 14px;
    font-weight: 600;
    text-align: left;
    transition: background-color 150ms var(--ease-emph);
  }
  .menu-btn:hover,
  .menu-btn:focus-visible {
    background: var(--state-hover);
  }
  .filter-bar {
    display: flex;
    justify-content: flex-end;
    margin-bottom: 14px;
  }
  .filter-input {
    width: min(100%, 300px);
    height: 48px;
  }
  .empty {
    padding: 20px 16px;
  }
  @container page (max-width: 680px) {
    .hero {
      flex-direction: column;
      align-items: flex-start;
      gap: 18px;
    }
    .art {
      width: min(60cqw, 230px);
    }
    .info {
      width: 100%;
    }
    h1 {
      font-size: clamp(28px, 8cqw, 44px);
    }
    .filter-input {
      width: 100%;
    }
  }
</style>
