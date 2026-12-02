<script lang="ts">
  // «Любимое» of the YouCloud account: every track liked in the app — and so downloaded on the
  // phone — or here, from all four services, the latest first; the same list the app shows,
  // without the files that only the phone has.
  import { tr } from '../lib/i18n.svelte'
  import { artistNames, SERVICES, track, type Service } from '../lib/catalog'
  import { favorites, retry } from '../lib/favorites.svelte'
  import { totalMinutes, tracksCount } from '../lib/format'
  import { shapePath } from '../lib/shapes'
  import { social } from '../lib/social.svelte'
  import { app, player, playQueue, toggle } from '../lib/state.svelte'
  import AccountForm from '../components/AccountForm.svelte'
  import ButtonGroup from '../components/ButtonGroup.svelte'
  import Icon from '../components/Icon.svelte'
  import LikedArt from '../components/LikedArt.svelte'
  import Loading from '../components/Loading.svelte'
  import PlaybackActions from '../components/PlaybackActions.svelte'
  import Problem from '../components/Problem.svelte'
  import ServiceGlyph from '../components/ServiceGlyph.svelte'
  import TrackRow from '../components/TrackRow.svelte'

  const ID = 'yc:liked'
  const COLOR = '#d81b60'

  let only = $state<Service | null>(null)
  let filterText = $state('')

  const visibleIds = $derived(favorites.ids.filter((id) => app.showLiveInLiked || !track(id).live))
  const byService = $derived(only ? visibleIds.filter((id) => track(id).service === only) : visibleIds)
  const shown = $derived.by(() => {
    const q = filterText.trim().toLowerCase()
    if (!q) return byService
    return byService.filter((id) => {
      const t = track(id)
      return t.title.toLowerCase().includes(q) || artistNames(t).toLowerCase().includes(q)
    })
  })
  const duration = $derived(shown.reduce((sum, id) => sum + (track(id).duration || 0), 0))
  const count = (svc: Service) => visibleIds.filter((id) => track(id).service === svc).length
  const filters = $derived([
    { value: 'all' as const, label: tr('Все') },
    ...SERVICES.filter((s) => count(s.id)).map((s) => ({ value: s.id, label: s.short })),
  ])
  $effect(() => {
    if (only && count(only) === 0) only = null
  })
  // Each filter its own queue: playing the Yandex ones isn't playing them all.
  const contextId = $derived(`${ID}:${only ?? 'all'}:${app.showLiveInLiked ? 'live' : 'songs'}`)

  function shuffle() {
    const ids = [...shown]
    for (let i = ids.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1))
      ;[ids[i], ids[j]] = [ids[j], ids[i]]
    }
    playQueue(ids, 0, tr('Любимое'), contextId)
  }
</script>

