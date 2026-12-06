package com.example.myapplication.ui

/**
 * Overlay-page back stack over [AppScreen.HOME].
 *
 * [AppScreen.HOME] sits permanently beneath every page and [AppScreen.MIX_DETAIL] is rendered in
 * its own overlay above pages, so neither is stored on the overlay stack: any page at index 0 sits
 * directly over home ([pageUnder] returns `null`).
 *
 * Each overlay screen exists at most once in the stack because [MusicViewModel] holds a single
 * state slot per detail screen; pushing a screen already deeper in the stack moves it to the top
 * so closing never cycles back to an overwritten or cleared screen.
 *
 * When the top page is popped, [lastPopped] keeps `(closedPage to pageUnderIt)` so Compose can
 * still query [pageUnder] for the outgoing `initialState` on the handoff frames immediately after
 * `onClose()` runs.
 */
internal class ScreenBackStack {
    private val stack = ArrayDeque<AppScreen>()
    private var currentScreen: AppScreen = AppScreen.HOME
    private var lastPopped: Pair<AppScreen, AppScreen?>? = null

    val current: AppScreen get() = currentScreen

    private fun isOverlayPage(screen: AppScreen): Boolean =
        screen != AppScreen.HOME && screen != AppScreen.MIX_DETAIL

    /** Pushes an overlay page on top of the current page stack (deduplicating earlier entries). */
    fun push(screen: AppScreen): AppScreen {
        if (screen == AppScreen.HOME) return resetHome()
        if (screen == AppScreen.MIX_DETAIL) return openMix()
        lastPopped = null
        if (stack.lastOrNull() != screen) {
            stack.remove(screen)
            stack.addLast(screen)
        }
        currentScreen = screen
        return currentScreen
    }

    /** Opens a top-level overlay page directly over [AppScreen.HOME], clearing any prior stack. */
    fun replaceRoot(screen: AppScreen): AppScreen {
        if (screen == AppScreen.HOME) return resetHome()
        if (screen == AppScreen.MIX_DETAIL) return openMix()
        lastPopped = null
        stack.clear()
        stack.addLast(screen)
        currentScreen = screen
        return currentScreen
    }

    /** Replaces the stack with a fixed chain over [AppScreen.HOME] (e.g. CHATS -> CHAT). */
    fun replaceChain(vararg screens: AppScreen): AppScreen {
        lastPopped = null
        stack.clear()
        for (s in screens) {
            if (isOverlayPage(s)) {
                stack.remove(s)
                stack.addLast(s)
            }
        }
        currentScreen = stack.lastOrNull() ?: AppScreen.HOME
        return currentScreen
    }

    /** Switches to [AppScreen.MIX_DETAIL] (an overlay above pages, anchored directly to home). */
    fun openMix(): AppScreen {
        lastPopped = null
        stack.clear()
        currentScreen = AppScreen.MIX_DETAIL
        return currentScreen
    }

    /** Returns directly to [AppScreen.HOME], clearing any overlay stack. */
    fun resetHome(): AppScreen {
        lastPopped = null
        stack.clear()
        currentScreen = AppScreen.HOME
        return currentScreen
    }

    /**
     * Closes [screen], returning the screen now active.
     *
     * If [screen] is not currently on top (e.g. a duplicate close call), the stack is left intact
     * so we never accidentally pop the page beneath it.
     */
    fun pop(screen: AppScreen): AppScreen {
        if (screen == AppScreen.MIX_DETAIL) {
            if (currentScreen == AppScreen.MIX_DETAIL) {
                lastPopped = null
                stack.clear()
                currentScreen = AppScreen.HOME
            }
            return currentScreen
        }
        if (screen == AppScreen.HOME) return currentScreen
        if (stack.lastOrNull() != screen) return currentScreen
        stack.removeLast()
        val under = stack.lastOrNull()
        lastPopped = screen to under
        currentScreen = under ?: AppScreen.HOME
        return currentScreen
    }

    /**
     * The overlay page directly underneath [screen], or `null` if [screen] sits directly over
     * [AppScreen.HOME] (or is itself home / mix detail).
     *
     * Still resolves the just-popped screen's underlay during Compose's pull-to-close handoff.
     */
    fun pageUnder(screen: AppScreen?): AppScreen? {
        if (screen == null || !isOverlayPage(screen)) return null
        val index = stack.indexOf(screen)
        if (index >= 0) return if (index > 0) stack[index - 1] else null
        return lastPopped?.takeIf { it.first == screen }?.second
    }
}
