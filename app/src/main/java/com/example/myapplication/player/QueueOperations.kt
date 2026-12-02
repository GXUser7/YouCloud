package com.example.myapplication.player

import java.net.URI

/**
 * Pure JVM state transitions for queue operations (remove, play-next, add-to-queue, clear-up-next,
 * reorder, radio tail reconciliation, initial scroll index, and Listen Together guest URL checks).
 *
 * Kept free of Android framework dependencies so every edge case is unit-tested directly on the JVM.
 */
internal object QueueOperations {

    data class RemoveResult<T>(
        val updatedQueue: List<T>,
        val removedItem: T,
        val removedWasCurrent: Boolean,
        /** Index of the track that should be current in [updatedQueue], or -1 when empty/unknown. */
        val newCurrentIndex: Int,
        /** True when the last track was removed while playing with repeat-all off: step back to previous. */
        val shouldAdvanceToPrevious: Boolean = false,
        /** True when the last track was removed while playing with repeat-all on: wrap to index 0. */
        val shouldWrapToFirst: Boolean = false
    )

    sealed interface InsertAction {
        /** Queue was empty or idle: start playback directly with this track. */
        data object StartPlaying : InsertAction

        /** Track is already the currently playing item: no mutation needed. */
        data object AlreadyPlaying : InsertAction

        /** Track is already sitting at the requested position: no mutation needed. */
        data object AlreadyAtTarget : InsertAction

        /** Insert brand-new item at [index] in the player timeline. */
        data class InsertAt(val index: Int) : InsertAction

        /** Move existing item from [fromIndex] to [toIndex] in the player timeline. */
        data class Move(val fromIndex: Int, val toIndex: Int) : InsertAction
    }

    data class InsertResult<T>(
        val updatedQueue: List<T>,
        val action: InsertAction,
        val newCurrentIndex: Int
    )

    data class ClearUpNextResult<T>(
        val keptQueue: List<T>,
        val removedItems: List<T>,
        val removeFromIndex: Int,
        val removeToIndexExclusive: Int
    )

    enum class TimelineNodeKind {
        HISTORY,
        CURRENT,
        PINNED_UPCOMING,
        UPCOMING
    }

    data class RestoreResult<T>(
        val updatedQueue: List<T>,
        val insertIndex: Int,
        val newCurrentIndex: Int,
        /** True when the queue was empty before restore, so playback must start directly. */
        val needsStartPlaying: Boolean
    )

    data class RestoreBatchResult<T>(
        val updatedQueue: List<T>,
        val insertIndex: Int,
        val itemsToInsert: List<T>
    )

    /** Classifies a row on Variant C's vertical timeline rail. */
    fun classifyTimelineNode(
        index: Int,
        currentIndex: Int,
        trackId: Long,
        isRadioActive: Boolean,
        pinnedIds: Set<Long>
    ): TimelineNodeKind = when {
        currentIndex >= 0 && index == currentIndex -> TimelineNodeKind.CURRENT
        currentIndex >= 0 && index < currentIndex -> TimelineNodeKind.HISTORY
        isRadioActive && trackId in pinnedIds -> TimelineNodeKind.PINNED_UPCOMING
        else -> TimelineNodeKind.UPCOMING
    }

    /**
     * Restores a single previously removed track at [targetIndex] for Undo.
     * Returns null if a track with the same ID is already present in [queue].
     */
    fun <T> restoreTrackAt(
        queue: List<T>,
        currentIndex: Int,
        track: T,
        targetIndex: Int,
        idOf: (T) -> Long
    ): RestoreResult<T>? {
        val trackId = idOf(track)
        if (queue.any { idOf(it) == trackId }) return null
        if (queue.isEmpty()) {
            return RestoreResult(
                updatedQueue = listOf(track),
                insertIndex = 0,
                newCurrentIndex = 0,
                needsStartPlaying = true
            )
        }
        val safeIndex = targetIndex.coerceIn(0, queue.size)
        val mutable = queue.toMutableList()
        mutable.add(safeIndex, track)
        val newCurrent = when {
            currentIndex !in queue.indices -> -1
            safeIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }
        return RestoreResult(
            updatedQueue = mutable,
            insertIndex = safeIndex,
            newCurrentIndex = newCurrent,
            needsStartPlaying = false
        )
    }

    /**
     * Restores a batch of tracks previously cleared by [clearUpNext], placing them immediately
     * after [currentIndex] while skipping any IDs that are already present in [queue].
     */
    fun <T> restoreClearedUpNext(
        queue: List<T>,
        currentIndex: Int,
        removedTracks: List<T>,
        idOf: (T) -> Long
    ): RestoreBatchResult<T>? {
        if (removedTracks.isEmpty()) return null
        val existingIds = queue.mapTo(HashSet()) { idOf(it) }
        val fresh = ArrayList<T>(removedTracks.size)
        for (item in removedTracks) {
            if (existingIds.add(idOf(item))) {
                fresh.add(item)
            }
        }
        if (fresh.isEmpty()) return null
        val insertIndex = if (currentIndex in queue.indices) {
            (currentIndex + 1).coerceIn(0, queue.size)
        } else {
            queue.size
        }
        val mutable = queue.toMutableList()
        mutable.addAll(insertIndex, fresh)
        return RestoreBatchResult(
            updatedQueue = mutable,
            insertIndex = insertIndex,
            itemsToInsert = fresh
        )
    }

