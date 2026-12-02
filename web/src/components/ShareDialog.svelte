<script lang="ts">
  // Modal dialog to send a track or album to one or more YouCloud friends in Music Chat.
  import { tr } from '../lib/i18n.svelte'
  import { chat, closeShareDialog, sendToFriends, WEB_SERVICE_MAP } from '../lib/chat.svelte'
  import { shapePath } from '../lib/shapes'
  import { avatarUrl, shownName, social, socialMessage } from '../lib/social.svelte'
  import { go } from '../lib/state.svelte'
  import { toast } from '../lib/toast.svelte'
  import Avatar from './Avatar.svelte'
  import Cover from './Cover.svelte'
  import Icon from './Icon.svelte'
  import ServiceGlyph from './ServiceGlyph.svelte'

  let dialog = $state<HTMLDialogElement>()
  let filter = $state('')
  let selected = $state<Set<string>>(new Set())
  let sending = $state(false)

  const target = $derived(chat.shareTarget)
  const accepted = $derived(social.friends.filter((f) => f.relation === 'friend'))
  const shown = $derived.by(() => {
    const q = filter.trim().toLowerCase()
    if (!q) return accepted
    return accepted.filter((f) => shownName(f).toLowerCase().includes(q) || f.nick.toLowerCase().includes(q))
  })
  const svc = $derived(target ? WEB_SERVICE_MAP[target.service] : undefined)

  $effect(() => {
    const el = dialog
    if (!el) return
    if (target) {
      filter = ''
      selected = new Set()
      sending = false
      if (!el.open) el.showModal()
    } else if (el.open) {
      el.close()
    }
  })

  function toggleFriend(id: string) {
    const next = new Set(selected)
    if (next.has(id)) next.delete(id)
    else if (next.size < 25) next.add(id)
    selected = next
  }

  async function send() {
    if (!target || !selected.size || sending) return
    sending = true
    try {
      const count = await sendToFriends([...selected], target)
      toast(tr('Отправлено %s', count === 1 ? tr('другу') : tr('%s друзьям', count)))
      closeShareDialog()
    } catch (e) {
      toast(socialMessage(e))
    } finally {
      sending = false
    }
  }
</script>

<dialog
  bind:this={dialog}
  class="glass-overlay share-dialog"
  aria-label={tr('Отправить друзьям')}
  oncancel={(e) => {
    e.preventDefault()
    closeShareDialog()
  }}
  onclick={(e) => {
    if (e.target === dialog) closeShareDialog()
  }}
