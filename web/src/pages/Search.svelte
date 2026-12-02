<script lang="ts">
  import { tr } from '../lib/i18n.svelte'
  import { onDestroy, untrack } from 'svelte'
  import { artist, artistNames, serviceName, SERVICES, set, track, type Service } from '../lib/catalog'
  import * as live from '../lib/live'
  import { shapePath } from '../lib/shapes'
  import { app, go, playSet, playTrack, remember, setService } from '../lib/state.svelte'
  import { reason } from '../lib/toast.svelte'
  import ArtistCard from '../components/ArtistCard.svelte'
  import Cover from '../components/Cover.svelte'
  import Icon from '../components/Icon.svelte'
  import Loading from '../components/Loading.svelte'
  import LoadMoreRow from '../components/LoadMoreRow.svelte'
  import Problem from '../components/Problem.svelte'
  import ServiceGlyph from '../components/ServiceGlyph.svelte'
  import SetCard from '../components/SetCard.svelte'
  import Shelf from '../components/Shelf.svelte'
  import TrackMenu from '../components/TrackMenu.svelte'
  import TrackRow from '../components/TrackRow.svelte'

  let topTrackMenu = $state<{ openAt: (x: number, y: number) => void }>()

  let results = $state<Promise<live.SearchResult> | null>(null)
  let found = $state<live.SearchResult | null>(null)
  // Tracks show a few at first, more on «Показать ещё»; the cards are rows (Shelf) that show all
  // they have and ask for the next page as they are scrolled to their end.
  const FIRST_TRACKS = 5
  let visible = $state<Record<live.SearchSection, number>>({ tracks: FIRST_TRACKS, artists: Infinity, albums: Infinity, playlists: Infinity })
  let loadingMore = $state<Partial<Record<live.SearchSection, boolean>>>({})
  let errors = $state<Partial<Record<live.SearchSection, string>>>({})
  let generation = 0
  let searchedQuery = ''
  let searchedService = app.service
  let timer: ReturnType<typeof setTimeout>

  onDestroy(() => {
    clearTimeout(timer)
    generation++
  })

  async function more(section: live.SearchSection) {
    if (!found || loadingMore[section] || app.query.trim() !== searchedQuery || app.service !== searchedService) return
    if (visible[section] < found[section].length) {
      visible[section] = Math.min(found[section].length, visible[section] + (section === 'tracks' ? 8 : 12))
      return
    }
    const next = found.more?.[section]
    if (!next) return
    const request = generation
    const q = searchedQuery
    const svc = searchedService
    loadingMore[section] = true
    errors[section] = ''
    try {
      const page = await next()
      if (request !== generation || app.query.trim() !== q || app.service !== svc || !found) return
      found = {
        ...found,
        [section]: [...new Set([...found[section], ...page.items])],
        more: { ...found.more, [section]: page.next },
      }
      visible[section] = Math.min(found[section].length, visible[section] + (section === 'tracks' ? 8 : 12))
    } catch (e) {
      if (request === generation && app.query.trim() === q && app.service === svc) errors[section] = reason(e)
    } finally {
      if (request === generation) loadingMore[section] = false
    }
  }

  function readRecent(): string[] {
    try {
      return JSON.parse(localStorage.getItem('yc.recent') ?? '[]')
    } catch {
      return []
    }
  }
  let recent = $state<string[]>(readRecent())

  function removeRecent(q: string) {
    recent = recent.filter((x) => x !== q)
    remember('recent', recent)
  }

  function run() {
    const q = app.query.trim()
    const svc = app.service
    const request = ++generation
    searchedQuery = q
    searchedService = svc
    found = null
    visible = { tracks: FIRST_TRACKS, artists: Infinity, albums: Infinity, playlists: Infinity }
    loadingMore = {}
    errors = {}
    results = q
      ? live.search(svc, q).then((r) => {
          if (request === generation) found = r
          return r
        })
      : null
    if (q) {
      recent = [q, ...recent.filter((x) => x.toLowerCase() !== q.toLowerCase())].slice(0, 8)
      remember('recent', recent)
    }
  }

  // Asks once typing pauses, and again whenever the service changes.
  function typed() {
    clearTimeout(timer)
    timer = setTimeout(run, app.query.trim() ? 380 : 0)
  }

  // A search asked again in the service just switched to; only the switch is followed here.
  let lastService = app.service
  $effect(() => {
    const svc = app.service
    if (svc === lastService) return
    lastService = svc
    untrack(run)
  })

  // Words in the address (#/search/<words>: Masaki's palette sends them so) go into the bar.
  $effect(() => {
    const words = app.route.name === 'search' ? app.route.id : undefined
    if (words) untrack(() => (app.query = words))
  })

  // The words come from the bar above the page: asked once typing pauses.
  $effect(() => {
    void app.query
    untrack(typed)
  })

  function pickService(svc: Service) {
    setService(svc)
  }

  const kindName = { artist: tr('Артист'), track: tr('Трек'), album: tr('Альбом'), playlist: tr('Плейлист') }
