@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.example.myapplication.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myapplication.data.ArtworkUrls
import com.example.myapplication.data.Playlist
import com.example.myapplication.data.SoundCloudTrack
import com.example.myapplication.i18n.english
import com.example.myapplication.i18n.tr
import com.example.myapplication.ui.theme.AppShapes
import com.example.myapplication.ui.theme.Display
import kotlinx.coroutines.launch

private val MultiSelectCookieShape: Shape by lazy { PolygonShape(MaterialShapes.Cookie9Sided) }

/**
 * Holds multi-select state for quick batch Add-to-Playlist across Search, Albums,
 * third-party collections/mixes, and Artist pages.
 *
 * Stores the selected [SoundCloudTrack] instances by ID so pagination or search refinement
 * never silently drops already-selected tracks.
 */
@Stable
internal class TrackMultiSelectState {
    var isActive by mutableStateOf(false)
        private set

    private val selectedMap = mutableStateMapOf<Long, SoundCloudTrack>()

    val selectedIds: Set<Long>
        get() = selectedMap.keys

    val selectedCount: Int
        get() = selectedMap.size

    fun isSelected(trackId: Long): Boolean = trackId in selectedMap

    fun enter(initialTrack: SoundCloudTrack? = null) {
        isActive = true
        if (initialTrack != null) {
            selectedMap[initialTrack.id] = initialTrack
        }
    }

    fun toggle(track: SoundCloudTrack) {
        if (!isActive) isActive = true
        if (track.id in selectedMap) {
            selectedMap.remove(track.id)
        } else {
            selectedMap[track.id] = track
        }
    }

    fun isAllSelected(visibleTracks: List<SoundCloudTrack>): Boolean =
        visibleTracks.isNotEmpty() && visibleTracks.all { it.id in selectedMap }

    fun toggleAll(visibleTracks: List<SoundCloudTrack>) {
        if (visibleTracks.isEmpty()) return
        if (isAllSelected(visibleTracks)) {
            visibleTracks.forEach { selectedMap.remove(it.id) }
        } else {
            isActive = true
            visibleTracks.forEach { selectedMap[it.id] = it }
        }
    }

    /**
     * Returns all selected tracks ordered by [visibleTracks] first, followed by any tracks
     * selected before a filter/search change.
     */
    fun selectedInOrder(visibleTracks: List<SoundCloudTrack>): List<SoundCloudTrack> {
        if (selectedMap.isEmpty()) return emptyList()
        val ordered = ArrayList<SoundCloudTrack>(selectedMap.size)
        val seen = HashSet<Long>(selectedMap.size)
        for (track in visibleTracks) {
            if (track.id in selectedMap && seen.add(track.id)) {
                ordered.add(track)
            }
        }
        for ((id, track) in selectedMap) {
            if (seen.add(id)) ordered.add(track)
        }
        return ordered
    }

    /** Keeps only IDs still present in a fixed collection (e.g. album or mix). */
    fun pruneTo(validIds: Set<Long>) {
        if (selectedMap.isEmpty()) return
        val iterator = selectedMap.keys.iterator()
        while (iterator.hasNext()) {
            if (iterator.next() !in validIds) iterator.remove()
        }
    }

    fun exit() {
        isActive = false
        selectedMap.clear()
    }
}

@Composable
internal fun rememberTrackMultiSelectState(
    resetKey: Any? = null,
    playerOpen: Boolean = false
): TrackMultiSelectState {
    val state = remember(resetKey) { TrackMultiSelectState() }
    LaunchedEffect(playerOpen) {
        if (playerOpen && state.isActive) {
            state.exit()
        }
    }
    BackHandler(enabled = state.isActive) {
        state.exit()
    }
    return state
}

/**
 * Material 3 Expressive selection badge: quiet circular outline when unselected, springing into
 * YouCloud's scalloped [MaterialShapes.Cookie9Sided] accent badge with a check mark when selected.
 * Zero decorative 1dp borders, zero positive status dots.
 */
@Composable
internal fun TrackSelectMark(
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "trackSelectScale"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) {
            PanelColors.accent
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        },
        animationSpec = tween(220),
        label = "trackSelectBg"
    )

    Box(
        modifier = modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(if (selected) MultiSelectCookieShape else CircleShape)
            .background(bg)
            .semantics {
                contentDescription = if (selected) tr("Выбран") else tr("Не выбран")
            },
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = PanelColors.onAccent,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Quiet thumb-accessible entry button for starting multi-select on screens without a collection
 * sheet (e.g. Artist popular tracks header or Search tracks header). Never placed in a top bar.
 */
@Composable
internal fun MultiSelectEntryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = tr("Выбрать")
) {
    val haptic = LocalHapticFeedback.current
    TextButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Rounded.Checklist,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}

/**
 * Compact 56dp M3E icon toggle matching [FollowButton] on Artist hero controls for 1-tap entry
 * into multi-select mode.
 */
