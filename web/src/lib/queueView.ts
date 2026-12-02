// The queue as its lists show it: the whole of it, not only what comes — the tracks already
// played stand above the one playing (dimmed), so any of them can be picked again from the list,
// not only by «Предыдущий». Positions are the queue's own, so a pick jumps to exactly that one.

import { player } from './state.svelte'

/** How many played tracks a list keeps above the one playing, and how many to come under it. */
const BEHIND = 50

/** The part of the queue a list shows: [from] is the first one's position in the queue. */
export function queueWindow(ahead: number): { from: number; ids: string[] } {
  const from = Math.max(0, player.index - BEHIND)
  return { from, ids: player.queue.slice(from, player.index + 1 + ahead) }
}

export type RevealOptions = number | { pad?: number; key?: unknown }

function offsetTopWithin(el: HTMLElement, ancestor: HTMLElement): number | null {
  let top = 0
  let cur: HTMLElement | null = el
  while (cur && cur !== ancestor) {
    top += cur.offsetTop
    cur = cur.offsetParent as HTMLElement | null
  }
  return cur === ancestor ? top : null
}

/**
 * Once the list is drawn, its own scroll (the list's, never the page's) is set so the track
 * playing — the child marked data-now — stands at its top, [pad] under it; what was played is
 * above, a scroll away.
 */
export function revealNow(list: HTMLElement, initial: RevealOptions = 8) {
  let frame = 0
  let lastKey: unknown = undefined

  function align(opts: RevealOptions) {
    const pad = typeof opts === 'number' ? opts : (opts.pad ?? 8)
    cancelAnimationFrame(frame)
    frame = requestAnimationFrame(() => {
      const now = list.querySelector<HTMLElement>('[data-now]')
      if (!now) return
      let box: HTMLElement | null = now.parentElement
      while (box && box !== document.body && !/(auto|scroll)/.test(getComputedStyle(box).overflowY)) box = box.parentElement
      if (!box || box === document.body) return
      // Use layout offset when available so CSS entrance scales (e.g. SidePanel) never skew scrollTop.
      const localTop = offsetTopWithin(now, box)
      if (localTop !== null) {
        box.scrollTop = Math.max(0, localTop - pad)
      } else {
        box.scrollTop += now.getBoundingClientRect().top - box.getBoundingClientRect().top - pad
      }
    })
  }

  lastKey = typeof initial === 'number' ? initial : initial.key
  align(initial)

  return {
    update(next: RevealOptions = 8) {
      const key = typeof next === 'number' ? next : next.key
      if (key === lastKey) return
      lastKey = key
      align(next)
    },
    destroy: () => cancelAnimationFrame(frame),
  }
}