</script>

{#if !results}
  <section class="search-idle glass rise">
    {#if recent.length}
      <div class="idle-head">
        <div>
          <span class="overline service-tag"><ServiceGlyph service={app.service} size={14} />{serviceName(app.service)}</span>
          <h2 class="headline">{tr('Недавние запросы')}</h2>
        </div>
        <button
          class="btn tonal small"
          onclick={() => {
            recent = []
            remember('recent', [])
          }}>{tr('Очистить')}</button
        >
      </div>
      <div class="chips">
        {#each recent as q (q)}
          <div class="recent-pill">
            <button
              class="recent-go"
              onclick={() => {
                app.query = q
                run()
              }}
            >
              <Icon name="history" size={18} /><span>{q}</span>
            </button>
            <button class="recent-del" onclick={() => removeRecent(q)} aria-label={tr('Удалить из истории')} title={tr('Удалить из истории')}>
              <Icon name="close" size={16} />
            </button>
          </div>
        {/each}
      </div>
    {:else}
      <div class="hint">
        <div class="hint-mark" aria-hidden="true">
          <svg viewBox="0 0 100 100"><path d={shapePath('softBurst')} /></svg>
          <span class="hint-icon"><Icon name="search" size={34} /></span>
        </div>
        <h2 class="headline">{tr('Поиск')}</h2>
        <p class="muted">{tr('Ищи в %s: трек, артиста или альбом. Сервис выбирается в строке поиска.', serviceName(app.service))}</p>
      </div>
    {/if}

    <div class="idle-foot">
      <div class="svc-pills" role="group" aria-label={tr('Сервис')}>
        {#each SERVICES as s (s.id)}
          {@const on = app.service === s.id}
          <button class="chip svc-chip" class:on onclick={() => pickService(s.id)}>
            <ServiceGlyph service={s.id} size={16} />{s.short}
          </button>
        {/each}
      </div>
      <span class="muted kbd-hint">{tr('Быстрая навигация Ctrl+K')}</span>
    </div>
  </section>
{:else}
  {#await results}
    <Loading text={tr('Ищу в %s…', serviceName(app.service))} />
  {:then initial}
    {@const r = found ?? initial}
    {#if !r.tracks.length && !r.artists.length && !r.albums.length && !r.playlists.length && !Object.values(r.more ?? {}).some(Boolean)}
      <Problem empty title={tr('Ничего не нашлось')} message={tr('«%s» в %s не находится. Попробуй написать иначе или поискать в другом сервисе.', app.query, serviceName(app.service))} />
    {:else}
      <section class="results rise" class:without-best={!r.best}>
        {#if r.best}
          {@const b = r.best}
          <div class="top-result">
            <div class="section-head"><h2>{tr('Лучший результат')}</h2></div>
            {#if b.type === 'artist'}
              {@const a = artist(b.id)}
              <div class="top-card glass">
                <div class="top-ambient" aria-hidden="true"><Cover seed={'artist-' + a.id} color={a.color} src={a.image} kind="artist" /></div>
                <button class="top-main" onclick={() => go('artist/' + a.id)}>
                  <span class="top-lift">
                    <span class="top-pic round"><Cover seed={'artist-' + a.id} color={a.color} src={a.image} kind="artist" /></span>
                  </span>
                  <span class="top-name display">{a.name}</span>
                  <span class="top-badges">
                    <span class="chip">{kindName.artist}</span>
                    {#if a.followers}<span class="muted top-sub">{a.followers}</span>{/if}
                  </span>
                </button>
              </div>
            {:else if b.type === 'track'}
              {@const t = track(b.id)}
              <div
                class="top-card glass"
                role="group"
                aria-label={t.title}
                oncontextmenu={(e) => {
                  e.preventDefault()
                  topTrackMenu?.openAt(e.clientX, e.clientY)
                }}
              >
                <div class="top-ambient" aria-hidden="true"><Cover seed={t.id} color={t.color} src={t.cover} /></div>
                <button class="top-main" onclick={() => playTrack(t.id, r.tracks.includes(t.id) ? r.tracks : [t.id], tr('Поиск'))}>
                  <span class="top-lift">
                    <span class="top-pic"><Cover seed={t.id} color={t.color} src={t.cover} /></span>
                  </span>
                  <span class="top-name display">{t.title}</span>
                  <span class="top-badges">
                    <span class="chip">{kindName.track}</span>
                    <span class="muted top-sub">{artistNames(t)}</span>
                  </span>
                </button>
                <span class="top-menu"><TrackMenu bind:this={topTrackMenu} id={t.id} /></span>
                <button class="top-play" onclick={() => playTrack(t.id, r.tracks.includes(t.id) ? r.tracks : [t.id], tr('Поиск'))} aria-label={tr('Играть %s', t.title)}>
                  <Icon name="play_arrow" fill size={30} />
                </button>
              </div>
            {:else}
              {@const s = set(b.id)}
              <div class="top-card glass">
                <div class="top-ambient" aria-hidden="true"><Cover seed={s.id} color={s.color} src={s.cover} kind={s.kind} /></div>
                <button class="top-main" onclick={() => go('set/' + s.id)}>
                  <span class="top-lift">
                    <span class="top-pic"><Cover seed={s.id} color={s.color} src={s.cover} kind={s.kind} /></span>
                  </span>
                  <span class="top-name display">{s.title}</span>
                  <span class="top-badges">
                    <span class="chip">{kindName[b.type]}</span>
                    {#if s.subtitle}<span class="muted top-sub">{s.subtitle}</span>{/if}
                  </span>
                </button>
                <button class="top-play" onclick={() => playSet(s.id)} aria-label={tr('Играть %s', s.title)}>
                  <Icon name="play_arrow" fill size={30} />
                </button>
              </div>
            {/if}
          </div>
        {/if}
        {#if r.tracks.length || r.more?.tracks}
          <div class="top-tracks">
            <div class="section-head"><h2>{tr('Треки')}</h2></div>
            <div class="result-group glass track-list">
              {#each r.tracks.slice(0, visible.tracks) as id (id)}
                <TrackRow {id} list={r.tracks} context={tr('Поиск: %s', app.query)} contextId={'search:' + app.query} />
              {/each}
              {@render moreRow('tracks', r)}
            </div>
          </div>
        {/if}
      </section>

      {#if r.artists.length}
        <Shelf title={tr('Артисты')} more={r.more?.artists ? () => more('artists') : undefined} loading={loadingMore.artists} error={errors.artists}>
          {#each r.artists as id (id)}<ArtistCard {id} />{/each}
        </Shelf>
      {/if}
      {#if r.albums.length}
        <Shelf title={tr('Альбомы')} more={r.more?.albums ? () => more('albums') : undefined} loading={loadingMore.albums} error={errors.albums}>
          {#each r.albums as id (id)}
            {@const s = set(id)}
            <SetCard {id} subtitle="{s.kind === 'single' ? tr('Сингл') : tr('Альбом')}{s.year ? ` · ${s.year}` : ''} · {s.subtitle}" />
          {/each}
        </Shelf>
      {/if}
      {#if r.playlists.length}
        <Shelf title={tr('Плейлисты')} more={r.more?.playlists ? () => more('playlists') : undefined} loading={loadingMore.playlists} error={errors.playlists}>
          {#each r.playlists as id (id)}<SetCard {id} />{/each}
        </Shelf>
      {/if}
    {/if}
  {:catch e}
    <Problem message={reason(e)} onretry={run} />
  {/await}
{/if}

{#snippet moreRow(section: live.SearchSection, r: live.SearchResult)}
  {#if visible[section] < r[section].length || r.more?.[section]}
    <LoadMoreRow loading={loadingMore[section]} error={errors[section]} onclick={() => more(section)} />
  {/if}
{/snippet}

<style>
  .search-idle {
    margin-top: 12px;
    padding: var(--pad);
    border-radius: var(--r-2xl);
    display: flex;
    flex-direction: column;
    gap: 20px;
  }
  .idle-head {
    display: flex;
    align-items: flex-end;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 12px;
  }
  .service-tag {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    margin-bottom: 6px;
  }
  .idle-head h2 {
    font-size: 24px;
  }
  .chips {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }
  .recent-pill {
    display: inline-flex;
    align-items: center;
    height: 38px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 9%, transparent);
    overflow: hidden;
    transition: background-color 180ms var(--ease-emph);
  }
  .recent-pill:hover {
    background: color-mix(in oklab, var(--on-surface) 14%, transparent);
  }
  .recent-go {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    height: 100%;
    padding: 0 8px 0 14px;
    font-weight: 600;
    font-size: 14px;
  }
  .recent-del {
    width: 32px;
    height: 100%;
    display: grid;
    place-items: center;
    color: var(--on-surface-variant);
  }
  .recent-del:hover {
    color: var(--on-surface);
  }

  .hint {
    padding: 20px 0 6px;
    max-width: 460px;
    margin: 0 auto;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 10px;
    text-align: center;
  }
  .hint h2 {
    font-size: 26px;
    margin-top: 6px;
  }
  .hint p {
    font-size: 15px;
    text-wrap: balance;
  }
  .hint-mark {
    position: relative;
    width: 88px;
    height: 88px;
    display: grid;
    place-items: center;
  }
  .hint-mark svg {
    width: 100%;
    height: 100%;
    fill: var(--secondary-container);
    animation: spin-slow 24s linear infinite;
  }
  .hint-icon {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    color: var(--on-secondary-container);
  }
  @keyframes spin-slow {
    to {
      transform: rotate(360deg);
    }
  }

  .idle-foot {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 12px;
    padding-top: 14px;
    border-top: 1px solid var(--glass-line);
  }
  .svc-pills {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .svc-chip.on {
    background: var(--primary);
    color: var(--on-primary);
  }
  .kbd-hint {
    font-size: 12.5px;
  }

  /* On the page grid (app.css): the best result two cards wide, the tracks over the rest; both
     columns as tall as each other, so neither ends in a gap beside the other. */
  .results {
    margin-top: 8px;
    display: grid;
    grid-template-columns: calc(var(--card) * 2 + var(--gap)) minmax(0, 1fr);
    gap: var(--gap);
    align-items: stretch;
  }
  .top-result,
  .top-tracks {
    min-width: 0;
    display: flex;
    flex-direction: column;
  }
  .top-tracks .result-group {
    flex: 1;
  }
  .results.without-best {
    grid-template-columns: minmax(0, 1fr);
  }
  .top-card {
    position: relative;
    isolation: isolate;
    overflow: hidden;
    flex: 1;
    border-radius: var(--r-2xl);
    display: flex;
    transition: background-color 200ms var(--ease-emph);
  }
  .top-card:hover {
    background: var(--glass-strong);
  }
  .top-ambient {
    position: absolute;
    inset: -36px;
    z-index: -1;
    opacity: 0.18;
    filter: blur(56px) saturate(1.2);
    pointer-events: none;
  }
  .top-main {
    width: 100%;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 12px;
    padding: var(--pad);
    text-align: left;
  }
  .top-lift {
    width: min(192px, 56%);
    filter: drop-shadow(0 18px 24px color-mix(in oklab, #000 36%, transparent));
    margin-bottom: 4px;
    transition: transform var(--d-spatial) var(--spring);
  }
  .top-card:hover .top-lift {
    transform: translateY(-4px);
  }
  .top-pic {
    display: block;
    width: 100%;
    aspect-ratio: 1;
    overflow: hidden;
    clip-path: var(--shape-row);
    transition: clip-path var(--d-slow) var(--spring);
  }
  .top-card:hover .top-pic {
    clip-path: var(--shape-cookie9);
  }
  .top-pic.round {
    clip-path: var(--shape-circle);
  }
  .top-card:hover .top-pic.round {
    clip-path: var(--shape-sunny);
  }
  .top-name {
    font-size: clamp(24px, 2.6cqw, 32px);
    max-width: 100%;
    overflow-wrap: anywhere;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }
  .top-badges {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px 10px;
    padding-right: 68px;
  }
  .top-sub {
    font-size: 14px;
  }
  .top-menu {
    position: absolute;
    top: 16px;
    right: 16px;
    z-index: 2;
  }
  .top-play {
    position: absolute;
    right: 20px;
    bottom: 20px;
    width: 58px;
    height: 58px;
    border-radius: var(--r-l);
    display: grid;
    place-items: center;
    background: var(--primary);
    color: var(--on-primary);
    box-shadow: var(--shadow);
    opacity: 0;
    transform: translateY(10px) scale(0.75);
    transition: opacity 200ms var(--ease-emph), transform var(--d-spatial) var(--spring-fast);
  }
  .top-card:hover .top-play,
  .top-card:focus-within .top-play {
    opacity: 1;
    transform: none;
  }
  .top-play:active {
    border-radius: 50%;
    transform: scale(0.92);
  }
  @media (hover: none) {
    .top-play {
      opacity: 1;
      transform: none;
    }
  }
  @container page (max-width: 860px) {
    .results {
      grid-template-columns: minmax(0, 1fr);
    }
  }
</style>
