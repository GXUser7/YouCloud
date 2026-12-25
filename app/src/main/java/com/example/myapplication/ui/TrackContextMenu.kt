@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.example.myapplication.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.data.DownloadState
import com.example.myapplication.data.FavoriteTrack
import com.example.myapplication.data.Playlist
import com.example.myapplication.data.SPOTIFY_ARTIST
import com.example.myapplication.data.SoundCloudTrack
import com.example.myapplication.data.SoundCloudUser
import com.example.myapplication.data.YT_ARTIST_REF
import com.example.myapplication.data.artistNames
import com.example.myapplication.data.isSoundCloudTrack
import com.example.myapplication.data.liveVideoId
import com.example.myapplication.data.social.ChatSharePayload
import com.example.myapplication.data.social.Relation
import com.example.myapplication.data.social.Social
import com.example.myapplication.data.spotifyId
import com.example.myapplication.data.youTubeVideoId
import com.example.myapplication.i18n.english
import com.example.myapplication.i18n.tr
import com.example.myapplication.ui.theme.AppShapes
import kotlinx.coroutines.launch

/**
 * Context-specific actions attached by the screen where a track was long-pressed
 * (e.g. multi-select / confirmed delete in Downloads, or removing a track from a user playlist).
 */
@Immutable
internal data class TrackMenuExtra(
    /** Remote artwork URL when [SoundCloudTrack.artworkUrl] points to a local `file://` cache path. */
    val remoteArtworkUrl: String? = null,
    /** Start batch multi-selection with this track (Downloads, Search, Albums, Mixes, Artist pages). */
    val onSelectForMultiPick: (() -> Unit)? = null,
    /** Optional custom title for multi-selection row (defaults to "Выбрать треки"). */
    val selectLabel: String? = null,
    /** Optional custom subtitle for multi-selection row. */
    val selectSubtitle: String? = null,
    /** Downloaded / Playlists / Saved albums: enter queue-style drag-to-reorder mode. */
    val onEnterReorderMode: (() -> Unit)? = null,
    /** Downloads screen: trigger the existing confirmed deletion dialog instead of deleting immediately. */
    val onRequestDeleteDownload: (() -> Unit)? = null,
    /** User playlist / saved album: label and action to remove this track from the collection. */
    val removeLabel: String? = null,
    val onRemoveFromCollection: (() -> Unit)? = null,
    /** Active queue sheet: remove this track from the queue (with Undo). */
    val onRemoveFromQueue: (() -> Unit)? = null
)

@Immutable
internal data class TrackMenuRequest(
    val track: SoundCloudTrack,
    val extra: TrackMenuExtra = TrackMenuExtra()
)

/**
 * Provided at the root of [MusicScreen] so every track list across the app can open the unified
 * M3 Expressive long-press context menu without threading dozens of callbacks through every screen.
 */
internal val LocalOpenTrackMenu = staticCompositionLocalOf<(SoundCloudTrack, TrackMenuExtra) -> Unit> {
    { _, _ -> }
}

/**
 * Returns every artist on [track] that [MusicViewModel.openArtistDetails] can genuinely navigate to.
 * Never returns local-file placeholders or broken ID-less entries from Spotify/YouTube.
 */
