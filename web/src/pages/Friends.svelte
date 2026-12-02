<script lang="ts">
  import { tr } from '../lib/i18n.svelte'
  import type { Service } from '../lib/catalog'
  import { chat, openChat, peerUnreadCount, WEB_SERVICE_MAP } from '../lib/chat.svelte'
  import { time } from '../lib/format'
  import { openLink } from '../lib/links'
  import { shapePath } from '../lib/shapes'
  import {
    acceptFriend,
    ago,
    avatarUrl,
    listeningNow,
    positionOf,
    removeFriend,
    requestFriend,
    searchPeople,
    shownName,
    social,
    socialMessage,
    type Person,
  } from '../lib/social.svelte'
  import { toast } from '../lib/toast.svelte'
  import AccountForm from '../components/AccountForm.svelte'
  import Avatar from '../components/Avatar.svelte'
  import Cover from '../components/Cover.svelte'
  import EqBars from '../components/EqBars.svelte'
  import Icon from '../components/Icon.svelte'
  import Loading from '../components/Loading.svelte'
  import PageHeader from '../components/PageHeader.svelte'
  import ServiceGlyph from '../components/ServiceGlyph.svelte'
  import WavyProgress from '../components/WavyProgress.svelte'

  // Friends' tracks move on in real time, as the app shows them.
  let now = $state(Date.now())
  $effect(() => {
    const timer = setInterval(() => (now = Date.now()), 1000)
    return () => clearInterval(timer)
  })

  const friends = $derived(social.friends.filter((p) => p.relation === 'friend'))
  const live = $derived(friends.filter((p) => listeningNow(p, now)))
  const recent = $derived(friends.filter((p) => !listeningNow(p, now) && p.title))
  const requests = $derived(social.friends.filter((p) => p.relation === 'incoming' || p.relation === 'outgoing'))

  let query = $state('')
  let found = $state<Person[] | null>(null)
  let searchTimer: ReturnType<typeof setTimeout>
  function typed() {
    clearTimeout(searchTimer)
    if (!query.trim()) {
      found = null
      return
    }
    searchTimer = setTimeout(async () => {
      try {
        found = await searchPeople(query)
      } catch (e) {
        toast(socialMessage(e))
      }
    }, 300)
  }

  async function act(f: () => Promise<unknown>) {
    try {
      await f()
      if (query.trim()) found = await searchPeople(query)
    } catch (e) {
      toast(socialMessage(e))
    }
  }

  let confirmRemoveId = $state<string | null>(null)
  let confirmTimer: ReturnType<typeof setTimeout> | undefined
  function askRemove(id: string) {
    if (confirmRemoveId === id) {
      clearTimeout(confirmTimer)
      confirmRemoveId = null
      void act(() => removeFriend(id))
      return
    }
    confirmRemoveId = id
    clearTimeout(confirmTimer)
    confirmTimer = setTimeout(() => {
      if (confirmRemoveId === id) confirmRemoveId = null
    }, 4000)
  }

  const SERVICES: Record<string, Service> = { soundcloud: 'sc', yandex: 'ya', youtube: 'yt', spotify: 'sp' }
  const serviceOf = (p: Person): Service | null => SERVICES[p.service ?? ''] ?? null
  const SERVICE_NAMES: Record<string, string> = {
    soundcloud: 'SoundCloud',
    yandex: tr('Яндекс Музыка'),
    youtube: 'YouTube Music',
    spotify: 'Spotify',
    device: tr('С устройства'),
  }
</script>

<PageHeader
  title={tr('Друзья')}
  subtitle={social.me
    ? live.length
      ? live.length === 1
        ? tr('%s слушает прямо сейчас', live.length)
        : tr('%s слушают прямо сейчас', live.length)
      : tr('Сейчас никто не слушает')
    : tr('Аккаунт YouCloud')}
