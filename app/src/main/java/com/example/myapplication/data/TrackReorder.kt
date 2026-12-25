package com.example.myapplication.data

/**
 * Pure, immutable track-reordering engine supporting both single-track moves and multi-select
 * group moves across Downloaded ("Скачанное"), Playlists, and Saved Albums.
 */
object TrackReorder {

    /**
     * Moves a single element from [fromIndex] to [toIndex].
     * Out-of-bounds [toIndex] is clamped into `0..items.lastIndex`.
     * Returns [items] unchanged when [items] has <= 1 element, [fromIndex] is invalid, or
     * [fromIndex] equals the clamped target.
     */
    fun <T> moveItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (items.size <= 1 || fromIndex !in items.indices) return items
        val clampedTo = toIndex.coerceIn(0, items.lastIndex)
        if (fromIndex == clampedTo) return items
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(clampedTo, moved)
        return mutable
    }

    /**
     * Moves every item in [items] whose key (from [keySelector]) is in [selectedKeys] together as
     * a single contiguous block to [targetIndex], preserving the relative order of both selected
     * and unselected items without off-by-one jumps or lost elements.
     *
     * Equivalent to calling the 5-argument [moveGroup] with `anchorIndex = null`.
     */
    fun <T, K> moveGroup(
        items: List<T>,
        selectedKeys: Set<K>,
        targetIndex: Int,
        keySelector: (T) -> K
    ): List<T> = moveGroup(
        items = items,
        selectedKeys = selectedKeys,
        targetIndex = targetIndex,
        anchorIndex = null,
        keySelector = keySelector
    )

    /**
     * Moves every item in [items] whose key is in [selectedKeys] together as a contiguous block to
     * [targetIndex], preserving relative order of selected items and unselected items.
     *
     * Geometry of [targetIndex] (clamped to `0..items.lastIndex`):
     * - Single selected item: matches [moveItem] identically at every index.
     * - Direction pivot: [anchorIndex] (when valid and pointing at a selected item — e.g. the row
     *   grabbed during a live drag gesture), otherwise the index of the first selected item.
     * - Moving UP or gathering (`clampedTarget <= pivot`): inserts the contiguous selected block
     *   immediately BEFORE `items[clampedTarget]`, so its leading edge lands on the targeted slot.
     * - Moving DOWN (`clampedTarget > pivot`): inserts the contiguous selected block immediately
     *   AFTER `items[clampedTarget]`, so its trailing edge steps cleanly past the targeted row
     *   one slot at a time without skipping items or jumping when dragging inside an already
     *   contiguous selection.
     */
    fun <T, K> moveGroup(
        items: List<T>,
        selectedKeys: Set<K>,
        targetIndex: Int,
        anchorIndex: Int?,
        keySelector: (T) -> K
    ): List<T> {
        if (items.size <= 1 || selectedKeys.isEmpty()) return items

        val selectedIndices = ArrayList<Int>()
        val selected = ArrayList<T>()
        val unselected = ArrayList<T>()
        items.forEachIndexed { index, item ->
            if (keySelector(item) in selectedKeys) {
                selectedIndices += index
                selected += item
            } else {
                unselected += item
            }
        }
        if (selected.isEmpty() || unselected.isEmpty()) return items

        val clampedTarget = targetIndex.coerceIn(0, items.lastIndex)
        val pivot = anchorIndex
            ?.takeIf { it in items.indices && keySelector(items[it]) in selectedKeys }
            ?: selectedIndices.first()

        val selectedIndexSet = selectedIndices.toHashSet()
        val insertAt = if (clampedTarget <= pivot) {
            (0 until clampedTarget).count { it !in selectedIndexSet }
        } else {
            (0..clampedTarget).count { it !in selectedIndexSet }
        }.coerceIn(0, unselected.size)

        val result = ArrayList<T>(items.size)
        for (i in 0 until insertAt) result += unselected[i]
        result.addAll(selected)
        for (i in insertAt until unselected.size) result += unselected[i]

        return if (result == items) items else result
    }

    /**
     * Applies a persisted [orderedKeys] ordering onto [items].
     *
     * Items present in [orderedKeys] appear strictly in [orderedKeys] order; stale keys no longer
     * present in [items] are ignored; newly added items absent from [orderedKeys] preserve their
     * relative order from [items] and are placed at the start when [newItemsFirst] is `true`
     * (matching "Скачанное" newest-first behavior) or at the end when `false`.
     */
    fun <T, K> applyOrder(
        items: List<T>,
        orderedKeys: List<K>,
        keySelector: (T) -> K,
        newItemsFirst: Boolean = true
    ): List<T> {
        if (items.size <= 1 || orderedKeys.isEmpty()) return items
        val rank = HashMap<K, Int>(orderedKeys.size * 2)
        orderedKeys.forEachIndexed { index, key ->
            rank.putIfAbsent(key, index)
        }

        val known = ArrayList<Pair<Int, T>>(items.size)
        val unseen = ArrayList<T>()
        for (item in items) {
            val r = rank[keySelector(item)]
            if (r != null) {
                known += r to item
            } else {
                unseen += item
            }
        }
        if (known.isEmpty()) return items
        known.sortBy { it.first }

        val result = ArrayList<T>(items.size)
        if (newItemsFirst) {
            result.addAll(unseen)
            known.forEach { result += it.second }
        } else {
            known.forEach { result += it.second }
            result.addAll(unseen)
        }
        return result
    }
}
