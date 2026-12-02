@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package com.example.myapplication.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.media3.common.Player
import com.example.myapplication.data.SoundCloudTrack
import com.example.myapplication.data.liveVideoId
import com.example.myapplication.data.spotifyId
import com.example.myapplication.data.youTubeVideoId
import com.example.myapplication.i18n.tr
import com.example.myapplication.player.QueueOperations
import com.example.myapplication.player.QueueOperations.TimelineNodeKind
import com.example.myapplication.together.TogetherState
import com.example.myapplication.ui.theme.AppShapes
import com.example.myapplication.ui.theme.Display
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val TimelineAutoScrollEdge = 170.dp
private val TimelineAutoScrollSpeed = 6.dp
private const val TimelineSwapIntervalMs = 90L
private const val QueueUndoDurationMs = 4_000L

private val CurrentNodeShape: Shape by lazy { PolygonShape(MaterialShapes.Sunny) }
private val WaveTailNodeShape: Shape by lazy { PolygonShape(MaterialShapes.Cookie9Sided) }

/**
 * Variant C ("Лента времени") queue sheet:
 * - Read-only top header (drag handle + title, tabular Display counter, context/mode chip; zero top buttons).
 * - Continuous vertical timeline rail connecting history (dashed), current track (Sunny node + tonal card),
 *   user-pinned tracks in radio/My Wave (accent node + chip), upcoming stream, and Wave tail footer.
 * - Opens anchored to the currently playing track; supports tap-to-jump, long-press context menu,
 *   one-tap remove, swipe-left-to-dismiss with Undo, and dedicated drag-handle reorder with edge auto-scroll.
 * - Compact single frosted bottom pill in the thumb zone with Shuffle/Repeat morph toggles, jump-to-current,
 *   and mode-aware primary CTA (Normal / My Wave / Listen Together Guest & Host / Google Cast).
 */
