<script lang="ts">
  import { tick } from 'svelte'
  import { tr } from '../lib/i18n.svelte'
  import { artistNames, serviceName, track as trackOf } from '../lib/catalog'
  import { openShareDialog, sharePayloadFromTrack } from '../lib/chat.svelte'
  import { portal } from '../lib/portal'
  import { setShowcase, showcaseFromTrack, social, socialMessage } from '../lib/social.svelte'
  import { addToQueue, cycleRepeat, go, isLiked, like, player, playNext, removeFromQueue, startRadio } from '../lib/state.svelte'
  import { toast } from '../lib/toast.svelte'
  import Cover from './Cover.svelte'
  import Icon from './Icon.svelte'
  import ServiceGlyph from './ServiceGlyph.svelte'

  let { id, small = true, large = false, inPlayer = false, queueIndex, onleave, onremove }: {
    id: string; small?: boolean; large?: boolean; inPlayer?: boolean; queueIndex?: number; onleave?: () => void; onremove?: () => void
  } = $props()
  const t = $derived(trackOf(id))
  const liked = $derived(isLiked(id))
  const shareable = $derived(sharePayloadFromTrack(t))
  let open = $state(false)
  let button: HTMLButtonElement
  let menu: HTMLDivElement | undefined = $state()
  let at = $state({ top: 0, left: 0, ready: false })

  function close(focus = false) {
    open = false
    if (focus) button?.focus()
  }

  async function showMenu(position: (m: DOMRect) => { top: number; left: number }) {
    window.dispatchEvent(new Event('yc-close-track-menus'))
    at = { top: 0, left: 0, ready: false }
    open = true
    await tick()
    if (!menu || !open) return
    const m = menu.getBoundingClientRect()
    const pos = position(m)
    at = {
      top: Math.max(12, Math.min(pos.top, innerHeight - m.height - 12)),
      left: Math.max(12, Math.min(pos.left, innerWidth - m.width - 12)),
      ready: true,
    }
    await tick()
    menu.querySelector<HTMLElement>('[role="menuitem"]')?.focus({ preventScroll: true })
  }

  export async function openAt(x: number, y: number) {
    await showMenu((m) => ({
      top: y + m.height <= innerHeight - 12 ? y : y - m.height,
      left: x + m.width <= innerWidth - 12 ? x : x - m.width,
    }))
  }

  async function toggle(e: MouseEvent) {
    e.stopPropagation()
    if (open) return close()
    await showMenu((m) => {
      const r = button.getBoundingClientRect()
      const below = r.bottom + 8
      return {
        top: below + m.height <= innerHeight - 12 ? below : r.top - m.height - 8,
        left: r.right - m.width,
      }
    })
  }

  function outside(e: PointerEvent) {
    if (open && !menu?.contains(e.target as Node) && !button.contains(e.target as Node)) close()
  }
  function scrolling(e: Event) {
    // Only an ancestor's scroll moves the anchor. Lyrics scroll themselves in a sibling panel.
    const target = e.target
    if (open && (target === document || (target instanceof Element && target.contains(button)))) close()
  }
  $effect(() => {
    id
    close()
  })
  $effect(() => {
    const dismiss = () => close()
    window.addEventListener('yc-close-track-menus', dismiss)
    document.addEventListener('scroll', scrolling, true)
    document.addEventListener('keydown', keys, true)
    return () => {
      window.removeEventListener('yc-close-track-menus', dismiss)
      document.removeEventListener('scroll', scrolling, true)
      document.removeEventListener('keydown', keys, true)
    }
  })
  function keys(e: KeyboardEvent) {
    if (!open) return
    if (e.key === 'Escape') {
      e.preventDefault()
      e.stopPropagation()
      close(true)
    } else if (['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(e.key)) {
      e.preventDefault()
      const items = Array.from(menu?.querySelectorAll<HTMLElement>('[role="menuitem"]') ?? [])
      const i = items.indexOf(document.activeElement as HTMLElement)
      const next = e.key === 'Home' ? 0 : e.key === 'End' ? items.length - 1 : (i + (e.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length
      items[next]?.focus({ preventScroll: true })
    } else if (e.key === 'Tab') close()
  }
  function act(f: () => void) {
    close()
    f()
  }
  function leave(path: string) {
    onleave?.()
    go(path)
  }
  async function copyLink() {
    try {
      await navigator.clipboard.writeText(t.link!)
      toast(tr('Ссылка скопирована'))
    } catch {
      toast(tr('Не получилось скопировать ссылку'))
    }
  }
  async function pinFavTrack() {
    try {
      await setShowcase('fav_track', showcaseFromTrack(t))
      toast(tr('Трек добавлен в витрину профиля'))
    } catch (e) {
      toast(socialMessage(e))
    }
  }
  const repeatLabel = $derived(
    player.repeat === 'one'
      ? tr('Повтор: трек')
      : player.repeat === 'all'
        ? tr('Повтор: очередь')
        : tr('Повтор: выкл'),
  )
</script>

<svelte:window onpointerdown={outside} onresize={() => close()} />

<button
  class="icon-btn more"
  class:s={small && !large}
  class:l={large}
  class:glassy={large}
  bind:this={button}
  onclick={toggle}
  aria-label={tr('Ещё')}
  aria-haspopup="menu"
  aria-expanded={open}
>
  <Icon name="more_horiz" size={large ? 26 : 22} />
</button>

{#if open}
  <div
    use:portal
    bind:this={menu}
    class="track-menu glass-overlay glass-overlay-menu"
    style:top="{at.top}px"
    style:left="{at.left}px"
    style:visibility={at.ready ? 'visible' : 'hidden'}
    role="menu"
    aria-label={tr('Действия с треком')}
  >
    <div class="menu-track">
      <span class="menu-cover"><Cover seed={t.id} color={t.color} src={t.cover} /></span>
      <div class="menu-meta">
        <span class="ellipsis menu-title">{t.title}</span>
        <span class="ellipsis menu-sub"><ServiceGlyph service={t.service} size={12} /> {artistNames(t)}</span>
      </div>
    </div>
    <div class="seg-list compact">
      <button class="seg-item" role="menuitem" onclick={() => act(() => like(id))}>
        <Icon name="favorite" fill={liked} size={20} /><span>{liked ? tr('Убрать из любимого') : tr('Нравится')}</span>
      </button>
      {#if !inPlayer}
        <button class="seg-item" role="menuitem" onclick={() => act(() => playNext(id))}>
          <Icon name="queue_play_next" size={20} /><span>{tr('Играть следующим')}</span>
        </button>
        <button class="seg-item" role="menuitem" onclick={() => act(() => addToQueue(id))}>
          <Icon name="playlist_add" size={20} /><span>{tr('Добавить в очередь')}</span>
        </button>
      {/if}
      {#if queueIndex !== undefined}
        <button class="seg-item" role="menuitem" onclick={() => act(() => (onremove ? onremove() : removeFromQueue(queueIndex!)))}>
          <Icon name="playlist_remove" size={20} /><span>{tr('Убрать из очереди')}</span>
        </button>
      {/if}
      {#if shareable}
        <button class="seg-item" role="menuitem" onclick={() => act(() => openShareDialog(shareable))}>
          <Icon name="send" size={20} /><span>{tr('Отправить другу')}</span>
        </button>
      {/if}
      <button class="seg-item" role="menuitem" onclick={() => act(() => startRadio(id))}>
        <Icon name="radio" size={20} /><span>{tr('Радио по треку')}</span>
      </button>
      {#if inPlayer}
        <button class="seg-item" role="menuitem" onclick={() => act(cycleRepeat)}>
          <Icon name={player.repeat === 'one' ? 'repeat_one' : 'repeat'} size={20} /><span>{repeatLabel}</span>
        </button>
      {/if}
      {#if social.me}
        <button class="seg-item" role="menuitem" onclick={() => act(pinFavTrack)}>
          <Icon name="star" size={20} /><span>{tr('В витрину: любимый трек')}</span>
        </button>
      {/if}
      {#if t.album}
        <button class="seg-item" role="menuitem" onclick={() => act(() => leave('set/' + t.album!.id))}>
          <Icon name="album" size={20} /><span class="ellipsis">{t.album.title || tr('Альбом')}</span>
        </button>
      {/if}
      {#each t.artists.slice(0, 3) as a (a.id)}
        <button class="seg-item" role="menuitem" onclick={() => act(() => leave('artist/' + a.id))}>
          <Icon name="person" size={20} /><span class="ellipsis">{a.name}</span>
        </button>
      {/each}
      {#if t.link}
        <button class="seg-item" role="menuitem" onclick={() => act(copyLink)}>
          <Icon name="link" size={20} /><span>{tr('Скопировать ссылку')}</span>
        </button>
        <a class="seg-item" role="menuitem" href={t.link} target="_blank" rel="noreferrer" onclick={() => close()}>
          <Icon name="open_in_new" size={20} /><span>{tr('Открыть в %s', serviceName(t.service))}</span>
        </a>
      {/if}
    </div>
  </div>
{/if}

<style>
  .track-menu {
    position: fixed;
    z-index: 100;
    width: max-content;
    min-width: min(260px, calc(100vw - 24px));
    max-width: min(320px, calc(100vw - 24px));
    max-height: calc(100dvh - 24px);
    overflow-y: auto;
    overscroll-behavior: contain;
    padding: 10px;
    border-radius: var(--r-2xl);
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .menu-track {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 8px;
    border-radius: var(--r-l);
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    min-width: 0;
  }
  .menu-cover {
    width: 40px;
    height: 40px;
    flex: none;
    overflow: hidden;
    clip-path: var(--shape-row);
  }
  .menu-meta {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
  }
  .menu-title {
    font-weight: 700;
    font-size: 13.5px;
  }
  .menu-sub {
    display: flex;
    align-items: center;
    gap: 4px;
    font-size: 12px;
    color: var(--on-surface-variant);
  }
  [role='menuitem'] {
    display: flex;
    align-items: center;
    gap: 12px;
    min-height: 44px;
    padding: 9px 12px;
    background: color-mix(in oklab, var(--on-surface) 5%, transparent);
    font-weight: 600;
    font-size: 14px;
    text-align: left;
    min-width: 0;
    transition: background-color 150ms var(--ease-emph);
  }
  [role='menuitem'] > span:last-child {
    min-width: 0;
  }
  [role='menuitem']:hover,
  [role='menuitem']:focus-visible {
    background: var(--state-hover);
  }
</style>
