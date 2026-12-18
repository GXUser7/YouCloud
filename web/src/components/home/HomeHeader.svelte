<script lang="ts">
  // Top row of a service's home: quiet greeting + inline service kicker.
  // Listener's likes & playlists live in their own regular shelf below (LibraryShelves), never
  // crammed into corner buttons; only a quiet sign-in action appears here when signed out.
  import type { Service } from '../../lib/catalog'
  import { serviceName } from '../../lib/catalog'
  import { greeting } from '../../lib/home.svelte'
  import { tr } from '../../lib/i18n.svelte'
  import { go } from '../../lib/state.svelte'
  import Icon from '../Icon.svelte'
  import ServiceGlyph from '../ServiceGlyph.svelte'

  let {
    service,
    note = '',
    signedIn = true,
  }: {
    service: Service
    note?: string
    signedIn?: boolean
  } = $props()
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

  {#if !signedIn}
    <button
      type="button"
      class="sign glass"
      onclick={() => go('settings')}
      title={tr('Войди в %s, чтобы видеть свои лайки и плейлисты', serviceName(service))}
    >
      <Icon name="login" size={17} />
      <span>{tr('Войти')}</span>
    </button>
  {/if}
</header>

<style>
  .hello {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 14px 20px;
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

  .sign {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    height: 38px;
    padding: 0 14px;
    border-radius: 14px;
    color: var(--on-surface);
    font-size: 13.5px;
    font-weight: 650;
    transition:
      background-color 180ms var(--ease-emph),
      transform var(--d-fast) var(--spring-fast);
  }
  .sign:hover {
    background: var(--glass-strong);
  }
  .sign:active {
    transform: scale(0.96);
  }
</style>
