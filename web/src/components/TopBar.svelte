<script lang="ts">
  // The bar over the page, everything of the site in one row: YouCloud and the way back on the
  // left; in the middle the search, with the services inside it — which one is chosen is both what
  // the page shows and where the search looks; the likes and the listener's menu on the right.
  // Friends are in that menu and in the bar's panel, not a button of their own up here.
  import { tick } from 'svelte'
  import { portal } from '../lib/portal'
  import { tr } from '../lib/i18n.svelte'
  import { SERVICES, type Service } from '../lib/catalog'
  import { signedIn } from '../lib/live'
  import { transparentInMasaki } from '../lib/masaki.svelte'
  import { avatarUrl, shownName, social } from '../lib/social.svelte'
  import { app, go, remember, setService, type ThemeMode } from '../lib/state.svelte'
  import AppIcon from './AppIcon.svelte'
  import Avatar from './Avatar.svelte'
  import Icon from './Icon.svelte'
  import ServiceGlyph from './ServiceGlyph.svelte'

  let input = $state<HTMLInputElement>()
  let menu = $state(false)
  let profileButton: HTMLButtonElement
  let menuElement = $state<HTMLDivElement>()
  let menuAt = $state({ top: 0, left: 0, ready: false })

  function closeMenu(focus = false) {
    menu = false
    if (focus) profileButton.focus({ preventScroll: true })
  }

  async function toggleMenu() {
    if (menu) return closeMenu()
    menuAt = { top: 0, left: 0, ready: false }
    menu = true
    await tick()
    if (!menu || !menuElement) return
    const anchor = profileButton.getBoundingClientRect()
    const rect = menuElement.getBoundingClientRect()
    const below = anchor.bottom + 8
    const top = below + rect.height <= innerHeight - 12 ? below : anchor.top - rect.height - 8
    menuAt = {
      top: Math.max(12, Math.min(top, innerHeight - rect.height - 12)),
      left: Math.max(12, Math.min(anchor.right - rect.width, innerWidth - rect.width - 12)),
      ready: true,
    }
    await tick()
    menuElement?.querySelector<HTMLElement>('[role="menuitem"]')?.focus({ preventScroll: true })
  }

  $effect(() => {
    const onScroll = (event: Event) => {
      if (menu && !menuElement?.contains(event.target as Node)) closeMenu()
    }
    document.addEventListener('scroll', onScroll, true)
    return () => document.removeEventListener('scroll', onScroll, true)
  })

  const home = $derived(app.route.name === 'home')

  function back() {
    if (history.length > 1) history.back()
    else go('home')
  }

  function pick(svc: Service) {
    const same = app.service === svc
    setService(svc)
    // A service is a place of its own: picking one opens its page; picking it again, from any
    // page of it, comes back there too. Search keeps its words and asks the new service.
    if (app.route.name !== 'search' || same) go('home')
  }

  function typed() {
    if (app.route.name !== 'search') go('search')
  }

  // Leaving the results lets the words go, so the field is empty for the next search.
  $effect(() => {
    if (app.route.name !== 'search' && document.activeElement !== input) app.query = ''
  })

  // Ctrl+K or / from anywhere: to the search field, as in the browser it sits in.
  function keys(e: KeyboardEvent) {
    const typing = e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement
    if ((e.key === 'k' && (e.ctrlKey || e.metaKey)) || (e.key === '/' && !typing)) {
      e.preventDefault()
      input?.focus()
      input?.select()
    }
    if (e.key === 'Escape' && menu) {
      e.preventDefault()
      closeMenu(true)
    }
  }

  function place(route: string) {
    closeMenu()
    go(route)
  }

  const transparent = $derived(transparentInMasaki())
  const themes: { value: ThemeMode; icon: string; label: string }[] = [
    { value: 'system', icon: 'contrast', label: tr('Системная') },
    { value: 'light', icon: 'light_mode', label: tr('Светлая') },
    { value: 'dark', icon: 'dark_mode', label: tr('Тёмная') },
  ]
  function pickTheme(mode: ThemeMode) {
    app.theme = mode
    remember('theme', mode)
  }
</script>

<svelte:window onkeydown={keys} onresize={() => closeMenu()} />