>
  {#snippet actions()}
    {#if social.me}
      <div class="header-tools">
        {#if live.length}
          <span class="live-pill"><EqBars size={13} /><span>{live.length}</span></span>
        {/if}
        <label class="tonal-field glass-strong add">
          <Icon name="person_search" size={20} />
          <input bind:value={query} oninput={typed} placeholder={tr('Найти по нику или имени')} spellcheck="false" />
          {#if query}
            <button class="icon-btn s" onclick={() => ((query = ''), (found = null))} aria-label={tr('Очистить')}>
              <Icon name="close" size={18} />
            </button>
          {/if}
        </label>
      </div>
    {/if}
  {/snippet}
</PageHeader>

{#if !social.ready}
  <Loading />
{:else if !social.me}
  <section class="signin glass rise">
    <div class="pitch">
      <div class="pitch-badge" aria-hidden="true">
        <svg viewBox="0 0 100 100"><path d={shapePath('cookie12')} /></svg>
        <span class="pitch-icon"><Icon name="group" fill size={32} /></span>
      </div>
      <h2 class="headline">{tr('Музыка вместе с друзьями')}</h2>
      <p class="muted">{tr('Войди в аккаунт YouCloud — тот же, что в приложении. Друзья увидят, что ты слушаешь, а ты — их, и одним нажатием включишь то же у себя.')}</p>
      <div class="perks">
        <span class="chip"><Icon name="waves" size={16} />{tr('Показывает, что слушают друзья, в реальном времени')}</span>
        <span class="chip"><Icon name="play_arrow" size={16} />{tr('Включает тот же трек у тебя в один клик')}</span>
        <span class="chip"><Icon name="favorite" size={16} />{tr('Хранит историю заявок и витрину профиля')}</span>
      </div>
    </div>
    <AccountForm />
  </section>
{:else}
  {#if found}
    <section class="section rise">
      <div class="section-head">
        <h2>{tr('Поиск')}</h2>
        <button class="btn text small" onclick={() => ((query = ''), (found = null))}>{tr('Очистить')}</button>
      </div>
      {#if found.length}
        <div class="seg-list">
          {#each found as p (p.id)}
            <div class="seg-item row glass">
              <span class="av-shape"><Avatar name={shownName(p)} color={p.color} src={avatarUrl(p)} size={46} /></span>
              <div class="who">
                <span class="name ellipsis">{shownName(p)}</span>
                <span class="nick ellipsis">@{p.nick}</span>
              </div>
              {#if p.relation === 'friend'}
                <span class="chip">{tr('Друг')}</span>
              {:else if p.relation === 'outgoing'}
                <button class="btn glassy small" onclick={() => act(() => removeFriend(p.id))}>{tr('Отменить заявку')}</button>
              {:else if p.relation === 'incoming'}
                <button class="btn filled small" onclick={() => act(() => acceptFriend(p.id))}>{tr('Принять')}</button>
              {:else}
                <button class="btn filled small" onclick={() => act(() => requestFriend(p.id))}>
                  <Icon name="person_add" size={18} />{tr('Добавить')}
                </button>
              {/if}
            </div>
          {/each}
        </div>
      {:else}
        <div class="empty-card glass">
          <p class="muted">{tr('Никого с таким ником.')}</p>
        </div>
      {/if}
    </section>
  {/if}

  {#if chat.inbox.new_items.some((m) => !m.read_at)}
    <section class="section rise">
      <div class="section-head">
        <h2>{tr('Новое в чате')}</h2>
        <span class="count-pill">{chat.inbox.unread_total}</span>
      </div>
      <div class="seg-list">
        {#each chat.inbox.new_items.filter((m) => !m.read_at).slice(0, 6) as m (m.id)}
          {@const svc = WEB_SERVICE_MAP[m.service]}
          <button class="seg-item row glass unread-item" onclick={() => openChat(m.sender_id)}>
            <Avatar name={m.sender_name || m.sender_nick || ''} color={m.sender_color} src={null} size={42} />
            <div class="who">
              <span class="name ellipsis">{m.sender_name || m.sender_nick}</span>
              <span class="nick chat-preview">
                {#if svc}<ServiceGlyph service={svc} size={13} />{/if}
                <span class="ellipsis">{m.kind === 'album' ? tr('Альбом') : tr('Трек')}: {m.title}</span>
              </span>
            </div>
            <span class="btn tonal small"><Icon name="chat_bubble" size={16} />{tr('Открыть')}</span>
          </button>
        {/each}
      </div>
    </section>
  {/if}

  {#if requests.length}
    <section class="section rise">
      <div class="section-head">
        <h2>{tr('Заявки')}</h2>
        <span class="count-pill">{requests.length}</span>
      </div>
      <div class="seg-list">
        {#each requests as p (p.id)}
          <div class="seg-item row glass">
            <span class="av-shape"><Avatar name={shownName(p)} color={p.color} src={avatarUrl(p)} size={46} /></span>
            <div class="who">
              <span class="name ellipsis">{shownName(p)}</span>
              <span class="nick ellipsis">@{p.nick} · {p.relation === 'incoming' ? tr('хочет дружить') : tr('ждёт ответа')}</span>
            </div>
            <div class="row-btns">
              {#if p.relation === 'incoming'}
                <button class="btn filled small" onclick={() => act(() => acceptFriend(p.id))}>{tr('Принять')}</button>
                <button class="btn glassy small" onclick={() => act(() => removeFriend(p.id))}>{tr('Отклонить')}</button>
              {:else}
                <button class="btn glassy small" onclick={() => act(() => removeFriend(p.id))}>{tr('Отменить')}</button>
              {/if}
            </div>
          </div>
        {/each}
      </div>
    </section>
  {/if}

  {#if live.length || recent.length}
    <section class="section">
      <div class="section-head">
        <h2>{live.length ? tr('Сейчас слушают') : tr('Слушали недавно')}</h2>
      </div>
      <div class="cards">
        {#each [...live, ...recent] as p, i (p.id)}
          {@const playing = listeningNow(p, now)}
          {@const at = positionOf(p, now)}
          {@const svc = serviceOf(p)}
          <article class="card glass rise" class:playing style:animation-delay="{i * 45}ms">
            <header>
              <Avatar name={shownName(p)} color={p.color} src={avatarUrl(p)} size={50} live={playing} />
              <div class="who">
                <span class="name ellipsis">{shownName(p)}</span>
                <span class="nick ellipsis">@{p.nick}</span>
              </div>
              <span class="state" class:live={playing}>
                {#if playing}<EqBars size={12} />{/if}
                {playing ? tr('слушает') : ago(p.updated_at, now)}
              </span>
              <button
                class="chat-icon"
                class:has-unread={peerUnreadCount(p.id) > 0}
                onclick={() => openChat(p.id)}
                aria-label={tr('Чат с %s', shownName(p))}
                title={tr('Чат')}
              >
                <Icon name="chat_bubble" size={16} />
                {#if peerUnreadCount(p.id) > 0}
                  <span class="unread-badge">{peerUnreadCount(p.id)}</span>
                {/if}
              </button>
            </header>

            <button
              class="np-well"
              disabled={!p.track_url}
              onclick={() => openLink(p.track_url!, tr('%s слушает', shownName(p)))}
              aria-label="{tr('Включить у себя')}: {p.title}"
            >
              <span class="np-cover">
                <Cover seed={p.id + (p.title ?? '')} color={p.color ?? '#9CC2A2'} src={p.cover_url} />
              </span>
              <span class="np-text">
                <span class="ellipsis np-title">{p.title}</span>
                <span class="ellipsis np-artist">{p.artist ?? ''}</span>
                {#if svc || SERVICE_NAMES[p.service ?? '']}
                  <span class="np-service">
                    {#if svc}<ServiceGlyph service={svc} size={13} />{/if}
                    <span>{SERVICE_NAMES[p.service ?? ''] ?? ''}</span>
                  </span>
                {/if}
              </span>
              {#if p.track_url}
                <span class="np-play" aria-hidden="true"><Icon name="play_arrow" fill size={22} /></span>
              {/if}
            </button>

            {#if playing && at != null && p.duration_ms}
              <div class="progress">
                <WavyProgress value={at / (p.duration_ms / 1000)} playing stroke={3} amplitude={2} wavelength={20} />
                <span class="times">{time(at)} / {time(p.duration_ms / 1000)}</span>
              </div>
            {/if}
          </article>
        {/each}
      </div>
    </section>
  {/if}

  <section class="section rise">
    <div class="section-head">
      <h2>{tr('Все друзья')}</h2>
      <span class="count-pill">{friends.length}</span>
    </div>
    {#if !social.friendsLoaded}
      <Loading tall={false} />
    {:else if friends.length}
      <div class="seg-list friends-grid">
        {#each friends as p (p.id)}
          {@const playing = listeningNow(p, now)}
          <div class="seg-item row glass">
            <Avatar name={shownName(p)} color={p.color} src={avatarUrl(p)} size={44} live={playing} />
            <div class="who">
              <span class="name ellipsis">{shownName(p)}</span>
              <span class="nick ellipsis">@{p.nick}</span>
            </div>
            <span class="seen" class:live={playing}>{playing ? tr('слушает') : p.updated_at ? ago(p.updated_at, now) : ''}</span>
            <button
              class="btn tonal small chat-pill"
              class:has-unread={peerUnreadCount(p.id) > 0}
              onclick={() => openChat(p.id)}
              aria-label={tr('Чат с %s', shownName(p))}
            >
              <Icon name="chat_bubble" size={16} />{tr('Чат')}
              {#if peerUnreadCount(p.id) > 0}
                <span class="unread-badge inline">{peerUnreadCount(p.id)}</span>
              {/if}
            </button>
            {#if confirmRemoveId === p.id}
              <button class="btn tonal small confirm-del" onclick={() => askRemove(p.id)}>
                <Icon name="person_remove" size={16} />{tr('Удалить?')}
              </button>
            {:else}
              <button class="icon-btn s glassy" onclick={() => askRemove(p.id)} aria-label={tr('Удалить')} title={tr('Удалить')}>
                <Icon name="person_remove" size={18} />
              </button>
            {/if}
          </div>
        {/each}
      </div>
    {:else}
      <div class="empty-card glass">
        <p class="muted">{tr('Друзей пока нет — найди их по нику вверху.')}</p>
      </div>
    {/if}
  </section>
{/if}

<style>
  .header-tools {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
  }
  .live-pill {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    height: 38px;
    padding: 0 14px;
    border-radius: var(--r-full);
    background: var(--primary-container);
    color: var(--on-primary-container);
    font-size: 13.5px;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
  }
  .add {
    width: min(100%, 320px);
    height: 52px;
  }

  .signin {
    margin-top: 28px;
    border-radius: var(--r-2xl);
    padding: var(--pad);
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(300px, 420px);
    gap: 36px;
    align-items: center;
  }
  .pitch {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 12px;
  }
  .pitch-badge {
    position: relative;
    width: 72px;
    height: 72px;
    display: grid;
    place-items: center;
  }
  .pitch-badge svg {
    width: 100%;
    height: 100%;
    fill: var(--primary-container);
    animation: spin-slow 28s linear infinite;
  }
  .pitch-icon {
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
  .pitch h2 {
    font-size: clamp(24px, 2.4cqw, 32px);
  }
  .pitch p {
    max-width: 54ch;
  }
  .perks {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-top: 4px;
  }
  .perks .chip {
    height: auto;
    min-height: 34px;
    padding: 6px 14px;
    font-size: 13px;
  }

  .count-pill {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    min-width: 28px;
    height: 26px;
    padding: 0 10px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 9%, transparent);
    color: var(--on-surface-variant);
    font-size: 13px;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
  }

  .cards {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 340px), 1fr));
    gap: var(--gap);
  }
  /* Static radius on glass hosts preserves Chromium backdrop-filter. */
  .card {
    border-radius: var(--r-2xl);
    padding: 20px;
    display: flex;
    flex-direction: column;
    gap: 14px;
  }
  header {
    display: flex;
    align-items: center;
    gap: 12px;
  }
  .who {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
  }
  .name {
    font-weight: 700;
    font-size: 15.5px;
  }
  .nick {
    font-size: 13px;
    color: var(--on-surface-variant);
  }
  .state {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    font-size: 12px;
    font-weight: 700;
    padding: 5px 11px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 8%, transparent);
    color: var(--on-surface-variant);
    white-space: nowrap;
  }
  .state.live {
    background: color-mix(in oklab, var(--primary) 20%, transparent);
    color: var(--primary);
  }

  .np-well {
    display: flex;
    align-items: center;
    gap: 14px;
    padding: 10px;
    border-radius: 18px;
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    text-align: left;
    transition: background-color 200ms var(--ease-emph), transform var(--d-fast) var(--spring-fast);
  }
  .np-well:not(:disabled):hover {
    background: color-mix(in oklab, var(--on-surface) 11%, transparent);
  }
  .np-well:not(:disabled):active {
    transform: scale(0.985);
  }
  .np-cover {
    width: 64px;
    height: 64px;
    flex: none;
    overflow: hidden;
    clip-path: var(--shape-row);
    transition: clip-path var(--d-slow) var(--spring);
  }
  .card.playing .np-cover,
  .np-well:hover .np-cover {
    clip-path: var(--shape-cookie9);
  }
  .np-text {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 1px;
  }
  .np-title {
    font-weight: 700;
    font-size: 15.5px;
  }
  .np-artist {
    font-size: 13.5px;
    color: var(--on-surface-variant);
  }
  .np-service {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    margin-top: 4px;
    font-size: 12px;
    font-weight: 650;
    color: var(--primary);
  }
  .np-play {
    width: 40px;
    height: 40px;
    flex: none;
    display: grid;
    place-items: center;
    border-radius: 50%;
    background: var(--primary);
    color: var(--on-primary);
    transition: transform var(--d-fast) var(--spring-fast);
  }
  .np-well:hover .np-play {
    transform: scale(1.06);
  }

  .progress {
    display: flex;
    align-items: center;
    gap: 12px;
  }
  .times {
    font-size: 12px;
    color: var(--on-surface-variant);
    font-variant-numeric: tabular-nums;
    white-space: nowrap;
  }

  .row {
    display: flex;
    align-items: center;
    gap: 14px;
    padding: 12px 16px;
  }
  .av-shape :global(.avatar .face) {
    border-radius: 0;
    clip-path: var(--shape-cookie12);
  }
  .row-btns {
    display: flex;
    align-items: center;
    gap: 6px;
  }
  .seen {
    font-size: 13px;
    color: var(--on-surface-variant);
    white-space: nowrap;
  }
  .seen.live {
    color: var(--primary);
    font-weight: 700;
  }
  .confirm-del {
    background: var(--error-container);
    color: var(--on-error-container);
  }
  .unread-item {
    width: 100%;
    text-align: left;
  }
  .chat-preview {
    display: flex;
    align-items: center;
    gap: 5px;
    min-width: 0;
  }
  .chat-icon {
    position: relative;
    width: 38px;
    height: 38px;
    flex-shrink: 0;
    border: 0;
    border-radius: 50%;
    display: grid;
    place-items: center;
    background: var(--surface-container-highest);
    color: var(--on-surface);
    cursor: pointer;
    transition: background 0.18s ease, color 0.18s ease, transform 0.15s ease;
  }
  .chat-icon:hover {
    background: color-mix(in srgb, var(--primary) 16%, var(--surface-container-highest));
  }
  .chat-icon:active {
    transform: scale(0.95);
  }
  .chat-icon.has-unread,
  .chat-pill.has-unread {
    background: var(--primary-container);
    color: var(--on-primary-container);
  }
  .chat-pill {
    position: relative;
    gap: 6px;
  }
  .unread-badge {
    position: absolute;
    top: -4px;
    right: -4px;
    min-width: 18px;
    height: 18px;
    padding: 0 5px;
    border-radius: 999px;
    background: var(--primary);
    color: var(--on-primary);
    font-size: 11px;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    line-height: 1;
    pointer-events: none;
  }
  .unread-badge.inline {
    position: static;
  }
  .empty-card {
    padding: 22px 24px;
    border-radius: var(--r-2xl);
  }

  @container page (max-width: 960px) {
    .signin {
      grid-template-columns: minmax(0, 1fr);
    }
  }
  @container page (max-width: 600px) {
    .add {
      width: 100%;
    }
    .row {
      flex-wrap: wrap;
      gap: 10px;
    }
    .row .who {
      flex: 1 1 calc(100% - 64px);
    }
    .row-btns {
      width: 100%;
      justify-content: flex-end;
    }
  }
</style>
