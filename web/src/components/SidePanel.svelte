<script lang="ts">
  // The panel on the right: what friends play right now, the queue, or the lyrics — whichever the
  // player's buttons last asked for.
  import { tr } from '../lib/i18n.svelte'
  import { artistNames, type Service } from '../lib/catalog'
  import { chat, closeChat, openChat, peerUnreadCount } from '../lib/chat.svelte'
  import { openLink } from '../lib/links'
  import { shapePath } from '../lib/shapes'
  import { ago, avatarUrl, listeningNow, shownName, social } from '../lib/social.svelte'
  import { app, currentTrack, go, jump, openPanel, player, remember, type Panel } from '../lib/state.svelte'
  import { queueWindow, revealNow } from '../lib/queueView'
  import Avatar from './Avatar.svelte'
  import ButtonGroup from './ButtonGroup.svelte'
  import ChatThread from './ChatThread.svelte'
  import Cover from './Cover.svelte'
  import EqBars from './EqBars.svelte'
  import Icon from './Icon.svelte'
  import Lyrics from './Lyrics.svelte'
  import ServiceGlyph from './ServiceGlyph.svelte'
  import TrackRow from './TrackRow.svelte'

  const tabs: { value: Panel; label: string }[] = [
    { value: 'friends', label: tr('Друзья') },
    { value: 'queue', label: tr('Очередь') },
    { value: 'lyrics', label: tr('Текст') },
  ]

  let now = $state(Date.now())
  $effect(() => {
    const timer = setInterval(() => (now = Date.now()), 30_000)
    return () => clearInterval(timer)
  })
  // Who plays now first, then who played last, as the app's friends list goes.
  const heard = $derived(
    social.friends
      .filter((p) => p.relation === 'friend' && p.title)
      .sort((a, b) => Number(listeningNow(b, now)) - Number(listeningNow(a, now)))
      .slice(0, 12),
  )
  const quietFriends = $derived(
    social.friends.filter((p) => p.relation === 'friend' && !heard.some((h) => h.id === p.id)),
  )
  const SERVICES: Record<string, Service> = { soundcloud: 'sc', yandex: 'ya', youtube: 'yt', spotify: 'sp' }
  const list = $derived(queueWindow(100))
  // The window's parts: what was played (above the one playing) and what comes.
  const before = $derived(list.ids.slice(0, player.index - list.from))
  const upNext = $derived(list.ids.slice(player.index - list.from + 1))
  const t = $derived(currentTrack())
  let source = $state<string | null>(null)
</script>

