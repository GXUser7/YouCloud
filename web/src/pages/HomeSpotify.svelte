<script lang="ts">
  // Spotify home: Pathfinder shelves, optional spotlight lead, "Любимое" & playlists quick
  // strip (`sp:likes` + user library), and inline track rows on the shared page grid.
  import { tr } from '../lib/i18n.svelte'
  import { leading, useHome } from '../lib/home.svelte'
  import { playQueue } from '../lib/state.svelte'
  import { reason } from '../lib/toast.svelte'
  import HomeHeader from '../components/home/HomeHeader.svelte'
  import Spotlight from '../components/home/Spotlight.svelte'
  import QuickRow from '../components/home/QuickRow.svelte'
  import LibraryShelves from '../components/home/LibraryShelves.svelte'
  import Icon from '../components/Icon.svelte'
  import Shelf from '../components/Shelf.svelte'
  import SetCard from '../components/SetCard.svelte'
  import TrackRow from '../components/TrackRow.svelte'
  import Loading from '../components/Loading.svelte'
  import Problem from '../components/Problem.svelte'

  const home = useHome('sp')
  const lead = $derived(leading(home.sections))
  const rest = $derived(home.sections.filter((s) => s !== lead))
</script>

<HomeHeader service="sp" />

{#if (home.status === 'checking' || home.status === 'loading') && !home.sections.length}
  <Loading text={tr('Загружаем Spotify…')} />
{:else if home.status === 'error' && !home.sections.length}
  <Problem message={reason(home.error)} onretry={home.retry} />
{:else}
  {#if lead}
    <Spotlight lead={lead.sets} title={lead.title} />
  {/if}

  <QuickRow service="sp" lib={home.lib} signedIn={home.signedIn} />

  <LibraryShelves lib={home.lib} />

  {#each rest as sec, i (sec.title)}
    {#if sec.tracks?.length}
      <section class="section rise">
        <div class="section-head">
          <h2>{sec.title}</h2>
          <button class="btn text small" onclick={() => sec.tracks && playQueue(sec.tracks, 0, sec.title, 'sp-home-' + i)}>
            <Icon name="play_arrow" fill size={20} />{tr('Слушать все')}
          </button>
        </div>
        <div class="picks-box glass">
          <div class="grid">
            {#each sec.tracks.slice(0, 12) as id (id)}
              <TrackRow {id} list={sec.tracks} context={sec.title} contextId={'sp-home-' + i} compact />
            {/each}
          </div>
        </div>
      </section>
    {:else if sec.sets.length}
      <Shelf title={sec.title}>
        {#each sec.sets as id (id)}
          <SetCard {id} size={184} />
        {/each}
      </Shelf>
    {/if}
  {/each}
{/if}

<style>
  .picks-box {
    border-radius: var(--r-2xl);
    padding: 8px;
  }
  .grid {
    display: grid;
    grid-template-columns: repeat(var(--picks), minmax(0, 1fr));
    gap: 2px var(--gap);
  }
</style>
