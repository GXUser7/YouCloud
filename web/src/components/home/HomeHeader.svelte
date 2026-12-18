<script lang="ts">
  // Top row of a service's home (3a): greeting + quiet inline service kicker on the left,
  // compact service «Любимое» shortcut (or sign-in action when signed out) on the right.
  // No bottom QuickRow cluttering the space between the hero stage and music shelves.
  import type { Service } from '../../lib/catalog'
  import { serviceName, set } from '../../lib/catalog'
  import { greeting } from '../../lib/home.svelte'
  import { tr } from '../../lib/i18n.svelte'
  import type { Library } from '../../lib/live'
  import { go, likedTracks } from '../../lib/state.svelte'
  import Icon from '../Icon.svelte'
  import LikedArt from '../LikedArt.svelte'
  import ServiceGlyph from '../ServiceGlyph.svelte'

  let {
    service,
    note = '',
    lib = null,
    signedIn = true,
  }: {
    service: Service
    note?: string
    lib?: Library | null
    signedIn?: boolean
  } = $props()

  const liked = $derived(lib ? set(lib.liked) : null)
  const likedIds = $derived(liked ? likedTracks(liked.tracks) : [])
</script>

<header class="hello rise">
  <div class="start">
    <h1 class="display">{greeting()}</h1>
    <span class="kicker">
      <ServiceGlyph {service} size={14} />
      <span>{serviceName(service)}</span>
      {#if note}<span class="note">· {note}</span>{/if}
    </span>
  </div>

  {#if liked}
    <button
      type="button"
      class="shortcut glass"
      onclick={() => go('set/' + liked.id)}
      title={tr('Любимое')}
    >
      <span class="shortcut-art">
        <LikedArt ids={likedIds} seed={liked.id} color={liked.color} />
      </span>
      <span class="shortcut-label">{tr('Любимое')}</span>
      {#if likedIds.length}
        <span class="shortcut-count">{likedIds.length}</span>
      {/if}
    </button>
  {:else if !signedIn}
    <button
      type="button"
      class="shortcut glass sign"
      onclick={() => go('settings')}
      title={tr('Войди в %s, чтобы видеть свои лайки и плейлисты', serviceName(service))}
    >
      <Icon name="login" size={17} />
      <span class="shortcut-label">{tr('Войти')}</span>
    </button>
  {/if}
</header>

<style>
  .hello {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    flex-wrap: wrap;
    padding-top: 4px;
  }
  .start {
    display: flex;
    align-items: baseline;
    flex-wrap: wrap;
    gap: 8px 14px;
    min-width: 0;
  }
  h1 {
    font-size: clamp(26px, 2.8cqw, 36px);
  }
  .kicker {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    font-size: 12px;
    font-weight: 700;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--on-surface-variant);
  }
  .note {
    text-transform: none;
    letter-spacing: 0;
    font-weight: 600;
    font-size: 13px;
  }

  .shortcut {
    display: inline-flex;
    align-items: center;
    gap: 9px;
    height: 40px;
    padding: 0 14px 0 7px;
    border-radius: 14px;
    color: var(--on-surface);
    font-size: 13.5px;
    font-weight: 650;
    transition:
      background-color 180ms var(--ease-emph),
      transform var(--d-fast) var(--spring-fast);
  }
  .shortcut.sign {
    padding: 0 14px;
    gap: 7px;
  }
  .shortcut:hover {
    background: var(--glass-strong);
  }
  .shortcut:active {
    transform: scale(0.96);
  }
  .shortcut-art {
    width: 26px;
    height: 26px;
    border-radius: 8px;
    overflow: hidden;
    flex: none;
  }
  .shortcut-count {
    color: var(--on-surface-variant);
    font-weight: 600;
    font-variant-numeric: tabular-nums;
  }

  @container page (max-width: 560px) {
    .hello {
      gap: 10px;
    }
    .shortcut {
      height: 36px;
      font-size: 13px;
      padding: 0 11px 0 6px;
    }
    .shortcut-art {
      width: 24px;
      height: 24px;
    }
  }
</style>
