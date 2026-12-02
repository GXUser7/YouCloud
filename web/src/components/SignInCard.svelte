<script lang="ts">
  // An invitation to sign in to a service, signing in right here when the extension can.
  import { tr } from '../lib/i18n.svelte'
  import type { Service } from '../lib/catalog'
  import { serviceName } from '../lib/catalog'
  import { connect } from '../lib/login'
  import { shapePath } from '../lib/shapes'
  import { reason, toast } from '../lib/toast.svelte'
  import Icon from './Icon.svelte'
  import ServiceGlyph from './ServiceGlyph.svelte'

  let { service, text }: { service: Service; text: string } = $props()
  let busy = $state(false)
  let error = $state('')

  async function signIn() {
    busy = true
    error = ''
    try {
      await connect(service)
    } catch (e) {
      error = reason(e)
      toast(error)
    } finally {
      busy = false
    }
  }
</script>

<section class="signin glass rise">
  <span class="mark-wrap" aria-hidden="true">
    <svg class="mark" viewBox="0 0 100 100"><path d={shapePath('cookie9')} /></svg>
    <span class="mark-glyph"><ServiceGlyph {service} size={36} /></span>
  </span>
  <div class="text">
    <h2 class="headline">{tr('Войди в %s', serviceName(service))}</h2>
    <p class="muted">{error || text}</p>
  </div>
  <button class="btn filled large action" disabled={busy} onclick={signIn}>
    <Icon name="login" />{busy ? tr('Жду вход…') : tr('Войти')}
  </button>
</section>

<style>
  .signin {
    margin-top: 24px;
    border-radius: var(--r-2xl);
    padding: 22px 26px;
    display: flex;
    align-items: center;
    gap: 20px;
  }
  .mark-wrap {
    position: relative;
    width: 76px;
    height: 76px;
    flex: none;
    display: grid;
    place-items: center;
  }
  .mark {
    width: 100%;
    height: 100%;
    animation: spin-slow 24s linear infinite;
  }
  .mark path {
    fill: var(--primary-container);
  }
  .mark-glyph {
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
  .text {
    flex: 1;
    min-width: 0;
  }
  h2 {
    font-size: 22px;
    margin-bottom: 4px;
  }
  .action {
    flex: none;
  }
  @container page (max-width: 600px) {
    .signin {
      flex-wrap: wrap;
    }
    .action {
      width: 100%;
    }
  }
</style>
