// A title set as large as its place allows: the largest font size, up to [max], at which the text
// fits its element's width (no word sticking out) and [height] — one line or several, whatever
// that size makes of it. Measured again when the text changes, the container resizes, the window
// resizes or the fonts arrive.

import type { Action } from 'svelte/action'

export type FitOptions = {
  /** What is set: the action measures again when it changes. */
  text: string
  max: number
  min?: number
  /** The most the text may take up and down, in px; asked again on every measure. */
  height: () => number
}

export const fit: Action<HTMLElement, FitOptions> = (node, initial) => {
  let opts = initial
  // Font-size must apply synchronously during binary search, even if global CSS sets transitions.
  const prevTransition = node.style.getPropertyValue('transition')
  const prevPriority = node.style.getPropertyPriority('transition')
  node.style.setProperty('transition', 'none', 'important')

  const fits = (limit: number) => node.scrollHeight <= limit + 1 && node.scrollWidth <= node.clientWidth + 1

  function measure() {
    const limit = opts.height()
    if (limit <= 0 || node.clientWidth <= 0) return
    let lo = opts.min ?? 14
    let hi = opts.max
    node.style.fontSize = `${hi}px`
    if (fits(limit)) return
    for (let i = 0; i < 10; i++) {
      const mid = (lo + hi) / 2
      node.style.fontSize = `${mid}px`
      if (fits(limit)) lo = mid
      else hi = mid
    }
    node.style.fontSize = `${Math.floor(lo)}px`
  }

  let frame = 0
  const later = () => {
    cancelAnimationFrame(frame)
    frame = requestAnimationFrame(measure)
  }

  const ro = new ResizeObserver(later)
  if (node.parentElement) ro.observe(node.parentElement)
  else ro.observe(node)

  measure()
  later()
  document.fonts?.ready.then(later)
  addEventListener('resize', later)

  return {
    update(next) {
      opts = next
      measure()
      later()
    },
    destroy() {
      cancelAnimationFrame(frame)
      ro.disconnect()
      removeEventListener('resize', later)
      if (prevTransition) node.style.setProperty('transition', prevTransition, prevPriority)
      else node.style.removeProperty('transition')
    },
  }
}