@Composable
internal fun MultiSelectHeroButton(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val corner by animateDpAsState(
        targetValue = if (active) 18.dp else 28.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "multiSelectHeroCorner"
    )
    val shape = RoundedCornerShape(corner)
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier = modifier
            .size(56.dp)
            .then(if (active) Modifier else Modifier.glassOr(shape, PanelColors.container)),
        shape = shape,
        color = if (active) PanelColors.accent else glassFill(PanelColors.container),
        contentColor = if (active) PanelColors.onAccent else PanelColors.accent
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (active) Icons.Rounded.Close else Icons.Rounded.Checklist,
                contentDescription = if (active) tr("Отменить выбор") else tr("Выбрать треки"),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Floating bottom thumb-zone action bar for multi-selecting tracks and adding them to a playlist.
 *
 * Follows YouCloud's 64dp frosted pill + squircle CTA rhythm with zero 1dp borders and fits
 * cleanly on narrow 320-360dp devices as well as large displays without clipping.
 */
@Composable
internal fun MultiSelectActionBar(
    selectedCount: Int,
    totalCount: Int,
    allSelected: Boolean,
    onCancel: () -> Unit,
    onToggleAll: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val glass = LocalGlass.current
    val canAdd = selectedCount > 0

    val ctaContainer by animateColorAsState(
        targetValue = if (canAdd) PanelColors.accent else PanelColors.container,
        animationSpec = tween(220),
        label = "multiSelectCtaBg"
    )
    val ctaContent by animateColorAsState(
        targetValue = if (canAdd) PanelColors.onAccent else PanelColors.content.copy(alpha = 0.44f),
        animationSpec = tween(220),
        label = "multiSelectCtaFg"
    )
    val ctaCorner by animateDpAsState(
        targetValue = if (canAdd) 20.dp else 26.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "multiSelectCtaCorner"
    )
    val ctaShape = RoundedCornerShape(ctaCorner)

    val countLabel = if (totalCount > 0) "$selectedCount/$totalCount" else selectedCount.toString()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Left frosted pill: Cancel + tabular counter + Select All / Deselect.
        // Wrapped in a single weighted Box so the pill receives all remaining width (never 50/50 split)
        // while still hugging its intrinsic width.
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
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
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCancel()
                        },
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = PanelColors.content.copy(alpha = 0.12f),
                        contentColor = PanelColors.content
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = tr("Отменить выбор"),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Text(
                        text = countLabel,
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

                    if (totalCount > 0) {
                        val toggleBg by animateColorAsState(
                            targetValue = if (allSelected) {
                                PanelColors.accent.copy(alpha = 0.22f)
                            } else {
                                Color.Transparent
                            },
                            animationSpec = tween(220),
                            label = "multiSelectAllBg"
                        )
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleAll()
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
        }

        // Primary CTA: Add selected tracks to playlist.
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onAddToPlaylist()
            },
            enabled = canAdd,
            modifier = Modifier
                .height(64.dp)
                .then(if (!canAdd && glass) Modifier.glassOr(ctaShape, ctaContainer) else Modifier),
            shape = ctaShape,
            color = if (!canAdd && glass) Color.Transparent else ctaContainer,
            contentColor = ctaContent,
            shadowElevation = if (glass) 0.dp else 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = tr("В плейлист"),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Bottom sheet for adding a batch of selected tracks to an existing playlist, a saved album,
 * or a newly created playlist in one flow.
 *
 * Saved albums are included alongside user playlists because saved albums are editable; adding a
 * foreign track to a saved album converts it into a regular editable playlist in the data layer.
 */
@Composable
internal fun BatchAddToPlaylistSheet(
    selectedTracks: List<SoundCloudTrack>,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onAddTracksToPlaylist: (Playlist, List<SoundCloudTrack>) -> Unit,
    onCreatePlaylistAndAdd: (String, List<SoundCloudTrack>) -> Unit
) {
    if (selectedTracks.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    val dismissSheet: () -> Unit = {
        sheetScope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }

    val editableCollections = remember(playlists) {
        val (own, savedAlbums) = playlists.partition { !it.isLikedAlbum }
        own + savedAlbums
    }
    val selectedIds = remember(selectedTracks) { selectedTracks.mapTo(HashSet()) { it.id } }
    val covers = remember(selectedTracks) {
        selectedTracks.asSequence()
            .mapNotNull { it.artworkUrl?.takeIf(String::isNotBlank) }
            .distinct()
            .take(4)
            .toList()
    }
    val previewNames = remember(selectedTracks) {
        selectedTracks.take(2)
            .mapNotNull { it.title?.takeIf(String::isNotBlank) }
            .joinToString(", ")
            .let { line ->
                if (selectedTracks.size > 2 && line.isNotEmpty()) "$line…" else line
            }
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = AppShapes.bottomSheet,
        containerColor = colors.background,
        contentColor = colors.onBackground,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.onSurfaceVariant.copy(alpha = 0.4f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: mini collage of selected tracks + count + preview names.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                BatchCoverThumbnail(urls = covers, modifier = Modifier.size(58.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Kicker(text = tr("В плейлист"), color = PanelColors.accent)
                    Text(
                        text = multiSelectTrackCount(selectedTracks.size),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (previewNames.isNotEmpty()) {
                        Text(
                            text = previewNames,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Grouped list of destinations: New Playlist + own playlists + saved albums.
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(PanelColors.container)
            ) {
                item(key = "batch-new-playlist") {
                    BatchSheetRow(
                        leading = {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(PanelColors.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = PanelColors.onAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        },
                        title = tr("Новый плейлист"),
                        subtitle = tr("Создать и сразу добавить выбранные треки"),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showCreateDialog = true
                        }
                    )
                }

                itemsIndexed(editableCollections, key = { _, pl -> "batch-pl-${pl.id}" }) { _, playlist ->
                    val existingIds = remember(playlist.tracks) { playlist.tracks.mapTo(HashSet()) { it.id } }
                    val overlap = remember(selectedIds, existingIds) { selectedIds.count { it in existingIds } }
                    val allAlreadyIn = overlap == selectedIds.size
                    val metaParts = buildList {
                        if (playlist.isLikedAlbum) add(tr("Альбом"))
                        add(multiSelectTrackCount(playlist.tracks.size))
                        if (overlap > 0 && !allAlreadyIn) add(tr("уже есть: %s", overlap))
                    }

                    BatchSheetDivider()
                    BatchSheetRow(
                        leading = {
                            if (!playlist.artworkUrl.isNullOrBlank()) {
                                CoverImage(
                                    url = playlist.artworkUrl,
                                    size = 44.dp,
                                    shape = RoundedCornerShape(14.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(PanelColors.content.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (playlist.isLikedAlbum) {
                                            Icons.Rounded.Album
                                        } else {
                                            Icons.AutoMirrored.Rounded.QueueMusic
                                        },
                                        contentDescription = null,
                                        tint = PanelColors.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        },
                        title = playlist.name,
                        subtitle = metaParts.joinToString(" · "),
                        trailing = if (allAlreadyIn) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = tr("Уже в плейлисте"),
                                    tint = PanelColors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val toAdd = selectedTracks.filterNot { it.id in existingIds }
                            if (toAdd.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    tr("Все выбранные треки уже в «%s»", playlist.name),
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                onAddTracksToPlaylist(playlist, toAdd)
                                Toast.makeText(
                                    context,
                                    tr("Добавлено в «%s»: %s", playlist.name, toAdd.size),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            dismissSheet()
                        }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(tr("Новый плейлист")) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text(tr("Название плейлиста")) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newPlaylistName.trim()
                        if (trimmed.isNotEmpty()) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCreatePlaylistAndAdd(trimmed, selectedTracks)
                            Toast.makeText(
                                context,
                                tr("Добавлено в «%s»: %s", trimmed, selectedTracks.size),
                                Toast.LENGTH_SHORT
                            ).show()
                            showCreateDialog = false
                            newPlaylistName = ""
                            dismissSheet()
                        }
                    }
                ) {
                    Text(tr("Создать"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(tr("Отмена"))
                }
            }
        )
    }
}

@Composable
private fun BatchCoverThumbnail(
    urls: List<String>,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(PanelColors.container),
        contentAlignment = Alignment.Center
    ) {
        when {
            urls.size >= 4 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    urls.take(4).chunked(2).forEach { pair ->
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            pair.forEach { url ->
                                AsyncImage(
                                    model = ArtworkUrls.highRes(url) ?: url,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
            urls.isNotEmpty() -> {
                CoverImage(url = urls.first(), size = 58.dp, shape = shape)
            }
            else -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = null,
                    tint = PanelColors.accent,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun BatchSheetRow(
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = PanelColors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = PanelColors.content.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun BatchSheetDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 72.dp, end = 16.dp)
            .height(1.dp)
            .background(PanelColors.content.copy(alpha = 0.09f))
    )
}

internal fun multiSelectTrackCount(count: Int): String {
    if (english()) return if (count == 1) "1 track" else "$count tracks"
    val mod100 = count % 100
    val mod10 = count % 10
    val noun = when {
        mod100 in 11..14 -> tr("треков")
        mod10 == 1 -> tr("трек")
        mod10 in 2..4 -> tr("трека")
        else -> tr("треков")
    }
    return "$count $noun"
}

/**
 * Clean dialog for renaming a playlist or an editable saved album.
 */
@Composable
internal fun RenameCollectionDialog(
    currentName: String,
    isAlbum: Boolean,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var input by remember(currentName) { mutableStateOf(currentName) }
    val trimmed = input.trim()
    val canSave = trimmed.isNotEmpty() && trimmed != currentName.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isAlbum) tr("Переименовать альбом") else tr("Переименовать плейлист"))
        },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(tr("Название")) },
                singleLine = true
            )
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    if (canSave) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onRename(trimmed)
                        onDismiss()
                    }
                }
            ) {
                Text(tr("Сохранить"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Отмена"))
            }
        }
    )
}
