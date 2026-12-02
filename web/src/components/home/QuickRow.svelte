<script lang="ts">
  // What of the listener's own is one click away on a service's home: «Любимое» and their
  // playlists arranged inside one unified M3E frosted deck with concentric 18px tonal cards,
  // padded polygon covers (so artwork never crashes into card corners) and an always-balanced
  // play circle. Signed out, a cohesive compact sign-in banner replaces raw tiles.
  import { tr } from '../../lib/i18n.svelte'
  import { serviceName, set, type Service } from '../../lib/catalog'
  import { plural, tracksCount } from '../../lib/format'
  import type { Library } from '../../lib/live'
  import { QUICK_PLAYLISTS } from '../../lib/home.svelte'
  import { clipPolygon } from '../../lib/shapes'
  import { go, likedContext, likedTracks, player, playQueue, playSet, toggle } from '../../lib/state.svelte'
  import Cover from '../Cover.svelte'
  import EqBars from '../EqBars.svelte'
  import Icon from '../Icon.svelte'
  import LikedArt from '../LikedArt.svelte'

  let { service, lib, signedIn }: { service: Service; lib: Library | null; signedIn: boolean } = $props()

  const liked = $derived(lib ? set(lib.liked) : null)
  const likedIds = $derived(liked ? likedTracks(liked.tracks) : [])
  const likedCtx = $derived(liked ? likedContext(liked.id) : '')
  const playlists = $derived(lib?.playlists.slice(0, QUICK_PLAYLISTS) ?? [])
  const tileCount = $derived((liked ? 1 : 0) + playlists.length)

  const PICKED_SHAPE = clipPolygon('cookie9')

  const isPlaying = (ctx: string) => player.contextId === ctx && player.playing
  function playLiked() {
    if (!liked) return
    if (player.contextId === likedCtx) toggle()
    else playQueue(likedIds, 0, liked.title, likedCtx)
  }
  function play(id: string) {
    if (player.contextId === id) toggle()
    else playSet(id)
  }
</script>

