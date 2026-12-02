<script lang="ts">
  // Playable music chat timeline with a YouCloud friend: shared tracks and albums,
  // emoji reactions, 1–5 star ratings, one-click play and quick sharing of the current track.
  import { tick, untrack } from 'svelte'
  import { tr } from '../lib/i18n.svelte'
  import {
    chat,
    deleteMessage,
    displayRatingOf,
    groupedReactions,
    markRead,
    QUICK_EMOJIS,
    RATING_OPTIONS,
    reactToMessage,
    sendToFriends,
    sharePayloadFromTrack,
    WEB_SERVICE_MAP,
    type ChatMessage,
  } from '../lib/chat.svelte'
  import { time } from '../lib/format'
  import { openLink } from '../lib/links'
  import { ago, avatarUrl, shownName, social, socialMessage } from '../lib/social.svelte'
  import { currentTrack } from '../lib/state.svelte'
  import { toast } from '../lib/toast.svelte'
  import Avatar from './Avatar.svelte'
  import Cover from './Cover.svelte'
  import Icon from './Icon.svelte'
  import LoadingIndicator from './LoadingIndicator.svelte'
  import ServiceGlyph from './ServiceGlyph.svelte'

  let { peerId, onback }: { peerId: string; onback: () => void } = $props()

  const peer = $derived(social.friends.find((f) => f.id === peerId))
  const list = $derived(chat.messages[peerId] ?? [])
  const loading = $derived(chat.loadingPeer === peerId && !list.length)
  const myId = $derived(social.me?.id ?? null)
  const curTrack = $derived(currentTrack())
  const curShare = $derived(sharePayloadFromTrack(curTrack))

  let scroller = $state<HTMLDivElement>()
  let pickerFor = $state<string | null>(null)
  let sendingNow = $state(false)

  $effect(() => {
    const id = peerId
    pickerFor = null
    untrack(() => {
      void markRead(id)
    })
  })

  $effect(() => {
    void list.length
    const el = scroller
    if (!el) return
    tick().then(() => {
      el.scrollTop = el.scrollHeight
    })
  })

  async function sendPlaying() {
    if (!curShare || sendingNow) return
    sendingNow = true
    try {
      await sendToFriends([peerId], curShare)
      toast(tr('Трек отправлен'))
    } catch (e) {
      toast(socialMessage(e))
    } finally {
      sendingNow = false
    }
  }

  function playItem(msg: ChatMessage) {
    void openLink(msg.item_url, peer ? shownName(peer) : '')
  }

  function myReaction(msg: ChatMessage) {
    return myId ? msg.reactions?.find((r) => r.user_id === myId) : undefined
  }
</script>

