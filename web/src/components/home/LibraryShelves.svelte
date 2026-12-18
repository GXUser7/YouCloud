<script lang="ts">
  // Everything of the listener's own on this service («Любимое» + all user playlists) as one clean
  // regular Shelf of standard SetCards matching the rest of the page, followed by «Твои артисты».
  import { set } from '../../lib/catalog'
  import { tracksCount } from '../../lib/format'
  import { tr } from '../../lib/i18n.svelte'
  import type { Library } from '../../lib/live'
  import { likedTracks } from '../../lib/state.svelte'
  import ArtistCard from '../ArtistCard.svelte'
  import SetCard from '../SetCard.svelte'
  import Shelf from '../Shelf.svelte'

  let { lib }: { lib: Library | null } = $props()

  const liked = $derived(lib ? set(lib.liked) : null)
  const likedCount = $derived(liked ? likedTracks(liked.tracks).length : 0)
  const hasLibrary = $derived(Boolean(liked || lib?.playlists.length))
</script>

{#if lib && hasLibrary}
  <Shelf title={tr('Твоя медиатека')}>
    {#if liked}
      <SetCard id={liked.id} size={184} subtitle={tracksCount(likedCount)} />
    {/if}
    {#each lib.playlists as id (id)}
      <SetCard {id} size={184} />
    {/each}
  </Shelf>
{/if}
{#if lib?.artists.length}
  <Shelf title={tr('Твои артисты')}>
    {#each lib.artists as id (id)}<ArtistCard {id} size={150} />{/each}
  </Shelf>
{/if}
