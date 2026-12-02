<script lang="ts">
  import { toasts } from '../lib/toast.svelte'
</script>

<div class="stack" aria-live="polite">
  {#each toasts as t (t.id)}
    <div class="snack glass-overlay">
      <span class="dot" aria-hidden="true"></span>
      <span>{t.text}</span>
    </div>
  {/each}
</div>

<style>
  .stack {
    position: fixed;
    left: 50%;
    bottom: 92px;
    translate: -50% 0;
    z-index: 40;
    display: flex;
    flex-direction: column;
    gap: 8px;
    align-items: center;
    pointer-events: none;
  }
  .snack {
    display: inline-flex;
    align-items: center;
    gap: 10px;
    max-width: min(560px, 90vw);
    padding: 12px 18px 12px 14px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--surface-container-highest) 88%, transparent);
    color: var(--on-surface);
    font-weight: 600;
    font-size: 14px;
    box-shadow: var(--overlay-shadow);
    animation: in var(--d-spatial) var(--spring-fast);
  }
  .dot {
    width: 8px;
    height: 8px;
    flex: none;
    border-radius: 50%;
    background: var(--primary);
  }
  @keyframes in {
    from {
      opacity: 0;
      transform: translateY(16px) scale(0.92);
    }
  }
</style>