@Composable
internal fun QueueTimelinePanel(
    activeQueue: List<SoundCloudTrack>,
    currentTrack: SoundCloudTrack,
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    pinnedQueueIds: Set<Long>,
    queueUndo: MusicViewModel.QueueUndoEvent?,
    waveRefilling: Boolean,
    activeRadioKind: ActiveRadioKind?,
    togetherState: TogetherState,
    castingTo: String?,
    playingFrom: String?,
    onDismiss: () -> Unit,
    onReorder: ((Int, Int) -> Unit)?,
    onPlayTrack: (SoundCloudTrack) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onClearUpNext: () -> Unit,
    onUndoQueue: () -> Unit,
    onDismissQueueUndo: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onRequestMoreWave: () -> Unit,
    onDisconnectCast: () -> Unit,
    onOpenTogether: () -> Unit,
    sheetOffset: () -> Float,
    onSheetDragStart: () -> Unit,
    onSheetDrag: (Float) -> Float,
    onSheetRelease: (Float) -> Unit,
    backHandlerEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val downloadedIds = LocalDownloadedIds.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val coroutineScope = rememberCoroutineScope()

    val isRadioActive = activeRadioKind != null
    val isTogetherGuest = togetherState is TogetherState.Joined
    val isTogetherHost = togetherState is TogetherState.Hosting
    val isCasting = castingTo != null

    val currentQueueIndex = remember(activeQueue, currentTrack.id) {
        activeQueue.indexOfFirst { it.id == currentTrack.id }
    }
    val hasUpNext = currentQueueIndex >= 0 && currentQueueIndex < activeQueue.lastIndex

    // Header sits above the LazyColumn, so track indices match LazyColumn item indices 1:1.
    val initialScrollIndex = remember {
        QueueOperations.initialQueueScrollIndex(
            queueSize = activeQueue.size,
            currentQueueIndex = currentQueueIndex,
            headerCount = 0
        )
    }
    val lazyListState = rememberLazyListState(initialFirstVisibleItemIndex = initialScrollIndex)
    var scrolledToCurrent by remember { mutableStateOf(currentQueueIndex >= 0) }
    LaunchedEffect(activeQueue, currentTrack.id) {
        if (!scrolledToCurrent) {
            val idx = activeQueue.indexOfFirst { it.id == currentTrack.id }
            if (idx >= 0) {
                val target = QueueOperations.initialQueueScrollIndex(
                    queueSize = activeQueue.size,
                    currentQueueIndex = idx,
                    headerCount = 0
                )
                lazyListState.scrollToItem(target)
                scrolledToCurrent = true
            }
        }
    }

    val isCurrentVisible by remember(currentQueueIndex) {
        derivedStateOf {
            if (currentQueueIndex < 0) return@derivedStateOf true
            lazyListState.layoutInfo.visibleItemsInfo.any { it.index == currentQueueIndex }
        }
    }

    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var grabOffset by remember { mutableFloatStateOf(0f) }
    var autoScroll by remember { mutableFloatStateOf(0f) }
    var lastSwapAt by remember { mutableLongStateOf(0L) }

    val latestActiveQueue by rememberUpdatedState(activeQueue)
    val latestOnReorder by rememberUpdatedState(onReorder)

    val settleDrag: () -> Unit = {
        val from = draggedIndex
        val now = System.currentTimeMillis()
        val queue = latestActiveQueue
        if (from != null && now - lastSwapAt >= TimelineSwapIntervalMs) {
            val info = lazyListState.layoutInfo
            val y = pointerY
            val target = info.visibleItemsInfo.firstOrNull { candidate ->
                candidate.index in queue.indices &&
                    candidate.index != from &&
                    y >= candidate.offset &&
                    y <= candidate.offset + candidate.size
            }
            if (target != null) {
                latestOnReorder?.invoke(from, target.index)
                draggedIndex = target.index
                lastSwapAt = now
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }
    val latestSettleDrag by rememberUpdatedState(settleDrag)

    LaunchedEffect(autoScroll) {
        if (autoScroll == 0f) return@LaunchedEffect
        while (currentCoroutineContext().isActive) {
            withFrameNanos { }
            val consumed = lazyListState.scrollBy(autoScroll)
            latestSettleDrag()
            if (consumed == 0f) break
        }
    }

    // Auto-dismiss Undo pill after 4 seconds of inactivity.
    LaunchedEffect(queueUndo?.id) {
        if (queueUndo != null) {
            delay(QueueUndoDurationMs)
            onDismissQueueUndo()
        }
    }
    var lastShownUndo by remember { mutableStateOf(queueUndo) }
    if (queueUndo != null) lastShownUndo = queueUndo

    BackHandler(enabled = backHandlerEnabled, onBack = onDismiss)

    val sheetScroll = remember(onSheetDragStart, onSheetDrag, onSheetRelease) {
        object : NestedScrollConnection {
            private var nestedDragActive = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && sheetOffset() > 0f) {
                    if (!nestedDragActive) {
                        nestedDragActive = true
                        onSheetDragStart()
                    }
                    return Offset(0f, onSheetDrag(available.y))
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    if (!nestedDragActive || sheetOffset() == 0f) {
                        nestedDragActive = true
                        onSheetDragStart()
                    }
                    return Offset(0f, onSheetDrag(available.y))
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                nestedDragActive = false
                if (sheetOffset() > 0f) {
                    onSheetRelease(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val scrollToCurrent: () -> Unit = {
        if (currentQueueIndex >= 0) {
            val target = QueueOperations.initialQueueScrollIndex(
                queueSize = activeQueue.size,
                currentQueueIndex = currentQueueIndex,
                headerCount = 0
            )
            coroutineScope.launch {
                lazyListState.animateScrollToItem(target)
            }
        }
    }

    val queueKeys = remember(activeQueue) {
        val counts = HashMap<Long, Int>(activeQueue.size)
        activeQueue.map { track ->
            val seen = counts[track.id] ?: 0
            counts[track.id] = seen + 1
            if (seen == 0) "queue-${track.id}" else "queue-${track.id}-$seen"
        }
    }

    val sheetSurfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val railDashEffect = remember(density) {
        with(density) { PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f) }
    }

    Card(
        shape = AppShapes.bottomSheet,
        colors = CardDefaults.cardColors(containerColor = sheetSurfaceColor),
        modifier = modifier
            // Keep taps inside the sheet from hitting the scrim behind it.
            .pointerInput(Unit) {}
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Read-only top area: drag handle + compact header (zero action buttons / zero ⋮).
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            val velocity = VelocityTracker()
                            detectVerticalDragGestures(
                                onDragStart = { startOffset ->
                                    velocity.resetTracking()
                                    velocity.addPosition(android.os.SystemClock.uptimeMillis(), startOffset)
                                    onSheetDragStart()
                                },
                                onVerticalDrag = { change, dy ->
                                    velocity.addPosition(change.uptimeMillis, change.position)
                                    change.consume()
                                    onSheetDrag(dy)
                                },
                                onDragEnd = { onSheetRelease(velocity.calculateVelocity().y) },
                                onDragCancel = { onSheetRelease(0f) }
                            )
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp, 5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f))
                        )
                    }

                    QueueReadOnlyHeader(
                        queueSize = activeQueue.size,
                        currentIndex = currentQueueIndex,
                        activeRadioKind = activeRadioKind,
                        togetherState = togetherState,
                        castingTo = castingTo,
                        playingFrom = playingFrom
                    )
                }

                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .nestedScroll(sheetScroll),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 14.dp,
                        top = 4.dp,
                        bottom = 132.dp + navBarBottom
                    ),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    if (activeQueue.isEmpty()) {
                        item(key = "queue-empty") {
                            QueueEmptyStateCard()
                        }
                    }

                    itemsIndexed(activeQueue, key = { index, _ -> queueKeys[index] }) { index, trackItem ->
                        val currentIndex by rememberUpdatedState(index)
                        val nodeKind = QueueOperations.classifyTimelineNode(
                            index = index,
                            currentIndex = currentQueueIndex,
                            trackId = trackItem.id,
                            isRadioActive = isRadioActive,
                            pinnedIds = pinnedQueueIds
                        )
                        val isCurrent = nodeKind == TimelineNodeKind.CURRENT
                        val isThisDragged = currentIndex == draggedIndex
                        val hasNextLine = index < activeQueue.lastIndex || (isRadioActive && activeQueue.isNotEmpty())
                        val nextNodeKind = if (index < activeQueue.lastIndex) {
                            QueueOperations.classifyTimelineNode(
                                index = index + 1,
                                currentIndex = currentQueueIndex,
                                trackId = activeQueue[index + 1].id,
                                isRadioActive = isRadioActive,
                                pinnedIds = pinnedQueueIds
                            )
                        } else {
                            null
                        }

                        val scale by animateFloatAsState(
                            targetValue = if (isThisDragged) 1.03f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "timelineDragScale"
                        )

                        TimelineTrackRow(
                            track = trackItem,
                            nodeKind = nodeKind,
                            nextNodeKind = nextNodeKind,
                            isFirst = index == 0,
                            hasNextLine = hasNextLine,
                            isPlaying = isCurrent && isPlaying,
                            isDownloaded = trackItem.id in downloadedIds,
                            isThisDragged = isThisDragged,
                            anyRowDragged = draggedIndex != null,
                            canReorder = onReorder != null,
                            showQuickRemove = !isCurrent,
                            dashEffect = railDashEffect,
                            onTap = {
                                if (!isCurrent && draggedIndex == null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPlayTrack(trackItem)
                                }
                            },
                            onLongPress = {
                                if (draggedIndex == null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    openTrackMenu(
                                        trackItem,
                                        TrackMenuExtra(
                                            onRemoveFromQueue = { onRemoveTrack(currentIndex) }
                                        )
                                    )
                                }
                            },
                            onRemove = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRemoveTrack(currentIndex)
                            },
                            onDragHandleStart = { startYInHandle, handleHeightPx ->
                                val info = lazyListState.layoutInfo
                                val me = info.visibleItemsInfo.firstOrNull { it.index == currentIndex }
                                if (me != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggedIndex = currentIndex
                                    val startYInRow = ((me.size - handleHeightPx) / 2f).coerceAtLeast(0f) + startYInHandle
                                    grabOffset = startYInRow
                                    pointerY = me.offset + startYInRow
                                }
                            },
                            onDragHandleMove = { dy ->
                                if (draggedIndex == null) return@TimelineTrackRow
                                val bounds = lazyListState.layoutInfo
                                pointerY = (pointerY + dy).coerceIn(
                                    bounds.viewportStartOffset.toFloat(),
                                    bounds.viewportEndOffset.toFloat()
                                )
                                settleDrag()

                                val top = bounds.viewportStartOffset.toFloat()
                                val bottom = bounds.viewportEndOffset.toFloat()
                                val edge = with(density) { TimelineAutoScrollEdge.toPx() }
                                val step = with(density) { TimelineAutoScrollSpeed.toPx() }
                                autoScroll = when {
                                    pointerY > bottom - edge -> step
                                    pointerY < top + edge -> -step
                                    else -> 0f
                                }
                            },
                            onDragHandleEnd = {
                                draggedIndex = null
                                autoScroll = 0f
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isThisDragged) 2f else 0f)
                                .graphicsLayer {
                                    translationY = if (isThisDragged) {
                                        val me = lazyListState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.index == currentIndex }
                                        if (me != null) pointerY - grabOffset - me.offset else 0f
                                    } else {
                                        0f
                                    }
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = if (draggedIndex != null && !isThisDragged) 0.58f else 1f
                                }
                                .then(if (isThisDragged) Modifier else Modifier.animateItem())
                        )
                    }

                    if (isRadioActive && activeQueue.isNotEmpty()) {
                        item(key = "wave-tail") {
                            WaveTailTimelineItem(
                                refilling = waveRefilling,
                                enabled = !isTogetherGuest && !waveRefilling,
                                onRequestMore = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRequestMoreWave()
                                }
                            )
                        }
                    }
                }
            }

            // Bottom thumb zone: gradient fade + floating Undo pill + single frosted dock pill.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.38f to sheetSurfaceColor.copy(alpha = 0.88f),
                            1f to sheetSurfaceColor
                        )
                    )
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedVisibility(
                        visible = queueUndo != null,
                        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(180)),
                        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(160))
                    ) {
                        val undoEvent = lastShownUndo
                        if (undoEvent != null) {
                            QueueUndoPill(
                                message = undoEvent.message,
                                onUndo = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onUndoQueue()
                                }
                            )
                        }
                    }

                    QueueBottomDock(
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        isRadioActive = isRadioActive,
                        isTogetherGuest = isTogetherGuest,
                        isCasting = isCasting,
                        waveRefilling = waveRefilling,
                        hasUpNext = hasUpNext,
                        hasCurrentTrack = currentQueueIndex >= 0,
                        isCurrentVisible = isCurrentVisible,
                        onToggleShuffle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleShuffle()
                        },
                        onCycleRepeat = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCycleRepeat()
                        },
                        onJumpToCurrent = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scrollToCurrent()
                        },
                        onClearUpNext = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClearUpNext()
                        },
                        onRequestMoreWave = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRequestMoreWave()
                        },
                        onDisconnectCast = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDisconnectCast()
                        },
                        onOpenTogether = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenTogether()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueReadOnlyHeader(
    queueSize: Int,
    currentIndex: Int,
    activeRadioKind: ActiveRadioKind?,
    togetherState: TogetherState,
    castingTo: String?,
    playingFrom: String?
) {
    val isRadio = activeRadioKind != null
    val countText = when {
        isRadio && currentIndex >= 0 -> "${currentIndex + 1} · ∞"
        isRadio -> "∞"
        queueSize > 0 && currentIndex >= 0 -> "${currentIndex + 1}/$queueSize"
        else -> queueSize.toString()
    }

    val radioLabel = activeRadioLabel(activeRadioKind)
    val modeChip: Pair<ImageVector, String>? = when {
        castingTo != null -> Icons.Rounded.CastConnected to castingTo
        togetherState is TogetherState.Joined -> Icons.Rounded.WifiTethering to tr("Вместе · %s", togetherState.host.name)
        togetherState is TogetherState.Hosting -> {
            val label = if (togetherState.guests.isNotEmpty()) {
                tr("Ведущий · %s", togetherState.guests.size.toString())
            } else {
                tr("Вместе")
            }
            Icons.Rounded.WifiTethering to label
        }
        radioLabel != null -> Icons.Rounded.Waves to radioLabel
        playingFrom == "downloads" -> ServiceIcons.OnPhone to tr("Скачано")
        else -> null
    }
    val chipAccent = castingTo != null || activeRadioKind != null || togetherState is TogetherState.Hosting

    val subtitleText: String? = when {
        togetherState is TogetherState.Joined -> tr("Порядком управляет %s", togetherState.host.name)
        (castingTo != null || togetherState is TogetherState.Hosting) && radioLabel != null -> radioLabel
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 18.dp, top = 2.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = tr("Очередь"),
                style = TextStyle(
                    fontFamily = Display,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    letterSpacing = (-0.4).sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text(
                    text = countText,
                    style = TextStyle(
                        fontFamily = Display,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (modeChip != null) {
                val chipBg = if (chipAccent) {
                    PanelColors.accent.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
                }
                val chipFg = if (chipAccent) {
                    PanelColors.accent
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = chipBg,
                    contentColor = chipFg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = modeChip.first,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = modeChip.second,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (subtitleText != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun activeRadioLabel(kind: ActiveRadioKind?): String? = when (kind) {
    ActiveRadioKind.YANDEX_WAVE -> tr("Моя волна")
    ActiveRadioKind.MULTI_WAVE -> tr("Мультиволна")
    ActiveRadioKind.YANDEX_TRACK -> tr("Радио · %s", tr("Яндекс Музыка"))
    ActiveRadioKind.SOUNDCLOUD_TRACK -> tr("Радио · %s", "SoundCloud")
    ActiveRadioKind.SPOTIFY_TRACK -> tr("Радио · %s", "Spotify")
    ActiveRadioKind.YOUTUBE_TRACK -> tr("Радио · %s", "YouTube Music")
    null -> null
}

@Composable
private fun TimelineTrackRow(
    track: SoundCloudTrack,
    nodeKind: TimelineNodeKind,
    nextNodeKind: TimelineNodeKind?,
    isFirst: Boolean,
    hasNextLine: Boolean,
    isPlaying: Boolean,
    isDownloaded: Boolean,
    isThisDragged: Boolean,
    anyRowDragged: Boolean,
    canReorder: Boolean,
    showQuickRemove: Boolean,
    dashEffect: PathEffect,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onRemove: () -> Unit,
    onDragHandleStart: (startYInHandle: Float, handleHeightPx: Float) -> Unit,
    onDragHandleMove: (dy: Float) -> Unit,
    onDragHandleEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val swipeOffset = remember(track.id) { Animatable(0f) }
    val maxSwipePx = with(density) { 124.dp.toPx() }
    val dismissThresholdPx = with(density) { 82.dp.toPx() }
    val flingVelocityPx = with(density) { 580.dp.toPx() }
    val handleHeightPx = with(density) { 40.dp.toPx() }
    val dragShadowPx = with(density) { 8.dp.toPx() }

    val latestAnyDragged by rememberUpdatedState(anyRowDragged)
    val latestOnRemove by rememberUpdatedState(onRemove)
    val latestOnDragStart by rememberUpdatedState(onDragHandleStart)
    val latestOnDragMove by rememberUpdatedState(onDragHandleMove)
    val latestOnDragEnd by rememberUpdatedState(onDragHandleEnd)

    LaunchedEffect(anyRowDragged) {
        if (anyRowDragged && swipeOffset.value != 0f) {
            swipeOffset.snapTo(0f)
        }
    }

    val isCurrent = nodeKind == TimelineNodeKind.CURRENT
    val isHistory = nodeKind == TimelineNodeKind.HISTORY
    val isPinned = nodeKind == TimelineNodeKind.PINNED_UPCOMING

    val cardShape = if (isCurrent) RoundedCornerShape(24.dp) else RoundedCornerShape(20.dp)
    val containerColor = when (nodeKind) {
        TimelineNodeKind.CURRENT -> PanelColors.container
        TimelineNodeKind.PINNED_UPCOMING -> PanelColors.accent.copy(alpha = 0.12f)
        TimelineNodeKind.HISTORY -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.24f)
        TimelineNodeKind.UPCOMING -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.48f)
    }
    val titleColor = if (isCurrent) PanelColors.content else MaterialTheme.colorScheme.onSurface
    val subtitleColor = if (isCurrent) {
        PanelColors.content.copy(alpha = 0.76f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    // Single-pass Box layout (zero IntrinsicSize.Min double-measure): the card determines row
    // height once and the left timeline rail stretches to match via matchParentSize().
    Box(modifier = modifier.fillMaxWidth()) {
        // Right row container with swipe-left-to-dismiss reveal behind the card.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 30.dp, top = 4.dp, bottom = 4.dp)
        ) {
            if (swipeOffset.value < -2f) {
                val revealFraction = (-swipeOffset.value / dismissThresholdPx).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(cardShape)
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f + 0.35f * revealFraction))
                        .padding(end = 18.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.graphicsLayer {
                            val s = 0.85f + 0.15f * revealFraction
                            scaleX = s
                            scaleY = s
                            alpha = revealFraction.coerceAtLeast(0.35f)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tr("Убрать"),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = swipeOffset.value
                        if (isThisDragged) shadowElevation = dragShadowPx
                        shape = cardShape
                        clip = true
                    }
                    .background(containerColor)
                    .pointerInput(track.id) {
                        val velocity = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = { velocity.resetTracking() },
                            onHorizontalDrag = { change, dragAmount ->
                                if (latestAnyDragged) return@detectHorizontalDragGestures
                                velocity.addPosition(change.uptimeMillis, change.position)
                                val next = (swipeOffset.value + dragAmount).coerceIn(-maxSwipePx, 0f)
                                if (next < 0f || swipeOffset.value < 0f) {
                                    change.consume()
                                    scope.launch { swipeOffset.snapTo(next) }
                                }
                            },
                            onDragEnd = {
                                val vx = velocity.calculateVelocity().x
                                val shouldDismiss = swipeOffset.value <= -dismissThresholdPx ||
                                    (swipeOffset.value <= -dismissThresholdPx * 0.45f && vx <= -flingVelocityPx)
                                scope.launch {
                                    if (shouldDismiss) {
                                        swipeOffset.animateTo(-maxSwipePx, tween(110))
                                        latestOnRemove()
                                        // Snap back if the row remains in place (e.g. Listen Together guest relay pending ack).
                                        swipeOffset.snapTo(0f)
                                    } else {
                                        swipeOffset.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    swipeOffset.animateTo(
                                        0f,
                                        spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        )
                    }
                    .combinedClickable(
                        onClick = onTap,
                        onLongClick = onLongPress
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (isCurrent) 12.dp else 10.dp,
                            end = 6.dp,
                            top = if (isCurrent) 10.dp else 8.dp,
                            bottom = if (isCurrent) 10.dp else 8.dp
                        )
                        .graphicsLayer { alpha = if (isHistory) 0.56f else 1f },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(
                        artworkUrl = track.artworkUrl,
                        size = if (isCurrent) 50.dp else 44.dp,
                        isPlaying = isPlaying
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f, fill = false)) {
                                TrackRowTitle(
                                    title = track.title ?: "Unknown Track",
                                    downloaded = isDownloaded,
                                    style = if (isCurrent) {
                                        MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                    } else {
                                        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                    },
                                    color = titleColor
                                )
                            }
                            if (isPinned) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = PanelColors.accent.copy(alpha = 0.2f),
                                    contentColor = PanelColors.accent
                                ) {
                                    Text(
                                        text = tr("Следом"),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = serviceGlyphFor(track),
                                contentDescription = null,
                                tint = subtitleColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = track.artistLine(),
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }

                    if (showQuickRemove) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onRemove)
                                .semantics { contentDescription = tr("Убрать из очереди") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = subtitleColor.copy(alpha = 0.72f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    if (canReorder) {
                        Box(
                            modifier = Modifier
                                .size(width = 34.dp, height = 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .semantics { contentDescription = tr("Перетащить для сортировки") }
                                .pointerInput(track.id) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            latestOnDragStart(start.y, handleHeightPx)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            latestOnDragMove(dragAmount.y)
                                        },
                                        onDragEnd = { latestOnDragEnd() },
                                        onDragCancel = { latestOnDragEnd() }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = null,
                                tint = subtitleColor.copy(alpha = if (isThisDragged) 1f else 0.65f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Left continuous timeline rail stretching across the measured row height with zero double-measure.
        Box(modifier = Modifier.matchParentSize()) {
            TimelineRailSegment(
                nodeKind = nodeKind,
                nextNodeKind = nextNodeKind,
                isFirst = isFirst,
                hasNextLine = hasNextLine,
                hideRail = isThisDragged,
                dashEffect = dashEffect,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(24.dp)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun TimelineRailSegment(
    nodeKind: TimelineNodeKind,
    nextNodeKind: TimelineNodeKind?,
    isFirst: Boolean,
    hasNextLine: Boolean,
    hideRail: Boolean,
    dashEffect: PathEffect,
    modifier: Modifier = Modifier
) {
    val accent = PanelColors.accent
    val historyLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f)
    val upcomingLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
    val accentLineColor = accent.copy(alpha = 0.48f)
    val surfaceCutout = MaterialTheme.colorScheme.surfaceContainerHigh
    val upcomingDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (hideRail) 0f else 1f },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val strokePx = 2.dp.toPx()
            val nodeGap = when (nodeKind) {
                TimelineNodeKind.CURRENT -> 10.dp.toPx()
                TimelineNodeKind.PINNED_UPCOMING -> 7.dp.toPx()
                TimelineNodeKind.HISTORY, TimelineNodeKind.UPCOMING -> 6.dp.toPx()
            }

            if (!isFirst) {
                val topDashed = nodeKind == TimelineNodeKind.HISTORY || nodeKind == TimelineNodeKind.CURRENT
                val topColor = when {
                    nodeKind == TimelineNodeKind.PINNED_UPCOMING -> accentLineColor
                    topDashed -> historyLineColor
                    else -> upcomingLineColor
                }
                val topEndY = (cy - nodeGap).coerceAtLeast(0f)
                if (topEndY > 0f) {
                    drawLine(
                        color = topColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, topEndY),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                        pathEffect = if (topDashed) dashEffect else null
                    )
                }
            }

            if (hasNextLine) {
                val bottomDashed = nodeKind == TimelineNodeKind.HISTORY
                val bottomAccent = nodeKind == TimelineNodeKind.CURRENT ||
                    nodeKind == TimelineNodeKind.PINNED_UPCOMING ||
                    nextNodeKind == TimelineNodeKind.PINNED_UPCOMING
                val bottomColor = when {
                    bottomDashed -> historyLineColor
                    bottomAccent -> accentLineColor
                    else -> upcomingLineColor
                }
                val bottomStartY = (cy + nodeGap).coerceAtMost(size.height)
                if (bottomStartY < size.height) {
                    drawLine(
                        color = bottomColor,
                        start = Offset(cx, bottomStartY),
                        end = Offset(cx, size.height),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                        pathEffect = if (bottomDashed) dashEffect else null
                    )
                }
            }

            // History and Upcoming nodes draw directly on Canvas; Current (Sunny) and Pinned render crisp clipped Boxes.
            when (nodeKind) {
                TimelineNodeKind.HISTORY -> {
                    val r = 4.dp.toPx()
                    drawCircle(color = historyLineColor, radius = r, center = Offset(cx, cy))
                    drawCircle(color = surfaceCutout, radius = r - 1.8.dp.toPx(), center = Offset(cx, cy))
                }
                TimelineNodeKind.UPCOMING -> {
                    drawCircle(color = upcomingDotColor, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
                }
                TimelineNodeKind.CURRENT, TimelineNodeKind.PINNED_UPCOMING -> Unit
            }
        }

        when (nodeKind) {
            TimelineNodeKind.CURRENT -> {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CurrentNodeShape)
                        .background(accent)
                )
            }
            TimelineNodeKind.PINNED_UPCOMING -> {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(accent)
                )
            }
            TimelineNodeKind.HISTORY, TimelineNodeKind.UPCOMING -> Unit
        }
    }
}

@Composable
private fun WaveTailTimelineItem(
    refilling: Boolean,
    enabled: Boolean,
    onRequestMore: () -> Unit
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
    val accent = PanelColors.accent

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = onRequestMore,
            enabled = enabled,
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.34f),
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 30.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Waves,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (refilling) tr("Подбираем треки…") else tr("Волна подбирает дальше"),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Box(modifier = Modifier.matchParentSize()) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(24.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val endY = (cy - 9.dp.toPx()).coerceAtLeast(0f)
                    if (endY > 0f) {
                        drawLine(
                            color = lineColor,
                            start = Offset(cx, 0f),
                            end = Offset(cx, endY),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
                if (refilling) {
                    AppLoadingIndicator(modifier = Modifier.size(18.dp), color = accent)
                } else {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(WaveTailNodeShape)
                            .background(accent.copy(alpha = 0.72f))
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueEmptyStateCard() {
    Surface(
        shape = AppShapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = null,
                tint = PanelColors.accent,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = tr("Очередь пуста"),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = tr("Добавьте треки из поиска или включите «Мою волну»"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QueueUndoPill(
    message: String,
    onUndo: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onUndo,
                shape = CircleShape,
                color = PanelColors.accent,
                contentColor = PanelColors.onAccent
            ) {
                Text(
                    text = tr("Вернуть"),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QueueBottomDock(
    shuffleEnabled: Boolean,
    repeatMode: Int,
    isRadioActive: Boolean,
    isTogetherGuest: Boolean,
    isCasting: Boolean,
    waveRefilling: Boolean,
    hasUpNext: Boolean,
    hasCurrentTrack: Boolean,
    isCurrentVisible: Boolean,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onJumpToCurrent: () -> Unit,
    onClearUpNext: () -> Unit,
    onRequestMoreWave: () -> Unit,
    onDisconnectCast: () -> Unit,
    onOpenTogether: () -> Unit
) {
    val canShuffle = !isRadioActive && !isTogetherGuest
    val canRepeat = !isTogetherGuest

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = PanelColors.container.copy(alpha = 0.96f),
        contentColor = PanelColors.content,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QueueDockIconButton(
                icon = Icons.Rounded.Shuffle,
                contentDescription = tr("Перемешать"),
                selected = shuffleEnabled && canShuffle,
                enabled = canShuffle,
                onClick = onToggleShuffle
            )

            QueueDockIconButton(
                icon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = tr("Повтор"),
                selected = repeatMode != Player.REPEAT_MODE_OFF && canRepeat,
                enabled = canRepeat,
                onClick = onCycleRepeat
            )

            QueueDockIconButton(
                icon = Icons.Rounded.MyLocation,
                contentDescription = tr("К текущему"),
                // Highlights with M3E accent morph + spring pop whenever scrolled away from the active track.
                selected = !isCurrentVisible && hasCurrentTrack,
                enabled = hasCurrentTrack,
                onClick = onJumpToCurrent
            )

            when {
                isCasting -> {
                    QueueDockCtaPill(
                        label = tr("Вернуть звук"),
                        icon = Icons.Rounded.Smartphone,
                        accent = true,
                        enabled = true,
                        loading = false,
                        onClick = onDisconnectCast
                    )
                }
                isRadioActive && !isTogetherGuest -> {
                    QueueDockCtaPill(
                        label = tr("Ещё в волну"),
                        icon = Icons.Rounded.Waves,
                        accent = true,
                        enabled = !waveRefilling,
                        loading = waveRefilling,
                        onClick = onRequestMoreWave
                    )
                }
                isTogetherGuest -> {
                    QueueDockCtaPill(
                        label = tr("Вместе"),
                        icon = Icons.Rounded.WifiTethering,
                        accent = false,
                        enabled = true,
                        loading = false,
                        onClick = onOpenTogether
                    )
                }
                else -> {
                    QueueDockCtaPill(
                        label = tr("Очистить"),
                        icon = Icons.Rounded.DeleteSweep,
                        accent = false,
                        enabled = hasUpNext,
                        loading = false,
                        onClick = onClearUpNext
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueDockIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp
) {
    val container by animateColorAsState(
        targetValue = when {
            selected -> PanelColors.accent
            enabled -> PanelColors.content.copy(alpha = 0.12f)
            else -> PanelColors.content.copy(alpha = 0.06f)
        },
        animationSpec = tween(260),
        label = "queueDockIconBg"
    )
    val content by animateColorAsState(
        targetValue = when {
            selected -> PanelColors.onAccent
            enabled -> PanelColors.content
            else -> PanelColors.content.copy(alpha = 0.36f)
        },
        animationSpec = tween(260),
        label = "queueDockIconFg"
    )
    val corner by animateDpAsState(
        targetValue = if (selected) size * 0.3f else size / 2,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "queueDockIconCorner"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "queueDockIconScale"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(corner),
        color = container,
        contentColor = content
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
private fun QueueDockCtaPill(
    label: String,
    icon: ImageVector,
    accent: Boolean,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit
) {
    val bg = when {
        accent -> PanelColors.accent.copy(alpha = if (enabled || loading) 1f else 0.55f)
        enabled -> PanelColors.content.copy(alpha = 0.14f)
        else -> PanelColors.content.copy(alpha = 0.06f)
    }
    val fg = when {
        accent -> PanelColors.onAccent
        enabled -> PanelColors.content
        else -> PanelColors.content.copy(alpha = 0.36f)
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(22.dp),
        color = bg,
        contentColor = fg,
        modifier = Modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (loading) {
                AppLoadingIndicator(modifier = Modifier.size(18.dp), color = fg)
            } else {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun serviceGlyphFor(track: SoundCloudTrack): ImageVector = when {
    track.urn?.startsWith("local:") == true -> Icons.Rounded.Smartphone
    track.spotifyId != null -> ServiceIcons.Spotify
    track.urn?.startsWith("yandex:") == true -> ServiceIcons.YandexMusic
    track.youTubeVideoId != null || track.liveVideoId != null -> ServiceIcons.YouTubeMusic
    else -> ServiceIcons.SoundCloud
}