<header class="topbar">
  <div class="start">
    <button class="brand" onclick={() => go('home')} aria-label={tr('YouCloud — главная')} title="YouCloud">
      <span class="brand-icon"><AppIcon size={58} /></span>
      <span class="wordmark">YouCloud</span>
    </button>
    {#if !home}
      <button class="icon-btn glass-strong" onclick={back} aria-label={tr('Назад')} title={tr('Назад')}>
        <Icon name="arrow_back" size={22} />
      </button>
    {/if}
  </div>

  <div class="search glass-strong" class:on={app.route.name === 'search'}>
    <div class="services" role="radiogroup" aria-label={tr('Сервис: где искать и что показать')}>
      {#each SERVICES as s (s.id)}
        {@const on = app.service === s.id}
        <button class="service" class:on role="radio" aria-checked={on} aria-label={s.name} title={s.name} onclick={() => pick(s.id)}>
          <span class="glyph">
            <ServiceGlyph service={s.id} size={21} />
            {#if signedIn(s.id)}<span class="dot" aria-hidden="true"></span>{/if}
          </span>
          {#if on}<span class="label">{s.short}</span>{/if}
        </button>
      {/each}
    </div>
    <label class="field">
      <input
        bind:this={input}
        bind:value={app.query}
        oninput={typed}
        onfocus={() => app.query && typed()}
        placeholder={tr('Найти трек, артиста или подборку')}
        aria-label={tr('Поиск')}
        spellcheck="false"
        autocomplete="off"
        enterkeyhint="search"
      />
      {#if app.query}
        <button class="icon-btn s" onclick={() => ((app.query = ''), input?.focus())} aria-label={tr('Очистить')}><Icon name="close" size={20} /></button>
      {:else}
        <span class="lens"><Icon name="search" size={22} /></span>
      {/if}
    </label>
  </div>

  <div class="end">
    <button class="icon-btn glass-strong" class:active={app.route.name === 'liked'} onclick={() => go('liked')} aria-label={tr('Любимое')} title={tr('Любимое')}>
      <Icon name="favorite" fill={app.route.name === 'liked'} size={22} />
    </button>
    <div class="me-wrap">
      <button class="me" class:open={menu} bind:this={profileButton} onclick={toggleMenu} aria-haspopup="menu" aria-expanded={menu} title={tr('Профиль и настройки')}>
        {#if social.me}
          <span class="profile-avatar"><Avatar name={shownName(social.me)} color={social.me.color} src={avatarUrl(social.me)} size={58} /></span>
        {:else}
          <span class="no-me"><Icon name="person" size={22} /></span>
        {/if}
      </button>
      {#if menu}
        <button use:portal class="scrim" aria-label={tr('Закрыть меню')} onclick={() => closeMenu()}></button>
        <div use:portal bind:this={menuElement} class="menu glass-overlay glass-overlay-menu" style:top="{menuAt.top}px" style:left="{menuAt.left}px" style:visibility={menuAt.ready ? 'visible' : 'hidden'} role="menu">
          <div class="who-card">
            <div class="who">
              {#if social.me}
                <span class="who-av"><Avatar name={shownName(social.me)} color={social.me.color} src={avatarUrl(social.me)} size={46} /></span>
                <span class="who-text"><b class="ellipsis">{shownName(social.me)}</b><small class="muted">@{social.me.nick}</small></span>
              {:else}
                <span class="no-me big"><Icon name="person" size={24} /></span>
                <span class="who-text"><b>{tr('Гость')}</b><small class="muted">{tr('Войди, чтобы видеть друзей')}</small></span>
              {/if}
            </div>
            <div class="svc-dots" aria-label={tr('Подключённые сервисы')}>
              {#each SERVICES as s (s.id)}
                {@const ok = signedIn(s.id)}
                <button
                  class="svc-dot"
                  class:ok
                  onclick={() => place('settings')}
                  title="{s.name}: {ok ? tr('Подключён') : tr('Не подключён')}"
                  aria-label="{s.name}: {ok ? tr('Подключён') : tr('Не подключён')}"
                >
                  <ServiceGlyph service={s.id} size={15} />
                </button>
              {/each}
            </div>
          </div>

          <div class="seg-list compact menu-nav">
            <button class="seg-item item" class:on={app.route.name === 'liked'} role="menuitem" onclick={() => place('liked')}>
              <Icon name="favorite" fill={app.route.name === 'liked'} size={21} /><span>{tr('Любимое')}</span>
            </button>
            <button class="seg-item item" class:on={app.route.name === 'friends'} role="menuitem" onclick={() => place('friends')}>
              <Icon name="group" fill={app.route.name === 'friends'} size={21} /><span>{tr('Друзья')}</span>
            </button>
            <button class="seg-item item" class:on={app.route.name === 'settings'} role="menuitem" onclick={() => place('settings')}>
              <Icon name="settings" fill={app.route.name === 'settings'} size={21} /><span>{tr('Настройки')}</span>
            </button>
          </div>

          {#if !transparent}
            <div class="theme-seg" role="group" aria-label={tr('Тема')}>
              {#each themes as th (th.value)}
                {@const on = app.theme === th.value}
                <button class="t-seg" class:on onclick={() => pickTheme(th.value)} title={th.label} aria-label={th.label} aria-pressed={on}>
                  <Icon name={th.icon} fill={on} size={18} />
                </button>
              {/each}
            </div>
          {/if}
        </div>
      {/if}
    </div>
  </div>
</header>

<style>
  /* Three columns, the middle one the search: it stays in the middle whatever the sides hold. The
     sides never get less than what they hold — with a panel open beside the page the bar is
     narrower than the window, and it is the search that gives way, not the buttons, which
     otherwise spilled over it. */
  .topbar {
    --topbar-control-size: 58px;
    position: relative;
    z-index: 5;
    flex: none;
    container: topbar / inline-size;
    display: grid;
    grid-template-columns: minmax(max-content, 1fr) minmax(0, 760px) minmax(max-content, 1fr);
    align-items: center;
    gap: 16px;
    width: 100%;
    max-width: calc(1480px + 72px);
    margin: 0 auto;
    padding: 0 36px 10px;
  }
  .start,
  .end {
    display: flex;
    align-items: center;
    gap: 8px;
    min-width: 0;
  }
  .end {
    justify-content: flex-end;
  }
  .start > .icon-btn,
  .end > .icon-btn {
    --s: var(--topbar-control-size);
  }

  .brand {
    display: flex;
    align-items: center;
    gap: 10px;
    min-width: 0;
    height: var(--topbar-control-size);
    padding-right: 6px;
    border-radius: var(--r-l);
    transition: transform var(--d-fast) var(--spring-fast);
  }
  .brand:active {
    transform: scale(0.95);
  }
  .brand-icon,
  .profile-avatar {
    width: var(--topbar-control-size);
    height: var(--topbar-control-size);
    display: grid;
    place-items: center;
  }
  .brand-icon :global(.app-icon),
  .profile-avatar :global(.avatar) {
    width: 100%;
    height: 100%;
  }
  .wordmark {
    font-family: var(--font-display);
    font-weight: 700;
    font-size: 19px;
    letter-spacing: -0.01em;
    color: var(--on-surface);
    white-space: nowrap;
  }

  .search {
    display: flex;
    align-items: center;
    gap: 10px;
    height: var(--topbar-control-size);
    padding: 5px 8px 5px 5px;
    border-radius: var(--r-full);
    box-shadow: 0 10px 30px -18px color-mix(in oklab, #000 70%, transparent);
    transition: box-shadow 200ms var(--ease-emph);
  }
  .search:focus-within,
  .search.on {
    box-shadow: 0 0 0 2px color-mix(in oklab, var(--primary) 70%, transparent);
  }

  /* The services as a well inside the field: the chosen one grows a name and a squircle. */
  .services {
    flex: none;
    display: flex;
    gap: 3px;
    padding: 2px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 7%, transparent);
  }
  .service {
    display: flex;
    align-items: center;
    gap: 8px;
    height: 44px;
    min-width: 44px;
    padding: 0 11px;
    border-radius: 22px;
    color: var(--on-surface-variant);
    font-size: 15px;
    font-weight: 700;
    white-space: nowrap;
    transition: background-color 220ms var(--ease-emph), color 220ms var(--ease-emph), transform var(--d-fast) var(--spring-fast);
  }
  .service:hover:not(.on) {
    background: var(--state-hover);
    color: var(--on-surface);
  }
  .service:active {
    transform: scale(0.94);
  }
  .service.on {
    padding: 0 16px 0 12px;
    border-radius: var(--r-m);
    background: var(--primary);
    color: var(--on-primary);
  }
  .glyph {
    position: relative;
    display: grid;
    place-items: center;
  }
  .label {
    animation: grow var(--d-spatial) var(--spring);
  }
  @keyframes grow {
    from {
      opacity: 0;
      transform: translateX(-6px);
    }
  }
  /* Signed in on that service. */
  .dot {
    position: absolute;
    right: -4px;
    bottom: -3px;
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: var(--primary);
    border: 2px solid var(--surface-container);
  }
  .service.on .dot {
    background: var(--on-primary);
    border-color: var(--primary);
  }

  .field {
    flex: 1;
    min-width: 0;
    height: 100%;
    display: flex;
    align-items: center;
    gap: 6px;
    color: var(--on-surface-variant);
    cursor: text;
  }
  input {
    flex: 1;
    min-width: 0;
    height: 100%;
    border: 0;
    outline: 0;
    background: none;
    font-size: 16px;
    color: var(--on-surface);
  }
  input::placeholder {
    color: var(--on-surface-variant);
  }
  .lens {
    display: grid;
    place-items: center;
    width: 40px;
  }

  .me-wrap {
    position: relative;
  }
  .me {
    display: grid;
    place-items: center;
    width: var(--topbar-control-size);
    height: var(--topbar-control-size);
    border-radius: 50%;
    transition:
      transform var(--d-fast) var(--spring-fast),
      box-shadow 200ms var(--ease-emph);
  }
  .me:hover,
  .me.open {
    box-shadow: 0 0 0 3px color-mix(in oklab, var(--primary) 55%, transparent);
  }
  .me:active {
    transform: scale(0.92);
  }
  .no-me {
    display: grid;
    place-items: center;
    width: var(--topbar-control-size);
    height: var(--topbar-control-size);
    border-radius: 50%;
    background: var(--glass-strong);
    color: var(--on-surface);
  }
  .no-me.big {
    width: 44px;
    height: 44px;
  }
  .scrim {
    position: fixed;
    inset: 0;
    z-index: 98;
    cursor: default;
  }
  .menu {
    position: fixed;
    z-index: 99;
    width: 280px;
    max-width: calc(100vw - 24px);
    max-height: calc(100dvh - 24px);
    overflow-y: auto;
    overscroll-behavior: contain;
    padding: 10px;
    border-radius: var(--r-2xl);
    display: flex;
    flex-direction: column;
    gap: 8px;
    transform-origin: top right;
    animation: pop var(--d-fast) var(--spring-fast);
  }
  @keyframes pop {
    from {
      opacity: 0;
      transform: scale(0.9);
    }
  }
  .who-card {
    padding: 12px;
    border-radius: var(--r-xl);
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .who {
    display: flex;
    align-items: center;
    gap: 12px;
  }
  .who-av :global(.avatar .face) {
    border-radius: 0;
    clip-path: var(--shape-sunny);
  }
  .who-text {
    display: flex;
    flex-direction: column;
    min-width: 0;
  }
  .who-text small {
    font-size: 12.5px;
  }
  .svc-dots {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 4px;
  }
  .svc-dot {
    height: 30px;
    display: grid;
    place-items: center;
    border-radius: var(--r-s);
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    color: var(--on-surface-variant);
    opacity: 0.65;
    transition: background-color 180ms var(--ease-emph), color 180ms var(--ease-emph), opacity 180ms;
  }
  .svc-dot.ok {
    background: var(--primary-container);
    color: var(--on-primary-container);
    opacity: 1;
  }
  .svc-dot:hover {
    opacity: 1;
  }
  .menu-nav {
    width: 100%;
  }
  .item {
    display: flex;
    align-items: center;
    gap: 12px;
    width: 100%;
    height: 46px;
    padding: 0 14px;
    background: color-mix(in oklab, var(--on-surface) 5%, transparent);
    font-weight: 600;
    font-size: 14.5px;
    transition: background-color 150ms var(--ease-emph), color 150ms var(--ease-emph);
  }
  .item:hover {
    background: var(--state-hover);
  }
  .item.on {
    background: var(--secondary-container);
    color: var(--on-secondary-container);
    font-weight: 700;
  }
  .item:active {
    background: var(--state-press);
  }
  .theme-seg {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 3px;
  }
  .t-seg {
    height: 36px;
    display: grid;
    place-items: center;
    border-radius: 6px;
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    color: var(--on-surface-variant);
    transition: background-color 180ms var(--ease-emph), color 180ms var(--ease-emph);
  }
  .t-seg:first-child {
    border-top-left-radius: var(--r-full);
    border-bottom-left-radius: var(--r-full);
  }
  .t-seg:last-child {
    border-top-right-radius: var(--r-full);
    border-bottom-right-radius: var(--r-full);
  }
  .t-seg:hover {
    background: var(--state-hover);
    color: var(--on-surface);
  }
  .t-seg.on {
    border-radius: var(--r-full);
    background: var(--primary);
    color: var(--on-primary);
  }

  /* The bar itself narrow (a panel beside it): the name goes, so the search keeps its room. */
  @container topbar (max-width: 1000px) {
    .wordmark {
      display: none;
    }
  }
  /* Narrower: the name goes first, then the sides close in on the search. */
  @media (max-width: 1100px) {
    .wordmark {
      display: none;
    }
    .topbar {
      grid-template-columns: auto minmax(0, 1fr) auto;
      padding: 0 20px 10px;
      gap: 10px;
    }
  }
  @media (max-width: 760px) {
    .service.on .label {
      display: none;
    }
    .service.on {
      padding: 0 11px;
    }
  }
  /* Narrowest — beside a browser's panel, on a phone: the likes wait in the profile's
     menu, the lens leaves its width to the field, and away from home the way back stands for the
     name. */
  @media (max-width: 680px) {
    .topbar {
      --topbar-control-size: 52px;
      padding: 0 12px 10px;
    }
    .search { padding: 3px 6px 3px 3px; gap: 6px; }
    .services { padding: 0; }
    .end > .icon-btn,
    .lens,
    .start:has(> .icon-btn) .brand {
      display: none;
    }
  }
  @media (max-width: 400px) {
    .service,
    .service.on {
      min-width: 36px;
      padding: 0 7px;
    }
  }
</style>
