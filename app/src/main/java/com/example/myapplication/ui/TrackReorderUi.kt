@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package com.example.myapplication.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.myapplication.data.DownloadState
import com.example.myapplication.data.FavoriteTrack
import com.example.myapplication.i18n.tr
import com.example.myapplication.ui.theme.Display
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

private val ReorderAutoScrollEdge = 156.dp
private val ReorderAutoScrollSpeed = 6.dp
private const val ReorderSwapIntervalMs = 85L

/**
 * Describes a single-item or multi-select group move triggered while dragging in reorder mode.
 *
 * - [selectedIds]: exact track IDs moving together (size 1 for single-item drag, >= 2 for group drag).
 * - [anchorTrackId]: track whose handle the user is currently holding.
 * - [candidateIndex]: index (in the pre-move track list) of the non-selected row the pointer crossed.
 * - [targetStartIndex]: destination index of the moved block's first item in the resulting list
 *   (equivalently, insertion index into the list of remaining unselected items).
 * - [movingDown]: whether the pointer moved toward higher indices relative to [anchorTrackId].
 */
@Immutable
internal data class ReorderMoveRequest(
    val selectedIds: Set<Long>,
    val anchorTrackId: Long,
    val candidateIndex: Int,
    val targetStartIndex: Int,
    val movingDown: Boolean
)

/**
 * Queue-style drag-to-reorder controller with multi-select group drag for Downloaded («Скачанное»),
 * saved albums, and playlists.
 *
 * Matches [QueueTimelinePanel]'s tactile feel: dedicated drag handle, live finger tracking offset,
 * edge auto-scroll, `TextHandleMove` haptic on slot crossing, and spring settle. Uses LazyColumn
 * item keys rather than raw list positions so header items in portrait/landscape never skew indices.
 */
@Stable
internal class TrackReorderState {
    var isActive by mutableStateOf(false)
        private set

    var selectedIds by mutableStateOf<Set<Long>>(emptySet())
        private set

    /** Track ID whose drag handle is actively held, or null when idle. */
    var draggedAnchorId by mutableStateOf<Long?>(null)
        internal set

    /** Active group moving during the current drag gesture (1 item or the checked group). */
    var activeDragGroup by mutableStateOf<Set<Long>>(emptySet())
        internal set

    internal var pointerY by mutableFloatStateOf(0f)
    internal var grabOffset by mutableFloatStateOf(0f)
    internal var autoScroll by mutableFloatStateOf(0f)
    internal var lastSwapAt by mutableLongStateOf(0L)

    val isDragging: Boolean
        get() = draggedAnchorId != null

    fun enter() {
        isActive = true
    }

    fun exit() {
        isActive = false
        selectedIds = emptySet()
        stopDrag()
    }

    fun toggleSelected(trackId: Long) {
        if (isDragging) return
        selectedIds = if (trackId in selectedIds) selectedIds - trackId else selectedIds + trackId
    }

    fun clearSelection() {
        if (isDragging) return
        selectedIds = emptySet()
    }

    fun toggleSelectAll(allTrackIds: List<Long>) {
        if (isDragging || allTrackIds.isEmpty()) return
        val all = allTrackIds.toSet()
        selectedIds = if (selectedIds.containsAll(all) && selectedIds.size == all.size) {
            emptySet()
        } else {
            all
        }
    }

    fun pruneTo(validIds: Set<Long>) {
        if (selectedIds.isNotEmpty()) {
            val kept = selectedIds.filterTo(LinkedHashSet()) { it in validIds }
            if (kept.size != selectedIds.size) selectedIds = kept
        }
        val anchor = draggedAnchorId
        if (anchor != null && anchor !in validIds) {
            stopDrag()
        }
    }

    internal fun stopDrag() {
        draggedAnchorId = null
        activeDragGroup = emptySet()
        autoScroll = 0f
    }
}

/**
 * Pure computation of the destination block index when [activeDragGroup] crosses a non-selected
 * row at [candidateIndex]. Returns null if [candidateIndex] is out of bounds or belongs to
 * [activeDragGroup] itself (preventing oscillation inside a dragged multi-track block).
 */