    fun <T> removeAt(
        queue: List<T>,
        removeIndex: Int,
        currentIndex: Int,
        repeatAll: Boolean = false
    ): RemoveResult<T>? {
        if (removeIndex !in queue.indices) return null
        val removed = queue[removeIndex]
        val updated = ArrayList<T>(queue.size - 1)
        for (i in queue.indices) {
            if (i != removeIndex) updated.add(queue[i])
        }
        if (updated.isEmpty()) {
            return RemoveResult(
                updatedQueue = emptyList(),
                removedItem = removed,
                removedWasCurrent = currentIndex == removeIndex,
                newCurrentIndex = -1
            )
        }
        if (currentIndex !in queue.indices) {
            return RemoveResult(
                updatedQueue = updated,
                removedItem = removed,
                removedWasCurrent = false,
                newCurrentIndex = -1
            )
        }
        return when {
            removeIndex < currentIndex -> RemoveResult(
                updatedQueue = updated,
                removedItem = removed,
                removedWasCurrent = false,
                newCurrentIndex = currentIndex - 1
            )
            removeIndex > currentIndex -> RemoveResult(
                updatedQueue = updated,
                removedItem = removed,
                removedWasCurrent = false,
                newCurrentIndex = currentIndex
            )
            // Removing the currently playing item while there is a track after it: next track slides into place.
            removeIndex < queue.lastIndex -> RemoveResult(
                updatedQueue = updated,
                removedItem = removed,
                removedWasCurrent = true,
                newCurrentIndex = removeIndex
            )
            // Removing the currently playing last item in a multi-item queue.
            repeatAll -> RemoveResult(
                updatedQueue = updated,
                removedItem = removed,
                removedWasCurrent = true,
                newCurrentIndex = 0,
                shouldWrapToFirst = true
            )
            else -> RemoveResult(
                updatedQueue = updated,
                removedItem = removed,
                removedWasCurrent = true,
                newCurrentIndex = updated.lastIndex,
                shouldAdvanceToPrevious = true
            )
        }
    }

    fun <T> playNext(
        queue: List<T>,
        currentIndex: Int,
        track: T,
        idOf: (T) -> Long
    ): InsertResult<T> {
        if (queue.isEmpty() || currentIndex !in queue.indices) {
            return InsertResult(
                updatedQueue = listOf(track),
                action = InsertAction.StartPlaying,
                newCurrentIndex = 0
            )
        }
        val trackId = idOf(track)
        if (idOf(queue[currentIndex]) == trackId) {
            return InsertResult(
                updatedQueue = queue,
                action = InsertAction.AlreadyPlaying,
                newCurrentIndex = currentIndex
            )
        }
        val existing = queue.indexOfFirst { idOf(it) == trackId }
        if (existing == currentIndex + 1) {
            return InsertResult(
                updatedQueue = queue,
                action = InsertAction.AlreadyAtTarget,
                newCurrentIndex = currentIndex
            )
        }
        if (existing >= 0) {
            val mutable = queue.toMutableList()
            val moved = mutable.removeAt(existing)
            // If removed from before currentIndex, currentIndex shifts left by 1, so (newCurrent + 1) == currentIndex.
            val targetIndex = if (existing < currentIndex) currentIndex else currentIndex + 1
            val newCurrent = if (existing < currentIndex) currentIndex - 1 else currentIndex
            mutable.add(targetIndex, moved)
            return InsertResult(
                updatedQueue = mutable,
                action = InsertAction.Move(fromIndex = existing, toIndex = targetIndex),
                newCurrentIndex = newCurrent
            )
        }
        val insertIndex = currentIndex + 1
        val mutable = queue.toMutableList()
        mutable.add(insertIndex, track)
        return InsertResult(
            updatedQueue = mutable,
            action = InsertAction.InsertAt(insertIndex),
            newCurrentIndex = currentIndex
        )
    }

