package com.example.myapplication.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MusicPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val controllerFuture: ListenableFuture<MediaController> =
        MediaController.Builder(
            appContext,
            SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        ).buildAsync()

    private var controller: MediaController? = null
    private var pendingQueueRequest: QueueRequest? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _currentTrack = MutableStateFlow<String?>(null)
    val currentTrack = _currentTrack.asStateFlow()

    private val _currentTrackId = MutableStateFlow<Long?>(null)

    /** The track the player is on. Listening together, the radio and the history go by it. */
    val currentTrackId = _currentTrackId.asStateFlow()

    /**
     * The track shown as playing: [currentTrackId], or, while a crossfade brings the next one in,
     * that one — heard from then, and shown from then. [positionMs], [durationMs] and
     * [livePositionMs] are the shown track's.
     */
    val shownTrackId: StateFlow<Long?> =
        combine(_currentTrackId, SessionBridge.crossfadeIncoming) { id, incoming -> incoming?.mediaId?.toLongOrNull() ?: id }
            .stateIn(scope, SharingStarted.Eagerly, null)

    private val _positionMs = MutableStateFlow(0L)
    val positionMs = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs = _durationMs.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode = _repeatMode.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled = _shuffleEnabled.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering = _isBuffering.asStateFlow()

    // Played to the end of the queue and stopped there: a radio that ran short finds more then.
    private val _ended = MutableStateFlow(false)
    val ended = _ended.asStateFlow()

    /** Set once the controller is connected, so [queueSnapshot] tells the truth. */
    private val _connected = MutableStateFlow(false)
    val connected = _connected.asStateFlow()

    /** The track that failed to play, by its id, until it plays or another comes. */
    private val _failedTrackId = MutableStateFlow<Long?>(null)
    val failedTrackId = _failedTrackId.asStateFlow()

    // Whether the track playing came by itself — the one before ended — rather than being picked.
    private var lastChangeByItself = false

    init {
        controllerFuture.addListener(
            {
                controller = runCatching { controllerFuture.get() }.getOrNull()
                controller?.addListener(playerListener)
                syncState()
                _connected.value = controller != null
                pendingQueueRequest?.let(::playQueue)
                pendingQueueRequest = null
            },
            ContextCompat.getMainExecutor(appContext)
        )

        scope.launch {
            while (true) {
                if (controller?.isPlaying == true) {
                    syncState()
                }
                delay(500)
            }
        }
        // The end of a crossfade: shown playing throughout, whatever the main player does unheard.
        scope.launch { SessionBridge.crossfadeSettling.collect { syncState() } }
        // A crossfade's next track coming in, or taken over: its position and length shown.
        scope.launch { SessionBridge.crossfadeIncoming.collect { syncState() } }
    }

    /** A crossfade's next track coming in, while the player is still on the track before it. */
    private fun incoming(): SessionBridge.CrossfadeIncoming? {
        val incoming = SessionBridge.crossfadeIncoming.value ?: return null
        return incoming.takeIf { controller?.currentMediaItem?.mediaId != it.mediaId }
    }

    /** Where the shown track is in the queue: the incoming one's place while a crossfade brings it in. */
    private fun shownIndex(player: Player): Int {
        val next = player.nextMediaItemIndex
        return if (incoming() != null && next != androidx.media3.common.C.INDEX_UNSET && next in 0 until player.mediaItemCount) {
            next
        } else {
            player.currentMediaItemIndex
        }
    }

    /** Playing, as the listener hears it: a crossfade settling plays on through the other player. */
    private fun heardPlaying(player: Player) =
        player.isPlaying || (SessionBridge.crossfadeSettling.value && player.playWhenReady)

    private fun heardLoading(player: Player) =
        player.playbackState == Player.STATE_BUFFERING && !SessionBridge.crossfadeSettling.value

    /** [tracks] from [startIndex], from [startPositionMs] into it; paused there unless [playWhenReady]. */
    fun playQueue(tracks: List<QueueTrack>, startIndex: Int, startPositionMs: Long = 0L, playWhenReady: Boolean = true) {
        if (tracks.isEmpty()) return

        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val player = controller
        if (player == null) {
            pendingQueueRequest = QueueRequest(tracks, safeIndex, startPositionMs, playWhenReady)
            return
        }

        val items = tracks.map(::toMediaItem)
        player.setMediaItems(items, safeIndex, startPositionMs.coerceAtLeast(0L))
        expect(tracks)
        player.prepare()
        if (playWhenReady) player.play() else player.pause()
        syncState()
    }

    /** Playing or paused, as said, rather than the other way round from where it is. */
    fun setPlaying(playing: Boolean) {
        controller?.let { player -> if (playing) player.play() else player.pause() }
    }

    /**
     * The speed, its pitch kept: listening together nudges it a few percent to catch up with the
     * host or let it catch up, too slightly to be heard.
     */
    fun setSpeed(speed: Float) {
        controller?.setPlaybackSpeed(speed)
    }

    /**
     * Rearranges the queue around whatever is playing right now, leaving the item under the
     * playhead untouched. [playQueue] cannot do this: `setMediaItems` replaces the whole timeline,
     * so the current track restarts from zero and the listener hears a gap even if the caller
     * seeks back afterwards. Here only the items before and after the current one are swapped out,
     * which ExoPlayer handles without interrupting decoding.
     *
     * Returns false when the reorder cannot be done safely — no controller yet, an empty timeline,
     * or a new queue whose [newIndex] is not the track currently playing. The caller is expected
     * to fall back to [playQueue] in that case.
     */
    fun reorderQueueKeepingCurrent(tracks: List<QueueTrack>, newIndex: Int): Boolean {
        if (tracks.isEmpty()) return false
        val player = controller ?: return false
        val count = player.mediaItemCount
        if (count == 0) return false
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex !in 0 until count) return false

        val safeIndex = newIndex.coerceIn(0, tracks.lastIndex)
        // Bail out unless the caller really is keeping the playing track in place; otherwise the
        // item we preserve would not be the one it thinks sits at safeIndex.
        val playingId = player.currentMediaItem?.mediaId ?: return false
        if (tracks[safeIndex].id.toString() != playingId) return false

        // Rebuilt around the playing item in an order that a TV's queue takes too: the Cast player
        // places a change by the item it finds at that index in the queue it last heard of from
        // the TV, which lags behind what was just asked of it. So every index below still points
        // at the item it means there — the ones after go, then the ones before are put in ahead of
        // the playing one (still at currentIndex), then the old ones before it go (still 0 until
        // currentIndex), and the ones after are added at the end, by no index at all. Done the
        // other way round, a radio started from the track playing on the TV lost all it added,
        // and the track couldn't be skipped.
        if (currentIndex + 1 < count) player.removeMediaItems(currentIndex + 1, count)

        val before = tracks.subList(0, safeIndex).map(::toMediaItem)
        val after = tracks.subList(safeIndex + 1, tracks.size).map(::toMediaItem)
        if (before.isNotEmpty()) player.addMediaItems(currentIndex, before)
        if (currentIndex > 0) player.removeMediaItems(0, currentIndex)
        if (after.isNotEmpty()) player.addMediaItems(after)

        expect(tracks)
        syncState()
        return true
    }

    fun updateQueue(tracks: List<QueueTrack>) {
        val player = controller ?: return
        // The track playing, and the one a crossfade is bringing in, are left as they are: an item
        // swapped for another (its download done, its address found) starts again from nought — a
        // track liked in the wave was heard over again once it ended. The service finds a
        // downloaded file for them by itself. On a TV nothing is swapped: the Cast player swaps
        // by an index that may point at another item by then.
        val playing = player.currentMediaItemIndex
        val shown = shownIndex(player)
        val casting = AudioOutputs.castingTo.value != null

        val countBeforeAdd = player.mediaItemCount
        val toAdd = ArrayList<MediaItem>()
        tracks.forEachIndexed { index, track ->
            if (index < countBeforeAdd) {
                if (casting || index == playing || index == shown) return@forEachIndexed
                val oldItem = player.getMediaItemAt(index)
                val newUri = track.url
                if (newUri.isNotEmpty()) {
                    val oldUriStr = oldItem.localConfiguration?.uri?.toString() ?: ""
                    val normOld = if (oldUriStr.startsWith("file://")) oldUriStr.substring(7) else oldUriStr
                    val normNew = if (newUri.startsWith("file://")) newUri.substring(7) else newUri
                    if (normOld != normNew || oldItem.mediaId != track.id.toString()) {
                        val newItem = toMediaItem(track)
                        player.replaceMediaItem(index, newItem)
                    }
                }
            } else {
                toAdd += toMediaItem(track)
            }
        }
        // Batch tail additions into one RPC so Cast doesn't receive N separate add calls while its count lags.
        if (toAdd.isNotEmpty()) {
            player.addMediaItems(toAdd)
        }
        // Remove excess tail items if new list is shorter than old queue
        while (player.mediaItemCount > tracks.size && player.mediaItemCount - 1 != playing) {
            player.removeMediaItem(player.mediaItemCount - 1)
        }
        expect(tracks)
    }

    // The queue as the app last laid it out, and how many times it has been put right since.
    private var expected: List<QueueTrack> = emptyList()
    private var mendings = 0
    private var mending: kotlinx.coroutines.Job? = null

    private fun expect(tracks: List<QueueTrack>) {
        expected = tracks
        mendings = 0
    }

    /**
     * On a TV, puts back the tracks missing from the end of the queue: the TV drops what is added
     * to its queue before it has loaded the queue itself (a radio's next tracks, asked for the
     * moment it starts), and says so only by the queue it then reports. Looked at once the TV's
     * queue has stood still a moment, so a change still on its way isn't taken for one lost. A
     * queue that differs other than by a missing end is left alone — it was changed on purpose.
     */
    private fun mendQueueSoon() {
        mending?.cancel()
        if (AudioOutputs.castingTo.value == null) return
        mending = scope.launch {
            delay(MEND_AFTER_MS)
            val player = controller ?: return@launch
            val wanted = expected
            val count = player.mediaItemCount
            if (count == 0 || count >= wanted.size || mendings >= MAX_MENDINGS) return@launch
            for (i in 0 until count) {
                if (player.getMediaItemAt(i).mediaId != wanted[i].id.toString()) return@launch
            }
            mendings++
            player.addMediaItems(wanted.drop(count).map(::toMediaItem))
        }
    }

    /**
     * Keeps the playing track and puts [next] after it, in place of whatever came after it (and
     * before it): a guest listening together has the host's next tracks queued, so they load
     * ahead and follow on by themselves. What is the same already stays, loaded as it is.
     */
    fun replaceUpcoming(next: List<QueueTrack>): Boolean {
        val player = controller ?: return false
        if (player.mediaItemCount == 0) return false
        // The host's queue, not this one's to put right.
        expect(emptyList())
        val current = player.currentMediaItemIndex
        if (current in 1..player.mediaItemCount) player.removeMediaItems(0, current)
        val queued = (1 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
        val wanted = next.map { it.id.toString() }
        val same = queued.zip(wanted).takeWhile { (a, b) -> a == b }.size
        if (same == queued.size && same == wanted.size) return true
        if (1 + same < player.mediaItemCount) player.removeMediaItems(1 + same, player.mediaItemCount)
        val added = next.drop(same).map(::toMediaItem)
        if (added.isNotEmpty()) player.addMediaItems(added)
        return true
    }

    /** The ids of the next [count] tracks, as the player will come to them. */
    fun upcomingIds(count: Int): List<Long> {
        if (count <= 0) return emptyList()
        val player = controller ?: return emptyList()
        val timeline = player.currentTimeline
        val itemCount = player.mediaItemCount
        if (timeline.isEmpty || itemCount == 0) return emptyList()
        // Repeating one track, "next" is still the next one.
        val repeat = if (player.repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_OFF else player.repeatMode
        val ids = ArrayList<Long>(count)
        val start = player.currentMediaItemIndex
        if (start !in 0 until timeline.windowCount) return emptyList()
        var index = start
        repeat(count) {
            index = timeline.getNextWindowIndex(index, repeat, player.shuffleModeEnabled)
            if (index == androidx.media3.common.C.INDEX_UNSET || index == start || index !in 0 until itemCount) return ids
            player.getMediaItemAt(index).mediaId.toLongOrNull()?.let(ids::add)
        }
        return ids
    }

    /** Whether [trackId] is the track loaded, ready to sound the moment it is played. */
    fun isReadyFor(trackId: Long): Boolean {
        val player = controller ?: return false
        return player.currentMediaItem?.mediaId == trackId.toString() && player.playbackState == Player.STATE_READY
    }

    /** Whether it is to play, loaded or not yet: what play and pause set. */
    fun wantsToPlay(): Boolean = controller?.playWhenReady == true

    /** Whether the track playing came on by itself, the one before having ended; not picked. */
    fun changedByItself(): Boolean = lastChangeByItself

    fun togglePlayPause() {
        controller?.let { player ->
            if (player.isPlaying) player.pause() else player.play()
        }
    }

    /** To [positionMs] in the shown track: the one coming in, while a crossfade brings it in. */
    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        val safePos = positionMs.coerceAtLeast(0L)
        if (incoming() != null) {
            val shown = shownIndex(player)
            if (shown in 0 until player.mediaItemCount) player.seekTo(shown, safePos) else player.seekTo(safePos)
        } else {
            player.seekTo(safePos)
        }
        _positionMs.value = safePos
    }

    /** To [positionMs] in the track the player is on, whatever is shown: listening together keeps to it. */
    fun seekPlayerTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    /**
     * Where the shown track is right now, to the millisecond: [positionMs] is only sampled twice a
     * second, too coarse to keep a music video's lips on the words. Main thread only.
     */
    fun livePositionMs(): Long =
        SessionBridge.crossfadeIncoming.value?.position?.invoke()?.coerceAtLeast(0L)
            ?: controller?.currentPosition?.coerceAtLeast(0L)
            ?: _positionMs.value

    /** Where the player is in its own track, whatever is shown. Main thread only. */
    fun playerPositionMs(): Long = controller?.currentPosition?.coerceAtLeast(0L) ?: _positionMs.value

    fun skipNext() {
        controller?.let { player ->
            if (!seekPastIncoming(player, next = true)) player.seekToNextMediaItem()
            if (player.playbackState == Player.STATE_ENDED || player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            player.play()
        }
    }

    /**
     * While a crossfade brings the next track in, "next" and "previous" go from it, as shown: on to
     * the track after it, or back to its start, or (in its first seconds) to the track before. False
     * when no crossfade is under way.
     */
    private fun seekPastIncoming(player: Player, next: Boolean): Boolean {
        if (incoming() == null) return false
        val timeline = player.currentTimeline
        val count = player.mediaItemCount
        if (timeline.isEmpty || count == 0) return false
        val shown = shownIndex(player)
        if (shown !in 0 until count || shown !in 0 until timeline.windowCount) return false
        if (next) {
            val repeat = if (player.repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_OFF else player.repeatMode
            val after = timeline.getNextWindowIndex(shown, repeat, player.shuffleModeEnabled)
            if (after != androidx.media3.common.C.INDEX_UNSET && after in 0 until count) {
                player.seekTo(after, 0L)
            } else {
                player.seekTo(shown, 0L)
            }
        } else {
            val current = player.currentMediaItemIndex
            if (livePositionMs() > 5_000 || current !in 0 until count) {
                player.seekTo(shown, 0L)
            } else {
                player.seekTo(current, 0L)
            }
        }
        return true
    }

    /**
     * Back to the start of the track once it has played a few seconds, else to the track before,
     * as every player does. How many seconds is the service's player's to say (5, there), so the
     * notification's and the car's buttons behave the same.
     */
    fun skipPrevious() {
        controller?.let { player ->
            if (!seekPastIncoming(player, next = false)) player.seekToPrevious()
            player.play()
        }
    }

    /** Whether there is a track to move to that way: the queue's next, or the one before. */
    fun hasNeighbourTrack(next: Boolean): Boolean {
        val player = controller ?: return false
        return if (next) player.hasNextMediaItem() else player.hasPreviousMediaItem()
    }

    /**
     * To the next track or the one before — the track before however far into this one: swiping
     * the cover back means the track, not its start.
     */
    fun skipToNeighbourTrack(next: Boolean) {
        controller?.let { player ->
            if (!seekPastIncoming(player, next)) {
                if (next) player.seekToNextMediaItem() else player.seekToPreviousMediaItem()
            }
            player.play()
        }
    }

    fun cycleRepeatMode() {
        val nextMode = when (_repeatMode.value) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller?.repeatMode = nextMode
        _repeatMode.value = nextMode
    }

    fun toggleShuffle() {
        val enabled = !_shuffleEnabled.value
        _shuffleEnabled.value = enabled
    }

    /**
     * Plays the queued track [trackId] from its start, where it stands in the queue: the queue
     * itself is left as it is, as a skip leaves it. False when the track isn't queued.
     */
    fun playQueuedItem(trackId: Long): Boolean {
        val player = controller ?: return false
        val id = trackId.toString()
        val index = (0 until player.mediaItemCount).firstOrNull { player.getMediaItemAt(it).mediaId == id } ?: return false
        player.seekTo(index, 0L)
        player.play()
        return true
    }

    /** Re-prepares the current item from [positionMs], e.g. after switching a Spotify track's audio source. */
    fun reloadCurrentTrack(positionMs: Long = 0L) {
        val player = controller ?: return
        val idx = player.currentMediaItemIndex
        if (idx !in 0 until player.mediaItemCount) return
        val item = player.getMediaItemAt(idx)
        player.replaceMediaItem(idx, item)
        player.seekTo(idx, positionMs.coerceAtLeast(0L))
        player.prepare()
        player.play()
    }

    fun currentMediaItemIndex(): Int {
        val player = controller ?: return -1
        val idx = player.currentMediaItemIndex
        return if (idx in 0 until player.mediaItemCount) idx else -1
    }

    private fun effectiveCount(player: Player): Int =
        if (AudioOutputs.castingTo.value != null) maxOf(player.mediaItemCount, expected.size) else player.mediaItemCount

    fun moveMediaItem(fromIndex: Int, toIndex: Int) {
        val player = controller
        if (player != null && fromIndex != toIndex &&
            fromIndex in 0 until player.mediaItemCount &&
            toIndex in 0 until player.mediaItemCount
        ) {
            player.moveMediaItem(fromIndex, toIndex)
        }
        if (fromIndex != toIndex && fromIndex in expected.indices && toIndex in expected.indices) {
            expected = expected.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
            mendings = 0
        }
    }

    /** Inserts [track] at [index] without disturbing the currently playing item. */
    fun insertMediaItem(index: Int, track: QueueTrack): Boolean {
        val player = controller ?: return false
        val safeIndex = index.coerceIn(0, player.mediaItemCount)
        expected = expected.toMutableList().apply {
            add(index.coerceIn(0, size), track)
        }
        mendings = 0
        player.addMediaItem(safeIndex, toMediaItem(track))
        syncState()
        return true
    }

    /** Inserts [tracks] as a single batch at [index] without disturbing the currently playing item. */
    fun insertMediaItems(index: Int, tracks: List<QueueTrack>): Boolean {
        if (tracks.isEmpty()) return true
        val player = controller ?: return false
        val safeIndex = index.coerceIn(0, player.mediaItemCount)
        expected = expected.toMutableList().apply {
            addAll(index.coerceIn(0, size), tracks)
        }
        mendings = 0
        player.addMediaItems(safeIndex, tracks.map(::toMediaItem))
        syncState()
        return true
    }

    /** Appends [track] to the end of the queue without disturbing the currently playing item. */
    fun appendMediaItem(track: QueueTrack): Boolean {
        val player = controller ?: return false
        expected = expected + track
        mendings = 0
        player.addMediaItem(toMediaItem(track))
        syncState()
        return true
    }

    /**
     * Removes the item at [index] cleanly across every edge case:
     * - single-item queue: stops and clears the player;
     * - removing before/after current: leaves playback uninterrupted;
     * - removing current with a next item: advances cleanly, preserving play/pause state;
     * - removing current when it is the last item: wraps to 0 on REPEAT_MODE_ALL or steps back to previous.
     */
    fun removeMediaItemAt(index: Int): Boolean {
        val player = controller ?: return false
        val count = effectiveCount(player)
        if (index !in 0 until count) return false
        if (index in expected.indices) {
            expected = expected.toMutableList().apply { removeAt(index) }
            mendings = 0
        }
        val playerCount = player.mediaItemCount
        if (index !in 0 until playerCount) {
            syncState()
            return true
        }
        if (playerCount == 1) {
            mending?.cancel()
            expected = emptyList()
            player.stop()
            player.clearMediaItems()
            syncState()
            return true
        }
        val currentIdx = player.currentMediaItemIndex
        val wasPlaying = player.playWhenReady
        when {
            index == currentIdx && index == playerCount - 1 -> {
                val targetIdx = if (player.repeatMode == Player.REPEAT_MODE_ALL) 0 else (index - 1).coerceAtLeast(0)
                player.removeMediaItem(index)
                if (player.mediaItemCount > 0) {
                    player.seekTo(targetIdx.coerceIn(0, player.mediaItemCount - 1), 0L)
                    player.prepare()
                    player.playWhenReady = wasPlaying
                }
            }
            index == currentIdx -> {
                player.removeMediaItem(index)
                if (player.playbackState == Player.STATE_ENDED || player.playbackState == Player.STATE_IDLE) {
                    player.prepare()
                }
                player.playWhenReady = wasPlaying
            }
            else -> {
                player.removeMediaItem(index)
            }
        }
        syncState()
        return true
    }

    /** Removes the half-open range `[fromIndex, toIndex)` without interrupting items outside it. */
    fun removeMediaItemsRange(fromIndex: Int, toIndex: Int): Boolean {
        val player = controller ?: return false
        val count = effectiveCount(player)
        val from = fromIndex.coerceIn(0, count)
        val to = toIndex.coerceIn(from, count)
        if (from >= to) return false
        if (from < expected.size) {
            val expTo = to.coerceIn(from, expected.size)
            expected = expected.toMutableList().apply { subList(from, expTo).clear() }
            mendings = 0
        }
        val playerFrom = from.coerceIn(0, player.mediaItemCount)
        val playerTo = to.coerceIn(playerFrom, player.mediaItemCount)
        if (playerFrom < playerTo) {
            player.removeMediaItems(playerFrom, playerTo)
        }
        syncState()
        return true
    }

    /** Stops playback and clears the entire queue. */
    fun clearQueue() {
        pendingQueueRequest = null
        mending?.cancel()
        expected = emptyList()
        mendings = 0
        controller?.let { player ->
            player.stop()
            player.clearMediaItems()
        }
        syncState()
    }

    fun getNextMediaItemIndex(): Int {
        return controller?.nextMediaItemIndex ?: -1
    }

    /**
     * The playback service's queue as it stands. It outlives the screen: reopened while music
     * plays, the app finds its queue here rather than starting from nothing.
     */
    fun queueSnapshot(): List<QueueItem> {
        val player = controller ?: return emptyList()
        return (0 until player.mediaItemCount).mapNotNull { index ->
            val item = player.getMediaItemAt(index)
            val id = item.mediaId.toLongOrNull() ?: return@mapNotNull null
            QueueItem(
                id = id,
                uri = item.localConfiguration?.uri?.toString(),
                title = item.mediaMetadata.title?.toString(),
                artist = item.mediaMetadata.artist?.toString(),
                artworkUrl = item.mediaMetadata.artworkUri?.toString(),
                durationMs = item.mediaMetadata.durationMs ?: 0L
            )
        }
    }

    fun release() {
        scope.cancel()
        controller?.removeListener(playerListener)
        controller = null
        MediaController.releaseFuture(controllerFuture)
    }

    private fun playQueue(request: QueueRequest) {
        playQueue(request.tracks, request.startIndex, request.startPositionMs, request.playWhenReady)
    }

    private fun toMediaItem(track: QueueTrack): MediaItem {
        val builder = MediaItem.Builder()
            .setUri(track.url)
            .setMediaId(track.id.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .apply {
                        track.artworkUrl?.let { setArtworkUri(Uri.parse(it)) }
                        if (track.durationMs > 0L) setDurationMs(track.durationMs)
                        if (track.leadArtist != null || track.source != null || track.link != null) {
                            setExtras(android.os.Bundle().apply {
                                track.leadArtist?.let { putString(PlayLog.EXTRA_LEAD_ARTIST, it) }
                                track.source?.let { putString(PlayLog.EXTRA_SOURCE, it) }
                                track.link?.let { putString(com.example.myapplication.data.social.NowPlayingPublisher.EXTRA_LINK, it) }
                            })
                        }
                    }
                    .build()
            )
        
        if (track.url.startsWith("soundcloud://") || track.url.startsWith("ytlive://") || track.url.contains("m3u8")) {
            builder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
        }
        return builder.build()
    }

    private fun syncState() {
        val player = controller
        if (player == null || player.mediaItemCount == 0) {
            _isPlaying.value = false
            _positionMs.value = 0L
            _durationMs.value = 0L
            _isBuffering.value = false
            _currentTrack.value = null
            _currentTrackId.value = null
            _ended.value = false
            return
        }
        _isPlaying.value = heardPlaying(player)
        val incoming = SessionBridge.crossfadeIncoming.value
        _positionMs.value = incoming?.position?.invoke()?.coerceAtLeast(0L) ?: player.currentPosition.coerceAtLeast(0L)
        _durationMs.value = incoming?.durationMs ?: player.duration.coerceAtLeast(0L)
        _currentTrack.value =
            player.currentMediaItem?.mediaMetadata?.title?.toString()
        _currentTrackId.value = player.currentMediaItem?.mediaId?.toLongOrNull()
        _repeatMode.value = player.repeatMode
        _isBuffering.value = heardLoading(player)
        _ended.value = player.playbackState == Player.STATE_ENDED
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = controller?.let(::heardPlaying) ?: isPlaying
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) _failedTrackId.value = null
            syncState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            lastChangeByItself = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
            _failedTrackId.value = null
            syncState()
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _failedTrackId.value = controller?.currentMediaItem?.mediaId?.toLongOrNull()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = repeatMode
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncState()
            mendQueueSoon()
        }
    }

    data class QueueTrack(
        val id: Long,
        val url: String,
        val title: String,
        val artist: String,
        val artworkUrl: String?,
        val durationMs: Long = 0L,
        // For "Итоги" (see PlayLog): the first artist alone, and the track's service.
        val leadArtist: String? = null,
        val source: String? = null,
        // The track's page, for friends to play it too (see NowPlayingPublisher).
        val link: String? = null
    )

    data class QueueItem(
        val id: Long,
        val uri: String?,
        val title: String?,
        val artist: String?,
        val artworkUrl: String?,
        val durationMs: Long = 0L
    )

    private companion object {
        // Tries at putting the end of one queue back: a TV that keeps refusing is left as it is.
        const val MAX_MENDINGS = 4
        const val MEND_AFTER_MS = 2_500L
    }

    private data class QueueRequest(
        val tracks: List<QueueTrack>,
        val startIndex: Int,
        val startPositionMs: Long = 0L,
        val playWhenReady: Boolean = true
    )
}