<section class="hero glass rise">
  <div class="ambient" aria-hidden="true">
    <LikedArt ids={shown} seed={ID} color={COLOR} />
  </div>
  <div class="art">
    <LikedArt ids={shown} seed={ID} color={COLOR} />
  </div>
  <div class="info">
    <span class="overline">{tr('YouCloud · приложение и сайт')}</span>
    <h1 class="display">{tr('Любимое')}</h1>
    <p class="muted sub">
      {#if social.me}
        {tr('Лайкнутое в приложении — и скачанное там — и здесь: со всех устройств, где вход в @%s.', social.me.nick)}
      {:else}
        {tr('То же «Любимое», что в приложении: войди в аккаунт YouCloud.')}
      {/if}
    </p>
    {#if favorites.loaded}
      <p class="muted meta">{tracksCount(shown.length)}{duration ? ` · ${totalMinutes(duration)}` : ''}</p>
    {/if}
    {#if social.me && favorites.loaded}
      <div class="hero-actions">
        <PlaybackActions
          playing={player.contextId === contextId && player.playing}
          disabled={!shown.length}
          onplay={() => (player.contextId === contextId ? toggle() : playQueue(shown, 0, tr('Любимое'), contextId))}
          onshuffle={shuffle}
        />
      </div>
    {/if}
  </div>
</section>

{#if !social.ready}
  <Loading />
{:else if !social.me}
  <section class="signin glass rise">
    <div class="pitch">
      <div class="pitch-badge" aria-hidden="true">
        <svg viewBox="0 0 100 100"><path d={shapePath('cookie9')} /></svg>
        <span class="pitch-icon"><Icon name="favorite" fill size={32} /></span>
      </div>
      <h2 class="headline">{tr('Одно «Любимое» везде')}</h2>
      <p class="muted">
        {tr('Войди в тот же аккаунт YouCloud, что в приложении. Всё, что лайкнуто на телефоне, появится здесь, а сердечко здесь — в приложении, и оно скачает трек.')}
      </p>
    </div>
    <AccountForm />
  </section>
{:else if favorites.error && !favorites.loaded}
  <Problem message={tr('«Любимое» не загрузилось: %s', favorites.error ?? '')} onretry={() => retry().catch(() => {})} />
{:else if !favorites.loaded}
  <Loading text={tr('Загружаю «Любимое»…')} />
{:else}
  <div class="bar rise">
    <div class="filters">
      <ButtonGroup variant="category" label={tr('Сервис')} options={filters} value={only ?? 'all'} allowNone onchange={(value) => (only = value === 'all' ? null : value)}>
        {#snippet item(option)}
          {#if option.value === 'all'}{option.label}{:else}
            <ServiceGlyph service={option.value} size={19} />{option.label}<span class="n">{count(option.value)}</span>
          {/if}
        {/snippet}
      </ButtonGroup>
    </div>
    {#if visibleIds.length > 0}
      <label class="tonal-field glass filter-input">
        <Icon name="search" size={20} />
        <input bind:value={filterText} placeholder={tr('Фильтр по трекам')} spellcheck="false" />
        {#if filterText}
          <button class="icon-btn s" onclick={() => (filterText = '')} aria-label={tr('Очистить')}>
            <Icon name="close" size={18} />
          </button>
        {/if}
      </label>
    {/if}
  </div>

  <section class="list track-list glass rise">
    {#each shown as id, i (id)}
      <TrackRow {id} list={shown} context={tr('Любимое')} {contextId} number={i + 1} />
    {:else}
      <p class="muted empty">
        {filterText.trim()
          ? tr('Ничего не нашлось по фильтру')
          : tr('Пока пусто. Сердечко у трека — здесь или в приложении — добавит его сюда.')}
      </p>
    {/each}
  </section>
{/if}

<style>
  .hero {
    position: relative;
    isolation: isolate;
    overflow: clip;
    display: flex;
    align-items: flex-end;
    gap: 28px;
    padding: var(--pad);
    margin-top: 8px;
    border-radius: var(--r-2xl);
  }
  .ambient {
    position: absolute;
    inset: -40px;
    z-index: -1;
    opacity: 0.24;
    filter: blur(64px) saturate(1.2);
    pointer-events: none;
  }
  .art {
    width: clamp(168px, 18vw, 240px);
    aspect-ratio: 1;
    border-radius: var(--r-xl);
    overflow: hidden;
    flex: none;
    box-shadow: var(--shadow);
  }
  .info {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
  }
  h1 {
    font-size: clamp(32px, 4.2vw, 60px);
    margin: 8px 0 10px;
  }
  .sub {
    max-width: 68ch;
  }
  .meta {
    margin-top: 10px;
    font-size: 14px;
    font-variant-numeric: tabular-nums;
  }
  .hero-actions {
    margin-top: 20px;
  }

  .bar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 12px;
    margin: 24px 0 16px;
  }
  .filters {
    max-width: 100%;
  }
  .filter-input {
    width: min(100%, 280px);
    height: 50px;
  }
  .n {
    font-variant-numeric: tabular-nums;
    opacity: 0.72;
  }
  .empty {
    padding: 20px 16px;
  }

  .signin {
    margin-top: 24px;
    border-radius: var(--r-2xl);
    padding: var(--pad);
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(300px, 420px);
    gap: 36px;
    align-items: center;
  }
  .pitch {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 12px;
  }
  .pitch-badge {
    position: relative;
    width: 72px;
    height: 72px;
    display: grid;
    place-items: center;
  }
  .pitch-badge svg {
    width: 100%;
    height: 100%;
    fill: var(--primary-container);
    animation: spin-slow 28s linear infinite;
  }
  .pitch-icon {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    color: var(--on-primary-container);
  }
  @keyframes spin-slow {
    to {
      transform: rotate(360deg);
    }
  }
  .pitch h2 {
    font-size: clamp(24px, 2.4cqw, 30px);
  }
  .pitch p {
    max-width: 54ch;
  }

  @container page (max-width: 760px) {
    .hero {
      flex-direction: column;
      align-items: flex-start;
      gap: 18px;
    }
    .art {
      width: min(56cqw, 220px);
    }
    .signin {
      grid-template-columns: minmax(0, 1fr);
    }
  }
  @container page (max-width: 620px) {
    .filters {
      width: 100%;
    }
    .filter-input {
      width: 100%;
    }
  }
</style>
