<script lang="ts">
  import { onMount } from 'svelte'
  import { tr } from '../lib/i18n.svelte'
  import { shapePath } from '../lib/shapes'
  import { go } from '../lib/state.svelte'
  import { finishSoundCloud, openSoundCloudChallenge, soundcloudChallenge as challenge } from '../lib/soundcloudChallenge.svelte'
  import Icon from './Icon.svelte'

  let dialog: HTMLDialogElement
  $effect(() => {
    if (!dialog) return
    if (challenge.open && !dialog.open) dialog.showModal()
    else if (!challenge.open && dialog.open) dialog.close()
  })
  onMount(() => () => finishSoundCloud(false))
</script>

<dialog bind:this={dialog} class="glass-overlay" oncancel={() => finishSoundCloud(false)} aria-labelledby="sc-challenge-title">
  <div class="heading">
    <span class="symbol" aria-hidden="true">
      <svg viewBox="0 0 100 100"><path d={shapePath('softBurst')} /></svg>
      <span class="symbol-icon"><Icon name="lock" size={28} /></span>
    </span>
    <button class="icon-btn glassy" onclick={() => finishSoundCloud(false)} aria-label={tr('Закрыть')}><Icon name="close" /></button>
  </div>
  <h2 id="sc-challenge-title" class="headline">{challenge.setup ? tr('Лайки в SoundCloud') : tr('Проверка SoundCloud')}</h2>
  {#if challenge.setup}
    <p class="muted desc">{tr('Для лайков и подписок с проверкой SoundCloud обнови расширение YouCloud или Masaki. Пока можно выполнить действие на странице SoundCloud.')}</p>
    <div class="actions">
      <a class="btn glassy" href="https://soundcloud.com/you/likes" target="_blank" rel="noreferrer">SoundCloud<Icon name="open_in_new" size={18} /></a>
      <button class="btn filled" onclick={() => { finishSoundCloud(false); go('settings') }}>{tr('Открыть настройки')}</button>
    </div>
  {:else}
    <p class="muted desc">{tr('SoundCloud просит пройти капчу. Открой проверку, пройди её сам во вкладке SoundCloud и вернись сюда. Лайк или подписка отправится после нажатия «Повторить».')}</p>
    <div class="seg-list compact steps-box">
      <div class="seg-item step-item">
        <span class="step-num">1</span>
        <span>{tr('Открыть проверку')}</span>
      </div>
      <div class="seg-item step-item">
        <span class="step-num">2</span>
        <span>{tr('Я прошёл проверку — повторить')}</span>
      </div>
    </div>
    <button class="btn filled launch" disabled={challenge.busy} onclick={openSoundCloudChallenge}>
      <Icon name="open_in_new" size={20} />{challenge.busy ? tr('Открываю…') : tr('Открыть проверку')}
    </button>
    {#if challenge.error}<p class="muted error" role="status">{challenge.error}</p>{/if}
    <div class="actions">
      <button class="btn glassy" onclick={() => finishSoundCloud(false)}>{tr('Отмена')}</button>
      <button class="btn tonal" disabled={challenge.busy} onclick={() => finishSoundCloud(true)}><Icon name="refresh" size={20} />{tr('Я прошёл проверку — повторить')}</button>
    </div>
  {/if}
</dialog>

<style>
  dialog {
    width: min(500px, calc(100vw - 32px));
    max-height: calc(100dvh - 32px);
    overflow: auto;
    margin: auto;
    padding: 28px;
    border-radius: var(--r-2xl);
    color: var(--on-surface);
  }
  dialog::backdrop {
    background: #0007;
    backdrop-filter: blur(10px);
  }
  .heading {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 16px;
  }
  .symbol {
    position: relative;
    display: grid;
    place-items: center;
    width: 64px;
    height: 64px;
  }
  .symbol svg {
    width: 100%;
    height: 100%;
    fill: var(--secondary-container);
    animation: spin-slow 24s linear infinite;
  }
  .symbol-icon {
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
  h2 {
    font-size: 24px;
  }
  .desc {
    margin-top: 12px;
    line-height: 1.55;
  }
  .steps-box {
    margin-top: 16px;
  }
  .step-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 10px 14px;
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    font-size: 13.5px;
    font-weight: 600;
  }
  .step-num {
    width: 26px;
    height: 26px;
    flex: none;
    display: grid;
    place-items: center;
    border-radius: 50%;
    background: var(--primary-container);
    color: var(--on-primary-container);
    font-size: 12px;
    font-weight: 800;
  }
  .launch {
    margin-top: 18px;
    width: 100%;
  }
  .error {
    margin-top: 12px;
    padding: 10px 12px;
    border-radius: var(--r-m);
    background: color-mix(in oklab, var(--error) 14%, transparent);
    color: var(--error);
    font-size: 13px;
    overflow-wrap: anywhere;
  }
  .actions {
    display: flex;
    justify-content: flex-end;
    flex-wrap: wrap;
    gap: 8px;
    margin-top: 20px;
  }
  .actions .btn {
    white-space: normal;
    height: auto;
    min-height: 46px;
    padding-block: 10px;
    text-align: center;
  }
</style>