>
  {#if target}
    <div class="head">
      <div class="badge" aria-hidden="true">
        <svg viewBox="0 0 100 100"><path d={shapePath('cookie9')} /></svg>
        <span class="badge-ic"><Icon name="send" size={22} /></span>
      </div>
      <div class="titles">
        <span class="overline">{tr('Музыкальный чат')}</span>
        <h2 class="headline">{tr('Отправить друзьям')}</h2>
      </div>
      <button type="button" class="icon-btn glassy" onclick={closeShareDialog} aria-label={tr('Закрыть')}>
        <Icon name="close" />
      </button>
    </div>

    <div class="preview">
      <span class="pv-art"><Cover seed={target.itemUrl} color="#9CC2A2" src={target.coverUrl} /></span>
      <div class="pv-meta">
        <span class="pv-kind">
          {#if svc}<ServiceGlyph service={svc} size={13} />{/if}
          {target.kind === 'album' ? tr('Альбом') : tr('Трек')}
        </span>
        <span class="ellipsis pv-title">{target.title}</span>
        {#if target.artist}<span class="ellipsis muted pv-artist">{target.artist}</span>{/if}
      </div>
    </div>

    {#if accepted.length > 5}
      <label class="tonal-field">
        <Icon name="person_search" size={18} />
        <input bind:value={filter} placeholder={tr('Найти друга')} spellcheck="false" />
      </label>
    {/if}

    <div class="friends-list">
      {#if !accepted.length}
        <div class="empty">
          <p class="muted">{tr('У тебя пока нет друзей, которым можно отправить трек')}</p>
          <button
            type="button"
            class="btn tonal small"
            onclick={() => {
              closeShareDialog()
              go('friends')
            }}
          >
            <Icon name="person_add" size={18} />{tr('Найти друзей')}
          </button>
        </div>
      {:else if !shown.length}
        <p class="muted none">{tr('Никого не нашлось')}</p>
      {:else}
        <div class="seg-list compact">
          {#each shown as f (f.id)}
            {@const checked = selected.has(f.id)}
            <button
              type="button"
              class="seg-item friend-row"
              class:on={checked}
              role="checkbox"
              aria-checked={checked}
              onclick={() => toggleFriend(f.id)}
            >
              <span class="av" class:picked={checked}><Avatar name={shownName(f)} color={f.color} src={avatarUrl(f)} size={40} /></span>
              <span class="who">
                <span class="ellipsis f-name">{shownName(f)}</span>
                <span class="ellipsis muted f-nick">@{f.nick}</span>
              </span>
              <span class="check-box" class:on={checked}>
                {#if checked}<Icon name="check" size={16} weight={700} />{/if}
              </span>
            </button>
          {/each}
        </div>
      {/if}
    </div>

    <div class="actions">
      <button type="button" class="btn glassy" onclick={closeShareDialog}>{tr('Отмена')}</button>
      <button type="button" class="btn filled" disabled={!selected.size || sending} onclick={send}>
        <Icon name="send" size={18} />
        {selected.size > 0 ? tr('Отправить (%s)', selected.size) : tr('Отправить')}
      </button>
    </div>
  {/if}
</dialog>

<style>
  .share-dialog {
    width: min(460px, calc(100vw - 24px));
    max-height: min(640px, calc(100dvh - 32px));
    margin: auto;
    padding: 22px;
    border-radius: var(--r-2xl);
    color: var(--on-surface);
    display: none;
    flex-direction: column;
    gap: 14px;
    overflow: hidden;
  }
  .share-dialog[open] {
    display: flex;
  }
  .share-dialog::backdrop {
    background: #0008;
    backdrop-filter: blur(10px);
  }
  .head {
    display: flex;
    align-items: center;
    gap: 14px;
  }
  .badge {
    position: relative;
    width: 48px;
    height: 48px;
    flex: none;
    display: grid;
    place-items: center;
  }
  .badge svg {
    width: 100%;
    height: 100%;
    fill: var(--primary-container);
  }
  .badge-ic {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    color: var(--on-primary-container);
  }
  .titles {
    flex: 1;
    min-width: 0;
  }
  .titles h2 {
    font-size: 21px;
    line-height: 1.1;
  }
  .preview {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 10px 12px;
    border-radius: var(--r-xl);
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
  }
  .pv-art {
    width: 52px;
    height: 52px;
    flex: none;
    overflow: hidden;
    clip-path: var(--shape-row);
  }
  .pv-meta {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 2px;
  }
  .pv-kind {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    font-size: 11px;
    font-weight: 800;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--primary);
  }
  .pv-title {
    font-weight: 700;
    font-size: 14.5px;
  }
  .pv-artist {
    font-size: 13px;
  }
  .friends-list {
    flex: 1;
    min-height: 140px;
    overflow-y: auto;
    scrollbar-width: none;
  }
  .friends-list::-webkit-scrollbar {
    display: none;
  }
  .empty,
  .none {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 12px;
    min-height: 140px;
    text-align: center;
    font-size: 14px;
  }
  .friend-row {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 8px 12px 8px 9px;
    background: color-mix(in oklab, var(--on-surface) 5.5%, transparent);
    text-align: left;
    transition: background-color 160ms var(--ease-emph);
  }
  .friend-row:hover {
    background: color-mix(in oklab, var(--on-surface) 10%, transparent);
  }
  .friend-row.on {
    background: color-mix(in oklab, var(--primary) 16%, transparent);
  }
  .av :global(.face) {
    transition: clip-path var(--d-slow) var(--spring);
  }
  .av.picked :global(.face) {
    border-radius: 0;
    clip-path: var(--shape-cookie9);
  }
  .who {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
  }
  .f-name {
    font-weight: 700;
    font-size: 14.5px;
  }
  .f-nick {
    font-size: 12.5px;
  }
  .check-box {
    width: 26px;
    height: 26px;
    flex: none;
    display: grid;
    place-items: center;
    border-radius: 50%;
    background: color-mix(in oklab, var(--on-surface) 10%, transparent);
    color: var(--on-primary);
    transition: background-color 160ms var(--ease-emph);
  }
  .check-box.on {
    background: var(--primary);
  }
  .actions {
    display: flex;
    justify-content: flex-end;
    gap: 8px;
    padding-top: 2px;
  }
</style>