internal fun navigableArtistsOf(track: SoundCloudTrack): List<SoundCloudUser> {
    val urn = track.urn.orEmpty()
    if (urn.startsWith("local:")) return emptyList()

    val raw = track.artists?.takeIf { it.isNotEmpty() } ?: listOfNotNull(track.user)
    val isLive = track.liveVideoId != null
    val isSpotify = track.spotifyId != null
    val isYouTube = track.youTubeVideoId != null
    val isYandex = urn.startsWith("yandex:track:")

    val normalized = raw.map { artist ->
        // SoundCloud tracks occasionally carry userId on the track while user.id is null.
        if (!isSpotify && !isYouTube && !isYandex && !isLive && artist.id == null && artist == track.user && track.userId != null) {
            artist.copy(id = track.userId)
        } else {
            artist
        }
    }

    val filtered = when {
        isSpotify -> normalized.filter { it.permalinkUrl?.startsWith(SPOTIFY_ARTIST) == true }
        isYouTube -> normalized.filter { it.permalinkUrl?.startsWith(YT_ARTIST_REF) == true }
        isLive -> {
            // YouTube broadcasts either carry a channel ref or resolve via YouTubeWeb.videoOwner(liveId).
            val withRef = normalized.filter { it.permalinkUrl?.startsWith(YT_ARTIST_REF) == true }
            when {
                withRef.isNotEmpty() -> withRef
                normalized.isNotEmpty() -> listOf(normalized.first())
                else -> listOf(SoundCloudUser(username = track.user?.username ?: tr("Канал трансляции")))
            }
        }
        isYandex -> {
            val usable = normalized.filter {
                it.permalinkUrl?.startsWith("yandex:artist:") == true || (it.id ?: 0L) != 0L
            }
            when {
                usable.isNotEmpty() -> usable
                // openArtistDetails resolves Yandex track artists via getTracksDetails(trackId) when trackUrn is passed.
                normalized.isNotEmpty() -> listOf(normalized.first())
                else -> listOf(SoundCloudUser(username = track.artistNames))
            }
        }
        else -> normalized.filter { !it.permalinkUrl.isNullOrBlank() || (it.id ?: 0L) != 0L }
    }

    return filtered.distinctBy { artist ->
        artist.permalinkUrl?.takeIf(String::isNotBlank)
            ?: artist.id?.takeIf { it != 0L }?.toString()
            ?: artist.username.orEmpty()
    }
}

/** Public HTTP(S) link to share or copy for [track], or null for local files / tracks without a URL. */
internal fun trackShareUrl(track: SoundCloudTrack): String? {
    if (track.urn?.startsWith("local:") == true) return null
    track.liveVideoId?.let { return "https://www.youtube.com/watch?v=$it" }
    ChatSharePayload.fromTrack(track)?.itemUrl?.let { return it }
    return track.permalinkUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
}

/** Whether [MusicViewModel.openTrackAlbum] supports opening an album page for [track]. */
internal fun trackCanOpenAlbum(track: SoundCloudTrack): Boolean {
    if (track.urn?.startsWith("local:") == true || track.liveVideoId != null) return false
    return track.urn?.startsWith("yandex:track:") == true ||
        track.youTubeVideoId != null ||
        track.spotifyId != null
}

private fun trackMenuServiceName(track: SoundCloudTrack): String = when {
    track.urn?.startsWith("local:") == true -> tr("С телефона")
    track.spotifyId != null -> "Spotify"
    track.liveVideoId != null -> tr("YouTube · в эфире")
    track.urn?.startsWith("yandex:") == true -> tr("Яндекс Музыка")
    track.youTubeVideoId != null -> "YouTube Music"
    else -> "SoundCloud"
}

private fun trackMenuServiceIcon(track: SoundCloudTrack): ImageVector = when {
    track.urn?.startsWith("local:") == true -> Icons.Rounded.Smartphone
    track.spotifyId != null -> ServiceIcons.Spotify
    track.liveVideoId != null || track.youTubeVideoId != null -> ServiceIcons.YouTubeMusic
    track.urn?.startsWith("yandex:") == true -> ServiceIcons.YandexMusic
    else -> ServiceIcons.SoundCloud
}

private fun formatMenuDuration(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
}