internal fun computeGroupMoveRequest(
    trackIds: List<Long>,
    activeDragGroup: Set<Long>,
    anchorTrackId: Long,
    candidateIndex: Int
): ReorderMoveRequest? {
    if (candidateIndex !in trackIds.indices) return null
    val candidateId = trackIds[candidateIndex]
    if (candidateId in activeDragGroup) return null
    val anchorIndex = trackIds.indexOf(anchorTrackId)
    if (anchorIndex < 0 || candidateIndex == anchorIndex) return null

    val movingDown = candidateIndex > anchorIndex
    var unselectedBefore = 0
    for (i in 0 until candidateIndex) {
        if (trackIds[i] !in activeDragGroup) unselectedBefore++
    }
    val targetStartIndex = if (movingDown) unselectedBefore + 1 else unselectedBefore
    return ReorderMoveRequest(
        selectedIds = activeDragGroup,
        anchorTrackId = anchorTrackId,
        candidateIndex = candidateIndex,
        targetStartIndex = targetStartIndex,
        movingDown = movingDown
    )
}

@Composable
internal fun rememberTrackReorderState(
    lazyListState: LazyListState,
    tracks: List<FavoriteTrack>,
    itemKey: (FavoriteTrack) -> Any,
    onMove: (ReorderMoveRequest) -> Unit,
    resetKey: Any? = null,
    playerOpen: Boolean = false
): TrackReorderController {
    val state = remember(resetKey) { TrackReorderState() }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val latestTracks by rememberUpdatedState(tracks)
    val latestItemKey by rememberUpdatedState(itemKey)
    val latestOnMove by rememberUpdatedState(onMove)

    LaunchedEffect(tracks) {
        state.pruneTo(tracks.mapTo(HashSet()) { it.id })
    }
    LaunchedEffect(playerOpen) {
        if (playerOpen && state.isActive) {
            state.exit()
        }
    }
    BackHandler(enabled = state.isActive) {
        state.exit()
    }

    val settleDrag: () -> Unit = {
        val anchorId = state.draggedAnchorId
        val dragGroup = state.activeDragGroup
        val now = System.currentTimeMillis()
        val currentTracks = latestTracks
        if (anchorId != null && dragGroup.isNotEmpty() && now - state.lastSwapAt >= ReorderSwapIntervalMs) {
            val keyToIndex = HashMap<Any, Int>(currentTracks.size)
            currentTracks.forEachIndexed { idx, t -> keyToIndex[latestItemKey(t)] = idx }

            val y = state.pointerY
            val candidateItem = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                val trackIndex = keyToIndex[item.key] ?: return@firstOrNull false
                val trackId = currentTracks[trackIndex].id
                trackId !in dragGroup &&
                    y >= item.offset &&
                    y <= item.offset + item.size
            }
            if (candidateItem != null) {
                val candidateIndex = keyToIndex[candidateItem.key]
                if (candidateIndex != null) {
                    val request = computeGroupMoveRequest(
                        trackIds = currentTracks.map { it.id },
                        activeDragGroup = dragGroup,
                        anchorTrackId = anchorId,
                        candidateIndex = candidateIndex
                    )
                    if (request != null) {
                        latestOnMove(request)
                        state.lastSwapAt = now
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
        }
    }
    val latestSettleDrag by rememberUpdatedState(settleDrag)

    LaunchedEffect(state.autoScroll) {
        if (state.autoScroll == 0f) return@LaunchedEffect
        while (currentCoroutineContext().isActive) {
            withFrameNanos { }
            val consumed = lazyListState.scrollBy(state.autoScroll)
            latestSettleDrag()
            if (consumed == 0f) break
        }
    }

    return remember(state, lazyListState, density, haptic) {
        TrackReorderController(
            state = state,
            lazyListState = lazyListState,
            edgePx = with(density) { ReorderAutoScrollEdge.toPx() },
            speedPx = with(density) { ReorderAutoScrollSpeed.toPx() },
            haptic = haptic,
            settle = { latestSettleDrag() }
        )
    }
}

@Stable
internal class TrackReorderController(
    val state: TrackReorderState,
    private val lazyListState: LazyListState,
    private val edgePx: Float,
    private val speedPx: Float,
    private val haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    private val settle: () -> Unit
) {
    fun onDragStart(trackId: Long, itemKey: Any, startYInHandle: Float, handleHeightPx: Float) {
        val me = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        state.draggedAnchorId = trackId
        state.activeDragGroup = if (trackId in state.selectedIds) {
            state.selectedIds
        } else {
            setOf(trackId)
        }
        val startYInRow = ((me.size - handleHeightPx) / 2f).coerceAtLeast(0f) + startYInHandle
        state.grabOffset = startYInRow
        state.pointerY = me.offset + startYInRow
    }

    fun onDragMove(dy: Float) {
        if (!state.isDragging) return
        val bounds = lazyListState.layoutInfo
        state.pointerY = (state.pointerY + dy).coerceIn(
            bounds.viewportStartOffset.toFloat(),
            bounds.viewportEndOffset.toFloat()
        )
        settle()

        val top = bounds.viewportStartOffset.toFloat()
        val bottom = bounds.viewportEndOffset.toFloat()
        state.autoScroll = when {
            state.pointerY > bottom - edgePx -> speedPx
            state.pointerY < top + edgePx -> -speedPx
            else -> 0f
        }
    }

    fun onDragEnd() {
        state.stopDrag()
    }

    fun anchorTranslationY(itemKey: Any): Float {
        val me = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return 0f
        return state.pointerY - state.grabOffset - me.offset
    }
}

/**
 * Quiet flat typography hint shown right under CountRule while reorder mode is active.
 * Zero box wrapper, zero status dots.
 */
@Composable
internal fun ReorderHintLine(
    selectedCount: Int,
    modifier: Modifier = Modifier
) {
    val text = when {
        selectedCount >= 2 -> tr("Потяните любой отмеченный трек за полоски — перенесутся все %s", selectedCount)
        selectedCount == 1 -> tr("Отметьте ещё треки для переноса группой или тяните за полоски справа")
        else -> tr("Тяните треки за полоски справа или отметьте несколько, чтобы перенести их вместе")
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
    )
}

/**
 * One track row in drag-to-reorder mode:
 * - Left: expressive M3E check selector for group drag selection (tapping anywhere on the row toggles it).
 * - Center: 52dp cover + title (with DownloadedMark if on device) + artist.
 * - Right: live group count badge while carrying >= 2 tracks + dedicated Queue-style drag handle.
 */
@Composable
internal fun ReorderTrackRow(
    track: FavoriteTrack,
    itemKey: Any,
    controller: TrackReorderController,
    isCurrent: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val state = controller.state
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val downloadedIds = LocalDownloadedIds.current

    val handleHeightPx = with(density) { 48.dp.toPx() }
    val dragShadowPx = with(density) { 10.dp.toPx() }

    val isSelectedForGroup = track.id in state.selectedIds
    val isDraggedAnchor = state.draggedAnchorId == track.id
    val isInDraggedGroup = track.id in state.activeDragGroup
    val isDraggedSibling = isInDraggedGroup && !isDraggedAnchor
    val anyDragging = state.isDragging
    val carriedCount = if (isDraggedAnchor) state.activeDragGroup.size else 0

    val latestController by rememberUpdatedState(controller)
    val latestKey by rememberUpdatedState(itemKey)

    val scale by animateFloatAsState(
        targetValue = when {
            isDraggedAnchor -> 1.03f
            isDraggedSibling -> 0.985f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "reorderRowScale"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isDraggedAnchor -> PanelColors.container
            isDraggedSibling -> PanelColors.accent.copy(alpha = 0.16f)
            isSelectedForGroup -> MaterialTheme.colorScheme.secondaryContainer
            else -> Color.Transparent
        },
        animationSpec = tween(180),
        label = "reorderRowBg"
    )

    val titleColor = when {
        isDraggedAnchor -> PanelColors.content
        isSelectedForGroup -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = when {
        isDraggedAnchor -> PanelColors.content.copy(alpha = 0.74f)
        isSelectedForGroup -> MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.74f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isDraggedAnchor) 3f else if (isDraggedSibling) 1f else 0f)
            .graphicsLayer {
                translationY = if (isDraggedAnchor) latestController.anchorTranslationY(latestKey) else 0f
                scaleX = scale
                scaleY = scale
                alpha = when {
                    isDraggedAnchor -> 1f
                    isDraggedSibling -> 0.82f
                    anyDragging -> 0.52f
                    else -> 1f
                }
                if (isDraggedAnchor) shadowElevation = dragShadowPx
                this.shape = shape
                clip = true
            }
            .background(containerColor)
            .clickable(
                enabled = !anyDragging,
                role = Role.Checkbox,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    state.toggleSelected(track.id)
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TrackSelectMark(selected = isSelectedForGroup)

            TrackArtwork(
                artworkUrl = track.displayArtworkUrl,
                size = 50.dp,
                isPlaying = isCurrent && isPlaying && !anyDragging,
                fallbackShape = RoundedCornerShape(14.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TrackRowTitle(
                    title = track.title,
                    downloaded = track.downloadState == DownloadState.DOWNLOADED || track.id in downloadedIds,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor
                )
                Text(
                    text = track.displayArtist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (carriedCount > 1) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PanelColors.accent,
                    contentColor = PanelColors.onAccent
                ) {
                    Text(
                        text = "×$carriedCount",
                        style = TextStyle(
                            fontFamily = Display,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 1
                    )
                }
            }

            // Dedicated Queue-style drag handle.
            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .semantics { contentDescription = tr("Перетащить для сортировки") }
                    .pointerInput(track.id) {
                        detectDragGestures(
                            onDragStart = { start ->
                                latestController.onDragStart(
                                    trackId = track.id,
                                    itemKey = latestKey,
                                    startYInHandle = start.y,
                                    handleHeightPx = handleHeightPx
                                )
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                latestController.onDragMove(dragAmount.y)
                            },
                            onDragEnd = { latestController.onDragEnd() },
                            onDragCancel = { latestController.onDragEnd() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = null,
                    tint = if (isDraggedAnchor || isSelectedForGroup) {
                        PanelColors.accent
                    } else {
                        subtitleColor.copy(alpha = 0.72f)
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Floating bottom thumb-zone bar for Drag-to-Reorder mode.
 *
 * Matches YouCloud's 64dp frosted pill + right squircle CTA geometry, zero 1dp borders,
 * clean on narrow 320-360dp devices as well as large displays.
 */
@Composable
internal fun ReorderBottomBar(
    selectedCount: Int,
    totalCount: Int,
    onClearSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val glass = LocalGlass.current
    val allSelected = totalCount > 0 && selectedCount == totalCount

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Same concentric 64dp pill geometry as HomeToolbar & CollectionToolbar:
        // 8dp outer inset, every circular slot strictly 48dp (64 - 2*8 = 48dp),
        // identical icon size (22dp), zero mismatched circles.
        Surface(
            modifier = Modifier
                .height(64.dp)
                .glassOr(CircleShape, PanelColors.container),
            shape = CircleShape,
            color = if (glass) Color.Transparent else PanelColors.container,
            contentColor = PanelColors.content,
            shadowElevation = if (glass) 0.dp else 6.dp
        ) {
            Row(
                modifier = Modifier.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (selectedCount > 0) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClearSelection()
                        },
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = PanelColors.content.copy(alpha = 0.12f),
                        contentColor = PanelColors.content
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = tr("Снять выделение"),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = "$selectedCount/$totalCount",
                        style = TextStyle(
                            fontFamily = Display,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = PanelColors.content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(PanelColors.content.copy(alpha = 0.10f))
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            tint = PanelColors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = tr("Порядок"),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = PanelColors.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (totalCount >= 2) {
                    val toggleBg by animateColorAsState(
                        targetValue = if (allSelected) {
                            PanelColors.accent.copy(alpha = 0.22f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(220),
                        label = "reorderSelectAllBg"
                    )
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleSelectAll()
                        },
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = toggleBg,
                        contentColor = if (allSelected) PanelColors.accent else PanelColors.content
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (allSelected) Icons.Rounded.Deselect else Icons.Rounded.SelectAll,
                                contentDescription = if (allSelected) tr("Снять выбор") else tr("Выбрать все"),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onDone()
            },
            modifier = Modifier.height(64.dp),
            shape = RoundedCornerShape(20.dp),
            color = PanelColors.accent,
            contentColor = PanelColors.onAccent,
            shadowElevation = if (glass) 0.dp else 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = tr("Готово"),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }
    }
}