    fun <T> addToQueue(
        queue: List<T>,
        currentIndex: Int,
        track: T,
        idOf: (T) -> Long
    ): InsertResult<T> {
        if (queue.isEmpty() || currentIndex !in queue.indices) {
            return InsertResult(
                updatedQueue = listOf(track),
                action = InsertAction.StartPlaying,
                newCurrentIndex = 0
            )
        }
        val trackId = idOf(track)
        if (idOf(queue[currentIndex]) == trackId) {
            return InsertResult(
                updatedQueue = queue,
                action = InsertAction.AlreadyPlaying,
                newCurrentIndex = currentIndex
            )
        }
        val existing = queue.indexOfFirst { idOf(it) == trackId }
        if (existing == queue.lastIndex) {
            return InsertResult(
                updatedQueue = queue,
                action = InsertAction.AlreadyAtTarget,
                newCurrentIndex = currentIndex
            )
        }
        if (existing >= 0) {
            val mutable = queue.toMutableList()
            val moved = mutable.removeAt(existing)
            val targetIndex = queue.lastIndex
            mutable.add(targetIndex, moved)
            val newCurrent = if (existing < currentIndex) currentIndex - 1 else currentIndex
            return InsertResult(
                updatedQueue = mutable,
                action = InsertAction.Move(fromIndex = existing, toIndex = targetIndex),
                newCurrentIndex = newCurrent
            )
        }
        val mutable = queue.toMutableList()
        mutable.add(track)
        return InsertResult(
            updatedQueue = mutable,
            action = InsertAction.InsertAt(queue.size),
            newCurrentIndex = currentIndex
        )
    }

    fun <T> clearUpNext(queue: List<T>, currentIndex: Int): ClearUpNextResult<T>? {
        if (currentIndex !in queue.indices || currentIndex >= queue.lastIndex) return null
        val kept = queue.subList(0, currentIndex + 1).toList()
        val removed = queue.subList(currentIndex + 1, queue.size).toList()
        return ClearUpNextResult(
            keptQueue = kept,
            removedItems = removed,
            removeFromIndex = currentIndex + 1,
            removeToIndexExclusive = queue.size
        )
    }

    fun <T> moveItem(queue: List<T>, fromIndex: Int, toIndex: Int): List<T>? {
        if (fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) return null
        val mutable = queue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    /**
     * Keeps a radio/My Wave session's tail marker valid after queue edits (removal, clear-up-next,
     * reorder). Returns null only if the queue is now completely empty.
     */
    fun <T> reconcileRadioTailId(
        updatedQueue: List<T>,
        currentTailId: Long?,
        idOf: (T) -> Long
    ): Long? {
        if (updatedQueue.isEmpty()) return null
        if (currentTailId != null && updatedQueue.any { idOf(it) == currentTailId }) {
            return currentTailId
        }
        return idOf(updatedQueue.last())
    }

    /**
     * Computes the initial LazyColumn item index so the queue sheet opens positioned on the
     * currently playing track without a visible jump, accounting for optional header items.
     */
    fun initialQueueScrollIndex(
        queueSize: Int,
        currentQueueIndex: Int,
        headerCount: Int
    ): Int {
        if (queueSize <= 0 || currentQueueIndex !in 0 until queueSize) return 0
        val safeHeaders = headerCount.coerceAtLeast(0)
        // When track 0 is playing, keep the top header visible right above it.
        if (currentQueueIndex == 0) return 0
        return currentQueueIndex + safeHeaders
    }

    private val YT_VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
    private val YANDEX_TRACK_ID = Regex("^[0-9]+(?::[0-9]+)?$")
    private val SOUNDCLOUD_TRACK_ID = Regex("^[0-9]{1,18}$")

    /**
     * Validates a host-provided direct stream URL or playback hint for a Listen Together guest.
     * Restricts schemes and hosts so a peer can never inject local files or arbitrary endpoints.
     *
     * For Spotify tracks, accepts the host's resolved audio source regardless of guest sign-in so
     * both devices play the exact same underlying recording in sync.
     */
    fun validateGuestStreamUrl(
        hostUrl: String?,
        isSpotify: Boolean,
        isYandex: Boolean,
        hasYandexToken: Boolean,
        hasSoundCloudClientId: Boolean
    ): String? {
        val raw = hostUrl?.takeIf { it.isNotBlank() } ?: return null
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase()

        fun isYandexDirectHttps(): Boolean =
            scheme == "https" && host != null && (host == "yandex.net" || host.endsWith(".yandex.net"))

        fun isSoundCloudDirectHttps(): Boolean =
            scheme == "https" && host != null && (host == "sndcdn.com" || host.endsWith(".sndcdn.com"))

        if (isYandex && !hasYandexToken) {
            return if (isYandexDirectHttps()) raw else null
        }

        if (isSpotify) {
            if (isYandexDirectHttps() || isSoundCloudDirectHttps()) return raw
            if (scheme == "ytmusic" && host == "track") {
                val vid = uri.path?.removePrefix("/")?.substringBefore('/')
                if (vid != null && YT_VIDEO_ID.matches(vid)) return raw
            }
            if (scheme == "yandex" && host == "track" && hasYandexToken) {
                val yid = uri.path?.removePrefix("/")?.substringBefore('/')
                if (yid != null && YANDEX_TRACK_ID.matches(yid)) return raw
            }
            if (scheme == "soundcloud" && host == "track" && hasSoundCloudClientId) {
                val scId = uri.path?.removePrefix("/")?.substringBefore('/')
                if (scId != null && SOUNDCLOUD_TRACK_ID.matches(scId)) return raw
            }
            return null
        }

        return null
    }
}
