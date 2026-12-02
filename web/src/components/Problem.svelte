<script lang="ts">
  // What went wrong, said plainly, with a way to try again — calm tonal card, never a screaming red banner.
  import { tr } from '../lib/i18n.svelte'
  import Icon from './Icon.svelte'
  import { shapePath } from '../lib/shapes'

  let {
    title = tr('Не загрузилось'),
    message,
    onretry,
    empty = false,
  }: { title?: string; message: string; onretry?: () => void; empty?: boolean } = $props()
</script>

<section class="problem glass rise" class:empty>
  <span class="mark-wrap" aria-hidden="true">
    <svg class="mark" viewBox="0 0 100 100"><path d={shapePath('softBurst')} /></svg>
    <span class="glyph"><Icon name={empty ? 'search_off' : 'info'} size={26} /></span>
  </span>
  <div class="text">
    <h2 class="headline">{title}</h2>
    <p class="muted">{message}</p>
  </div>
  {#if onretry}
    <button class="btn filled action" onclick={onretry}><Icon name="refresh" size={20} />{tr('Повторить')}</button>
  {/if}
</section>

<style>
  .problem {
    margin-top: var(--gap, 24px);
    border-radius: var(--r-2xl);
    padding: 22px 24px;
    display: flex;
    align-items: center;
    gap: 20px;
  }
  .mark-wrap {
    position: relative;
    width: 60px;
    height: 60px;
    flex: none;
    display: grid;
    place-items: center;
  }
  .mark-wrap > * {
    grid-area: 1 / 1;
  }
  .mark {
    width: 100%;
    height: 100%;
    animation: turn 20s linear infinite;
  }
  .mark path {
    fill: var(--primary-container);
  }
  .glyph {
    display: grid;
    color: var(--on-primary-container);
  }
  .empty .mark path {
    fill: var(--secondary-container);
  }
  .empty .glyph {
    color: var(--on-secondary-container);
  }
  .text {
    flex: 1;
    min-width: 0;
  }
  h2 {
    font-size: 21px;
    margin-bottom: 4px;
  }
  p {
    overflow-wrap: anywhere;
    font-size: 14.5px;
  }
  .action {
    flex: none;
  }
  @keyframes turn {
    to {
      transform: rotate(360deg);
    }
  }
  @container page (max-width: 600px) {
    .problem {
      flex-wrap: wrap;
    }
    .action {
      width: 100%;
    }
  }
</style>
