<script lang="ts">
  // Modal chat container used on narrow screens or when opened from the Friends page overlay.
  import { tr } from '../lib/i18n.svelte'
  import { chat, closeChat } from '../lib/chat.svelte'
  import ChatThread from './ChatThread.svelte'

  let dialog = $state<HTMLDialogElement>()

  $effect(() => {
    const el = dialog
    if (!el) return
    if (chat.modalOpen && chat.activePeerId) {
      if (!el.open) el.showModal()
    } else if (el.open) {
      el.close()
    }
  })
</script>

<dialog
  bind:this={dialog}
  class="glass-overlay chat-modal"
  aria-label={tr('Музыкальный чат')}
  oncancel={(e) => {
    e.preventDefault()
    closeChat()
  }}
  onclick={(e) => {
    if (e.target === dialog) closeChat()
  }}
>
  {#if chat.modalOpen && chat.activePeerId}
    <ChatThread peerId={chat.activePeerId} onback={closeChat} />
  {/if}
</dialog>

<style>
  .chat-modal {
    width: min(520px, calc(100vw - 20px));
    height: min(680px, calc(100dvh - 28px));
    margin: auto;
    padding: 18px;
    border-radius: var(--r-2xl);
    color: var(--on-surface);
    overflow: hidden;
  }
  .chat-modal[open] {
    display: flex;
    flex-direction: column;
  }
  .chat-modal::backdrop {
    background: #0008;
    backdrop-filter: blur(10px);
  }
</style>