private fun menuTrackCountText(count: Int): String {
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

private val MenuDownloadedShape: Shape by lazy { PolygonShape(MaterialShapes.Cookie9Sided) }

/**
 * Thumb-friendly Material 3 Expressive context menu shown on long-press of any track across the app.
 *
 * Uses tonal elevation (`colors.background` -> `PanelColors.container`) with zero 1dp borders,
 * springy corner-morphing quick tiles at the top, expandable inline panels (Share to Friend,
 * Playlists, Multi-Artist chooser), and grouped full-width rows underneath — every item wired
 * to a real working action.
 */
@Composable
internal fun TrackContextMenuSheet(
    request: TrackMenuRequest,
    favoriteEntry: FavoriteTrack?,
    downloadedInPlaylist: Boolean,
    downloadProgress: () -> Float?,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onOpenArtist: (SoundCloudUser) -> Unit,
    onOpenAlbum: (() -> Unit)?,
    onRadio: (() -> Unit)?,
    radioLabel: String,
    radioDescription: String,
    radioIcon: ImageVector,
    onDownload: (() -> Unit)?,
    onRedownload: (() -> Unit)?,
    onDeleteDownload: (() -> Unit)?,
    onOpenFriends: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val track = request.track
    val extra = request.extra
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScope = rememberCoroutineScope()

    val dismissSheet: () -> Unit = {
        sheetScope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }

    val isLocal = track.urn?.startsWith("local:") == true
    val isLive = track.liveVideoId != null
    val isFavorite = favoriteEntry != null
    val downloadState = favoriteEntry?.downloadState
    val isDownloaded = downloadState == DownloadState.DOWNLOADED
    val isDownloading = downloadState == DownloadState.DOWNLOADING

    // Use remote artwork (never a device-local file:// path) when building chat share payloads.
    val shareTrack = remember(track, extra.remoteArtworkUrl) {
        val remoteCover = extra.remoteArtworkUrl?.takeIf { it.isNotBlank() && !it.startsWith("file://") }
            ?: track.artworkUrl?.takeUnless { it.startsWith("file://") }
        track.copy(artworkUrl = remoteCover)
    }
    val sharePayload = remember(shareTrack, isLive) { if (isLive) null else ChatSharePayload.fromTrack(shareTrack) }
    val shareUrl = remember(shareTrack) { trackShareUrl(shareTrack) }
    val artists = remember(track) { navigableArtistsOf(track) }
    // Include both user playlists and saved albums (saved albums are editable; adding a foreign
    // track converts a saved album into a regular editable playlist in the repository).
    val userPlaylists = remember(playlists) {
        val (own, savedAlbums) = playlists.partition { !it.isLikedAlbum }
        own + savedAlbums
    }

    val social = remember { Social.get(context) }
    val session by social.session.collectAsState()
    val friendsAll by social.friends.collectAsState()
    LaunchedEffect(session?.userId, sharePayload != null) {
        if (sharePayload != null && session != null && friendsAll == null) {
            social.reloadFriends()
        }
    }
    val acceptedFriends = remember(friendsAll) {
        friendsAll.orEmpty().filter { it.relationKind == Relation.FRIEND }
    }

    var choosingShare by remember { mutableStateOf(false) }
    var choosingPlaylist by remember { mutableStateOf(false) }
    var choosingArtist by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistNameInput by remember { mutableStateOf("") }

    val colors = MaterialTheme.colorScheme
    val displayCover = favoriteEntry?.displayArtworkUrl ?: track.artworkUrl
    val artistSubtitle = remember(track) {
        val who = track.artistNames ?: tr("Неизвестный исполнитель")
        val duration = track.duration.takeIf { it > 0L }?.let { " · " + formatMenuDuration(it) }.orEmpty()
        who + duration
    }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Track header: artwork, service badge + downloaded/live mark, title and artist.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CoverImage(
                    url = displayCover,
                    size = 58.dp,
                    shape = RoundedCornerShape(16.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = trackMenuServiceIcon(track),
                            contentDescription = null,
                            tint = PanelColors.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Kicker(
                            text = trackMenuServiceName(track),
                            color = PanelColors.accent
                        )
                        if (isDownloaded || downloadedInPlaylist) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(MenuDownloadedShape)
                                    .background(PanelColors.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = tr("Скачано"),
                                    tint = PanelColors.onAccent,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                        if (isLive) {
                            Text(
                                text = tr("В эфире").uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFFF3B30))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = track.title?.takeIf { it.isNotBlank() } ?: tr("Без названия"),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artistSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Expressive quick-action tiles: Favorite, Add to Playlist, Send to Friend.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ContextMenuTile(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (isFavorite) tr("В любимом") else tr("В любимое"),
                    selected = isFavorite,
                    description = if (isFavorite) tr("Убрать из любимого") else tr("В любимое"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleFavorite()
                    },
                    modifier = Modifier.weight(1f)
                )
                ContextMenuTile(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    label = tr("В плейлист"),
                    selected = choosingPlaylist,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        choosingPlaylist = !choosingPlaylist
                        choosingShare = false
                        choosingArtist = false
                    },
                    modifier = Modifier.weight(1f)
                )
                if (sharePayload != null) {
                    ContextMenuTile(
                        icon = Icons.AutoMirrored.Rounded.Send,
                        label = tr("Отправить другу"),
                        selected = choosingShare,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            choosingShare = !choosingShare
                            choosingPlaylist = false
                            choosingArtist = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Inline expandable Send to Friend panel (uses YouCloud 8.1 ShareToFriendPanel).
            AnimatedVisibility(
                visible = choosingShare && sharePayload != null,
                enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut()
            ) {
                sharePayload?.let { payload ->
                    when {
                        session != null && acceptedFriends.isNotEmpty() -> {
                            ShareToFriendPanel(
                                payload = payload,
                                friends = acceptedFriends,
                                social = social,
                                onSent = dismissSheet,
                                onExternalShare = {
                                    shareUrl?.let { shareText(context, it) }
                                    dismissSheet()
                                }
                            )
                        }
                        session != null && friendsAll == null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(PanelColors.container)
                                    .padding(vertical = 22.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AppLoadingIndicator(modifier = Modifier.size(36.dp), color = PanelColors.accent)
                            }
                        }
                        else -> {
                            SendToFriendEmptyCard(
                                signedIn = session != null,
                                onPrimaryAction = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (session != null) onOpenFriends() else onOpenProfile()
                                    dismissSheet()
                                },
                                onExternalShare = shareUrl?.let { url ->
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        shareText(context, url)
                                        dismissSheet()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Inline expandable Playlist picker.
            AnimatedVisibility(
                visible = choosingPlaylist,
                enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(PanelColors.container)
                ) {
                    item(key = "ctx-new-playlist") {
                        ContextMenuRow(
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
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
                            subtitle = tr("Создать свою подборку"),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showCreatePlaylistDialog = true
                            }
                        )
                    }
                    itemsIndexed(userPlaylists, key = { _, pl -> "ctx-pl-${pl.id}" }) { _, playlist ->
                        val alreadyIn = playlist.tracks.any { it.id == track.id }
                        val countText = menuTrackCountText(playlist.tracks.size)
                        val rowSubtitle = if (playlist.isLikedAlbum) {
                            "${tr("Альбом")} · $countText"
                        } else {
                            countText
                        }
                        ContextMenuDivider()
                        ContextMenuRow(
                            leading = {
                                if (!playlist.artworkUrl.isNullOrBlank()) {
                                    CoverImage(
                                        url = playlist.artworkUrl,
                                        size = 42.dp,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                } else {
                                    ContextMenuIconPuck(
                                        if (playlist.isLikedAlbum) {
                                            Icons.Rounded.Album
                                        } else {
                                            Icons.AutoMirrored.Rounded.QueueMusic
                                        }
                                    )
                                }
                            },
                            title = playlist.name,
                            subtitle = rowSubtitle,
                            trailing = if (alreadyIn) {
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
                                if (alreadyIn) {
                                    Toast.makeText(context, tr("Уже в «%s»", playlist.name), Toast.LENGTH_SHORT).show()
                                } else {
                                    onAddToPlaylist(playlist)
                                    Toast.makeText(context, tr("Добавлено в «%s»", playlist.name), Toast.LENGTH_SHORT).show()
                                }
                                dismissSheet()
                            }
                        )
                    }
                }
            }

            // Primary group: Queue, Radio/Wave, Artist, Album.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(PanelColors.container)
            ) {
                ContextMenuRow(
                    leading = { ContextMenuIconPuck(Icons.Rounded.QueuePlayNext) },
                    title = tr("Играть следующим"),
                    subtitle = tr("Сразу после текущего трека"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPlayNext()
                        dismissSheet()
                    }
                )
                ContextMenuDivider()
                ContextMenuRow(
                    leading = { ContextMenuIconPuck(Icons.AutoMirrored.Rounded.QueueMusic) },
                    title = tr("Добавить в очередь"),
                    subtitle = tr("В конец текущей очереди"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAddToQueue()
                        dismissSheet()
                    }
                )
                if (onRadio != null) {
                    ContextMenuDivider()
                    ContextMenuRow(
                        leading = { ContextMenuIconPuck(radioIcon) },
                        title = radioLabel,
                        subtitle = radioDescription,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRadio()
                            dismissSheet()
                        }
                    )
                }
                if (artists.isNotEmpty()) {
                    ContextMenuDivider()
                    val singleArtist = artists.singleOrNull()
                    if (singleArtist != null) {
                        ContextMenuRow(
                            leading = { ContextMenuIconPuck(Icons.Rounded.Person) },
                            title = tr("Открыть артиста"),
                            subtitle = singleArtist.username?.takeIf { it.isNotBlank() },
                            trailing = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = PanelColors.content.copy(alpha = 0.55f),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenArtist(singleArtist)
                                dismissSheet()
                            }
                        )
                    } else {
                        val namesLine = remember(artists) {
                            artists.mapNotNull { it.username?.takeIf(String::isNotBlank) }.joinToString(", ")
                        }
                        ContextMenuRow(
                            leading = { ContextMenuIconPuck(Icons.Rounded.Person) },
                            title = tr("Открыть артиста"),
                            subtitle = namesLine.takeIf { it.isNotBlank() },
                            trailing = {
                                Icon(
                                    imageVector = if (choosingArtist) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = PanelColors.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                choosingArtist = !choosingArtist
                                choosingShare = false
                                choosingPlaylist = false
                            }
                        )
                        AnimatedVisibility(
                            visible = choosingArtist,
                            enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                            exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(PanelColors.content.copy(alpha = 0.05f))
                            ) {
                                artists.forEach { artist ->
                                    ContextMenuDivider(startInset = 68.dp)
                                    ContextMenuRow(
                                        leading = {
                                            if (!artist.avatarUrl.isNullOrBlank()) {
                                                CoverImage(
                                                    url = artist.avatarUrl,
                                                    size = 38.dp,
                                                    shape = CircleShape
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(PanelColors.content.copy(alpha = 0.1f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Person,
                                                        contentDescription = null,
                                                        tint = PanelColors.accent,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        },
                                        title = artist.username?.takeIf { it.isNotBlank() } ?: tr("Артист"),
                                        subtitle = null,
                                        trailing = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = PanelColors.content.copy(alpha = 0.55f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onOpenArtist(artist)
                                            dismissSheet()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                if (onOpenAlbum != null) {
                    ContextMenuDivider()
                    ContextMenuRow(
                        leading = { ContextMenuIconPuck(Icons.Rounded.Album) },
                        title = tr("Открыть альбом"),
                        subtitle = null,
                        trailing = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = PanelColors.content.copy(alpha = 0.55f),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenAlbum()
                            dismissSheet()
                        }
                    )
                }
            }

            // Secondary group: Offline download/delete, Share/Copy link, and list-specific actions.
            val showDownloadRow = !isLocal && !isLive && !isDownloaded && !downloadedInPlaylist && (isDownloading || onDownload != null)
            val showRedownloadRow = !isLocal && !isLive && (isDownloaded || downloadedInPlaylist) && onRedownload != null
            val showDeleteDownloadRow = onDeleteDownload != null && (isDownloaded || (isLocal && extra.onRequestDeleteDownload != null))
            val showShareLinkRow = shareUrl != null
            val showSelectRow = extra.onSelectForMultiPick != null
            val showReorderRow = extra.onEnterReorderMode != null
            val showRemoveRow = extra.onRemoveFromCollection != null || extra.onRemoveFromQueue != null

            if (showDownloadRow || showRedownloadRow || showDeleteDownloadRow || showShareLinkRow || showSelectRow || showReorderRow || showRemoveRow) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(PanelColors.container)
                ) {
                    var needsDivider = false

                    if (showDownloadRow) {
                        needsDivider = true
                        if (isDownloading) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(42.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppCircularProgress(
                                        progress = downloadProgress,
                                        modifier = Modifier.size(34.dp),
                                        color = PanelColors.accent
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tr("Скачивается…"),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PanelColors.content,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tr("Трек сохраняется на устройство"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PanelColors.content.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else if (onDownload != null) {
                            ContextMenuRow(
                                leading = { ContextMenuIconPuck(Icons.Rounded.Download) },
                                title = tr("Скачать"),
                                subtitle = if (isFavorite) {
                                    tr("Сохранить файл на устройство")
                                } else {
                                    tr("Сохранить в любимое и на устройство")
                                },
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDownload()
                                    dismissSheet()
                                }
                            )
                        }
                    }

                    if (showRedownloadRow) {
                        if (needsDivider) ContextMenuDivider()
                        needsDivider = true
                        ContextMenuRow(
                            leading = { ContextMenuIconPuck(Icons.Rounded.Refresh) },
                            title = tr("Перескачать"),
                            subtitle = tr("Скачать файл заново на устройство"),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRedownload?.invoke()
                                dismissSheet()
                            }
                        )
                    }

                    if (shareUrl != null) {
                        if (needsDivider) ContextMenuDivider()
                        needsDivider = true
                        ContextMenuRow(
                            leading = { ContextMenuIconPuck(Icons.Rounded.Share) },
                            title = tr("Поделиться ссылкой"),
                            subtitle = tr("Отправить или скопировать ссылку"),
                            trailing = {
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        copyText(context, shareUrl)
                                        Toast.makeText(context, tr("Ссылка скопирована"), Toast.LENGTH_SHORT).show()
                                        dismissSheet()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = PanelColors.content.copy(alpha = 0.1f),
                                    contentColor = PanelColors.accent,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = tr("Скопировать ссылку"),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            },
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                shareText(context, shareUrl)
                                dismissSheet()
                            }
                        )
                    }

                    extra.onSelectForMultiPick?.let { onSelect ->
                        if (needsDivider) ContextMenuDivider()
                        needsDivider = true
                        ContextMenuRow(
                            leading = { ContextMenuIconPuck(Icons.Rounded.Checklist) },
                            title = extra.selectLabel ?: tr("Выбрать треки"),
                            subtitle = extra.selectSubtitle ?: tr("Выделить несколько треков"),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSelect()
                                dismissSheet()
                            }
                        )
                    }

                    extra.onEnterReorderMode?.let { onReorder ->
                        if (needsDivider) ContextMenuDivider()
                        needsDivider = true
                        ContextMenuRow(
                            leading = { ContextMenuIconPuck(Icons.Rounded.SwapVert) },
                            title = tr("Изменить порядок"),
                            subtitle = tr("Перетаскивать треки по одному или группой"),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onReorder()
                                dismissSheet()
                            }
                        )
                    }

                    extra.onRemoveFromQueue?.let { onRemoveFromQueue ->
                        if (needsDivider) ContextMenuDivider()
                        needsDivider = true
                        ContextMenuRow(
                            leading = { ContextMenuIconPuck(Icons.Rounded.RemoveCircleOutline, tint = colors.error) },
                            title = tr("Убрать из очереди"),
                            subtitle = null,
                            titleColor = colors.error,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRemoveFromQueue()
                                dismissSheet()
                            }
                        )
                    }

                    extra.onRemoveFromCollection?.let { onRemove ->
                        if (needsDivider) ContextMenuDivider()
                        needsDivider = true
                        ContextMenuRow(
                            leading = { ContextMenuIconPuck(Icons.Rounded.RemoveCircleOutline, tint = colors.error) },
                            title = extra.removeLabel ?: tr("Убрать из плейлиста"),
                            subtitle = null,
                            titleColor = colors.error,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRemove()
                                dismissSheet()
                            }
                        )
                    }

                    if (showDeleteDownloadRow) {
                        if (needsDivider) ContextMenuDivider()
                        ContextMenuRow(
                            leading = { ContextMenuIconPuck(Icons.Rounded.DeleteOutline, tint = colors.error) },
                            title = tr("Удалить из загрузок"),
                            subtitle = if (isLocal) {
                                tr("Удалить импортированный файл из приложения")
                            } else {
                                tr("Файл удалится с телефона, в любимых трек останется")
                            },
                            titleColor = colors.error,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDeleteDownload?.invoke()
                                dismissSheet()
                            }
                        )
                    }
                }
            }
        }

        if (showCreatePlaylistDialog) {
            AlertDialog(
                onDismissRequest = { showCreatePlaylistDialog = false },
                title = { Text(tr("Новый плейлист")) },
                text = {
                    OutlinedTextField(
                        value = playlistNameInput,
                        onValueChange = { playlistNameInput = it },
                        placeholder = { Text(tr("Название плейлиста")) },
                        singleLine = true
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val name = playlistNameInput.trim()
                            if (name.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCreatePlaylist(name)
                                showCreatePlaylistDialog = false
                                playlistNameInput = ""
                            }
                        }
                    ) {
                        Text(tr("Создать"))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCreatePlaylistDialog = false }) {
                        Text(tr("Отмена"))
                    }
                }
            )
        }
    }
}

@Composable
private fun ContextMenuTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    description: String? = null
) {
    val container by animateColorAsState(
        targetValue = if (selected) PanelColors.accent else PanelColors.container,
        animationSpec = tween(250),
        label = "ctxTileContainer"
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) PanelColors.onAccent else PanelColors.accent,
        animationSpec = tween(250),
        label = "ctxTileIcon"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) PanelColors.onAccent else PanelColors.content,
        animationSpec = tween(250),
        label = "ctxTileText"
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 32.dp else 22.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "ctxTileCorner"
    )
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(86.dp)
            .semantics { if (description != null) contentDescription = description },
        shape = RoundedCornerShape(corner),
        color = container,
        contentColor = iconColor
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 15.sp),
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SendToFriendEmptyCard(
    signedIn: Boolean,
    onPrimaryAction: () -> Unit,
    onExternalShare: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(PanelColors.container)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (signedIn) {
                tr("Добавь друзей, чтобы отправлять треки прямо в чат")
            } else {
                tr("Войди в аккаунт YouCloud, чтобы отправлять треки друзьям")
            },
            style = MaterialTheme.typography.bodySmall,
            color = PanelColors.content.copy(alpha = 0.78f)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onPrimaryAction,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PanelColors.accent,
                    contentColor = PanelColors.onAccent
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) {
                Icon(
                    imageVector = if (signedIn) Icons.Rounded.Group else Icons.AutoMirrored.Rounded.Login,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (signedIn) tr("Открыть друзей") else tr("Войти"),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onExternalShare != null) {
                Surface(
                    onClick = onExternalShare,
                    shape = RoundedCornerShape(16.dp),
                    color = PanelColors.content.copy(alpha = 0.1f),
                    contentColor = PanelColors.content,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = tr("Отправить через другое приложение"),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuRow(
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    titleColor: Color = PanelColors.content,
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
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = PanelColors.content.copy(alpha = 0.7f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun ContextMenuIconPuck(
    icon: ImageVector,
    tint: Color = PanelColors.accent
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(PanelColors.content.copy(alpha = 0.1f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun ContextMenuDivider(startInset: androidx.compose.ui.unit.Dp = 70.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startInset, end = 16.dp)
            .height(1.dp)
            .background(PanelColors.content.copy(alpha = 0.09f))
    )
}