<section class="quick-deck glass rise" style:--shape-picked={PICKED_SHAPE} aria-label={tr('Твоя медиатека')}>
  {#if liked}
    <div class="deck-head">
      <span class="deck-label"><Icon name="library_music" size={16} />{tr('Твоя медиатека')}</span>
      <span class="deck-count">{plural(tileCount, 'подборка', 'подборки', 'подборок')}</span>
    </div>

    <div class="tiles">
      <div class="tile liked" class:now={player.contextId === likedCtx}>
        <button type="button" class="open" onclick={() => go('set/' + liked.id)}>
          <span class="art liked-art"><LikedArt ids={likedIds} seed={liked.id} color={liked.color} /></span>
          <span class="text">
            <span class="title ellipsis">{tr('Любимое')}</span>
            <span class="sub ellipsis">{tracksCount(likedIds.length)}</span>
          </span>
        </button>
        <button
          type="button"
          class="go"
          class:playing={isPlaying(likedCtx)}
          onclick={playLiked}
          aria-label={tr('Играть любимое')}
        >
          {#if isPlaying(likedCtx)}
            <EqBars size={15} />
          {:else}
            <Icon name="play_arrow" fill size={19} />
          {/if}
        </button>
      </div>

      {#each playlists as id (id)}
        {@const s = set(id)}
        {@const active = player.contextId === id}
        {@const activePlaying = isPlaying(id)}
        <div class="tile" class:now={active}>
          <button type="button" class="open" onclick={() => go('set/' + id)}>
            <span class="art"><Cover seed={s.id} color={s.color} src={s.cover} kind={s.kind} label={s.label} /></span>
            <span class="text">
              <span class="title ellipsis">{s.title}</span>
              {#if s.subtitle}<span class="sub ellipsis">{s.subtitle}</span>{/if}
            </span>
          </button>
          <button
            type="button"
            class="go"
            class:playing={activePlaying}
            onclick={() => play(id)}
            aria-label={tr('Играть %s', s.title)}
          >
            {#if activePlaying}
              <EqBars size={15} />
            {:else}
              <Icon name="play_arrow" fill size={19} />
            {/if}
          </button>
        </div>
      {/each}
    </div>
  {:else}
    <div class="guest-row">
      <div class="guest-art"><LikedArt seed="liked-{service}" color="#d81b60" /></div>
      <div class="guest-text">
        <span class="guest-title">{tr('Твои лайки и плейлисты')}</span>
        <span class="muted guest-sub">
          {signedIn ? tr('Загружаю…') : tr('Войди в %s, чтобы видеть свои лайки и плейлисты', serviceName(service))}
        </span>
      </div>
      {#if !signedIn}
        <button type="button" class="btn tonal sign" onclick={() => go('settings')}>
          <Icon name="login" size={18} />{tr('Войти')}
        </button>
      {/if}
    </div>
  {/if}
</section>

<style>
  .quick-deck {
    margin-top: var(--gap);
    border-radius: var(--r-2xl);
    padding: 14px 16px 16px;
    display: flex;
    flex-direction: column;
    gap: 12px;
  }
  .deck-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 0 4px;
  }
  .deck-label {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    font-size: 12px;
    font-weight: 800;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--on-surface-variant);
  }
  .deck-count {
    font-size: 12px;
    font-weight: 700;
    color: var(--on-surface-variant);
    padding: 3px 10px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 7%, transparent);
    font-variant-numeric: tabular-nums;
  }

  .tiles {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 10px;
  }
  .tile {
    position: relative;
    height: 68px;
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 8px 10px 8px 8px;
    border-radius: 18px;
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    transition: background-color 220ms var(--ease-emph), transform var(--d-fast) var(--spring-fast);
  }
  .tile.liked {
    background: color-mix(in oklab, var(--primary) 13%, color-mix(in oklab, var(--on-surface) 4%, transparent));
  }
  .tile:hover {
    background: color-mix(in oklab, var(--on-surface) 11%, transparent);
  }
  .tile.liked:hover {
    background: color-mix(in oklab, var(--primary) 19%, color-mix(in oklab, var(--on-surface) 5%, transparent));
  }
  .tile.now {
    background: color-mix(in oklab, var(--primary) 18%, color-mix(in oklab, var(--on-surface) 4%, transparent));
  }
  .tile:active {
    transform: scale(0.985);
  }

  .open {
    flex: 1;
    min-width: 0;
    height: 100%;
    display: flex;
    align-items: center;
    gap: 11px;
    text-align: left;
  }
  .art {
    width: 52px;
    height: 52px;
    flex: none;
    overflow: hidden;
    clip-path: var(--shape-row);
    transition: clip-path var(--d-slow) var(--spring), transform var(--d-slow) var(--spring);
  }
  .art.liked-art,
  .tile:hover .art,
  .tile.now .art {
    clip-path: var(--shape-picked);
  }
  .tile:hover .art {
    transform: scale(1.04);
  }
  .text {
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 2px;
  }
  .title {
    font-weight: 700;
    font-size: 14px;
    color: var(--on-surface);
  }
  .now .title {
    color: var(--primary);
  }
  .sub {
    font-size: 12.5px;
    color: var(--on-surface-variant);
  }

  /* Play affordance sits cleanly inside the card's right margin at rest and springs to accent on hover/play. */
  .go {
    width: 36px;
    height: 36px;
    flex: none;
    display: grid;
    place-items: center;
    border-radius: 50%;
    background: color-mix(in oklab, var(--on-surface) 9%, transparent);
    color: var(--on-surface-variant);
    transition:
      background-color 200ms var(--ease-emph),
      color 200ms var(--ease-emph),
      transform var(--d-fast) var(--spring-fast);
  }
  .tile:hover .go,
  .go:focus-visible,
  .tile.now .go,
  .go.playing {
    background: var(--primary);
    color: var(--on-primary);
  }
  .go:hover {
    transform: scale(1.08);
  }
  .go:active {
    transform: scale(0.92);
  }

  /* Signed-out banner */
  .guest-row {
    display: flex;
    align-items: center;
    gap: 14px;
    padding: 4px;
  }
  .guest-art {
    width: 56px;
    height: 56px;
    flex: none;
    overflow: hidden;
    clip-path: var(--shape-picked);
  }
  .guest-text {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 2px;
  }
  .guest-title {
    font-weight: 700;
    font-size: 16px;
  }
  .guest-sub {
    font-size: 13.5px;
  }
  .sign {
    flex: none;
  }

  @container page (max-width: 1120px) {
    .tiles {
      grid-template-columns: repeat(3, minmax(0, 1fr));
    }
  }
  @container page (max-width: 780px) {
    .tiles {
      grid-template-columns: repeat(2, minmax(0, 1fr));
    }
  }
  @container page (max-width: 520px) {
    .quick-deck {
      padding: 12px;
    }
    .tiles {
      grid-template-columns: minmax(0, 1fr);
    }
    .guest-row {
      flex-wrap: wrap;
    }
    .sign {
      width: 100%;
      justify-content: center;
    }
  }
</style>