<aside class="panel glass-overlay">
  <header>
    <ButtonGroup
      options={tabs}
      value={app.panel}
      size="s"
      stretch
      onchange={(v) => {
        if (v) {
          app.panel = v
          remember('panel', v)
        }
      }}
    />
    <button class="icon-btn s glassy" onclick={() => openPanel(app.panel)} aria-label={tr('Скрыть панель')}>
      <Icon name="close" size={20} />
    </button>
  </header>

  {#if app.panel === 'friends'}
    {#if social.me && chat.activePeerId && !chat.modalOpen}
      <div class="chat-wrap">
        <ChatThread peerId={chat.activePeerId} onback={closeChat} />
      </div>
    {:else}
    <div class="scroll">
      {#if !social.me}
        <div class="signed-out">
          <div class="out-badge" aria-hidden="true">
            <svg viewBox="0 0 100 100"><path d={shapePath('cookie12')} /></svg>
            <span class="out-icon"><Icon name="group" fill size={28} /></span>
          </div>
          <p class="muted">{tr('Войди в аккаунт YouCloud — здесь будет видно, что слушают друзья.')}</p>
          <button class="btn tonal small" onclick={() => go('friends')}><Icon name="login" size={18} />{tr('Войти')}</button>
        </div>
      {:else}
        <p class="overline head">{heard.some((p) => listeningNow(p, now)) ? tr('Сейчас слушают') : tr('Слушали недавно')}</p>
        {#if heard.length}
          <div class="seg-list compact friend-list">
            {#each heard as f (f.id)}
              {@const playing = listeningNow(f, now)}
              {@const svc = SERVICES[f.service ?? '']}
              {@const unread = peerUnreadCount(f.id)}
              <div class="seg-item friend">
                <div class="friend-top">
                  <Avatar name={shownName(f)} color={f.color} src={avatarUrl(f)} size={38} live={playing} />
                  <div class="who">
                    <span class="name ellipsis">{shownName(f)}</span>
                    <span class="nick ellipsis">@{f.nick}</span>
                  </div>
                  {#if playing}
                    <span class="live-chip"><EqBars size={12} /></span>
                  {:else}
                    <span class="ago">{ago(f.updated_at, now)}</span>
                  {/if}
                  <button
                    class="chat-icon-btn"
                    class:has-unread={unread > 0}
                    onclick={() => openChat(f.id)}
                    aria-label={tr('Чат с %s', shownName(f))}
                    title={tr('Чат')}
                  >
                    <Icon name="chat_bubble" size={16} />
                    {#if unread > 0}<span class="unread-num">{unread}</span>{/if}
                  </button>
                </div>
                <button class="np" disabled={!f.track_url} onclick={() => openLink(f.track_url!, tr('%s слушает', shownName(f)))}>
                  <span class="mini-cover"><Cover seed={f.id + f.title} color={f.color ?? '#9CC2A2'} src={f.cover_url} /></span>
                  <span class="np-text">
                    <span class="ellipsis np-title">{f.title}</span>
                    <span class="ellipsis np-artist">{#if svc}<ServiceGlyph service={svc} size={12} />{/if} {f.artist ?? ''}</span>
                  </span>
                  {#if f.track_url}
                    <span class="np-play"><Icon name="play_arrow" fill size={18} /></span>
                  {/if}
                </button>
              </div>
            {/each}
          </div>
        {:else}
          <p class="muted empty">{social.friendsLoaded ? tr('Друзья пока ничего не слушали.') : tr('Загружаю друзей…')}</p>
        {/if}

        {#if quietFriends.length}
          <p class="overline head">{tr('Чаты')}</p>
          <div class="seg-list compact friend-list">
            {#each quietFriends as f (f.id)}
              {@const unread = peerUnreadCount(f.id)}
              <button class="seg-item quiet-row" onclick={() => openChat(f.id)}>
                <Avatar name={shownName(f)} color={f.color} src={avatarUrl(f)} size={34} />
                <div class="who">
                  <span class="name ellipsis">{shownName(f)}</span>
                  <span class="nick ellipsis">@{f.nick}</span>
                </div>
                <span class="chat-icon-btn" class:has-unread={unread > 0}>
                  <Icon name="chat_bubble" size={15} />
                  {#if unread > 0}<span class="unread-num">{unread}</span>{/if}
                </span>
              </button>
            {/each}
          </div>
        {/if}

        <button class="btn tonal small all" onclick={() => go('friends')}>
          {tr('Все друзья')} <Icon name="arrow_forward" size={18} />
        </button>
      {/if}
    </div>
    {/if}
  {:else if app.panel === 'queue'}
    <div class="scroll" use:revealNow={{ pad: 8, key: `${app.panelOpen}:${app.panel}` }}>
      {#if t}
        {#if before.length}
          <p class="overline head">{tr('Ранее')}</p>
          {#each before as id, i (list.from + i + ':' + id)}
            <div class="past"><TrackRow {id} list={player.queue} compact context={player.context} contextId={player.contextId} queueIndex={list.from + i} onplay={() => jump(list.from + i)} /></div>
          {/each}
        {/if}
        <div class="now-slot" data-now>
          <p class="overline now-label">{tr('Сейчас играет')}</p>
          <TrackRow id={t.id} list={player.queue} compact context={player.context} contextId={player.contextId} queueIndex={player.index} />
        </div>
        <div class="queue-head">
          <p class="overline">{tr('Далее')}</p>
          <span class="from ellipsis">{player.wave ? tr('Моя волна') : player.context}</span>
        </div>
        {#each upNext as id, i (player.index + 1 + i + ':' + id)}
          <TrackRow {id} list={player.queue} compact context={player.context} contextId={player.contextId} queueIndex={player.index + 1 + i} onplay={() => jump(player.index + 1 + i)} />
        {:else}
          <p class="muted empty">
            {player.radio ? tr('Радио подбирает следующие треки…') : tr('Очередь закончилась. Включи радио по треку — и музыка не кончится.')}
          </p>
        {/each}
      {:else}
        <p class="muted empty">{tr('Очередь пуста. Включи трек или подборку.')}</p>
      {/if}
    </div>
  {:else}
    <div class="lyrics-wrap">
      {#if t}
        <div class="lyrics-head">
          <span class="mini-cover"><Cover seed={t.id} color={t.color} src={t.cover} /></span>
          <div class="np-text">
            <span class="ellipsis np-title">{t.title}</span>
            <span class="ellipsis np-artist"><ServiceGlyph service={t.service} size={12} /> {artistNames(t)}</span>
          </div>
        </div>
      {/if}
      <Lyrics onsource={(s) => (source = s)} />
      {#if source}<p class="credit muted">{tr('Текст: %s', source)}</p>{/if}
    </div>
  {/if}
</aside>

<style>
  .panel {
    --shadow: var(--overlay-shadow);
    grid-area: side;
    border-radius: var(--r-2xl);
    display: flex;
    flex-direction: column;
    min-height: 0;
    overflow: hidden;
    z-index: 2;
    animation: enter var(--d-spatial) var(--spring);
  }
  @keyframes enter {
    from {
      opacity: 0;
      transform: translateX(24px) scale(0.98);
    }
  }
  header {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 14px 12px 10px 14px;
  }
  header > :global(:first-child) {
    flex: 1;
    min-width: 0;
  }
  .scroll {
    position: relative;
    flex: 1;
    overflow-y: auto;
    padding: 4px 12px 16px;
    mask-image: linear-gradient(transparent, #000 12px, #000 calc(100% - 16px), transparent);
  }
  .head {
    padding: 10px 6px 8px;
  }

  /* ---- Queue ---- */
  .past {
    opacity: 0.55;
    transition: opacity 150ms;
  }
  .past:hover,
  .past:focus-within {
    opacity: 1;
  }
  .now-slot {
    margin: 6px 0 4px;
    padding: 8px 4px 4px;
    border-radius: var(--r-l);
    background: color-mix(in oklab, var(--primary) 10%, transparent);
  }
  .now-label {
    padding: 2px 10px 4px;
    color: var(--primary);
  }
  .queue-head {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    gap: 10px;
    padding: 16px 6px 8px;
  }
  .from {
    font-size: 12.5px;
    color: var(--primary);
    font-weight: 650;
  }

  /* ---- Friends ---- */
  .friend-list {
    margin-bottom: 12px;
  }
  .friend {
    padding: 10px;
    background: color-mix(in oklab, var(--on-surface) 5%, transparent);
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .friend-top {
    display: flex;
    align-items: center;
    gap: 10px;
  }
  .who {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
  }
  .name {
    font-weight: 700;
    font-size: 14px;
  }
  .nick {
    font-size: 12px;
    color: var(--on-surface-variant);
  }
  .live-chip {
    display: inline-flex;
    align-items: center;
    padding: 4px 8px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--primary) 18%, transparent);
    color: var(--primary);
  }
  .ago {
    font-size: 11.5px;
    color: var(--on-surface-variant);
    white-space: nowrap;
  }
  .chat-wrap {
    flex: 1;
    min-height: 0;
    padding: 4px 12px 12px;
    display: flex;
    flex-direction: column;
  }
  .chat-icon-btn {
    position: relative;
    width: 30px;
    height: 30px;
    flex: none;
    display: grid;
    place-items: center;
    border-radius: 50%;
    background: color-mix(in oklab, var(--on-surface) 8%, transparent);
    color: var(--on-surface-variant);
    transition: background-color 160ms, color 160ms;
  }
  .chat-icon-btn:hover,
  .chat-icon-btn.has-unread {
    background: color-mix(in oklab, var(--primary) 18%, transparent);
    color: var(--primary);
  }
  .unread-num {
    position: absolute;
    top: -4px;
    right: -4px;
    min-width: 16px;
    height: 16px;
    padding: 0 4px;
    border-radius: 99px;
    background: var(--primary);
    color: var(--on-primary);
    font-size: 10px;
    font-weight: 800;
    display: grid;
    place-items: center;
    font-variant-numeric: tabular-nums;
  }
  .quiet-row {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 9px 10px;
    background: color-mix(in oklab, var(--on-surface) 5%, transparent);
    text-align: left;
    transition: background-color 180ms var(--ease-emph);
  }
  .quiet-row:hover {
    background: color-mix(in oklab, var(--on-surface) 10%, transparent);
  }
  .np {
    width: 100%;
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 6px;
    border-radius: var(--r-m);
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    text-align: left;
    transition: background-color 200ms var(--ease-emph), transform var(--d-fast) var(--spring-fast);
  }
  .np:not(:disabled):hover {
    background: color-mix(in oklab, var(--on-surface) 11%, transparent);
  }
  .np:not(:disabled):active {
    transform: scale(0.985);
  }
  .mini-cover {
    width: 40px;
    height: 40px;
    clip-path: var(--shape-row);
    overflow: hidden;
    flex: none;
  }
  .np-text {
    display: flex;
    flex-direction: column;
    min-width: 0;
    flex: 1;
  }
  .np-title {
    font-weight: 650;
    font-size: 13.5px;
  }
  .np-artist {
    font-size: 12px;
    color: var(--on-surface-variant);
    display: flex;
    align-items: center;
    gap: 4px;
  }
  .np-play {
    width: 30px;
    height: 30px;
    flex: none;
    border-radius: 50%;
    display: grid;
    place-items: center;
    background: var(--primary);
    color: var(--on-primary);
    opacity: 0.78;
    transition: opacity 150ms, transform var(--d-fast) var(--spring-fast);
  }
  .np:hover .np-play {
    opacity: 1;
    transform: scale(1.06);
  }
  .all {
    width: 100%;
  }
  .empty {
    padding: 12px 6px;
    font-size: 14px;
  }
  .signed-out {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 12px;
    padding: 18px 14px;
    margin-top: 8px;
    border-radius: var(--r-xl);
    background: color-mix(in oklab, var(--on-surface) 5%, transparent);
  }
  .out-badge {
    position: relative;
    width: 56px;
    height: 56px;
    display: grid;
    place-items: center;
  }
  .out-badge svg {
    width: 100%;
    height: 100%;
    fill: var(--primary-container);
  }
  .out-icon {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    color: var(--on-primary-container);
  }

  /* ---- Lyrics ---- */
  .lyrics-wrap {
    flex: 1;
    min-height: 0;
    display: flex;
    flex-direction: column;
    padding: 4px 12px 12px;
  }
  .lyrics-head {
    display: flex;
    gap: 10px;
    align-items: center;
    padding: 8px 10px;
    margin-bottom: 4px;
    border-radius: var(--r-l);
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
  }
  .lyrics-wrap :global(.lyrics) {
    flex: 1;
    min-height: 0;
  }
  .credit {
    font-size: 12px;
    padding: 6px 8px 0;
  }
</style>
