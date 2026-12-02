<script lang="ts">
  // Asks each service for something real through the Worker and shows what came back: the first
  // check anyone makes when a service stops answering.
  import { tr } from '../lib/i18n.svelte'
  import type { Service } from '../lib/mock'
  import { SERVICES } from '../lib/mock'
  import * as soundcloud from '../lib/services/soundcloud'
  import * as spotify from '../lib/services/spotify'
  import * as yandex from '../lib/services/yandex'
  import * as youtube from '../lib/services/youtube'
  import { extension, onExtension } from '../lib/extension'
  import { routeOf, type Route } from '../lib/net'
  import Icon from './Icon.svelte'
  import LoadingIndicator from './LoadingIndicator.svelte'
  import ServiceGlyph from './ServiceGlyph.svelte'

  type Result = { state: 'idle' | 'busy' | 'ok' | 'warn' | 'fail'; ms?: number; detail?: string; route?: Route }

  const QUERY = 'muse'
  const probes: Record<Service, () => Promise<string>> = {
    sc: async () => {
      const [first] = await soundcloud.searchTracks(QUERY, 1)
      return first ? `${first.user?.username} — ${first.title}` : tr('ответ пустой')
    },
    ya: async () => {
      const [first] = await yandex.searchTracks(QUERY)
      return first ? `${first.artists.map((a) => a.name).join(', ')} — ${first.title}` : tr('ответ пустой')
    },
    yt: async () => {
      const [first] = await youtube.searchSongs(QUERY)
      if (!first) return tr('ответ пустой')
      // Search answers anyone; the sound is what YouTube withholds from addresses it distrusts.
      const sound = await youtube.playability(first.videoId)
      const found = `${first.artists} — ${first.title}`
      if (sound.status !== 'OK' || !sound.audio.length) throw new SoundRefused(tr('%s · аудио нет: %s', found, sound.reason || sound.status))
      return tr('%s · аудио есть', found)
    },
    sp: async () => {
      const first = await spotify.searchProbe(QUERY)
      return first ? `${first.artist} — ${first.title}` : tr('ответ пустой')
    },
  }

  /** The service answered, but not with everything: shown as a warning, not a failure. */
  class SoundRefused extends Error {}

  const HOSTS: Record<Service, string> = {
    sc: 'https://api-v2.soundcloud.com/',
    ya: 'https://api.music.yandex.net/',
    yt: 'https://www.youtube.com/',
    sp: 'https://api-partner.spotify.com/',
  }

  let ext = $state<string | null>(null)
  $effect(() => {
    extension().then((v) => (ext = v))
    return onExtension((v) => (ext = v))
  })

  let results = $state<Record<Service, Result>>({ sc: { state: 'idle' }, ya: { state: 'idle' }, yt: { state: 'idle' }, sp: { state: 'idle' } })
  const busy = $derived(Object.values(results).some((r) => r.state === 'busy'))

  async function run() {
    for (const s of SERVICES) {
      const route = await routeOf(HOSTS[s.id])
      results[s.id] = { state: 'busy', route }
      const started = performance.now()
      const ms = () => Math.round(performance.now() - started)
      probes[s.id]()
        .then((detail) => (results[s.id] = { state: 'ok', ms: ms(), detail, route }))
        .catch((e: Error) => (results[s.id] = { state: e instanceof SoundRefused ? 'warn' : 'fail', ms: ms(), detail: e.message, route }))
    }
  }
</script>

<div class="check">
  <div class="seg-list">
    {#each SERVICES as s (s.id)}
      {@const r = results[s.id]}
      <div class="seg-item row" data-state={r.state}>
        <span class="glyph"><ServiceGlyph service={s.id} size={22} /></span>
        <div class="text">
          <span class="name">
            {s.name}
            {#if r.route}
              <span class="route">{r.route === 'extension' ? tr('через расширение') : tr('через Worker')}</span>
            {/if}
          </span>
          <span class="detail ellipsis">
            {#if r.state === 'idle'}{tr('не проверялся')}{:else if r.state === 'busy'}{tr('спрашиваю «%s»…', QUERY)}{:else}{r.detail}{/if}
          </span>
        </div>
        <span class="status">
          {#if r.state === 'busy'}
            <LoadingIndicator size={32} contained={false} />
          {:else if r.state === 'ok'}
            <span class="ms">{tr('%s мс', r.ms)}</span><Icon name="check_circle" fill size={22} />
          {:else if r.state === 'warn'}
            <span class="ms">{tr('%s мс', r.ms)}</span><Icon name="warning" fill size={22} />
          {:else if r.state === 'fail'}
            <Icon name="error" fill size={22} />
          {/if}
        </span>
      </div>
    {/each}
  </div>

  <div class="foot">
    <p class="ext muted">
      <Icon name="extension" size={18} />
      <span>{ext ? tr('Расширение YouCloud %s подключено: Яндекс и YouTube идут с твоего IP', ext) : tr('Расширения нет: Яндекс и аудио YouTube с Cloudflare не работают')}</span>
    </p>
    <button class="btn tonal" disabled={busy} onclick={run}><Icon name="network_check" size={20} />{tr('Проверить связь')}</button>
  </div>
</div>

<style>
  .check {
    display: flex;
    flex-direction: column;
    gap: 14px;
  }
  .row {
    display: flex;
    align-items: center;
    gap: 14px;
    padding: 12px 16px;
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    transition: background-color 220ms var(--ease-emph);
  }
  .glyph {
    width: 44px;
    height: 44px;
    display: grid;
    place-items: center;
    flex: none;
    clip-path: var(--shape-row);
    background: color-mix(in oklab, var(--on-surface) 9%, transparent);
    color: var(--on-surface-variant);
    transition:
      clip-path var(--d-slow) var(--spring),
      background-color 260ms var(--ease-emph),
      color 260ms var(--ease-emph);
  }
  [data-state='ok'] .glyph {
    clip-path: var(--shape-cookie9);
    background: var(--primary-container);
    color: var(--on-primary-container);
  }
  [data-state='warn'] .glyph {
    background: var(--tertiary-container);
    color: var(--on-tertiary-container);
  }
  [data-state='fail'] .glyph {
    background: var(--error-container);
    color: var(--on-error-container);
  }
  .text {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 2px;
  }
  .name {
    font-weight: 700;
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
  }
  .route {
    display: inline-flex;
    align-items: center;
    height: 22px;
    padding: 0 9px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 9%, transparent);
    font-size: 11px;
    font-weight: 700;
    color: var(--on-surface-variant);
  }
  [data-state='warn'] .detail,
  [data-state='warn'] .status {
    color: var(--tertiary);
  }
  .detail {
    font-size: 13px;
    color: var(--on-surface-variant);
  }
  [data-state='fail'] .detail {
    color: var(--error);
  }
  .status {
    display: flex;
    align-items: center;
    gap: 8px;
    color: var(--primary);
    flex: none;
  }
  [data-state='fail'] .status {
    color: var(--error);
  }
  .ms {
    padding: 3px 9px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 8%, transparent);
    font-size: 12px;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    color: var(--on-surface-variant);
  }
  .foot {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 12px;
  }
  .ext {
    flex: 1;
    min-width: 220px;
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 13px;
  }
</style>