<div class="chat-thread">
  <header class="thread-head">
    <button type="button" class="icon-btn s glassy" onclick={onback} aria-label={tr('Назад')}>
      <Icon name="arrow_back" size={20} />
    </button>
    {#if peer}
      <Avatar name={shownName(peer)} color={peer.color} src={avatarUrl(peer)} size={36} />
      <div class="peer-meta">
        <span class="ellipsis peer-name">{shownName(peer)}</span>
        <span class="ellipsis muted peer-nick">@{peer.nick}</span>
      </div>
    {:else}
      <div class="peer-meta"><span class="peer-name">{tr('Чат')}</span></div>
    {/if}
    {#if curShare}
      <button
        type="button"
        class="btn tonal small send-now"
        disabled={sendingNow}
        onclick={sendPlaying}
        title={tr('Отправить текущий трек')}
      >
        <Icon name="send" size={16} />
        <span class="send-label">{tr('Отправить')}</span>
      </button>
    {/if}
  </header>

  <div class="messages" bind:this={scroller}>
    {#if loading}
      <div class="center"><LoadingIndicator size={40} /></div>
    {:else if !list.length}
      <div class="center empty">
        <Icon name="chat_bubble" size={32} />
        <p class="muted">{tr('Пока пусто — отправь первый трек или альбом через меню «Ещё»')}</p>
      </div>
    {:else}
      {#each list as msg (msg.id)}
        {@const mine = msg.sender_id === myId}
        {@const svc = WEB_SERVICE_MAP[msg.service]}
        {@const grouped = groupedReactions(msg.reactions, myId)}
        {@const rating = displayRatingOf(msg.reactions, myId)}
        {@const ratingInfo = rating ? RATING_OPTIONS.find((r) => r.score === rating) : null}
        {@const mineReact = myReaction(msg)}
        <article class="msg" class:mine>
          <button type="button" class="card" onclick={() => playItem(msg)}>
            <span class="art"><Cover seed={msg.id + msg.title} color={svc === 'ya' ? '#f5b041' : '#80a1c1'} src={msg.cover_url} /></span>
            <span class="body">
              <span class="kicker">
                {#if svc}<ServiceGlyph service={svc} size={12} />{/if}
                {msg.kind === 'album' ? tr('Альбом') : tr('Трек')}
                {#if msg.duration_ms}
                  · {time(msg.duration_ms / 1000)}
                {:else if msg.track_count}
                  · {msg.track_count}
                {/if}
              </span>
              <span class="ellipsis title">{msg.title}</span>
              {#if msg.artist}<span class="ellipsis muted artist">{msg.artist}</span>{/if}
            </span>
            <span class="play-badge"><Icon name="play_arrow" fill size={18} /></span>
          </button>

          <div class="msg-foot">
            <div class="pills">
              {#if ratingInfo}
                <span class="rate-pill" style:--rate-color={ratingInfo.color ?? 'var(--primary)'}>
                  {ratingInfo.score}/5 · {ratingInfo.label}
                </span>
              {/if}
              {#each grouped as g (g.emoji)}
                <button
                  type="button"
                  class="react-pill"
                  class:mine={g.mine}
                  onclick={() => reactToMessage(msg.id, peerId, g.mine ? { clearEmoji: true } : { emoji: g.emoji })}
                >
                  <span>{g.emoji}</span>
                  {#if g.count > 1}<span>{g.count}</span>{/if}
                </button>
              {/each}
              <button
                type="button"
                class="react-add"
                class:on={pickerFor === msg.id}
                onclick={() => (pickerFor = pickerFor === msg.id ? null : msg.id)}
                aria-label={tr('Реакция')}
              >
                <Icon name="add_reaction" size={16} />
              </button>
              {#if mine}
                <button
                  type="button"
                  class="react-del"
                  onclick={() => deleteMessage(msg.id, peerId).catch((e) => toast(socialMessage(e)))}
                  aria-label={tr('Удалить')}
                  title={tr('Удалить')}
                >
                  <Icon name="delete" size={15} />
                </button>
              {/if}
            </div>
            {#if msg.created_at}
              <span class="muted time">{ago(msg.created_at)}</span>
            {/if}
          </div>

          {#if pickerFor === msg.id}
            <div class="picker">
              <div class="emoji-row">
                {#each QUICK_EMOJIS as e (e)}
                  <button
                    type="button"
                    class="e-btn"
                    class:on={mineReact?.emoji === e}
                    onclick={() => {
                      void reactToMessage(msg.id, peerId, mineReact?.emoji === e ? { clearEmoji: true } : { emoji: e })
                      pickerFor = null
                    }}
                  >{e}</button>
                {/each}
              </div>
              <div class="rate-row">
                {#each RATING_OPTIONS as opt (opt.score)}
                  <button
                    type="button"
                    class="r-btn"
                    class:on={mineReact?.rating === opt.score}
                    onclick={() => {
                      void reactToMessage(
                        msg.id,
                        peerId,
                        mineReact?.rating === opt.score ? { clearRating: true } : { rating: opt.score },
                      )
                      pickerFor = null
                    }}
                  >{opt.score}</button>
                {/each}
              </div>
            </div>
          {/if}
        </article>
      {/each}
    {/if}
  </div>
</div>

<style>
  .chat-thread {
    height: 100%;
    min-height: 0;
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .thread-head {
    display: flex;
    align-items: center;
    gap: 10px;
    padding-bottom: 4px;
  }
  .peer-meta {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
  }
  .peer-name {
    font-weight: 700;
    font-size: 14.5px;
  }
  .peer-nick {
    font-size: 12px;
  }
  .send-now {
    height: 34px;
    padding: 0 12px;
    font-size: 12.5px;
  }
  .messages {
    flex: 1;
    min-height: 0;
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: 12px;
    padding: 4px 2px 18px;
    scrollbar-width: none;
  }
  .messages::-webkit-scrollbar {
    display: none;
  }
  .center {
    flex: 1;
    min-height: 180px;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 10px;
    text-align: center;
    padding: 20px;
    color: var(--on-surface-variant);
    font-size: 13.5px;
  }
  .msg {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 5px;
    max-width: 92%;
  }
  .msg.mine {
    align-self: flex-end;
    align-items: flex-end;
  }
  .card {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 9px 10px 9px 9px;
    border-radius: 18px;
    background: color-mix(in oklab, var(--on-surface) 8%, transparent);
    text-align: left;
    max-width: 100%;
    transition: background-color 180ms var(--ease-emph), transform var(--d-fast) var(--spring-fast);
  }
  .mine .card {
    background: color-mix(in oklab, var(--primary) 18%, color-mix(in oklab, var(--on-surface) 5%, transparent));
  }
  .card:hover {
    background: color-mix(in oklab, var(--on-surface) 14%, transparent);
  }
  .mine .card:hover {
    background: color-mix(in oklab, var(--primary) 24%, color-mix(in oklab, var(--on-surface) 6%, transparent));
  }
  .card:active {
    transform: scale(0.98);
  }
  .art {
    width: 48px;
    height: 48px;
    flex: none;
    overflow: hidden;
    clip-path: var(--shape-row);
  }
  .body {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 1px;
  }
  .kicker {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    font-size: 10.5px;
    font-weight: 800;
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: var(--primary);
  }
  .title {
    font-weight: 700;
    font-size: 14px;
  }
  .artist {
    font-size: 12.5px;
  }
  .play-badge {
    width: 32px;
    height: 32px;
    flex: none;
    display: grid;
    place-items: center;
    border-radius: 50%;
    background: var(--primary);
    color: var(--on-primary);
  }

  .msg-foot {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 6px;
    max-width: 100%;
  }
  .pills {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 4px;
  }
  .rate-pill {
    display: inline-flex;
    align-items: center;
    height: 24px;
    padding: 0 9px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--rate-color) 22%, transparent);
    color: var(--on-surface);
    font-size: 11.5px;
    font-weight: 800;
  }
  .react-pill {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    height: 24px;
    padding: 0 8px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--on-surface) 8%, transparent);
    font-size: 12px;
    font-weight: 700;
  }
  .react-pill.mine {
    background: var(--primary-container);
    color: var(--on-primary-container);
  }
  .react-add,
  .react-del {
    width: 24px;
    height: 24px;
    display: grid;
    place-items: center;
    border-radius: 50%;
    color: var(--on-surface-variant);
    transition: background-color 150ms, color 150ms;
  }
  .react-add:hover,
  .react-add.on,
  .react-del:hover {
    background: color-mix(in oklab, var(--on-surface) 10%, transparent);
    color: var(--on-surface);
  }
  .time {
    font-size: 11px;
  }

  .picker {
    display: flex;
    flex-direction: column;
    gap: 6px;
    padding: 8px;
    border-radius: 16px;
    background: color-mix(in oklab, var(--surface-container-highest) 94%, transparent);
    box-shadow: var(--overlay-shadow);
  }
  .emoji-row,
  .rate-row {
    display: flex;
    align-items: center;
    gap: 4px;
  }
  .e-btn,
  .r-btn {
    min-width: 30px;
    height: 28px;
    padding: 0 6px;
    border-radius: 10px;
    font-size: 14px;
    font-weight: 700;
    background: color-mix(in oklab, var(--on-surface) 7%, transparent);
    transition: background-color 140ms, transform var(--d-fast) var(--spring-fast);
  }
  .r-btn {
    font-size: 12px;
    font-variant-numeric: tabular-nums;
  }
  .e-btn:hover,
  .r-btn:hover {
    background: color-mix(in oklab, var(--on-surface) 14%, transparent);
    transform: scale(1.06);
  }
  .e-btn.on,
  .r-btn.on {
    background: var(--primary);
    color: var(--on-primary);
  }

  @media (max-width: 440px) {
    .send-label {
      display: none;
    }
  }
</style>
