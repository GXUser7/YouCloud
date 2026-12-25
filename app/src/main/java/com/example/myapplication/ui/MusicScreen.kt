@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.example.myapplication.ui

import com.example.myapplication.i18n.english
import com.example.myapplication.i18n.tr
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.animation.core.animateDecay
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.SizeTransform
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import kotlin.math.roundToInt
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.unit.em
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.util.lerp
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Download
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.input.pointer.PointerEventPass
import com.example.myapplication.data.ActionQueueNotice
import com.example.myapplication.data.LyricLine
import com.example.myapplication.data.YtAuth
import com.example.myapplication.data.YtShelf
import com.example.myapplication.data.SPOTIFY_LIKED
import com.example.myapplication.data.SPOTIFY_PLAYLIST
import com.example.myapplication.data.SOUNDCLOUD_LIKED_PLAYLIST_ID
import com.example.myapplication.data.SoundCloudLikesAlbum
import com.example.myapplication.data.isSoundCloudLiked
import com.example.myapplication.data.spotifyId
import com.example.myapplication.data.social.ShowcaseSlot
import com.example.myapplication.data.isYtLikedMusic
import com.example.myapplication.data.youTubeTrackId
import com.example.myapplication.data.liveVideoId
import com.example.myapplication.data.youTubeVideoId
import com.example.myapplication.data.artistNames
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.AutoAwesome
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.zIndex
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.isActive
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.myapplication.ui.theme.AppShapes
import com.example.myapplication.ui.theme.AppTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.example.myapplication.data.SettingsRepository
import com.example.myapplication.data.SpotifyAudioPriority
import com.example.myapplication.data.social.ChatSharePayload
import com.example.myapplication.data.social.Relation
import com.example.myapplication.data.social.Social
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import androidx.media3.common.Player
import com.example.myapplication.data.DownloadState
import com.example.myapplication.data.FavoriteTrack
import com.example.myapplication.data.MixSection
import com.example.myapplication.data.MoreSection
import com.example.myapplication.data.SoundCloudMix
import com.example.myapplication.data.SharedLinks
import com.example.myapplication.data.SoundCloudTrack
import com.example.myapplication.data.Playlist
import com.example.myapplication.data.SoundCloudPlaylist
import com.example.myapplication.data.SoundCloudUser
import com.example.myapplication.data.ArtworkUrls
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import kotlin.math.max
import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import android.os.Message
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import android.content.Context
import android.widget.FrameLayout
import android.widget.Toast
import android.view.ViewGroup
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.absoluteValue
import kotlin.math.pow
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.min
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.unit.DpSize
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.myapplication.data.WaveSource
import com.example.myapplication.data.isSoundCloudTrack
import com.example.myapplication.data.sourceKey
import androidx.compose.material.icons.filled.Radio

/**
 * Offscreen WebView that refreshes SoundCloud credentials without interrupting the user.
 *
 * The browser session cookie usually outlives the OAuth token, so loading a normal page
 * makes the site's own scripts issue authorised API calls; we read the fresh `client_id`
 * and `Authorization: OAuth` straight off those requests — the same interception the
 * visible login screen uses.
 *
 * Parked far off-screen rather than sized to zero: it still lays out and runs scripts at a
 * realistic viewport, but can never be seen or touched.
 */
@Composable
fun MusicScreen(viewModel: MusicViewModel) {
    val haptic = LocalHapticFeedback.current
    // How far search's dock (the field, the services) has gone down out of the way of the results,
    // 0 to 1: the mini player standing on it goes down with it (see SearchDockHide).
    val searchDockHidden = remember { Animatable(0f) }
    // Signed in to SoundCloud: no longer what the app waits behind, a service like the others.
    val soundCloudConnected by viewModel.soundCloudConnected.collectAsState()
    val soundCloudLoginOpen by viewModel.soundCloudLoginOpen.collectAsState()
    val tracks by viewModel.tracks.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    // Looked up by the progress bars themselves as they draw: see [DownloadProgressOf].
    val downloadProgressMap = viewModel.downloadProgress.collectAsState()
    val downloadProgress = remember { DownloadProgressOf { downloadProgressMap.value[it] } }
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isPlaybackBuffering by viewModel.isPlaybackBuffering.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val shuffleEnabled by viewModel.shuffleEnabled.collectAsState()
    val currentTrackTitle by viewModel.currentTrackTitle.collectAsState()
    val selectedTrack by viewModel.selectedTrack.collectAsState()
    val currentPlayingTrack by viewModel.currentPlayingTrack.collectAsState()
    val trackVideo by viewModel.trackVideo.collectAsState()
    val pendingTrackVideo by viewModel.pendingTrackVideo.collectAsState()
    val currentTrackId by viewModel.currentTrackId.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val downloadedFolderArtworkUri by viewModel.downloadedFolderArtworkUri.collectAsState()
    val clientId by viewModel.clientId.collectAsState()
    val oauthToken by viewModel.oauthToken.collectAsState()
    val mixSection by viewModel.mixSection.collectAsState()
    val stationSection by viewModel.stationSection.collectAsState()
    val trendingSection by viewModel.trendingSection.collectAsState()
    val moreSections by viewModel.moreSections.collectAsState()
    val lyrics by viewModel.lyrics.collectAsState()
    val ytHome by viewModel.ytHome.collectAsState()
    val ytPlaylists by viewModel.ytPlaylists.collectAsState()
    val soundCloudPlaylists by viewModel.soundCloudPlaylists.collectAsState()
    val ytHomeLoading by viewModel.ytHomeLoading.collectAsState()
    val ytHomeError by viewModel.ytHomeError.collectAsState()
    val ytMusicAccount by viewModel.ytMusicAccount.collectAsState()
    val spotifyAccount by viewModel.spotifyAccount.collectAsState()
    val spotifyHome by viewModel.spotifyHome.collectAsState()
    val spotifyLoading by viewModel.spotifyHomeLoading.collectAsState()
    val spotifyError by viewModel.spotifyHomeError.collectAsState()
    val ytLoginOpen by viewModel.ytLoginOpen.collectAsState()
    val mixesLoading by viewModel.mixesLoading.collectAsState()
    val loadingMixId by viewModel.loadingMixId.collectAsState()
    val selectedMix by viewModel.selectedMix.collectAsState()
    val playingMixId by viewModel.playingMixId.collectAsState()
    val mixTracks by viewModel.mixTracks.collectAsState()
    // Held, not read: it changes twice a second while a track plays, and read here it rebuilt this
    // whole screen each time. Only the seek bar, the lyrics and the mini player's progress read it.
    val playbackPosition = viewModel.playbackPositionMs.collectAsState()
    val playbackDurationMs by viewModel.playbackDurationMs.collectAsState()
    val castingTo by com.example.myapplication.player.AudioOutputs.castingTo.collectAsState()
    val isCasting = castingTo != null
    val screen by viewModel.screen.collectAsState()
    val activeQueue by viewModel.activeQueue.collectAsState()
    val pinnedQueueIds by viewModel.pinnedQueueTrackIds.collectAsState()
    val queueUndo by viewModel.queueUndo.collectAsState()
    val waveRefilling by viewModel.waveRefilling.collectAsState()
    val userId by viewModel.userId.collectAsState()
    val playlists by viewModel.playlists.collectAsState(initial = emptyList())
    val selectedPlaylist by viewModel.selectedPlaylist.collectAsState()
    val isClientIdExpired by viewModel.isClientIdExpired.collectAsState()
    val needsRelogin by viewModel.needsRelogin.collectAsState()
    val homeSelectedTab by viewModel.homeSelectedTab.collectAsState()
    var showTrackActionsDialog by remember { mutableStateOf(false) }
    var trackMenuRequest by remember { mutableStateOf<TrackMenuRequest?>(null) }
    // The full player pulled off its place: see TrackDetailScreen's onPulledChange.
    var playerPulled by remember { mutableStateOf(false) }
    // A finger on the full player, which may be about to pull it down.
    var playerTouched by remember { mutableStateOf(false) }
    // Tracks being picked in "Скачанное": their toolbar has the bottom edge, as home's has.
    // The page over home, if any (a mix opens over it on its own, see mixShown), and whether one
    // is being pulled off its place.
    val pages = androidx.compose.animation.core.updateTransition(
        targetState = screen.takeIf { it != AppScreen.HOME && it != AppScreen.MIX_DETAIL },
        label = "pages"
    )
    var pagePulled by remember { mutableStateOf(false) }
    // The page being pulled off, as the pull began, and what lies under it (or home when null).
    // Read from the page pulled, not from where the screens are going: once closed onto the page
    // under it, the pull stays on for a frame or two while the outgoing page disposes, and reading
    // from the new targetState would flash home or mount the next page under it for a frame.
    var pulledPage by remember { mutableStateOf<AppScreen?>(null) }
    val pageUnder by remember { derivedStateOf { if (pagePulled) viewModel.pageUnder(pulledPage) else null } }
    val homeUnderPull by remember { derivedStateOf { pagePulled && pageUnder == null } }
    val mixShown = remember { MutableTransitionState(false) }
    // It stays under the player opened from it, as any screen does: hidden while the player was
    // up, it went away with its list and came back in from the top of it, and pulling the player
    // down showed home instead of the mix.
    mixShown.targetState = selectedMix != null
    val playerShown = remember { MutableTransitionState(false) }
    playerShown.targetState = selectedTrack != null
    // The full player, opaque, covers the whole screen: the backdrop and the screens under it
    // aren't drawn meanwhile. With a video in the player they were painted again on every frame
    // of it, unseen — half of what the phone's graphics had to do. A finger on the player draws
    // them again at once, so that a pull finds them there.
    val playerCovers by remember {
        derivedStateOf { playerShown.isIdle && playerShown.currentState && !playerPulled && !playerTouched }
    }
    // How much of home shows: it fades back as a page comes over it — search and settings are
    // see-through between their cards, and home under them in full showed through as they came in
    // — and back in as the page goes. Under a page being pulled off it shows at once, whole: that
    // is what the pull uncovers.
    val homeShown = remember { Animatable(if (screen == AppScreen.HOME || screen == AppScreen.MIX_DETAIL) 1f else 0f) }
    LaunchedEffect(homeShown) {
        snapshotFlow { (pages.targetState == null) to homeUnderPull }.collectLatest { (noPage, uncovered) ->
            when {
                uncovered -> homeShown.snapTo(1f)
                noPage -> homeShown.animateTo(1f, tween(240))
                else -> homeShown.animateTo(0f, tween(160))
            }
        }
    }
    // Gone from under a page, or under a mix that has come up over it, home isn't drawn at all.
    val homeHidden by remember {
        derivedStateOf {
            !homeUnderPull && (homeShown.value == 0f || (mixShown.isIdle && mixShown.currentState))
        }
    }
    // What is covered, for what moves by itself there (see LocalCovered): read as it is needed,
    // so that nothing composes again each time a finger lands on the player.
    val homeCovered = remember { { homeHidden || playerCovers } }
    val pagesCovered = remember { { playerCovers } }
    val showDebugPercentage by viewModel.showDebugPercentage.collectAsState()
    val downloadedPercentages by viewModel.downloadedPercentages.collectAsState()
    val isAllArtistTracksLoaded by viewModel.isAllArtistTracksLoaded.collectAsState()
    val backgroundMotion by viewModel.settingsRepo.backgroundMotion.collectAsState()
    val smoothMotion by viewModel.settingsRepo.smoothMotion.collectAsState()
    // Read by the loops on every frame, not composed: see MotionPace.
    androidx.compose.runtime.SideEffect { MotionPace.smooth = smoothMotion }
    val freeShelfSwipe by viewModel.settingsRepo.freeShelfSwipe.collectAsState()
    androidx.compose.runtime.SideEffect { ShelfSwipe.free = freeShelfSwipe }
    val playerCoverColors by viewModel.settingsRepo.playerCoverColors.collectAsState()
    val videoGlowStyle by viewModel.settingsRepo.videoGlowStyle.collectAsState()
    val coverGlowStyle by viewModel.settingsRepo.coverGlowStyle.collectAsState()

    // The playing track's cover colours are worked out before the player opens, so it opens in
    // them instead of fading over from the app's own every time; and its neighbours' in the queue
    // as well, so the player turns to the next track's colours with its cover, not a while later.
    val coverContext = LocalContext.current
    LaunchedEffect(playerCoverColors, currentPlayingTrack?.id, activeQueue) {
        if (!playerCoverColors) return@LaunchedEffect
        val current = currentPlayingTrack ?: return@LaunchedEffect
        val index = activeQueue.indexOfFirst { it.id == current.id }
        val neighbours = if (index < 0) emptyList() else activeQueue.drop(index + 1).take(2) + listOfNotNull(activeQueue.getOrNull(index - 1))
        (listOf(current) + neighbours)
            .mapNotNull { it.artworkUrl?.takeIf(String::isNotBlank) }
            .forEach { prefetchCoverColors(coverContext, it) }
    }

    val yandexPlaylists by viewModel.yandexPlaylists.collectAsState()
    val yandexShelves by viewModel.yandexShelves.collectAsState()
    // What each service's home opens on, in its big carousel (see HomeSetupOverlay).
    val homeHeroes by viewModel.settingsRepo.homeHeroes.collectAsState()
    val multiServiceWave by viewModel.settingsRepo.multiServiceWave.collectAsState()
    val waveSources by viewModel.settingsRepo.waveSources.collectAsState()
    val yandexWavePicks by viewModel.yandexWavePicks.collectAsState()
    val activeRadioKind by viewModel.activeRadioKind.collectAsState()
    val yandexWaveOn by viewModel.yandexWaveOn.collectAsState()
    val yandexRadioOn by viewModel.yandexRadioOn.collectAsState()
    val trackFx by viewModel.trackFx.collectAsState()
    val playerFxButton by viewModel.settingsRepo.playerFxButton.collectAsState()
    val yandexWaveStarting by viewModel.yandexWaveStarting.collectAsState()
    val yandexToken by viewModel.yandexToken.collectAsState()
    val hasYandexToken = yandexToken.isNotEmpty()
    val yandexLoginUrl by viewModel.yandexLoginUrl.collectAsState()
    val antiBotCaptchaUrl by viewModel.antiBotCaptchaUrl.collectAsState()

    val searchOpenedPlaylist by viewModel.searchOpenedPlaylist.collectAsState()
    // An album opened over the artist's page: a collection screen, with its toolbar under the thumb.
    val artistAlbumOpen by viewModel.selectedArtistPlaylist.collectAsState()
    val playingFrom by viewModel.playingFrom.collectAsState()
    val togetherState by viewModel.together.state.collectAsState()
    val crossfadeSeconds by viewModel.settingsRepo.crossfadeSeconds.collectAsState()
    var showTogether by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    // The friends opened on the requests: from the profile's "заявки", or the avatar's menu.
    var friendsOnRequests by remember { mutableStateOf(false) }
    // The avatar's menu on home (see AccountMenu): shut once anything else comes over home.
    val accountMenu = rememberAccountMenuState()
    // Signed in, the profile has a dock at its foot, as search has, for the mini player to stand on.
    val socialSession by remember { com.example.myapplication.data.social.Social.get(coverContext) }.session.collectAsState()
    val notifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            com.example.myapplication.data.social.ChatNotifications.ensureChannel(coverContext)
            com.example.myapplication.data.social.ChatNotifications.ensureScheduled(coverContext)
        }
    }
    LaunchedEffect(socialSession?.userId) {
        if (socialSession != null) {
            if (com.example.myapplication.data.social.ChatNotifications.hasPermission(coverContext)) {
                com.example.myapplication.data.social.ChatNotifications.ensureChannel(coverContext)
            } else if (!com.example.myapplication.data.social.ChatNotifications.wasPermissionAsked(coverContext)) {
                com.example.myapplication.data.social.ChatNotifications.markPermissionAsked(coverContext)
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    LaunchedEffect(screen, selectedMix != null, selectedTrack != null) {
        if (screen != AppScreen.HOME || selectedMix != null || selectedTrack != null) accountMenu.close()
    }

    val downloadedTracks by viewModel.downloadedTracks.collectAsState()
    val downloadedIds = remember(downloadedTracks) { downloadedTracks.mapTo(HashSet()) { it.id } }
    val soundCloudLikesAlbum by viewModel.soundCloudLikesAlbum.collectAsState()
    val pendingActionsCount by viewModel.pendingActionsCount.collectAsState()
    val actionQueueNotice by viewModel.actionQueueNotice.collectAsState()
    val pendingActionsRetrying by viewModel.pendingActionsRetrying.collectAsState()
    val history by viewModel.history.collectAsState()

    // Checks the SoundCloud session whenever the app comes back, so a token that lapsed in the
    // meantime is renewed before the next tap needs it; and «Любимое» hears of changes made on
    // other devices while the app is in sight.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) viewModel.onAppForeground()
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) viewModel.onAppBackground()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onAppBackground()
        }
    }

    BackHandler(enabled = selectedTrack != null) {
        viewModel.closeTrack()
    }

    BackHandler(enabled = selectedMix != null && selectedTrack == null) {
        viewModel.closeMix()
    }

    BackHandler(enabled = selectedTrack == null && selectedMix == null && screen != AppScreen.HOME) {
        when (screen) {
            AppScreen.SEARCH -> if (searchOpenedPlaylist != null) {
                viewModel.closeSearchPlaylist()
            } else {
                viewModel.closeSearch()
            }
            AppScreen.DOWNLOADS -> viewModel.closeDownloads()
            AppScreen.HISTORY -> viewModel.closeHistory()
            AppScreen.PROFILE -> viewModel.closeProfile()
            AppScreen.FRIENDS -> viewModel.closeFriends()
            AppScreen.PERSON -> viewModel.closePerson()
            AppScreen.CHATS -> viewModel.closeChats()
            AppScreen.CHAT -> viewModel.closeChat()
            AppScreen.PLAYLISTS -> viewModel.closePlaylists()
            AppScreen.SETTINGS -> viewModel.closeSettings()
            AppScreen.MIX_DETAIL -> viewModel.closeMix()
            AppScreen.PLAYLIST_DETAIL -> viewModel.closePlaylist()
            AppScreen.YANDEX_PLAYLIST_DETAIL -> viewModel.deselectYandexPlaylist()
            AppScreen.YTM_SET_DETAIL -> viewModel.closeYtSet()
            // An album opened on the artist's page closes back to the page, as pulling it down does.
            AppScreen.ARTIST_DETAIL -> if (viewModel.selectedArtistPlaylist.value != null) {
                viewModel.deselectArtistPlaylist()
            } else {
                viewModel.closeArtist()
            }
            AppScreen.HOME -> Unit
        }
    }

    // What glass shows: the screens over the backdrop (for the mini player, which floats over them
    // all). The backdrop itself is under the window, and glass opens down to it (see frosted).
    val screensFrost = rememberFrostSource()
    Box(modifier = Modifier.fillMaxSize()) {
        // The full player is opaque; nothing behind it needs a frame, or the accelerometer.
        ExpressiveBackground(motionEnabled = backgroundMotion, animated = selectedTrack == null && !playerCovers)

        if (soundCloudLoginOpen) {
            SoundCloudLoginDialog(viewModel = viewModel, onDismiss = viewModel::cancelSoundCloudLogin)
        }

        yandexLoginUrl?.let { url ->
            YandexLoginDialog(
                loginUrl = url,
                onTokenCaptured = { token ->
                    viewModel.onYandexTokenCaptured(token)
                },
                onDismiss = {
                    viewModel.cancelYandexLogin()
                }
            )
        }

        antiBotCaptchaUrl?.let { url ->
            AntiBotCaptchaDialog(
                captchaUrl = url,
                onSolved = viewModel::onAntiBotCaptchaSolved,
                onDismiss = viewModel::dismissAntiBotCaptcha
            )
        }

        if (ytLoginOpen) {
            YtMusicLoginDialog(
                onCaptured = viewModel::onYtMusicLoginCaptured,
                onDismiss = viewModel::cancelYtMusicLogin
            )
        }

        val albumLibrary = remember(playlists) {
            AlbumLibrary(
                likedBySource = playlists.mapNotNull { p -> p.sourceKey?.let { it to p } }.toMap(),
                onToggleLike = { album, artistName ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.toggleAlbumLike(album, artistName)
                },
                onDownload = { playlist ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.downloadPlaylist(playlist.id)
                },
                onDownloadAlbum = { album, artistName ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.downloadAlbum(album, artistName)
                },
                onTogglePlay = viewModel::togglePlayPause,
                onShuffle = { tracks, source ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.playShuffled(tracks, source = source)
                },
                onToggleMix = { mix, title, tracks ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.toggleMixSave(mix, title, tracks)
                },
                onDownloadMix = { mix, title, tracks ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.downloadMix(mix, title, tracks)
                }
            )
        }
        val playlistBatchPicker = remember(playlists) {
            PlaylistBatchPicker(
                playlists = playlists,
                onAddTracks = { target, tracksToAdd ->
                    viewModel.addTracksToPlaylist(target.id, tracksToAdd)
                },
                onCreateAndAdd = { name, tracksToAdd ->
                    viewModel.createPlaylistWithTracks(name, tracksToAdd)
                }
            )
        }
        var artistMultiSelectActive by remember { mutableStateOf(false) }
        LaunchedEffect(screen) {
            if (screen != AppScreen.ARTIST_DETAIL) artistMultiSelectActive = false
        }
        androidx.compose.runtime.CompositionLocalProvider(
            LocalAlbumLibrary provides albumLibrary,
            LocalPlaylistBatchPicker provides playlistBatchPicker,
            LocalPlayerOpen provides (selectedTrack != null),
            LocalMiniPlayerShown provides (currentTrackTitle != null),
            LocalOpenTrackMenu provides { track, extra -> trackMenuRequest = TrackMenuRequest(track, extra) },
            LocalFrostSources provides emptyList(),
            LocalNowPlaying provides NowPlaying(isPlaying, playingFrom, currentTrackId),
            LocalDownloadedIds provides downloadedIds,
            LocalTogether provides togetherLabel(togetherState)?.let { label -> TogetherBadge(label) { showTogether = true } }
        ) {
            Box(modifier = Modifier.fillMaxSize().drawWithContent { if (!playerCovers) drawContent() }.frostSource(screensFrost)) {
            // Every screen stands on the moving backdrop: their pages, panels, buttons and cards
            // are glass. (Not the full player, which draws its own backdrop.)
            androidx.compose.runtime.CompositionLocalProvider(
                LocalGlass provides true,
                // Lists past their ends move rather than stretch: see GlassOverscroll.
                androidx.compose.foundation.LocalOverscrollFactory provides GlassOverscrollFactory,
                LocalPagePulled provides { pulled ->
                    if (pulled && !pagePulled) pulledPage = pages.targetState
                    pagePulled = pulled
                    if (!pulled) pulledPage = null
                }
            ) {
            // Home at the bottom, always there: a page over it pulled down shows it under the page
            // at once, as the player shows what it was opened from, and coming back finds it as it
            // was left. Covered by a page that has settled it isn't drawn, nor does anything on it
            // move by itself (see LocalCovered).
            // Under a page pulled off it, whole at once: on the frame the pull starts, not the next
            // (homeShown snaps to it a frame later), its glass blurring the backdrop with it.
            UnderPages(hidden = { homeHidden }, shown = { if (homeUnderPull) 1f else homeShown.value }) {
                androidx.compose.runtime.CompositionLocalProvider(LocalCovered provides homeCovered) {
                        HomeScreen(
                            mixSection = mixSection,
                            stationSection = stationSection,
                            trendingSection = trendingSection,
                            moreSections = moreSections,
                            soundCloudPlaylists = soundCloudPlaylists,
                            ytShelves = ytHome,
                            ytPlaylists = ytPlaylists,
                            spotifyShelves = spotifyHome,
                            spotifyConnected = spotifyAccount != null,
                            spotifyLoading = spotifyLoading,
                            spotifyError = spotifyError,
                            onSpotifyLogin = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openSpotifyLogin()
                            },
                            onReloadSpotify = viewModel::loadSpotifyHome,
                            onOpenSpotifyArtist = { artist ->
                                viewModel.openArtistDetails(artist.id ?: 0L, artist.permalinkUrl, artist.username, avatarUrl = artist.avatarUrl)
                            },
                            ytConnected = ytMusicAccount != null,
                            yandexConnected = hasYandexToken,
                            soundCloudConnected = soundCloudConnected,
                            ytLoading = ytHomeLoading,
                            ytError = ytHomeError,
                            onOpenYtSet = { set ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openYtSet(set)
                            },
                            onPlayYtTrack = { track, queue ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.playQueuedTrack(track, queue)
                            },
                            onYtLogin = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openYtMusicLogin()
                            },
                            onReloadYt = { viewModel.loadYtHome(again = true) },
                            onReloadYandex = viewModel::loadYandexPlaylists,
                            mixesLoading = mixesLoading,
                            loadingMixId = loadingMixId,
                            hasOauthToken = oauthToken.isNotBlank(),
                            mixesError = if (screen == AppScreen.HOME) errorMessage else null,
                            clientId = clientId,
                            playingMixId = playingMixId,
                            isPlaying = isPlaying,
                            isClientIdExpired = isClientIdExpired,
                            needsRelogin = needsRelogin,
                            downloadedCount = downloadedTracks.size,
                            downloadedFolderArtworkUri = downloadedFolderArtworkUri,
                            history = history,
                            soundCloudLikesAlbum = soundCloudLikesAlbum,
                            playlists = playlists,
                            yandexPlaylists = yandexPlaylists,
                            yandexShelves = yandexShelves,
                            onPlayYandexTrack = { track, queue -> viewModel.playYandexTrack(track, queue) },
                            wave = run {
                                val availableWaveSources = buildList {
                                    if (hasYandexToken) add(WaveSource.YANDEX)
                                    if (soundCloudConnected) add(WaveSource.SOUNDCLOUD)
                                    if (ytMusicAccount != null) add(WaveSource.YOUTUBE)
                                    if (spotifyAccount != null) add(WaveSource.SPOTIFY)
                                }
                                val selectedWaveSources = availableWaveSources
                                    .filter { it in waveSources }
                                    .ifEmpty { availableWaveSources.take(1) }
                                HomeWave(
                                    on = yandexWaveOn,
                                    starting = yandexWaveStarting,
                                    multiMode = multiServiceWave,
                                    picks = yandexWavePicks,
                                    availableSources = availableWaveSources,
                                    selectedSources = selectedWaveSources,
                                    onToggle = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.toggleYandexWave()
                                    },
                                    onPick = viewModel::pickYandexWave,
                                    onReset = viewModel::resetYandexWave,
                                    onToggleSource = viewModel::toggleWaveSource,
                                    onSelectAllSources = viewModel::selectAllWaveSources
                                )
                            },
                            heroes = homeHeroes,
                            miniPlayerShown = currentTrackTitle != null,
                            onOpenPlaylist = viewModel::openPlaylist,
                            onOpenYandexPlaylist = { playlist ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.selectYandexPlaylist(playlist)
                            },
                            onCreatePlaylist = viewModel::createPlaylist,
                            onRelogin = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openSoundCloudLogin()
                            },
                            onAutoRefreshClientId = viewModel::tryAutoRefreshClientId,
                            selectedTab = homeSelectedTab,
                            onTabSelected = viewModel::setHomeSelectedTab,
                            onOpenSearch = { spotifySelected ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (spotifySelected) viewModel.setSearchSource(SearchSource.SPOTIFY)
                                viewModel.openSearch()
                            },
                            onOpenDownloads = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openDownloads()
                            },
                            onOpenHistory = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openHistory()
                            },
                            onOpenSoundCloudLikes = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openSoundCloudLikesAlbum()
                            },
                            onOpenSettings = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openSettings()
                            },
                            onOpenProfile = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openProfile()
                            },
                            onOpenFriends = { requests ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                friendsOnRequests = requests
                                viewModel.openFriends()
                            },
                            onOpenPerson = { id ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openPerson(id)
                            },
                            onOpenChats = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openChats()
                            },
                            accountMenu = accountMenu,
                            onOpenMix = { mix ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openMix(mix)
                            },
                            onReloadMixes = viewModel::loadMixes,
                            updates = viewModel.updates
                        )
                }
            }
            // The account's pages: as pages, and under one of them being pulled off (see pageUnder).
            val accountPage: @Composable (AppScreen) -> Unit = { page ->
                when (page) {
                    AppScreen.PROFILE -> ProfileScreen(
                        onClose = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.closeProfile()
                        },
                        onOpenSettings = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.openSettings()
                        },
                        onOpenFriends = { requests ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            friendsOnRequests = requests
                            viewModel.openFriends()
                        },
                        onOpenPerson = { id ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.openPerson(id)
                        },
                        nowPlaying = currentPlayingTrack,
                        isPlaying = isPlaying,
                        onOpenNowPlaying = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentPlayingTrack?.let(viewModel::openTrack)
                        },
                        onPickShowcase = { slot ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.pickShowcase(slot)
                        },
                        onPlayLink = viewModel::openSharedText
                    )
                    AppScreen.FRIENDS -> FriendsScreen(
                        onClose = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.closeFriends()
                        },
                        onOpenPerson = { id ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.openPerson(id)
                        },
                        startWithRequests = friendsOnRequests
                    )
                    AppScreen.PERSON -> {
                        val personId by viewModel.personId.collectAsState()
                        personId?.let { id ->
                            PersonScreen(
                                id = id,
                                onClose = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.closePerson()
                                },
                                onPlayLink = viewModel::openSharedText
                            )
                        }
                    }
                    AppScreen.CHATS -> ChatListScreen(
                        onClose = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.closeChats()
                        },
                        onOpenChat = { id ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.openChat(id)
                        },
                        onOpenItem = { link ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.openSharedText(link, openPlayer = false)
                        }
                    )
                    AppScreen.CHAT -> {
                        val chatPeerId by viewModel.chatPeerId.collectAsState()
                        chatPeerId?.let { id ->
                            ChatThreadScreen(
                                peerId = id,
                                onClose = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.closeChat()
                                },
                                onOpenPerson = { pid ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.openPerson(pid)
                                },
                                onPlayTrackLink = { link ->
                                    viewModel.openSharedText(link, openPlayer = false)
                                },
                                onOpenAlbumLink = { link ->
                                    viewModel.openSharedText(link, openPlayer = false)
                                },
                                onLikeTrackLink = viewModel::likeTrackFromLink
                            )
                        }
                    }
                    else -> Unit
                }
            }
            // Search: as a page, and under an artist opened from it being pulled off (see pageUnder).
            val searchPage: @Composable () -> Unit = {
                val searchSource by viewModel.searchSource.collectAsState()
                val ytSearch by viewModel.ytSearch.collectAsState()
                val spotifySearch by viewModel.spotifySearch.collectAsState()
                // Each service once connected in settings, SoundCloud as the others. None at all:
                // SoundCloud's page, which says to connect one.
                val searchSources = buildList {
                    if (soundCloudConnected) add(SearchSource.SOUNDCLOUD)
                    if (hasYandexToken) add(SearchSource.YANDEX)
                    if (ytMusicAccount != null) add(SearchSource.YOUTUBE)
                    if (spotifyAccount != null) add(SearchSource.SPOTIFY)
                }.ifEmpty { listOf(SearchSource.SOUNDCLOUD) }
                val yandexSearchQuery by viewModel.yandexSearchQuery.collectAsState()
                val yandexTracks by viewModel.yandexTracks.collectAsState()
                val yandexLoading by viewModel.yandexLoading.collectAsState()
                val yandexError by viewModel.yandexError.collectAsState()
                val yandexHasMore by viewModel.yandexHasMore.collectAsState()
                val yandexLoadingMore by viewModel.yandexLoadingMore.collectAsState()
                val searchAlbums by viewModel.searchAlbums.collectAsState()
                val searchPlaylists by viewModel.searchPlaylists.collectAsState()
                val searchArtists by viewModel.searchArtists.collectAsState()
                val yandexSearchAlbums by viewModel.yandexSearchAlbums.collectAsState()
                val yandexSearchPlaylists by viewModel.yandexSearchPlaylists.collectAsState()
                val yandexSearchArtists by viewModel.yandexSearchArtists.collectAsState()
                val searchHasMore by viewModel.searchHasMore.collectAsState()
                val searchLoadingMore by viewModel.searchLoadingMore.collectAsState()
                val searchPlaylistLoading by viewModel.searchPlaylistLoading.collectAsState()
                val searchPlaylistError by viewModel.searchPlaylistError.collectAsState()
                // Picking for the profile's showcase: a tap on what it wants puts it there.
                val showcasePick by viewModel.showcasePick.collectAsState()
                SearchScreen(
                    dockHidden = searchDockHidden,
                    title = showcasePick?.pickTitle ?: tr("Поиск"),
                    allowMultiSelect = showcasePick == null,
                    query = searchQuery,
                    tracks = tracks,
                    favorites = favorites,
                    currentTrackId = currentTrackId,
                    downloadProgress = downloadProgress,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    onBack = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.closeSearch()
                    },
                    onQueryChange = viewModel::onSearchQueryChange,
                    onPlayTrack = { track ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (showcasePick == ShowcaseSlot.TRACK) viewModel.chooseShowcaseTrack(track) else viewModel.playQueuedTrack(track)
                    },
                    onFavoriteClick = { track ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.toggleFavorite(track)
                    },
                    source = searchSource,
                    sources = searchSources,
                    onSearchSourceChanged = viewModel::setSearchSource,
                    yandexQuery = yandexSearchQuery,
                    yandexTracks = yandexTracks,
                    yandexLoading = yandexLoading,
                    yandexError = yandexError,
                    onYandexQueryChange = viewModel::onYandexSearchQueryChange,
                    ytSearch = ytSearch,
                    spotifySearch = spotifySearch,
                    onSpotifyQueryChange = viewModel::onSpotifySearchQueryChange,
                    onYtQueryChange = viewModel::onYtSearchQueryChange,
                    albums = searchAlbums,
                    playlists = searchPlaylists,
                    artists = searchArtists,
                    yandexAlbums = yandexSearchAlbums,
                    yandexPlaylists = yandexSearchPlaylists,
                    yandexArtists = yandexSearchArtists,
                    onOpenArtist = { artist ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (showcasePick == ShowcaseSlot.ARTIST) viewModel.chooseShowcaseArtist(artist) else viewModel.openArtistFromSearch(artist)
                    },
                    hasMore = when (searchSource) {
                        SearchSource.SOUNDCLOUD -> searchHasMore
                        SearchSource.YANDEX -> yandexHasMore
                        SearchSource.YOUTUBE -> ytSearch.page?.continuation != null
                        SearchSource.SPOTIFY -> spotifySearch.page?.continuation != null
                    },
                    isLoadingMore = when (searchSource) {
                        SearchSource.SOUNDCLOUD -> searchLoadingMore
                        SearchSource.YANDEX -> yandexLoadingMore
                        SearchSource.YOUTUBE -> ytSearch.loadingMore
                        SearchSource.SPOTIFY -> spotifySearch.loadingMore
                    },
                    onLoadMore = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        when (searchSource) {
                            SearchSource.SOUNDCLOUD -> viewModel.loadMoreSearchTracks()
                            SearchSource.YANDEX -> viewModel.loadMoreYandexSearchTracks()
                            SearchSource.YOUTUBE -> viewModel.loadMoreYtSearchTracks()
                            SearchSource.SPOTIFY -> viewModel.loadMoreSpotifyTracks()
                        }
                    },
                    openedPlaylist = searchOpenedPlaylist,
                    isPlaylistLoading = searchPlaylistLoading,
                    playlistError = searchPlaylistError,
                    onOpenPlaylist = { playlist ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (showcasePick == ShowcaseSlot.ALBUM) viewModel.chooseShowcaseSet(playlist) else viewModel.openSearchPlaylist(playlist)
                    },
                    onClosePlaylist = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.closeSearchPlaylist()
                    },
                    onPlayPlaylistTrack = { track, queue ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.playQueuedTrack(track, queue, source = searchOpenedPlaylist?.let { "set-${it.id}" })
                    }
                )
            }
            // Any overlay page over home: rendered both live in [pages] and passively underneath
            // another page being pulled down (see [pageUnder]).
            val renderPage: @Composable (AppScreen) -> Unit = { page ->
                when (page) {
                    AppScreen.HOME, AppScreen.MIX_DETAIL -> Unit
                    AppScreen.PROFILE, AppScreen.FRIENDS, AppScreen.PERSON, AppScreen.CHATS, AppScreen.CHAT -> accountPage(page)
                    AppScreen.HISTORY -> HistoryScreen(
                        tracks = history,
                        favorites = favorites,
                        currentTrackId = currentTrackId,
                        downloadProgress = downloadProgress,
                        isPlaying = isPlaying,
                        onBack = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.closeHistory()
                        },
                        onPlayTrack = { track ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playHistoryTrack(track)
                        },
                        onTogglePlay = viewModel::togglePlayPause,
                        onShuffle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playHistoryShuffled()
                        },
                        onFavoriteClick = { track ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleFavorite(track)
                        },
                        onClear = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.clearHistory()
                        }
                    )

                    AppScreen.PLAYLISTS -> PlaylistsScreen(
                        playlists = playlists,
                        yandexPlaylists = yandexPlaylists,
                        hasYandexToken = hasYandexToken,
                        onBack = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.closePlaylists()
                        },
                        onCreatePlaylist = viewModel::createPlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onOpenPlaylist = viewModel::openPlaylist,
                        onOpenYandexPlaylist = { playlist ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.selectYandexPlaylist(playlist)
                        }
                    )

                    AppScreen.SEARCH -> searchPage()

                    AppScreen.DOWNLOADS -> DownloadsScreen(
                        tracks = downloadedTracks,
                        folderArtworkUri = downloadedFolderArtworkUri,
                        currentTrackId = currentTrackId,
                        playerOpen = selectedTrack != null,
                        downloadProgress = downloadProgress,
                        isPlaying = isPlaying,
                        onBack = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.closeDownloads()
                        },
                        onChangeArtwork = viewModel::updateDownloadedFolderArtworkUri,
                        onPlayTrack = { track ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playFavorite(track)
                        },
                        onDeleteDownloads = { tracks ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            tracks.forEach(viewModel::deleteDownloadedTrack)
                        },
                        onImportTracks = viewModel::importLocalTracks,
                        onReorderGroup = { req ->
                            viewModel.reorderDownloadedTracks(
                                selectedTrackIds = req.selectedIds,
                                targetIndex = req.candidateIndex,
                                anchorIndex = downloadedTracks.indexOfFirst { it.id == req.anchorTrackId }.takeIf { it >= 0 }
                            )
                        },
                        onShuffle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playDownloadsShuffled()
                        },
                        showDebugPercentage = showDebugPercentage,
                        downloadedPercentages = downloadedPercentages
                    )

                    AppScreen.SETTINGS -> {
                        val likesPushStatus by viewModel.likesPushStatus.collectAsState()
                        SettingsScreen(
                            onOpenTogether = { showTogether = true },
                            onOpenStats = { showStats = true },
                            settingsRepository = viewModel.settingsRepo,
                            likesPushStatus = likesPushStatus,
                            pushLikesToSoundCloud = viewModel::pushLikesToSoundCloud,
                            resetLikesPushStatus = viewModel::resetLikesPushStatus,
                            onBack = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.closeSettings()
                            },
                            soundCloudConnected = soundCloudConnected,
                            soundCloudNeedsRelogin = needsRelogin,
                            onSoundCloudLoginClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openSoundCloudLogin()
                            },
                            onSoundCloudLogoutClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.logout()
                            },
                            onClearCache = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.clearAppCache()
                            },
                            onYandexLoginClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.startYandexLogin()
                            },
                            onYandexLogoutClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.logoutYandex()
                            },
                            ytMusicAccount = ytMusicAccount,
                            spotifyAccount = spotifyAccount,
                            onSpotifyLogin = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openSpotifyLogin()
                            },
                            onSpotifyLogout = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.logoutSpotify()
                            },
                            onYtMusicLoginClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openYtMusicLogin()
                            },
                            onYtMusicLogoutClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.logoutYtMusic()
                            },
                            updates = viewModel.updates
                        )
                    }

                    AppScreen.PLAYLIST_DETAIL -> {
                        val rememberedPlaylist = remember { mutableStateOf(selectedPlaylist) }
                        if (selectedPlaylist != null) rememberedPlaylist.value = selectedPlaylist
                        (selectedPlaylist ?: rememberedPlaylist.value)?.let { playlist ->
                            PlaylistDetailScreen(
                                playlist = playlist,
                                currentTrackId = currentTrackId,
                                downloadProgress = downloadProgress,
                                isPlaying = isPlaying,
                                onBack = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.closePlaylist()
                                },
                                onPlayTrack = { track ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.playPlaylistTrack(playlist, track)
                                },
                                onRemoveTrack = { track ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.removeTrackFromPlaylist(playlist.id, track.id)
                                },
                                onRenamePlaylist = { newName ->
                                    viewModel.renamePlaylist(playlist.id, newName)
                                },
                                onReorderGroup = { req ->
                                    viewModel.reorderPlaylistTracks(
                                        playlistId = playlist.id,
                                        selectedTrackIds = req.selectedIds,
                                        targetIndex = req.candidateIndex,
                                        anchorIndex = playlist.tracks.indexOfFirst { it.id == req.anchorTrackId }.takeIf { it >= 0 }
                                    )
                                },
                                onChangeArtwork = { uri ->
                                    viewModel.updatePlaylistArtwork(playlist.id, uri)
                                },
                                onMoveDownloadedToDownloads = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.moveDownloadedTracksToDownloads(playlist)
                                },
                                onDeletePlaylist = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.deletePlaylist(playlist.id)
                                    viewModel.closePlaylist()
                                },
                                onShuffle = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.playPlaylistShuffled(playlist)
                                },
                                onDownloadAll = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.downloadPlaylist(playlist.id)
                                }
                            )
                        }
                    }

                    AppScreen.YANDEX_PLAYLIST_DETAIL -> {
                        val selectedYandexPlaylist by viewModel.selectedYandexPlaylist.collectAsState()
                        val yandexPlaylistLoading by viewModel.yandexPlaylistLoading.collectAsState()
                        val rememberedYandexPlaylist = remember { mutableStateOf(selectedYandexPlaylist) }
                        if (selectedYandexPlaylist != null) rememberedYandexPlaylist.value = selectedYandexPlaylist
                        (selectedYandexPlaylist ?: rememberedYandexPlaylist.value)?.let { playlist ->
                            YandexPlaylistDetailScreen(
                                playlist = playlist,
                                isLoading = yandexPlaylistLoading,
                                currentTrackId = currentTrackId,
                                downloadProgress = downloadProgress,
                                isPlaying = isPlaying,
                                favorites = favorites,
                                onBack = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.deselectYandexPlaylist()
                                },
                                onPlayTrack = { track ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.playQueuedTrack(track, playlist.tracks, source = "set-${playlist.id}")
                                },
                                onFavoriteClick = { track ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.toggleFavorite(track)
                                },
                                onChangeArtwork = { uri ->
                                    viewModel.updateYandexPlaylistArtwork(playlist.id, uri)
                                }
                            )
                        }
                    }

                    AppScreen.YTM_SET_DETAIL -> {
                        val ytOpenedSet by viewModel.ytOpenedSet.collectAsState()
                        val ytSetLoading by viewModel.ytSetLoading.collectAsState()
                        val ytSetError by viewModel.ytSetError.collectAsState()
                        val rememberedSet = remember { mutableStateOf(ytOpenedSet) }
                        if (ytOpenedSet != null) {
                            rememberedSet.value = ytOpenedSet
                        } else if (ytSetLoading) {
                            rememberedSet.value = null
                        }
                        val set = ytOpenedSet ?: rememberedSet.value
                        if (set != null) {
                            SetDetailContent(
                                playlist = set,
                                subtitle = set.user?.username.orEmpty(),
                                isLoading = ytSetLoading,
                                error = ytSetError,
                                onRetry = { viewModel.openYtSet(set, forceRefresh = true) },
                                favorites = favorites,
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                downloadProgress = downloadProgress,
                                onBack = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.closeYtSet()
                                },
                                onPlayTrack = { track ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.playQueuedTrack(track, set.tracks, source = "set-${set.id}")
                                },
                                onFavoriteClick = { track ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.toggleFavorite(track)
                                },
                                onArtistClick = { artist ->
                                    viewModel.openArtistDetails(
                                        userId = artist.id ?: 0L,
                                        permalinkUrl = artist.permalinkUrl,
                                        username = artist.username,
                                        avatarUrl = artist.avatarUrl
                                    )
                                }
                            )
                        } else if (ytSetLoading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                AppLoadingIndicator()
                            }
                        }
                    }

                    AppScreen.ARTIST_DETAIL -> {
                        val currentArtist by viewModel.currentArtist.collectAsState()
                        val currentArtistTracks by viewModel.currentArtistTracks.collectAsState()
                        val currentArtistPlaylists by viewModel.currentArtistPlaylists.collectAsState()
                        val artistLoading by viewModel.artistLoading.collectAsState()
                        val artistAlbumLoading by viewModel.artistAlbumLoading.collectAsState()
                        val artistError by viewModel.artistError.collectAsState()
                        val selectedArtistPlaylist by viewModel.selectedArtistPlaylist.collectAsState()
                        val artistFollow by viewModel.artistFollow.collectAsState()
                        val artistLives by viewModel.artistLives.collectAsState()
                        val artistShelves by viewModel.artistShelves.collectAsState()
                        val ytArtistShowAll by viewModel.settingsRepo.ytArtistShowAll.collectAsState()
                        val artistTracksAreVideos by viewModel.artistTracksAreVideos.collectAsState()
                        val rememberedArtist = remember { mutableStateOf(currentArtist) }
                        if (currentArtist != null) {
                            rememberedArtist.value = currentArtist
                        } else if (artistLoading) {
                            rememberedArtist.value = null
                        }
                        val shownArtist = currentArtist ?: rememberedArtist.value
                        shownArtist?.let { artist ->
                            ArtistDetailScreen(
                                artist = artist,
                                tracks = currentArtistTracks,
                                playlists = currentArtistPlaylists,
                                tracksTitle = if (artistTracksAreVideos) tr("Видео") else tr("Популярные треки"),
                                follow = artistFollow,
                                onToggleFollow = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.toggleArtistFollow()
                                },
                                lives = artistLives,
                                // The page whole, or as before: its tracks, albums and broadcasts.
                                shelves = if (ytArtistShowAll) artistShelves else emptyList(),
                                onPlayFrom = { track, queue ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.playQueuedTrack(track, queue)
                                },
                                onOpenArtist = { other ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.openArtistDetails(
                                        userId = 0L,
                                        permalinkUrl = other.permalinkUrl,
                                        username = other.username,
                                        avatarUrl = other.avatarUrl
                                    )
                                },
                                onRetry = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.retryArtist()
                                },
                                isLoading = artistLoading,
                                error = artistError,
                                currentTrackId = currentTrackId,
                                downloadProgress = downloadProgress,
                                isPlaying = isPlaying,
                                favorites = favorites,
                                onBack = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.closeArtist()
                                },
                                onPlayTrack = { track ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val queue = selectedArtistPlaylist?.tracks ?: currentArtistTracks
                                    viewModel.playQueuedTrack(track, queue, source = selectedArtistPlaylist?.let { "set-${it.id}" })
                                },
                                onFavoriteClick = { track ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.toggleFavorite(track)
                                },
                                onPlaylistClick = { playlist ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.selectArtistPlaylist(playlist)
                                },
                                selectedPlaylist = selectedArtistPlaylist,
                                isAlbumLoading = artistAlbumLoading,
                                onDeselectPlaylist = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.deselectArtistPlaylist()
                                },
                                isAllTracksLoaded = isAllArtistTracksLoaded,
                                onLoadAllTracks = {
                                    val isYandex = artist.permalinkUrl?.startsWith("yandex") == true || artist.id.toString().startsWith("yandex:")
                                    viewModel.loadAllArtistTracks(artist.id.toString(), isYandex)
                                },
                                onShuffle = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.playShuffled(currentArtistTracks)
                                },
                                onMultiSelectActiveChange = { active -> artistMultiSelectActive = active }
                            )
                        }
                        if (shownArtist == null && artistLoading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                AppLoadingIndicator()
                            }
                        }
                    }
                }
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalCovered provides pagesCovered) {
            // What a page pulled off another page uncovers: that page, there as the pull begins, so
            // that it is what shows under the pull and what stays once the page has gone. It tells
            // nobody it is pulled: it isn't.
            pageUnder?.let { under ->
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalPagePulled provides {},
                    LocalPageUnder provides true,
                    LocalPageSettled provides true
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        androidx.compose.runtime.key(under) {
                            renderPage(under)
                        }
                    }
                }
            }
            pages.AnimatedContent(
                transitionSpec = {
                    // Screens share the top-bar geometry now, so a soft fade+scale makes the bar
                    // look like it stays put while only the content beneath it swaps.
                    // No size animation: every screen fills the window, and animating the size only
                    // ever showed when a screen drew nothing for a moment — it then grew out of the
                    // top-left corner.
                    if (pagePulled && initialState != null && viewModel.pageUnder(initialState) == targetState) {
                        // Pulled off onto what lies under it (another page, or home when null): it is on screen already.
                        (EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None) using null
                    } else {
                        // Faded on what they draw (see glassFade).
                        (scaleIn(initialScale = 0.97f, animationSpec = tween(240)) togetherWith
                            scaleOut(targetScale = 1.02f, animationSpec = tween(160))) using null
                    }
                },
                contentKey = { it }
            ) { screen ->
                val snapped = pagePulled && (pages.targetState == null || viewModel.pageUnder(pulledPage) == pages.targetState)
                val instantHandoff = remember { pagePulled && screen != null && viewModel.pageUnder(pulledPage) == screen }
                // Pulled off onto the page under it, that page is on screen already: no fade.
                val fade = glassFade(enter = if (snapped) snap() else tween(240), exit = if (snapped) snap() else tween(160))
                // Home is under the pages, not one of them.
                if (screen != null) androidx.compose.runtime.CompositionLocalProvider(LocalPageSettled provides instantHandoff) {
                    Box(
                        // A touch on a page stops there: none reaches home under it.
                        modifier = Modifier.fillMaxSize().then(fade).pointerInput(Unit) { }
                    ) {
                        renderPage(screen)
                    }
                }
            }
            }

            // Under the player, still and not drawn, as the pages are.
            androidx.compose.runtime.CompositionLocalProvider(LocalCovered provides pagesCovered) {
            AnimatedVisibility(
                visibleState = mixShown,
                // Faded on what it draws (see glassFade), as fadeIn and fadeOut would.
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                Box(modifier = Modifier.fillMaxSize().then(glassFade(PageFadeSpring, PageFadeSpring))) {
                selectedMix?.let { mix ->
                    MixDetailScreen(
                        mix = mix,
                        tracks = mixTracks,
                        currentTrackId = currentTrackId,
                        favorites = favorites,
                        downloadProgress = downloadProgress,
                        isPlaying = isPlaying,
                        isActive = playingMixId == mix.id,
                        onShuffle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playShuffled(mixTracks, fromMix = true)
                        },
                        onTogglePlay = viewModel::togglePlayPause,
                        onBack = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.closeMix()
                        },
                        onPlayTrack = { track ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playMixTrack(track)
                        },
                        onFavoriteClick = { track ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleFavorite(track)
                        }
                    )
                }
                }
            }
            }
            }
            }

            // On home the floating toolbar owns the bottom edge; the mini player sits on top of it.
            // So it does on a collection's screen (an album, a playlist, a mix), whose toolbar is
            // laid out as home's (see CollectionToolbar).
            val searchTabsShown = screen == AppScreen.SEARCH && selectedMix == null && searchOpenedPlaylist == null
            val collectionShown = selectedMix != null || when (screen) {
                AppScreen.PLAYLIST_DETAIL, AppScreen.YANDEX_PLAYLIST_DETAIL, AppScreen.YTM_SET_DETAIL,
                AppScreen.DOWNLOADS, AppScreen.HISTORY -> true
                AppScreen.ARTIST_DETAIL -> artistAlbumOpen != null || artistMultiSelectActive
                AppScreen.SEARCH -> searchOpenedPlaylist != null
                else -> false
            }
            val miniPlayerLift by animateDpAsState(
                targetValue = when {
                    collectionShown -> HomeToolbarClearance
                    screen == AppScreen.HOME -> homeToolbarHeight() + 12.dp
                    searchTabsShown -> searchDockHeight(listOf(soundCloudConnected, hasYandexToken, ytMusicAccount != null, spotifyAccount != null).count { it } > 1) - 4.dp
                    screen == AppScreen.FRIENDS && selectedMix == null -> searchDockHeight(tabs = true) - 4.dp
                    screen == AppScreen.CHATS && selectedMix == null -> searchDockHeight(tabs = false) - 4.dp
                    screen == AppScreen.PROFILE && socialSession != null && selectedMix == null -> searchDockHeight(tabs = true) - 4.dp
                    else -> 0.dp
                },
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                label = "miniPlayerLift"
            )
            // Under a player being pulled down it is there already, in its place and without
            // coming in: the player folds away onto it, rather than it rising after the player
            // has gone.
            val sideways = isLandscape()
            AnimatedVisibility(
                // Not while the avatar's menu stands where it is.
                visible = currentTrackTitle != null && (selectedTrack == null || playerPulled) && !accountMenu.open,
                enter = if (selectedTrack != null) EnterTransition.None else slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier
                    // Sideways, at the foot of the pane on the right, under the thumb.
                    .align(if (sideways) Alignment.BottomEnd else Alignment.BottomCenter)
                    .then(
                        if (sideways) {
                            Modifier
                                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                                .width(LandscapePaneWidth)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        // On search the tabs ride the keyboard, and the mini player rides them.
                        if (searchTabsShown) {
                            Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                        } else {
                            Modifier.navigationBarsPadding()
                        }
                    )
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + miniPlayerLift)
                    // Search's dock gone down out of the way: the mini player down to the foot, in
                    // its place. Placed, not composed, frame by frame.
                    .offset {
                        IntOffset(0, if (searchTabsShown && !sideways) (miniPlayerLift.toPx() * searchDockHidden.value).roundToInt() else 0)
                    }
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalFrostSources provides listOf(screensFrost),
                    LocalGlass provides true
                ) {
                // Faded on what it draws (see glassFade), never into an offscreen layer that breaks frosted blur.
                Box(modifier = glassFade(enter = if (selectedTrack != null) snap() else tween(220), exit = tween(160))) {
                PlayerBar(
                    title = currentTrackTitle.orEmpty(),
                    // Every credited artist, as the player shows them: it was only the first.
                    artist = currentPlayingTrack?.artistNames.orEmpty(),
                    artworkUrl = currentPlayingTrack?.artworkUrl,
                    isPlaying = isPlaying,
                    progress = {
                        val barDurationMs = effectivePlaybackDurationMs(
                            trackDurationMs = currentPlayingTrack?.duration ?: 0L,
                            playerDurationMs = playbackDurationMs,
                            isCasting = isCasting
                        )
                        // A broadcast has no end to be part way to: the line runs full. Playing,
                        // where the player is this very frame, not the twice-a-second sample.
                        if (currentPlayingTrack?.liveVideoId != null) {
                            1f
                        } else if (barDurationMs > 0L) {
                            val at = if (isPlaying) viewModel.livePositionMs() else playbackPosition.value
                            at.coerceIn(0L, barDurationMs).toFloat() / barDurationMs.toFloat()
                        } else {
                            0f
                        }
                    },
                    onTogglePlay = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.togglePlayPause()
                    },
                    onOpen = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentPlayingTrack?.let(viewModel::openTrack)
                    },
                    onSwipe = viewModel::skipToNeighbourTrack,
                    canSwipe = viewModel::hasNeighbourTrack
                )
                }
                }
            }

            AnimatedVisibility(
                visibleState = playerShown,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                selectedTrack?.let { track ->
                    val favorite = favorites.firstOrNull { it.id == track.id }
                    CoverTheme(enabled = playerCoverColors, artworkUrl = track.artworkUrl) {
                    TrackDetailScreen(
                        track = track,
                        activeQueue = activeQueue,
                        pinnedQueueIds = pinnedQueueIds,
                        queueUndo = queueUndo,
                        waveRefilling = waveRefilling,
                        activeRadioKind = activeRadioKind,
                        togetherState = togetherState,
                        castingTo = castingTo,
                        playingFrom = playingFrom,
                        // Guests follow the host's queue order; local & My Wave/radio queues can be reordered cleanly.
                        onReorderQueue = if (togetherState is com.example.myapplication.together.TogetherState.Joined) {
                            null
                        } else {
                            viewModel::reorderActiveQueue
                        },
                        onPlayTrackFromQueue = { qTrack ->
                            viewModel.playQueuedTrack(qTrack, activeQueue, fromQueueManager = true)
                        },
                        onRemoveFromQueue = viewModel::removeFromQueue,
                        onClearUpNext = viewModel::clearUpNext,
                        onUndoQueue = viewModel::undoQueueEdit,
                        onDismissQueueUndo = viewModel::dismissQueueUndo,
                        onRequestMoreWave = viewModel::requestMoreWaveTracks,
                        onDisconnectCast = {
                            runCatching {
                                com.google.android.gms.cast.framework.CastContext.getSharedInstance()?.sessionManager?.endCurrentSession(true)
                            }
                        },
                        onOpenTogether = { showTogether = true },
                        isFavorite = favorite != null,
                        favoriteTrack = favorite,
                        downloadState = favorite?.downloadState,
                        isPlaying = isPlaying,
                        isBuffering = isPlaybackBuffering,
                        isLoading = isLoading,
                        repeatMode = repeatMode,
                        shuffleEnabled = shuffleEnabled,
                        positionMs = { playbackPosition.value },
                        // Prefer the actual playing stream's duration once ExoPlayer knows it, so a
                        // shorter resolved audio (e.g. 1:20 vs Spotify's 2:06 metadata) shrinks the seekbar cleanly,
                        // while shielding Cast from reporting a single 10s HLS segment as the whole track.
                        durationMs = effectivePlaybackDurationMs(
                            trackDurationMs = track.duration,
                            playerDurationMs = if (currentTrackId == track.id) playbackDurationMs else 0L,
                            isCasting = isCasting
                        ),
                        lyrics = lyrics?.takeIf { it.trackId == track.id }?.lines,
                        video = trackVideo?.takeIf { it.trackId == track.id },
                        upcomingVideo = pendingTrackVideo?.takeIf { it.trackId == track.id },
                        livePosition = viewModel::livePositionMs,
                        videoGlowStyle = videoGlowStyle,
                        coverGlowStyle = coverGlowStyle,
                        hasNeighbourTrack = viewModel::hasNeighbourTrack,
                        onSwipeTrack = { next ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.skipToNeighbourTrack(next)
                        },
                        onBack = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.closeTrack()
                        },
                        onTogglePlay = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.togglePlayPause()
                        },
                        onSeek = viewModel::seekTo,
                        onFavoriteClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleFavorite(track)
                        },
                        onPrevious = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.skipPrevious()
                        },
                        onNext = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.skipNext()
                        },
                        onRepeat = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.cycleRepeatMode()
                        },
                        onShuffle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleShuffle()
                        },
                        // A radio or wave has no order to shuffle: in its place, "not for me".
                        onDislike = if (yandexRadioOn) viewModel::dislikeRadioTrack else null,
                        trackFx = trackFx.takeIf { playerFxButton },
                        onTrackFxChange = viewModel::setTrackFx,
                        ytAuth = viewModel.settingsRepo::ytMusicAuth,
                        onLongPressCover = {
                            showTrackActionsDialog = true
                        },
                        onArtistClick = { artist ->
                            viewModel.openArtistDetails(
                                userId = artist.id ?: 0L,
                                permalinkUrl = artist.permalinkUrl,
                                username = artist.username,
                                trackUrn = track.urn
                            )
                        },
                        onAlbumClick = viewModel::openTrackAlbum,
                        onSelectSpotifyVariant = viewModel::selectSpotifyAudioVariant,
                        onPulledChange = { playerPulled = it },
                        onTouchedChange = { playerTouched = it }
                    )
                    }
                }
            }

            // Smart offline action queue notice: Exception-Based banner floating above BOTH
            // bottom chrome/MiniPlayer and the full-screen player under the thumb.
            val pendingNoticeUi = remember(actionQueueNotice, pendingActionsCount, pendingActionsRetrying) {
                when (val notice = actionQueueNotice) {
                    is ActionQueueNotice.QueuedForNetwork -> PendingNoticeUiState(
                        id = notice.id,
                        kind = PendingNoticeKind.QUEUED_FOR_NETWORK,
                        title = notice.message,
                        detail = notice.detail,
                        queuedCount = maxOf(notice.pendingCount, pendingActionsCount),
                        retrying = pendingActionsRetrying
                    )
                    is ActionQueueNotice.RejectedByService -> PendingNoticeUiState(
                        id = notice.id,
                        kind = PendingNoticeKind.REJECTED_BY_SERVICE,
                        title = notice.message,
                        detail = notice.detail,
                        queuedCount = 0,
                        retrying = false
                    )
                    null -> null
                }
            }
            val noticeOverOpaquePlayer = selectedTrack != null && !playerPulled
            val noticeBottomLift by animateDpAsState(
                targetValue = when {
                    noticeOverOpaquePlayer -> 16.dp
                    currentTrackTitle != null && !accountMenu.open -> miniPlayerLift + MiniPlayerHeight + 24.dp
                    else -> miniPlayerLift + 16.dp
                },
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                label = "pendingNoticeLift"
            )
            androidx.compose.runtime.CompositionLocalProvider(
                LocalFrostSources provides if (noticeOverOpaquePlayer) emptyList() else listOf(screensFrost),
                LocalGlass provides !noticeOverOpaquePlayer
            ) {
                PendingQueueNoticeBanner(
                    notice = pendingNoticeUi,
                    onRetryNow = viewModel::retryPendingActionsNow,
                    onDismiss = viewModel::dismissActionQueueNotice,
                    modifier = Modifier
                        .align(if (sideways) Alignment.BottomEnd else Alignment.BottomCenter)
                        .then(
                            if (sideways) {
                                Modifier
                                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                                    .width(LandscapePaneWidth)
                            } else {
                                Modifier
                            }
                        )
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = noticeBottomLift)
                )
            }
        }
    }

    // The first time the app opens (and whenever asked for again in settings): the services, each a
    // tap from its sign-in — none of them a must, SoundCloud no more than the others — and what each
    // service's home opens on.
    val spotifyLogin by viewModel.spotifyLogin.collectAsState()
    if (spotifyLogin) {
        val busy by viewModel.spotifyLoginBusy.collectAsState()
        val error by viewModel.spotifyLoginError.collectAsState()
        SpotifyLoginDialog(
            busy = busy,
            error = error,
            onSession = viewModel::onSpotifySessionCaptured,
            onRetry = viewModel::retrySpotifyLogin,
            onDismiss = viewModel::cancelSpotifyLogin
        )
    }
    val homeSetupDone by viewModel.settingsRepo.homeSetupDone.collectAsState()
    val homeChoicesOpen by viewModel.settingsRepo.homeChoicesOpen.collectAsState()
    // The first time the app opens (and whenever asked for again in settings): the gestures
    // nothing on screen shows, each tried out on the real thing — after the setup.
    val onboardingDone by viewModel.settingsRepo.onboardingDone.collectAsState()
    if (!homeSetupDone || homeChoicesOpen) {
        HomeSetupOverlay(
            services = listOf(
                SetupService(
                    title = "SoundCloud",
                    icon = ServiceIcons.SoundCloud,
                    about = tr("Миксы, станции и тренды"),
                    connected = soundCloudConnected,
                    onConnect = viewModel::openSoundCloudLogin
                ),
                SetupService(
                    title = tr("Яндекс Музыка"),
                    icon = ServiceIcons.YandexMusic,
                    about = tr("Моя форма, медиатека и подборки"),
                    connected = hasYandexToken,
                    onConnect = viewModel::startYandexLogin
                ),
                SetupService(
                    title = "YouTube Music",
                    icon = ServiceIcons.YouTubeMusic,
                    about = tr("Подборки, клипы и эфиры"),
                    connected = ytMusicAccount != null,
                    onConnect = viewModel::openYtMusicLogin
                ),
                SetupService(
                    title = "Spotify",
                    icon = ServiceIcons.Spotify,
                    about = tr("Медиатека, плейлисты и исполнители"),
                    connected = spotifyAccount != null,
                    onConnect = viewModel::openSpotifyLogin
                )
            ),
            heroes = heroChoices(homeHeroes, soundCloudConnected, hasYandexToken, ytMusicAccount != null, spotifyAccount != null, ytHome, yandexShelves, spotifyHome, playlists),
            onPick = viewModel.settingsRepo::setHomeHero,
            onFinish = {
                viewModel.settingsRepo.setHomeSetupDone(true)
                viewModel.settingsRepo.homeChoicesOpen.value = false
            },
            // Asked for again from the settings: the carousels alone.
            homeOnly = homeSetupDone
        )
    } else if (!onboardingDone) {
        OnboardingOverlay(onFinish = {
            viewModel.settingsRepo.setOnboardingDone(true)
        })
    }

    val context = LocalContext.current
    if (showStats) {
        StatsSheet(onDismiss = { showStats = false })
    }
    if (showTogether) {
        TogetherSheet(
            together = viewModel.together,
            missingServices = remember { com.example.myapplication.together.TogetherServices.ALL - viewModel.signedInServices() },
            onHost = viewModel::hostTogether,
            onSearch = viewModel::searchTogether,
            onJoin = viewModel::joinTogether,
            onLeave = viewModel::leaveTogether,
            onDismiss = { showTogether = false }
        )
    }
    (togetherState as? com.example.myapplication.together.TogetherState.Hosting)?.request?.let { request ->
        TogetherRequestDialog(request) { accept ->
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.answerTogether(request, accept)
        }
    }

    if (showTrackActionsDialog && selectedTrack != null) {
        // Capture to local val to prevent NPE if state changes (#3)
        val capturedTrack = selectedTrack ?: return
        val favoriteEntry = favorites.firstOrNull { it.id == capturedTrack.id }
        val downloadedInPlaylist = playlists.any { pl ->
            pl.tracks.any { it.id == capturedTrack.id && it.downloadState == DownloadState.DOWNLOADED }
        }
        val canRedownload = capturedTrack.urn?.startsWith("local:") != true &&
            capturedTrack.liveVideoId == null &&
            (favoriteEntry != null || downloadedInPlaylist)
        TrackActionsDialog(
            track = capturedTrack,
            playlists = playlists,
            onDismiss = { showTrackActionsDialog = false },
            onAddToPlaylist = { playlist ->
                viewModel.addTrackToPlaylist(playlist.id, capturedTrack)
            },
            onCreatePlaylist = { name ->
                viewModel.createPlaylist(name)
            },
            onShare = {
                val url = capturedTrack.permalinkUrl?.takeIf {
                    it.startsWith("http://") || it.startsWith("https://")
                } ?: ChatSharePayload.fromTrack(capturedTrack)?.itemUrl
                url?.let { link ->
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, link)
                        type = "text/plain"
                    }
                    val shareIntent = Intent.createChooser(sendIntent, null)
                    context.startActivity(shareIntent)
                }
            },
            // A file added from the phone has nowhere to be downloaded again from, a broadcast is
            // never downloaded at all, and an unliked track not on the device has nothing to redownload.
            onRedownload = if (!canRedownload) null else {
                { viewModel.redownloadTrack(capturedTrack) }
            },
            // The player has no menu of its own at the top any more: a downloaded track is taken
            // off the phone from here.
            onDeleteDownload = favoriteEntry
                ?.takeIf { it.downloadState == DownloadState.DOWNLOADED }
                ?.let { fav -> { viewModel.deleteDownloadedTrack(fav) } },
            onRadio = when {
                capturedTrack.spotifyId != null && spotifyAccount != null -> {
                    { viewModel.playSpotifyRadio(capturedTrack) }
                }
                capturedTrack.youTubeVideoId != null -> {
                    { viewModel.playYtRadio(capturedTrack) }
                }
                capturedTrack.urn?.startsWith("yandex:track:") == true -> {
                    { viewModel.playYandexRadio(capturedTrack) }
                }
                isSoundCloudTrack(capturedTrack) && clientId.isNotBlank() -> {
                    { viewModel.playSoundCloudRadio(capturedTrack) }
                }
                else -> null
            },
            radioDescription = when {
                capturedTrack.spotifyId != null -> tr("Трек и похожие записи из каталога Spotify — без конца")
                capturedTrack.youTubeVideoId != null -> tr("Трек и то, что YouTube Music поставит за ним — без конца")
                isSoundCloudTrack(capturedTrack) -> tr("Трек, а за ним похожие треки SoundCloud — без конца")
                else -> tr("Трек, а за ним радио Яндекс Музыки — без конца, под то, что слушаешь")
            },
            onTogether = {
                showTrackActionsDialog = false
                showTogether = true
            },
            crossfadeSeconds = crossfadeSeconds,
            onCrossfade = viewModel.settingsRepo::setCrossfadeSeconds
        )
    }

    trackMenuRequest?.let { req ->
        val capturedTrack = req.track
        val favoriteEntry = favorites.firstOrNull { it.id == capturedTrack.id }
        val downloadedInPlaylist = playlists.any { pl ->
            pl.tracks.any { it.id == capturedTrack.id && it.downloadState == DownloadState.DOWNLOADED }
        }
        val isLocal = capturedTrack.urn?.startsWith("local:") == true
        val isLive = capturedTrack.liveVideoId != null
        val canRedownload = !isLocal && !isLive && (favoriteEntry != null || downloadedInPlaylist)
        val radioSpec: Triple<String, String, ImageVector>? = when {
            capturedTrack.spotifyId != null && spotifyAccount != null -> Triple(
                tr("Радио по треку"),
                tr("Трек и похожие записи из каталога Spotify — без конца"),
                Icons.Rounded.Radio
            )
            capturedTrack.youTubeVideoId != null -> Triple(
                tr("Радио по треку"),
                tr("Трек и то, что YouTube Music поставит за ним — без конца"),
                Icons.Rounded.Radio
            )
            capturedTrack.urn?.startsWith("yandex:track:") == true && hasYandexToken -> Triple(
                tr("Моя волна по треку"),
                tr("Трек, а за ним радио Яндекс Музыки — без конца, под то, что слушаешь"),
                Icons.Rounded.Waves
            )
            isSoundCloudTrack(capturedTrack) && clientId.isNotBlank() -> Triple(
                tr("Радио по треку"),
                tr("Трек, а за ним похожие треки SoundCloud — без конца"),
                Icons.Rounded.Radio
            )
            else -> null
        }
        TrackContextMenuSheet(
            request = req,
            favoriteEntry = favoriteEntry,
            downloadedInPlaylist = downloadedInPlaylist,
            downloadProgress = { downloadProgress[capturedTrack.id] },
            playlists = playlists,
            onDismiss = { trackMenuRequest = null },
            onPlayNext = { viewModel.playNext(capturedTrack) },
            onAddToQueue = { viewModel.addToQueue(capturedTrack) },
            onToggleFavorite = { viewModel.toggleFavorite(capturedTrack) },
            onAddToPlaylist = { playlist ->
                if (favoriteEntry != null) {
                    viewModel.addFavoriteTrackToPlaylist(playlist.id, favoriteEntry)
                } else {
                    viewModel.addTrackToPlaylist(playlist.id, capturedTrack)
                }
            },
            onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
            onOpenArtist = { artist ->
                viewModel.openArtistDetails(
                    userId = artist.id ?: 0L,
                    permalinkUrl = artist.permalinkUrl,
                    username = artist.username,
                    trackUrn = capturedTrack.urn,
                    avatarUrl = artist.avatarUrl
                )
            },
            onOpenAlbum = if (trackCanOpenAlbum(capturedTrack)) {
                { viewModel.openTrackAlbum(capturedTrack) }
            } else {
                null
            },
            onRadio = radioSpec?.let {
                {
                    when {
                        capturedTrack.spotifyId != null -> viewModel.playSpotifyRadio(capturedTrack)
                        capturedTrack.youTubeVideoId != null -> viewModel.playYtRadio(capturedTrack)
                        capturedTrack.urn?.startsWith("yandex:track:") == true -> viewModel.playYandexRadio(capturedTrack)
                        isSoundCloudTrack(capturedTrack) -> viewModel.playSoundCloudRadio(capturedTrack)
                    }
                }
            },
            radioLabel = radioSpec?.first.orEmpty(),
            radioDescription = radioSpec?.second.orEmpty(),
            radioIcon = radioSpec?.third ?: Icons.Rounded.Radio,
            onDownload = if (!isLocal && !isLive) {
                { viewModel.downloadTrack(capturedTrack) }
            } else {
                null
            },
            onRedownload = if (canRedownload) {
                { viewModel.redownloadTrack(capturedTrack) }
            } else {
                null
            },
            onDeleteDownload = req.extra.onRequestDeleteDownload
                ?: favoriteEntry
                    ?.takeIf { it.downloadState == DownloadState.DOWNLOADED }
                    ?.let { fav -> { viewModel.deleteDownloadedTrack(fav) } },
            onOpenFriends = {
                friendsOnRequests = false
                viewModel.openFriends()
            },
            onOpenProfile = viewModel::openProfile
        )
    }
}

/** The places home switches between, in the order the floating toolbar shows them. */
/** What home's toolbar picks between: a service, or what is on the device. */
private enum class HomeService(private val ru: String, val icon: (() -> ImageVector)?, val letter: String? = null) {
    SoundCloud("SoundCloud", { ServiceIcons.SoundCloud }),
    Yandex("Яндекс Музыка", { ServiceIcons.YandexMusic }),
    YouTube("YouTube Music", { ServiceIcons.YouTubeMusic }),
    Spotify("Spotify", { ServiceIcons.Spotify }),
    // Not only downloads: history and playlists too, a library.
    Downloads("Моя музыка", { Icons.Default.LibraryMusic });

    // In the app's language as it is shown, not as the enum was made: it may change meanwhile.
    val title: String get() = tr(ru)
}

// The order is persisted (the saved tab is an ordinal): new sections go at the end.
private enum class HomeCategory(private val ru: String, val service: HomeService) {
    Mixes("Миксы", HomeService.SoundCloud),
    Stations("Станции", HomeService.SoundCloud),
    Trending("Тренды", HomeService.SoundCloud),
    YouTube("YouTube Music", HomeService.YouTube),
    Library("Медиатека", HomeService.Yandex),
    MyMusic("Моя музыка", HomeService.Downloads),
    MyWave("Моя форма", HomeService.Yandex),
    YandexShelf("Яндекс Музыка", HomeService.Yandex),
    Spotify("Spotify", HomeService.Spotify);

    val title: String get() = tr(ru)
}

/** "Моя форма" on home: pure Yandex Wave (Mood/Familiarity) when Multi-Wave is off, or Multi-Wave v2 source picker when on. */
private class HomeWave(
    val on: Boolean,
    val starting: Boolean,
    val multiMode: Boolean = false,
    val picks: Map<String, String> = emptyMap(),
    val availableSources: List<WaveSource> = emptyList(),
    val selectedSources: List<WaveSource> = emptyList(),
    val onToggle: () -> Unit,
    val onPick: (key: String, seed: String) -> Unit,
    val onReset: () -> Unit,
    val onToggleSource: (WaveSource) -> Unit,
    val onSelectAllSources: () -> Unit
)

/**
 * A row of YouTube Music's home as hero tiles: each song its own tile, playing with the row's
 * songs after it, and each playlist, mix or album a tile that opens it.
 */
private fun ytShelfItems(
    shelf: YtShelf,
    onOpen: (SoundCloudPlaylist) -> Unit,
    onPlay: (SoundCloudTrack, List<SoundCloudTrack>) -> Unit
): List<HeroItem> = buildList {
    fun addSet(set: SoundCloudPlaylist) {
        val isSpotifyLiked = set.permalinkUrl == SPOTIFY_LIKED
        val collage = if (set.artworkUrl == null && isSpotifyLiked) recentCovers(set.knownTracks) else emptyList()
        add(
            HeroItem(
                key = "yt-set-${set.id}",
                title = set.title ?: tr("Без названия"),
                subtitle = set.user?.username,
                artworkUrl = set.artworkUrl,
                collage = collage,
                icon = if (isSpotifyLiked) Icons.Default.Favorite else null,
                source = "set-${set.id}",
                onClick = { onOpen(set) }
            )
        )
    }
    // The liked songs lead the row they're in, ahead of its songs: the first row's, always
    // (see YouTubeMusicClient.home and SpotifyClient.home).
    val (liked, sets) = shelf.sets.partition { it.isYtLikedMusic || it.permalinkUrl == SPOTIFY_LIKED }
    liked.forEach(::addSet)
    shelf.tracks.forEach { track ->
        add(
            HeroItem(
                key = "yt-track-${track.id}",
                title = track.title ?: tr("Без названия"),
                subtitle = track.user?.username,
                artworkUrl = track.artworkUrl,
                trackId = track.id,
                track = track,
                onClick = { onPlay(track, shelf.tracks) }
            )
        )
    }
    sets.forEach(::addSet)
}.distinctBy { it.key }

/**
 * Home under the pages opened over it: drawn, and there for TalkBack, only while [hidden] says it
 * shows — while a page comes in or goes, or is pulled off it. [shown] is how much of it: fading
 * back a touch as it goes, as the screens did when one replaced another.
 */
@Composable
private fun UnderPages(hidden: () -> Boolean, shown: () -> Float = { 1f }, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithContent { if (!hidden()) drawContent() }
            .graphicsLayer {
                val amount = shown()
                alpha = amount
                val scale = 1f + 0.02f * (1f - amount)
                scaleX = scale
                scaleY = scale
            }
            // Its glass fades on the backdrop with it, and isn't there at all while it is hidden.
            .glassShown { if (hidden()) 0f else shown() }
            .then(if (hidden()) Modifier.clearAndSetSemantics { } else Modifier)
    ) {
        content()
    }
}

/** What home's floating toolbar takes off the bottom edge, including its gap to the mini player. */
private val HomeToolbarClearance = 64.dp + 12.dp

/** What home's feed keeps clear at its foot: the floating toolbar, the mini player over it, a gap. */
private val FeedBottomRoom = HomeToolbarClearance + 72.dp + 12.dp + 16.dp

/** What a shelf shows its items as: picked from what it holds, never from its name. */
private enum class ShelfKind { Stage, Squares, Tracks, Circles, Live, Genres }

/** A note in a shelf's place — not signed in, not loaded, failed — and what can be done about it. */
@androidx.compose.runtime.Immutable
private class ShelfNote(
    val text: String,
    val action: String? = null,
    val onAction: () -> Unit = {},
    // Its mark, where the text alone doesn't say (see TroubleNote), and its button's.
    val mark: ImageVector? = null,
    val actionIcon: ImageVector = Icons.Rounded.Refresh
)

/**
 * A shelf of home's feed: a section of a service as a row of what is in it, or a note in its place
 * while there is nothing to show.
 */
@androidx.compose.runtime.Immutable
private class HomeShelf(
    val key: String,
    val title: String,
    val kind: ShelfKind,
    items: List<HeroItem>,
    val note: ShelfNote? = null,
    val loading: Boolean = false,
    // Tries again while it is still loading, past [SlowLoadMs]: a request hanging on a bad network
    // kept only the spinner on screen, a minute, with nothing to do about it.
    val onRetry: (() -> Unit)? = null,
    // Something in it is on air now, as YouTube's broadcasts are.
    val live: Boolean = false,
    // How many it holds, when one of its items only makes another (a new playlist).
    count: Int? = null
) {
    // Each once: a row's items are told apart by their keys, and a key twice in one row stops the app.
    val items: List<HeroItem> = items.distinctBy { it.key }
    val count: Int = count ?: this.items.size

    // Opened whole only when it holds more than a glance takes in.
    val openable: Boolean get() = note == null && items.size > 2
}

/** A row of YouTube Music's or Yandex Music's home as a shelf: songs alone as rows of songs, broadcasts as frames. */
private fun rowShelf(key: String, shelf: YtShelf, items: List<HeroItem>, lead: Boolean): HomeShelf {
    val live = shelf.tracks.any { it.liveVideoId != null }
    val kind = when {
        lead -> ShelfKind.Stage
        live -> ShelfKind.Live
        shelf.sets.isEmpty() && shelf.tracks.isEmpty() && shelf.artists.isNotEmpty() -> ShelfKind.Circles
        shelf.sets.isEmpty() && shelf.tracks.isNotEmpty() -> ShelfKind.Tracks
        else -> ShelfKind.Squares
    }
    return HomeShelf(key = key, title = shelf.title, kind = kind, items = items, live = live)
}

/** [this] with the shelf on the stage first, the rest in their order. */
private fun List<HomeShelf>.stageFirst(): List<HomeShelf> = sortedBy { if (it.kind == ShelfKind.Stage) 0 else 1 }

// «Моя форма» as Yandex's carousel: the choice's key.
private const val HERO_WAVE = "wave"

/**
 * What each service's carousel can open on, for the setup to offer (see HomeSetupOverlay):
 * SoundCloud's and the phone's shelves by their keys, Yandex's and YouTube's own rows by their
 * titles as the services have them now — YouTube changes its own, and the one picked may be gone
 * by the next day (its first opens then).
 */
private fun heroChoices(
    picked: Map<String, String>,
    soundCloud: Boolean,
    yandex: Boolean,
    youTube: Boolean,
    spotify: Boolean,
    ytRows: List<YtShelf>,
    yandexRows: List<YtShelf>,
    spotifyRows: List<YtShelf>,
    playlists: List<Playlist>
): List<HeroChoices> {
    fun rows(rows: List<YtShelf>, count: Int) = rows
        .filter { it.title.isNotBlank() && (it.tracks.isNotEmpty() || it.sets.isNotEmpty()) }
        .map { "row:" + it.title to it.title }
        .distinctBy { it.first }
        .take(count)
    // A row picked before and gone meanwhile still shows, as the one picked.
    fun withPicked(options: List<Pair<String, String>>, choice: String) =
        if (choice.startsWith("row:") && options.none { it.first == choice }) options + (choice to choice.removePrefix("row:")) else options
    return buildList {
        if (soundCloud) {
            add(
                HeroChoices(
                    service = HomeService.SoundCloud.name,
                    title = HomeService.SoundCloud.title,
                    icon = ServiceIcons.SoundCloud,
                    options = listOf("mixes" to HomeCategory.Mixes.title, "stations" to HomeCategory.Stations.title, "trending" to HomeCategory.Trending.title),
                    picked = picked[HomeService.SoundCloud.name] ?: "mixes"
                )
            )
        }
        if (yandex) {
            val choice = picked[HomeService.Yandex.name] ?: HERO_WAVE
            add(
                HeroChoices(
                    service = HomeService.Yandex.name,
                    title = HomeService.Yandex.title,
                    icon = ServiceIcons.YandexMusic,
                    options = withPicked(listOf(HERO_WAVE to tr("Моя форма"), "library" to HomeCategory.Library.title) + rows(yandexRows, 3), choice),
                    picked = choice
                )
            )
        }
        if (youTube) {
            val choice = picked[HomeService.YouTube.name].orEmpty()
            val own = rows(ytRows, 5)
            add(
                HeroChoices(
                    service = HomeService.YouTube.name,
                    title = HomeService.YouTube.title,
                    icon = ServiceIcons.YouTubeMusic,
                    options = withPicked(listOf("" to tr("Что YouTube поставит первым")) + own, choice),
                    picked = choice,
                    note = if (own.isEmpty()) {
                        tr("Подборки появятся, когда YouTube Music загрузится: выбрать их можно будет в настройках.")
                    } else {
                        tr("YouTube Music меняет свои подборки: если выбранной не окажется, откроется первая.")
                    }
                )
            )
        }
        if (spotify && spotifyRows.isNotEmpty()) {
            val choice = picked[HomeService.Spotify.name].orEmpty()
            add(
                HeroChoices(
                    service = HomeService.Spotify.name,
                    title = "Spotify",
                    icon = ServiceIcons.Spotify,
                    options = withPicked(rows(spotifyRows, 5), choice),
                    picked = choice.ifBlank { rows(spotifyRows, 5).firstOrNull()?.first.orEmpty() }
                )
            )
        }
        add(
            HeroChoices(
                service = HomeService.Downloads.name,
                title = HomeService.Downloads.title,
                icon = Icons.Default.LibraryMusic,
                options = listOf("device" to tr("На устройстве")) +
                    (if (playlists.any { it.isLikedAlbum }) listOf("albums" to tr("Альбомы")) else emptyList()) +
                    ("playlists" to tr("Плейлисты")),
                picked = picked[HomeService.Downloads.name] ?: "device"
            )
        )
    }
}

/** The service's own line under its name, over its feed. */
private fun feedLine(service: HomeService, shelves: List<HomeShelf>): String {
    val sections = plural(shelves.size, tr("раздел"), tr("раздела"), tr("разделов"))
    return when (service) {
        HomeService.Yandex -> tr("Моя форма и %s", sections)
        HomeService.Downloads -> tr("Скачанное, история и плейлисты")
        else -> {
            val total = shelves.sumOf { it.items.size }
            if (total == 0) sections else sections + " · " + plural(total, tr("подборка"), tr("подборки"), tr("подборок"))
        }
    }
}

@Composable
private fun HomeScreen(
    mixSection: MixSection?,
    stationSection: MixSection?,
    trendingSection: MixSection?,
    // SoundCloud's other rows, each a shelf after the first three.
    moreSections: List<MoreSection>,
    soundCloudPlaylists: List<SoundCloudPlaylist>,
    ytShelves: List<YtShelf>,
    ytPlaylists: List<SoundCloudPlaylist>,
    spotifyShelves: List<YtShelf>,
    spotifyConnected: Boolean,
    spotifyLoading: Boolean,
    spotifyError: String?,
    onSpotifyLogin: () -> Unit,
    onReloadSpotify: () -> Unit,
    onOpenSpotifyArtist: (SoundCloudUser) -> Unit,
    ytConnected: Boolean,
    yandexConnected: Boolean,
    soundCloudConnected: Boolean,
    ytLoading: Boolean,
    ytError: String?,
    onOpenYtSet: (SoundCloudPlaylist) -> Unit,
    onPlayYtTrack: (SoundCloudTrack, List<SoundCloudTrack>) -> Unit,
    onYtLogin: () -> Unit,
    onReloadYt: () -> Unit,
    onReloadYandex: () -> Unit,
    mixesLoading: Boolean,
    loadingMixId: String?,
    hasOauthToken: Boolean,
    mixesError: String?,
    clientId: String,
    playingMixId: String?,
    isPlaying: Boolean,
    isClientIdExpired: Boolean,
    needsRelogin: Boolean,
    downloadedCount: Int,
    downloadedFolderArtworkUri: String?,
    history: List<SoundCloudTrack>,
    soundCloudLikesAlbum: SoundCloudLikesAlbum = SoundCloudLikesAlbum(),
    playlists: List<Playlist>,
    yandexPlaylists: List<SoundCloudPlaylist>,
    yandexShelves: List<YtShelf>,
    onPlayYandexTrack: (SoundCloudTrack, List<SoundCloudTrack>) -> Unit,
    wave: HomeWave,
    // What each service's carousel opens on, by service (see heroChoices).
    heroes: Map<String, String>,
    // Whether the mini player stands on the toolbar: the hero keeps clear of it.
    miniPlayerShown: Boolean,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenYandexPlaylist: (SoundCloudPlaylist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRelogin: () -> Unit,
    onAutoRefreshClientId: () -> Unit,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onOpenSearch: (spotifySelected: Boolean) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSoundCloudLikes: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenFriends: (requests: Boolean) -> Unit,
    onOpenPerson: (String) -> Unit,
    onOpenChats: () -> Unit,
    accountMenu: AccountMenuState,
    onOpenMix: (SoundCloudMix) -> Unit,
    onReloadMixes: () -> Unit,
    updates: com.example.myapplication.data.UpdateRepository
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // The toolbar picks a service; a service not connected in settings isn't offered — SoundCloud
    // as much as the others. What is on the phone always is.
    val services = remember(ytConnected, yandexConnected, soundCloudConnected, spotifyConnected) {
        HomeService.entries.filter { service ->
            when (service) {
                HomeService.SoundCloud -> soundCloudConnected
                HomeService.Yandex -> yandexConnected
                HomeService.YouTube -> ytConnected
                HomeService.Spotify -> spotifyConnected
                HomeService.Downloads -> true
            }
        }
    }
    // [selectedTab] is a category's ordinal, kept between launches: the service it belongs to.
    val savedCategory = HomeCategory.entries.getOrNull(selectedTab)
    var pickedService by remember { mutableStateOf(savedCategory?.service ?: services.first()) }
    // Signed out of the service meanwhile: the first one there is instead.
    val service = pickedService.takeIf { it in services } ?: services.first()
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistNameInput by remember { mutableStateOf("") }
    // Each service's feed where it was left: there again when the service comes back into view,
    // the pager having let go of its page meanwhile.
    val feedStates = HomeService.entries.associateWith { rememberLazyListState() }
    // A shelf opened whole over its feed: by its service and its key, so that it shows what the
    // shelf holds now, not what it held when it was opened.
    var opened by remember { mutableStateOf<Pair<HomeService, String>?>(null) }
    // Sideways «Моя форма» stays pure and clean; long-pressing the shape opens its frosted
    // tuning card centered over home (just like the original MyWavePage).
    var waveTuningOpen by remember { mutableStateOf(false) }
    val homeLandscape = isLandscape()
    LaunchedEffect(homeLandscape) {
        if (!homeLandscape) waveTuningOpen = false
    }

    val mixes = mixSection?.mixes.orEmpty()
    val stations = stationSection?.mixes.orEmpty()
    val trending = trendingSection?.mixes.orEmpty()
    val ytRows = remember(ytShelves) { ytShelves.filter { it.tracks.isNotEmpty() || it.sets.isNotEmpty() } }
    // Each service's carousel as picked (see heroChoices); what isn't there, the service's own first.
    val scLead = heroes[HomeService.SoundCloud.name]?.takeIf { it == "stations" || it == "trending" } ?: "mixes"
    val yaLead = heroes[HomeService.Yandex.name] ?: HERO_WAVE
    val ytLead = heroes[HomeService.YouTube.name].orEmpty()
    val dlLead = heroes[HomeService.Downloads.name] ?: "device"

    // The shelves, each worked out again only when what it shows changes: never as a frame goes by,
    // nor as playing starts or stops — the covers that stand for what plays light up by themselves
    // (see LocalNowPlaying).
    val soundCloudFeed = remember(mixes, stations, trending, moreSections, hasOauthToken, mixesError, mixesLoading, loadingMixId, scLead) {
        val leadKind = when (scLead) {
            "stations" -> HomeCategory.Stations
            "trending" -> HomeCategory.Trending
            else -> HomeCategory.Mixes
        }
        fun items(list: List<SoundCloudMix>, kind: HomeCategory) = list.map { mix ->
            HeroItem(
                key = mix.id,
                title = when (kind) {
                    HomeCategory.Stations -> mix.title
                    HomeCategory.Trending -> localizedGenre(mix.title)
                    else -> localizedMixTitle(mix.title)
                },
                // Mixes ship their artist list in `description`. Stations put "Artist station"
                // there, which is not a caption — the station's artist is its title. A genre's
                // description is an English sentence about the chart.
                subtitle = when (kind) {
                    HomeCategory.Stations -> tr("Станция")
                    HomeCategory.Trending -> tr("Чарт недели")
                    else -> mix.description?.takeIf { it.isNotBlank() }
                },
                // The stage's cover is large; a station's circle and a genre's tile are not.
                artworkUrl = artworkUrlForSize(mix.artworkUrl, if (kind == HomeCategory.Mixes || kind == leadKind) 500.dp else 120.dp),
                // What a mix's queue is started from (see MusicViewModel.playingFrom).
                source = "mix-${mix.id}",
                isLoading = loadingMixId == mix.id,
                onClick = { onOpenMix(mix) }
            )
        }
        fun note(list: List<SoundCloudMix>, missing: String, error: String?): ShelfNote? = when {
            list.isNotEmpty() || mixesLoading -> null
            error != null -> ShelfNote(error, tr("Повторить"), onReloadMixes)
            else -> ShelfNote(missing, tr("Обновить"), onReloadMixes)
        }
        if (!hasOauthToken) {
            // Said once, on the first shelf: the other two would only say it again.
            listOf(
                HomeShelf(
                    key = "mixes",
                    title = HomeCategory.Mixes.title,
                    kind = ShelfKind.Stage,
                    items = emptyList(),
                    note = ShelfNote(
                        tr("Добавь OAuth-токен в настройках, чтобы увидеть персональные миксы."), tr("Открыть настройки"), onOpenSettings,
                        mark = Icons.Rounded.Key, actionIcon = Icons.Rounded.Settings
                    )
                )
            )
        } else {
            fun kind(key: String, own: ShelfKind) = if (key == scLead) ShelfKind.Stage else own
            listOf(
                HomeShelf("mixes", HomeCategory.Mixes.title, kind("mixes", ShelfKind.Squares), items(mixes, HomeCategory.Mixes),
                    note = note(mixes, tr("Подборка пока не загрузилась."), mixesError), loading = mixesLoading && mixes.isEmpty()),
                HomeShelf("stations", HomeCategory.Stations.title, kind("stations", ShelfKind.Circles), items(stations, HomeCategory.Stations),
                    note = note(stations, tr("Станции пока не загрузились."), null), loading = mixesLoading && stations.isEmpty()),
                HomeShelf("trending", HomeCategory.Trending.title, kind("trending", ShelfKind.Genres), items(trending, HomeCategory.Trending),
                    note = note(trending, tr("Тренды пока не загрузились."), null), loading = mixesLoading && trending.isEmpty())
            ).stageFirst() + moreSections.map { section ->
                // SoundCloud's own playlists open as mixes do, the ones people put together as sets.
                HomeShelf(
                    key = "sc-${section.key}",
                    title = soundCloudRowTitle(section),
                    kind = ShelfKind.Squares,
                    items = section.mixes.map { mix ->
                        HeroItem(
                            key = mix.id,
                            title = localizedMixTitle(mix.title),
                            subtitle = mix.description?.takeIf { it.isNotBlank() },
                            artworkUrl = artworkUrlForSize(mix.artworkUrl, 210.dp),
                            source = "mix-${mix.id}",
                            isLoading = loadingMixId == mix.id,
                            onClick = { onOpenMix(mix) }
                        )
                    } + section.playlists.map { set ->
                        HeroItem(
                            key = "sc-set-${set.id}",
                            title = set.title ?: tr("Без названия"),
                            subtitle = set.user?.username,
                            artworkUrl = artworkUrlForSize(set.artworkUrl, 210.dp),
                            // Most sets have no cover of their own: its mark, not a blank square.
                            icon = Icons.AutoMirrored.Filled.QueueMusic,
                            source = "set-${set.id}",
                            onClick = { onOpenYtSet(set) }
                        )
                    }
                )
            }
        }
    }
    val yandexFeed = remember(yandexPlaylists, yandexShelves, yaLead) {
        // The row picked, the first of that name.
        val leadRow = yandexShelves.indexOfFirst { "row:" + it.title == yaLead }
        // User playlists live on the "Моя музыка" page; Yandex home keeps only "Мне нравится".
        val likedOnly = yandexPlaylists.filter { it.id == -100L }
        (listOf(
            HomeShelf(
                key = "library",
                title = HomeCategory.Library.title,
                kind = if (yaLead == "library") ShelfKind.Stage else ShelfKind.Squares,
                items = likedOnly.map { playlist ->
                    HeroItem(
                        key = "yandex-${playlist.id}",
                        title = playlist.title ?: tr("Без названия"),
                        subtitle = plural(playlist.trackCount, tr("трек"), tr("трека"), tr("треков")),
                        artworkUrl = playlist.artworkUrl,
                        icon = Icons.Rounded.Favorite,
                        source = "set-${playlist.id}",
                        onClick = { onOpenYandexPlaylist(playlist) }
                    )
                },
                note = if (likedOnly.isEmpty()) ShelfNote(tr("Плейлисты Яндекс Музыки пока не загрузились."), tr("Обновить"), onReloadYandex) else null
            )
        ) + yandexShelves.mapIndexed { index, shelf ->
            // Each row of Yandex Music's home a shelf of its own, as YouTube Music's are.
            rowShelf("ya-$index-${shelf.title}", shelf, ytShelfItems(shelf, onOpenYtSet, onPlayYandexTrack), lead = index == leadRow)
        }).stageFirst()
    }
    // «Моя форма» is Yandex's carousel unless another shelf was picked for it, and is there.
    val yandexWaveLeads = yandexFeed.none { it.kind == ShelfKind.Stage }
    val youTubeFeed = remember(ytRows, ytError, ytLoading, ytLead) {
        if (ytRows.isEmpty()) {
            listOf(
                HomeShelf(
                    key = "yt",
                    title = "YouTube Music",
                    kind = ShelfKind.Stage,
                    items = emptyList(),
                    note = when {
                        ytError != null -> ShelfNote(ytError, tr("Повторить"), onReloadYt)
                        ytLoading -> null
                        else -> ShelfNote(tr("Подборки YouTube Music пока не загрузились."), tr("Обновить"), onReloadYt)
                    },
                    loading = ytLoading,
                    onRetry = onReloadYt
                )
            )
        } else {
            // Each row of YouTube Music's home a shelf of its own, as on the site; on the stage the
            // one picked — YouTube changes its rows, and gone, its first.
            val leadRow = ytRows.indexOfFirst { "row:" + it.title == ytLead }.coerceAtLeast(0)
            ytRows.mapIndexed { index, shelf ->
                rowShelf("yt-$index-${shelf.title}", shelf, ytShelfItems(shelf, onOpenYtSet, onPlayYtTrack), lead = index == leadRow)
            }.stageFirst()
        }
    }
    val spotifyLead = heroes[HomeService.Spotify.name].orEmpty()
    val spotifyFeed = remember(spotifyShelves, spotifyConnected, spotifyLoading, spotifyError, spotifyLead) {
        val rows = spotifyShelves.filter { it.sets.isNotEmpty() || it.tracks.isNotEmpty() || it.artists.isNotEmpty() }
        if (rows.isEmpty()) {
            val note = when {
                !spotifyConnected -> ShelfNote(tr("Войдите в Spotify, чтобы увидеть свою медиатеку."), tr("Войти"), onSpotifyLogin)
                spotifyLoading -> null
                else -> ShelfNote(spotifyError ?: tr("Подборки Spotify пока не загрузились."), tr("Обновить"), onReloadSpotify)
            }
            listOf(HomeShelf("spotify", "Spotify", ShelfKind.Stage, emptyList(), note = note, loading = spotifyLoading))
        } else {
            val lead = rows.indexOfFirst { "row:" + it.title == spotifyLead }.coerceAtLeast(0)
            rows.mapIndexed { index, shelf ->
                val artists = shelf.artists.map { artist ->
                    HeroItem(
                        key = artist.permalinkUrl ?: "spotify-artist-${artist.id}",
                        title = artist.username ?: tr("Артист"),
                        subtitle = tr("Артист"),
                        artworkUrl = artist.avatarUrl,
                        icon = Icons.Default.Person,
                        onClick = { onOpenSpotifyArtist(artist) }
                    )
                }
                rowShelf("spotify-$index-${shelf.title}", shelf, ytShelfItems(shelf, onOpenYtSet, onPlayYtTrack) + artists, lead = index == lead)
            }.stageFirst()
        }
    }
    val myMusicFeed = remember(
        downloadedCount,
        downloadedFolderArtworkUri,
        history,
        soundCloudLikesAlbum,
        playlists,
        dlLead,
        soundCloudConnected,
        soundCloudPlaylists,
        yandexConnected,
        yandexPlaylists,
        ytConnected,
        ytPlaylists,
        spotifyConnected,
        spotifyShelves
    ) {
        fun item(playlist: Playlist): HeroItem {
            val count = plural(playlist.tracks.size, tr("трек"), tr("трека"), tr("треков"))
            return HeroItem(
                key = "local-${playlist.id}",
                title = playlist.name,
                subtitle = if (playlist.isLikedAlbum) {
                    listOfNotNull(playlist.artist?.takeIf { it.isNotBlank() }, count).joinToString(" · ")
                } else {
                    count
                },
                artworkUrl = playlist.artworkUrl,
                icon = if (playlist.isLikedAlbum) Icons.Default.Album else Icons.AutoMirrored.Filled.QueueMusic,
                source = "playlist-${playlist.id}",
                onClick = { onOpenPlaylist(playlist) }
            )
        }
        // Liked albums newest first, as they are kept; hand-made playlists after, and a new one last.
        val (albums, own) = playlists.partition { it.isLikedAlbum }
        // Liked albums on the stage only while there are some.
        val lead = dlLead.takeIf { it != "albums" || albums.isNotEmpty() } ?: "device"
        fun kind(key: String) = if (key == lead) ShelfKind.Stage else ShelfKind.Squares
        val spotifyPlaylists = if (spotifyConnected) {
            spotifyShelves.firstOrNull()?.sets.orEmpty().filter {
                it.permalinkUrl == SPOTIFY_LIKED || it.permalinkUrl?.startsWith(SPOTIFY_PLAYLIST) == true
            }
        } else {
            emptyList()
        }
        buildList {
            // What is on the phone, on the stage as the other services lead with theirs: where
            // the listener goes most.
            add(
                HomeShelf(
                    key = "device",
                    title = tr("На устройстве"),
                    kind = kind("device"),
                    items = buildList {
                        add(
                            HeroItem(
                                key = "downloads",
                                title = tr("Скачанное"),
                                subtitle = plural(downloadedCount, tr("трек"), tr("трека"), tr("треков")),
                                artworkUrl = downloadedFolderArtworkUri,
                                icon = Icons.Default.Download,
                                source = "downloads",
                                onClick = onOpenDownloads
                            )
                        )
                        // What was listened to: its latest covers together, as a folder of them.
                        add(
                            HeroItem(
                                key = "history",
                                title = tr("История"),
                                subtitle = if (history.isEmpty()) tr("Пока пусто") else plural(history.size, tr("трек"), tr("трека"), tr("треков")),
                                artworkUrl = null,
                                collage = recentCovers(history),
                                icon = Icons.Default.History,
                                source = "history",
                                onClick = onOpenHistory
                            )
                        )
                    }
                )
            )
            if (albums.isNotEmpty()) add(HomeShelf("albums", tr("Альбомы"), kind("albums"), albums.map(::item)))
            add(
                HomeShelf(
                    key = "playlists",
                    title = tr("Плейлисты"),
                    kind = kind("playlists"),
                    count = own.size,
                    items = own.map(::item) + HeroItem(
                        key = "create",
                        title = tr("Создать плейлист"),
                        subtitle = tr("Своя подборка"),
                        artworkUrl = null,
                        icon = Icons.Default.Add,
                        onClick = { showCreatePlaylistDialog = true }
                    )
                )
            )
            // Read-only playlists from each connected account, kept below local music.
            // SoundCloud Likes sits first in "Плейлисты SoundCloud", matching "Мне нравится"
            // in Yandex, "Понравившиеся" in YouTube Music, and "Любимые треки" in Spotify.
            if (soundCloudConnected || !soundCloudLikesAlbum.isEmpty) {
                add(
                    HomeShelf(
                        key = "acc-soundcloud",
                        title = tr("Плейлисты SoundCloud"),
                        kind = ShelfKind.Squares,
                        items = buildList {
                            add(
                                HeroItem(
                                    key = "dl-sc-likes",
                                    title = tr("Лайки SoundCloud"),
                                    subtitle = if (soundCloudLikesAlbum.isEmpty) {
                                        tr("Нажми, чтобы загрузить")
                                    } else {
                                        plural(soundCloudLikesAlbum.count, tr("трек"), tr("трека"), tr("треков"))
                                    },
                                    artworkUrl = soundCloudLikesAlbum.artworkUrl,
                                    collage = soundCloudLikesAlbum.collageArtworkUrls,
                                    icon = Icons.Rounded.Favorite,
                                    source = "set-$SOUNDCLOUD_LIKED_PLAYLIST_ID",
                                    onClick = onOpenSoundCloudLikes
                                )
                            )
                            soundCloudPlaylists.forEach { set ->
                                add(
                                    HeroItem(
                                        key = "dl-sc-${set.id}",
                                        title = set.title ?: tr("Без названия"),
                                        subtitle = set.trackCount.takeIf { it > 0 }?.let { plural(it, tr("трек"), tr("трека"), tr("треков")) }
                                            ?: set.user?.username,
                                        artworkUrl = artworkUrlForSize(set.displayArtworkUrl, 210.dp),
                                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                                        source = "set-${set.id}",
                                        onClick = { onOpenYtSet(set) }
                                    )
                                )
                            }
                        }
                    )
                )
            }
            if (yandexConnected && yandexPlaylists.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "acc-yandex",
                        title = tr("Плейлисты Яндекс Музыки"),
                        kind = ShelfKind.Squares,
                        items = yandexPlaylists.map { playlist ->
                            HeroItem(
                                key = "dl-ya-${playlist.id}",
                                title = playlist.title ?: tr("Без названия"),
                                subtitle = plural(playlist.trackCount, tr("трек"), tr("трека"), tr("треков")),
                                artworkUrl = playlist.artworkUrl,
                                icon = if (playlist.id == -100L) Icons.Rounded.Favorite else Icons.Default.Album,
                                source = "set-${playlist.id}",
                                onClick = { onOpenYandexPlaylist(playlist) }
                            )
                        }
                    )
                )
            }
            if (ytConnected && ytPlaylists.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "acc-youtube",
                        title = tr("Плейлисты YouTube Music"),
                        kind = ShelfKind.Squares,
                        items = ytPlaylists.map { set ->
                            HeroItem(
                                key = "dl-yt-${set.id}",
                                title = set.title ?: tr("Без названия"),
                                subtitle = set.user?.username,
                                artworkUrl = set.artworkUrl,
                                icon = if (set.isYtLikedMusic) Icons.Rounded.Favorite else Icons.AutoMirrored.Filled.QueueMusic,
                                source = "set-${set.id}",
                                onClick = { onOpenYtSet(set) }
                            )
                        }
                    )
                )
            }
            if (spotifyConnected && spotifyPlaylists.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "acc-spotify",
                        title = tr("Плейлисты Spotify"),
                        kind = ShelfKind.Squares,
                        items = spotifyPlaylists.map { set ->
                            val isSpotifyLiked = set.permalinkUrl == SPOTIFY_LIKED
                            val collage = if (set.artworkUrl == null && isSpotifyLiked) recentCovers(set.knownTracks) else emptyList()
                            HeroItem(
                                key = "dl-sp-${set.id}",
                                title = set.title ?: tr("Без названия"),
                                subtitle = if (isSpotifyLiked && set.trackCount > 0) {
                                    plural(set.trackCount, tr("трек"), tr("трека"), tr("треков"))
                                } else {
                                    set.user?.username
                                },
                                artworkUrl = set.artworkUrl,
                                collage = collage,
                                icon = if (isSpotifyLiked) Icons.Rounded.Favorite else Icons.AutoMirrored.Filled.QueueMusic,
                                source = "set-${set.id}",
                                onClick = { onOpenYtSet(set) }
                            )
                        }
                    )
                )
            }
        }.stageFirst()
    }
    fun shelvesOf(shown: HomeService): List<HomeShelf> = when (shown) {
        HomeService.SoundCloud -> soundCloudFeed
        HomeService.Yandex -> yandexFeed
        HomeService.YouTube -> youTubeFeed
        HomeService.Spotify -> spotifyFeed
        HomeService.Downloads -> myMusicFeed
    }
    val openedShelf = opened?.let { (shown, key) -> shelvesOf(shown).firstOrNull { it.key == key }?.let { shown to it } }

    // The services side by side, a page each, following the finger.
    val servicePager = rememberPagerState(initialPage = services.indexOf(service).coerceAtLeast(0)) { services.size }
    // The service the toolbar lights: the page the pager is on, even mid-swipe.
    val shownService = services.getOrElse(servicePager.currentPage) { service }
    // Restore by service before observing the page index when a login shifts the pages.
    LaunchedEffect(services) {
        val index = services.indexOf(service)
        if (index >= 0 && index != servicePager.settledPage) servicePager.scrollToPage(index)
        snapshotFlow { servicePager.settledPage }.collect { page ->
            val settled = services.getOrNull(page) ?: return@collect
            if (settled != pickedService) {
                pickedService = settled
                HomeCategory.entries.firstOrNull { it.service == settled }?.let { onTabSelected(it.ordinal) }
            }
        }
    }

    // SoundCloud's troubles, said only while signed in to it: not signed in is no trouble.
    val hasWarning = soundCloudConnected && (clientId.isBlank() || needsRelogin || isClientIdExpired)
    val menuItems = accountMenuItems(
        open = accountMenu.open,
        onOpenProfile = onOpenProfile,
        onOpenSettings = onOpenSettings,
        onOpenFriends = onOpenFriends,
        onOpenPerson = onOpenPerson,
        onOpenChats = onOpenChats
    )
    val notices: @Composable () -> Unit = {
        if (hasWarning) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                when {
                    clientId.isBlank() -> ClientIdWarningCard(onOpenSettings = onOpenSettings)
                    needsRelogin -> ReloginRequiredCard(onRelogin = onRelogin)
                    else -> ClientIdExpiredWarningCard(
                        onOpenSettings = onOpenSettings,
                        onAutoRefresh = onAutoRefreshClientId
                    )
                }
            }
        }
        UpdateBanner(
            updates = updates,
            onOpenBackupSettings = onOpenSettings,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp)
        )
    }
    val landscape = isLandscape()
    val toolbarHeight = homeToolbarHeight()
    val toolbarClearance = toolbarHeight + 12.dp
    val homeFeedBottomRoom = toolbarClearance + MiniPlayerHeight + 12.dp + 16.dp
    // What floats over the foot of the feed: the toolbar, and the mini player on it while it shows.
    val chrome = if (miniPlayerShown) homeFeedBottomRoom else toolbarClearance + 20.dp

    // Under a shelf opened whole: dimmed as it comes, there again at once while it is pulled
    // away, and once it has settled not drawn at all, nor moving by itself.
    val pageShown = remember { Animatable(0f) }
    var pagePulled by remember { mutableStateOf(false) }
    LaunchedEffect(openedShelf != null) { pageShown.animateTo(if (openedShelf != null) 1f else 0f, tween(if (openedShelf != null) 240 else 160)) }
    val feedHidden by remember { derivedStateOf { pageShown.value >= 1f && !pagePulled } }
    val outerCovered = LocalCovered.current
    val feedCovered = remember(outerCovered) { { outerCovered() || feedHidden } }
    // The feed and a shelf opened over it, recorded for the toolbar floating over them: its glass
    // shows them blurred, as the mini player's and search's tabs do, rather than the backdrop
    // alone painted over them. The glass inside the record keeps to the backdrop.
    val backdrop = LocalFrostSources.current
    val feedFrost = rememberFrostSource()

    Box(modifier = Modifier.fillMaxSize()) {
    // Home stands on the moving backdrop: its panels and buttons are glass.
    androidx.compose.runtime.CompositionLocalProvider(LocalGlass provides true) {
    Box(modifier = Modifier.fillMaxSize().frostSource(feedFrost)) {
        // A service a page: a swipe anywhere the rows don't take it drags the next one in, and lets
        // it settle on a spring.
        androidx.compose.runtime.CompositionLocalProvider(LocalCovered provides feedCovered) {
        HorizontalPager(
            state = servicePager,
            // A swipe off a shelf's end turns the services at its own speed (see the connection).
            pageNestedScrollConnection = rememberServicePageConnection(servicePager),
            modifier = Modifier
                .fillMaxSize()
                .settlesPages(servicePager)
                .drawWithContent { if (!feedHidden) drawContent() }
                .graphicsLayer {
                    val under = if (pagePulled) 0f else pageShown.value
                    alpha = 1f - 0.65f * under
                    val scale = 1f - 0.02f * under
                    scaleX = scale
                    scaleY = scale
                },
            key = { services.getOrNull(it) ?: "missing-service-$it" },
            beyondViewportPageCount = 1,
            flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                state = servicePager,
                // A third of the way over is enough to be meant.
                snapPositionalThreshold = 0.3f,
                snapAnimationSpec = ServicePageSpring
            )
        ) { page ->
            val shown = services.getOrNull(page) ?: return@HorizontalPager
            val shelves = shelvesOf(shown)
            val line = feedLine(shown, shelves)
            val pageModifier = Modifier
                .fillMaxSize()
                // The page on its way out sinks back a little and dims, the one coming in rises
                // from it.
                .graphicsLayer {
                    val away = ((servicePager.currentPage - page) + servicePager.currentPageOffsetFraction)
                        .absoluteValue.coerceIn(0f, 1f)
                    val scale = 1f - 0.06f * away
                    scaleX = scale
                    scaleY = scale
                    // Entirely off to the side it isn't drawn at all: dimmed, the page was
                    // painted into a picture of its own on every frame, out of sight.
                    alpha = if (away >= 1f) 0f else 1f - 0.45f * away
                }
            // A service's page kept beside the one shown is covered too: «Моя форма» turning on it
            // drew frames nobody saw.
            val pageCovered = remember(page, feedCovered) {
                { feedCovered() || (servicePager.settledPage != page && !servicePager.isScrollInProgress) }
            }
            val feed: @Composable (Modifier, Boolean) -> Unit = { feedModifier, header ->
                val waveTab = if (yandexConnected) HomeService.Yandex else services.firstOrNull { it != HomeService.Downloads }
                val showWave = shown == HomeService.Yandex || (wave.multiMode && wave.availableSources.isNotEmpty() && shown == waveTab)
                androidx.compose.runtime.CompositionLocalProvider(LocalCovered provides pageCovered) {
                ServiceFeed(
                    service = shown,
                    line = line,
                    shelves = shelves,
                    wave = wave.takeIf { showWave },
                    waveLeads = if (shown == HomeService.Yandex) yandexWaveLeads else false,
                    isPlaying = isPlaying,
                    listState = feedStates.getValue(shown),
                    header = header,
                    chrome = chrome,
                    feedBottomRoom = homeFeedBottomRoom,
                    notices = if (header) notices else ({}),
                    onOpenWaveTuning = { waveTuningOpen = true },
                    onOpenShelf = { shelf ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        opened = shown to shelf.key
                    },
                    modifier = feedModifier
                )
                }
            }
            if (landscape) {
                // Sideways: the huge hero + shelves feed on the left (with the same magnetic snap
                // as upright), and on the right, by the thumb, the service's header and notices
                // over the mini player and the toolbar at the foot.
                Row(modifier = pageModifier) {
                    feed(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start)),
                        false
                    )
                    Column(
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                            .width(LandscapePaneWidth)
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .padding(top = 12.dp)
                    ) {
                        FeedHeader(service = shown, line = line)
                        notices()
                    }
                }
            } else {
                feed(pageModifier, true)
            }
        }
        }

        // A shelf opened whole, over the feed and under the toolbar.
        AnimatedContent(
            targetState = openedShelf,
            transitionSpec = {
                // Faded on what it draws (see glassFade).
                slideInVertically(tween(320)) { it / 30 } togetherWith androidx.compose.animation.ExitTransition.KeepUntilTransitionsFinished
            },
            contentKey = { it?.second?.key },
            label = "shelfPage",
            modifier = Modifier.fillMaxSize()
        ) { shown ->
            val fade = glassFade(enter = tween(240), exit = tween(160))
            if (shown != null) Box(modifier = Modifier.fillMaxSize().then(fade)) {
                androidx.compose.runtime.CompositionLocalProvider(LocalPagePulled provides { pagePulled = it }) {
                    ShelfPage(
                        service = shown.first,
                        shelf = shown.second,
                        onClose = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            // Pulled away, the feed is in full view already: it isn't dimmed again
                            // only to come back.
                            if (pagePulled) scope.launch { pageShown.snapTo(0f) }
                            pagePulled = false
                            opened = null
                        }
                    )
                }
            }
        }
    }
    }

        androidx.compose.runtime.CompositionLocalProvider(LocalFrostSources provides backdrop + feedFrost) {
        if (landscape) {
            LandscapeWaveTuningOverlay(
                visible = waveTuningOpen,
                wave = wave,
                onDismiss = { waveTuningOpen = false }
            )
        }
        // Over home, under the toolbar: the avatar's button stays where it is, the menu's toggle.
        AccountMenuOverlay(
            state = accountMenu,
            items = menuItems,
            placement = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .then(
                    if (isLandscape()) Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End)) else Modifier
                )
                // At the toolbar's margin, over the button and a gap.
                .padding(end = 16.dp, bottom = 16.dp + toolbarClearance)
        )
        HomeToolbar(
            services = services,
            selected = shownService,
            onSelect = { picked ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                when {
                    accountMenu.open -> accountMenu.close()
                    // The service shown tapped again: the shelf over it closes, or the feed goes
                    // back to its top.
                    picked == service && picked == shownService -> {
                        if (opened != null) {
                            opened = null
                        } else {
                            scope.launch { feedStates.getValue(picked).animateScrollToItem(0) }
                        }
                    }
                    else -> {
                        opened = null
                        val index = services.indexOf(picked)
                        if (index >= 0) scope.launch { servicePager.animateScrollToPage(index, animationSpec = ServicePageSpring) }
                    }
                }
            },
            onSearch = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (accountMenu.open) accountMenu.close() else onOpenSearch(shownService == HomeService.Spotify && spotifyConnected)
            },
            menu = accountMenu,
            menuItems = menuItems,
            modifier = if (isLandscape()) {
                Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                    .width(LandscapePaneWidth)
                    .padding(16.dp)
            } else {
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
            }
        )
        }
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text(tr("Создать плейлист")) },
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
                        if (playlistNameInput.isNotBlank()) {
                            onCreatePlaylist(playlistNameInput)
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

// A shelf's room above and below it, and the edges its rows keep.
private val ShelfTop = 24.dp
private val ShelfTopLandscape = 8.dp
private val ShelfBottom = 4.dp
private val ShelfEdge = 20.dp
private val ShelfGap = 12.dp
private val StageCaptionHeight = 80.dp
private val ShelfTrackHeight = 66.dp
private val ShelfTrackCover = 54.dp

/**
 * How large a shelf's things are, worked out from how wide the feed is: sizes fixed for one phone
 * read as tiny on a larger one. The stage is as wide as the old home's carousel; a row of covers
 * shows two and a half, so it is plain it goes on.
 */
@androidx.compose.runtime.Immutable
private class ShelfMetrics(width: Dp, height: Dp) {
    // Sideways the feed is wider than it is tall: the stage never taller than half the screen.
    val stage: Dp = minOf(width - (16.dp + HeroStrip + HeroGap) * 2, height * 0.46f).coerceIn(200.dp, 440.dp)
    val square: Dp = ((width - ShelfEdge - ShelfGap * 2) / 2.55f).coerceIn(112.dp, 210.dp)
    val circle: Dp = square * 0.92f
    // 16:9 broadcast card: wide enough that the next broadcast peeks cleanly, capped by height sideways.
    val live: Dp = minOf((width - ShelfEdge * 2) * 0.84f, height * 0.56f * (16f / 9f)).coerceIn(240.dp, 460.dp)
    // Room after the last broadcast so it aligns to ShelfEdge instead of stopping halfway between two.
    val liveEnd: Dp = (width - ShelfEdge - live).coerceAtLeast(ShelfEdge)
    val trackRow: Dp = (width - ShelfEdge * 2 - 32.dp).coerceIn(260.dp, 440.dp)
    val genreWidth: Dp = ((width - ShelfEdge - ShelfGap) / 2.3f).coerceIn(150.dp, 260.dp)
    val genreHeight: Dp = genreWidth * 0.5f
    val wave: Dp = minOf(width * 0.64f, height * 0.42f).coerceIn(160.dp, 360.dp)
    // A page of two collections (see ShelfBlocks): short of the width by the next page's covers
    // looking in. Sideways the two covers keep to the height, for a shelf's name to show over them.
    val blockPage: Dp = (width - ShelfEdge - ShelfGap - BlockPeek).coerceIn(240.dp, 460.dp)
    val blockCover: Dp = minOf(blockPage * 0.37f, (height - 120.dp) / 2.6f).coerceIn(84.dp, 160.dp)
    // Room after the last page, for it to come to the start as every other does: without it the
    // row stopped with the last page at the far edge, its names cut off there and a sliver of the
    // page before it at the near one.
    val blockEnd: Dp = (width - ShelfEdge - blockPage).coerceAtLeast(ShelfEdge)
}

// How much of the next page of a shelf of collections looks in at the edge.
private val BlockPeek = 32.dp

// Between the two collections of a page.
private val BlockGap = 12.dp

// How many of a shelf's dots show at once: a window of them goes along a longer row.
private const val MaxShelfDots = 5

private val LocalShelfMetrics = staticCompositionLocalOf { ShelfMetrics(400.dp, 860.dp) }

/** [content] with the shelves sized for the room it has. */
@Composable
private fun SizedShelves(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.BoxWithConstraintsScope.() -> Unit) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    BoxWithConstraints(modifier = modifier) {
        val metrics = remember(maxWidth, screenHeight) { ShelfMetrics(maxWidth, screenHeight) }
        androidx.compose.runtime.CompositionLocalProvider(LocalShelfMetrics provides metrics) {
            content()
        }
    }
}

/**
 * A service's home. Upright, it opens on its first thing — «Моя форма», its mixes, what YouTube
 * Music puts first, what is on the phone — held in focus on a page of its own (see [HeroPage]),
 * as the old home showed a section: its name large in the middle at the top, the covers under it,
 * and the way on to the rest under them. A swipe takes the feed on to the shelves, one under
 * another, each sideways on its own; flung back up, it settles on the hero again (see
 * [HeroMagnet]). Sideways the shelves simply run on from the top. Scrolled past the hero, the
 * service's name stays on a bar at the top.
 */
@Composable
private fun ServiceFeed(
    service: HomeService,
    line: String,
    shelves: List<HomeShelf>,
    wave: HomeWave?,
    // «Моя форма» on the hero's page; false, another shelf has it, and the wave is a shelf under it.
    waveLeads: Boolean = true,
    isPlaying: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    header: Boolean,
    // What floats over the foot of the screen, which the hero keeps clear of: the toolbar, and the
    // mini player on it while something plays.
    chrome: Dp,
    feedBottomRoom: Dp = FeedBottomRoom,
    notices: @Composable () -> Unit,
    onOpenWaveTuning: () -> Unit = {},
    onOpenShelf: (HomeShelf) -> Unit,
    modifier: Modifier = Modifier
) {
    val landscape = !header
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val waveHero = wave != null && waveLeads
    val heroShelf = if (!waveHero) shelves.firstOrNull()?.takeIf { it.kind == ShelfKind.Stage } else null
    val heroPage = waveHero || heroShelf != null
    // «Моя форма» given up the hero's page: the first shelf under it.
    val waveShelf = if (heroPage && !waveHero) wave else null
    val rest = if (heroShelf != null) shelves.drop(1) else shelves
    val density = LocalDensity.current
    // How tall the hero's page came out, and where the shelves rest: upright, the collapsing bar
    // covers the top strip so shelves settle HeroPageOverlap below it; sideways, the service name
    // sits in the right pane so shelves settle right at the top with a tiny 4dp overlap so item 0
    // stays anchored in the viewport.
    var heroPx by remember { mutableIntStateOf(0) }
    val overlapPx = with(density) { (if (landscape) 4.dp else HeroPageOverlap).toPx() }
    val shelvesAt = { (heroPx - overlapPx).coerceAtLeast(0f) }
    val downAt = remember { floatArrayOf(Float.MAX_VALUE) }
    val magnet = rememberHeroMagnet(listState, shelvesAt, { heroPx }) { downAt[0] }
    // 0 on the hero, 1 once the shelves have it: read as it is drawn.
    val away = {
        val at = shelvesAt()
        when {
            listState.firstVisibleItemIndex > 0 -> 1f
            at <= 0f -> 0f
            else -> (listState.firstVisibleItemScrollOffset / at).coerceIn(0f, 1f)
        }
    }
    val plainFling = androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior()
    // How tall each shelf after the hero came out: a short feed (SoundCloud's two) gets room at
    // its end for the shelves to come all the way up under the bar, not stop half way.
    val shelfHeights = remember { androidx.compose.runtime.mutableStateMapOf<String, Int>() }
    SizedShelves(modifier = modifier) {
        val pageHeight = maxHeight - top - 8.dp
        val viewportPx = with(density) { maxHeight.roundToPx() }
        // Sideways nothing floats over the feed's foot — the toolbar and the mini player stand in
        // the pane beside it — so it needn't keep clear of them.
        val footRoom = if (header) feedBottomRoom else 24.dp
        val paddingPx = with(density) { (top + 8.dp + bottom + footRoom).roundToPx() }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (heroPage) {
                        Modifier.pointerInput(listState) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                downAt[0] = when (listState.firstVisibleItemIndex) {
                                    0 -> listState.firstVisibleItemScrollOffset.toFloat()
                                    1 -> if (heroPx > 0) (heroPx + listState.firstVisibleItemScrollOffset).toFloat() else Float.MAX_VALUE
                                    else -> Float.MAX_VALUE
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
            contentPadding = PaddingValues(top = top + 8.dp, bottom = bottom + footRoom),
            flingBehavior = if (heroPage) magnet else plainFling,
            // No band past its ends: nothing on it is glass to flicker as it stretched, and the
            // magnet setting its place took a drag landing meanwhile for one past its end.
            overscrollEffect = null
        ) {
            if (heroPage) {
                item(key = "hero", contentType = "hero") {
                    HeroPage(
                        height = pageHeight,
                        bottomRoom = if (landscape) bottom else bottom + chrome,
                        peek = rest.isNotEmpty() || waveShelf != null,
                        away = away,
                        landscape = landscape,
                        waveHero = waveHero,
                        top = {
                            HeroTitle(
                                service = service,
                                title = if (waveHero) tr("Моя форма") else heroShelf?.title.orEmpty(),
                                live = heroShelf?.live == true,
                                waveSources = if (waveHero && wave?.multiMode == true) wave.selectedSources else emptyList(),
                                compact = landscape
                            )
                            notices()
                        },
                        hero = { size ->
                            if (wave != null && waveHero) {
                                if (landscape) {
                                    WaveHeroLandscape(
                                        wave = wave,
                                        isPlaying = isPlaying,
                                        size = size,
                                        onLongPress = onOpenWaveTuning
                                    )
                                } else {
                                    WaveHero(wave = wave, isPlaying = isPlaying, size = size)
                                }
                            } else if (heroShelf != null) {
                                StageHero(
                                    shelf = heroShelf,
                                    size = size,
                                    onOpen = { onOpenShelf(heroShelf) },
                                    landscape = landscape
                                )
                            }
                        },
                        modifier = Modifier.onSizeChanged { heroPx = it.height }
                    )
                }
                if (waveShelf != null) {
                    item(key = "wave", contentType = "wave") {
                        Box(
                            modifier = Modifier
                                .onSizeChanged { shelfHeights["wave"] = it.height }
                                // Looking in under the hero, quieter than it, as a shelf does.
                                .graphicsLayer {
                                    alpha = 0.6f + 0.4f * away()
                                    compositingStrategy = CompositingStrategy.ModulateAlpha
                                }
                        ) {
                            WaveShelfRow(wave = waveShelf, isPlaying = isPlaying)
                        }
                    }
                }
            } else {
                if (header) {
                    item(key = "header", contentType = "header") { FeedHeader(service = service, line = line) }
                }
                item(key = "notices", contentType = "notices") { notices() }
                if (wave != null) {
                    item(key = "wave", contentType = "wave") { WaveShelfRow(wave = wave, isPlaying = isPlaying) }
                }
            }
            itemsIndexed(rest, key = { _, shelf -> shelf.key }, contentType = { _, shelf -> shelf.kind }) { index, shelf ->
                Box(
                    modifier = if (heroPage) {
                        Modifier
                            .onSizeChanged { shelfHeights[shelf.key] = it.height }
                            // The shelf looking in under the hero, quieter than it: all there once
                            // the shelves have the feed.
                            .then(
                                if (index == 0 && waveShelf == null) {
                                    Modifier.graphicsLayer {
                                        alpha = 0.6f + 0.4f * away()
                                        compositingStrategy = CompositingStrategy.ModulateAlpha
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    } else {
                        Modifier
                    }
                ) {
                    ShelfView(shelf = shelf, onOpen = { onOpenShelf(shelf) })
                }
            }
            if (heroPage) {
                item(key = "tail", contentType = "tail") {
                    val shelvesPx = rest.sumOf { shelfHeights[it.key] ?: 0 } + (if (waveShelf != null) shelfHeights["wave"] ?: 0 else 0)
                    val tailPx = (viewportPx - paddingPx - shelvesPx - overlapPx.toInt()).coerceAtLeast(0)
                    Spacer(modifier = Modifier.height(with(density) { tailPx.toDp() }))
                }
            }
        }
        if (header) CollapsingTopBar(title = service.title, collapsed = rememberCollapsed(listState, 40.dp))
    }
}

// How much of the hero's page stays scrolled in when the shelves have the feed: the strip under the
// bar at the top (72 dp under the status bar, the list starting 8 dp under it), and a little more,
// for the first shelf's name to stand clear of the bar.
private val HeroPageOverlap = 48.dp

// A fling faster than this goes to the hero or to the shelves, whichever way it is going.
private val HeroMagnetFling = 400.dp

// What shows of the shelf after the hero over the mini player and the toolbar: its name, and the
// room over it.
private val HeroPeek = ShelfTop + 48.dp
private val HeroPeekLandscape = ShelfTopLandscape + 48.dp

// Between the section's name and the hero, at the least.
private val HeroTopGap = 16.dp
private val HeroTopGapLandscape = 8.dp

/**
 * The hero's page of a service's feed: [top] at the top — the service, the section's name large in
 * the middle; a notice if there is one — and under it [hero], given its size. Under the page, over
 * the mini player and the toolbar ([bottomRoom]), the next shelf's name looks in ([peek]): the way
 * on to the rest is the rest itself.
 *
 * Every service's hero is laid out alike — a stage of covers, «Моя форма» — the same size at the
 * same height, worked out from the room alone, never from what is on it: a tab swiped to another
 * leaves the hero where it stood. What the wave has under its shape is the most anything has, so
 * the size leaves it room: the covers' caption under theirs is shorter, and the stage stands in the
 * middle of the room over the shelf looking in. As the feed leaves for the shelves ([away]) the
 * hero sinks back a little and fades.
 */
@Composable
private fun HeroPage(
    height: Dp,
    bottomRoom: Dp,
    peek: Boolean,
    away: () -> Float,
    top: @Composable () -> Unit,
    hero: @Composable (size: Dp) -> Unit,
    modifier: Modifier = Modifier,
    landscape: Boolean = false,
    waveHero: Boolean = false
) {
    // The mini player comes and goes: the hero rises over it and settles back, on a spring.
    val room by animateDpAsState(
        targetValue = bottomRoom,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "heroRoom"
    )
    SubcomposeLayout(modifier = modifier.fillMaxWidth()) { constraints ->
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        val topPlaced = subcompose("top") { Column { top() } }.map { it.measure(loose) }
        val roomPx = room.roundToPx()
        val heightPx = height.roundToPx()
        val peekPx = (if (landscape) HeroPeekLandscape else HeroPeek).roundToPx()
        val from = topPlaced.sumOf { it.height } + (if (landscape) HeroTopGapLandscape else HeroTopGap).roundToPx()
        val area = (heightPx - roomPx - peekPx - from).coerceAtLeast(0)
        val sizePx: Int
        val offset: Int
        if (landscape) {
            val captionPx = if (waveHero) 0 else HeroCaptionHeightLandscape.roundToPx()
            val widest = if (waveHero) {
                width - (ShelfEdge * 2).roundToPx()
            } else {
                width - ((HeroStrip + HeroGap + 8.dp) * 2).roundToPx()
            }
            sizePx = minOf(widest, area - captionPx, HeroMaxSizeLandscape.roundToPx())
                .coerceAtLeast(HeroMinSizeLandscape.roundToPx())
            offset = ((area - sizePx - captionPx) / 2).coerceAtLeast(0)
        } else {
            val captionPx = HeroCaptionHeight.roundToPx()
            val wavePx = (WaveChoicesHeight + 10.dp).roundToPx()
            // The wave's choices may go down over the shelf looking in: on its page the shelf is lower.
            val widest = width - ((HeroStrip + HeroGap + 8.dp) * 2).roundToPx()
            sizePx = minOf(widest, area + peekPx - wavePx, HeroMaxSize.roundToPx()).coerceAtLeast(HeroMinSize.roundToPx())
            offset = minOf((area - sizePx - captionPx) / 2, area + peekPx - sizePx - wavePx).coerceAtLeast(0)
        }
        val heroPlaced = subcompose("hero") {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val gone = away()
                        val scale = 1f - 0.06f * gone
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - 0.5f * gone
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                    }
                    .glassShown { 1f - 0.5f * away() }
            ) { hero(sizePx.toDp()) }
        }.map { it.measure(loose) }
        val heroY = from + offset
        val heroBottom = heroY + heroPlaced.sumOf { it.height }
        // Ends where the next shelf looks in; with none after it, at the foot of the screen. Never
        // shorter than what it holds: on a short screen, the wave's page goes on under the toolbar.
        val pageHeight = if (peek) {
            maxOf(heightPx - roomPx - peekPx, heroBottom)
        } else {
            maxOf(heightPx, heroBottom + roomPx)
        }
        layout(width, pageHeight) {
            var y = 0
            topPlaced.forEach { it.place(0, y); y += it.height }
            heroPlaced.forEach { it.place((width - it.width) / 2, heroY) }
        }
    }
}

// The hero's size, however much room there is or isn't.
private val HeroMinSize = 200.dp
private val HeroMaxSize = 360.dp
private val HeroMinSizeLandscape = 148.dp
private val HeroMaxSizeLandscape = 320.dp

// Under the hero's covers: the one in front's name and what it is, and the way to all of them.
private val HeroCaptionHeight = 64.dp
private val HeroCaptionHeightLandscape = 52.dp

// The section's name over the hero: as tall for one line as for two.
private val HeroTitleHeight = 64.dp

/**
 * Over the hero, as the old home had it: the service in small capitals with its mark, and the
 * section's name large in the middle — in a box as tall for one line as for two, for every
 * service's hero to stand at the same height. Sideways ([compact]) the service's name already
 * stands in the right pane, so only a crisp single-line section title sits above the huge hero.
 */
@Composable
private fun HeroTitle(
    service: HomeService,
    title: String,
    live: Boolean,
    waveSources: List<WaveSource> = emptyList(),
    compact: Boolean = false
) {
    if (compact) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = ShelfEdge, top = 4.dp, end = ShelfEdge)
                .height(34.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (live) Box(modifier = Modifier.size(10.dp).background(Color(0xFFFF3B30), CircleShape))
                if (waveSources.size > 1) {
                    waveSources.forEach { source ->
                        Icon(
                            imageVector = waveSourceMark(source),
                            contentDescription = null,
                            tint = PanelColors.accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                val long = title.length > 16
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = if (long) 20.sp else 24.sp,
                        lineHeight = 28.sp
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ShelfEdge, top = 20.dp, end = ShelfEdge),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (waveSources.size > 1) {
                waveSources.forEach { source ->
                    Icon(
                        imageVector = waveSourceMark(source),
                        contentDescription = null,
                        tint = PanelColors.accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Kicker(text = tr("Мультиволна"))
            } else if (waveSources.size == 1) {
                val only = waveSources.first()
                Icon(
                    imageVector = waveSourceMark(only),
                    contentDescription = null,
                    tint = PanelColors.accent,
                    modifier = Modifier.size(16.dp)
                )
                Kicker(text = waveSourceTitle(only))
            } else {
                service.icon?.let { icon ->
                    Icon(imageVector = icon(), contentDescription = null, tint = PanelColors.accent, modifier = Modifier.size(16.dp))
                }
                Kicker(text = service.title)
            }
        }
        Box(
            modifier = Modifier.padding(top = 6.dp).height(HeroTitleHeight),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // On air now, as YouTube's broadcasts are: the red of the player's «В эфире».
                if (live) Box(modifier = Modifier.size(12.dp).background(Color(0xFFFF3B30), CircleShape))
                // A long name ("Послушать ещё раз") a step smaller, to keep to a line where it can.
                val long = title.length > 12
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = if (long) 26.sp else 34.sp,
                        lineHeight = if (long) 32.sp else 40.sp
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// What «Моя форма» needs under its shape: two frosted-glass rows (Mood & Familiarity) in Yandex Wave mode,
// or one frosted-glass source ribbon in Multi-Wave mode.
private val WaveChoicesHeight = 160.dp

/** «Моя форма» as a shelf among the others: its name, mode/sources, and the shape. */
@Composable
private fun WaveShelfRow(wave: HomeWave, isPlaying: Boolean) {
    val shelfTop = if (isLandscape()) ShelfTopLandscape else ShelfTop
    Column(modifier = Modifier.padding(top = shelfTop, bottom = ShelfBottom)) {
        ShelfHeader(
            title = tr("Моя форма"),
            count = null,
            action = null
        )
        if (wave.multiMode && wave.selectedSources.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                wave.selectedSources.forEach { source ->
                    Icon(
                        imageVector = waveSourceMark(source),
                        contentDescription = null,
                        tint = PanelColors.accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Kicker(
                    text = if (wave.selectedSources.size > 1) tr("Мультиволна") else waveSourceTitle(wave.selectedSources.first())
                )
            }
        }
        MyWaveShelf(
            waveOn = wave.on,
            isPlaying = isPlaying,
            starting = wave.starting,
            multiMode = wave.multiMode,
            picks = wave.picks,
            availableSources = wave.availableSources,
            selectedSources = wave.selectedSources,
            onToggle = wave.onToggle,
            onPick = wave.onPick,
            onReset = wave.onReset,
            onToggleSource = wave.onToggleSource,
            onSelectAllSources = wave.onSelectAllSources,
            size = LocalShelfMetrics.current.wave
        )
    }
}

/** «Моя форма» as Yandex Music's hero: the shape as large as every service's hero, [size]. */
@Composable
private fun WaveHero(wave: HomeWave, isPlaying: Boolean, size: Dp) {
    MyWaveShelf(
        waveOn = wave.on,
        isPlaying = isPlaying,
        starting = wave.starting,
        multiMode = wave.multiMode,
        picks = wave.picks,
        availableSources = wave.availableSources,
        selectedSources = wave.selectedSources,
        onToggle = wave.onToggle,
        onPick = wave.onPick,
        onReset = wave.onReset,
        onToggleSource = wave.onToggleSource,
        onSelectAllSources = wave.onSelectAllSources,
        size = size
    )
}

/**
 * «Моя форма» sideways: pure minimalism — only the huge spinning shape centered on the left feed
 * with magnetic snap to the shelves. Tap toggles playback; long-press opens the frosted-glass
 * tuning overlay (mood/familiarity or Multi-Wave sources), just like early YouCloud.
 */
@Composable
private fun WaveHeroLandscape(
    wave: HomeWave,
    isPlaying: Boolean,
    size: Dp,
    onLongPress: () -> Unit
) {
    val playing = wave.on && isPlaying
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val mood = if (!wave.multiMode) WaveTuning.moods.firstOrNull { it.seed == wave.picks[WaveTuning.MOOD] } else null
    val (lobes, depth) = if (wave.multiMode) {
        waveShapeForSources(wave.selectedSources)
    } else {
        (mood?.lobes ?: 8) to (mood?.depth ?: 0.07f)
    }
    val latestOnToggle by rememberUpdatedState(wave.onToggle)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShelfEdge),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { latestOnToggle() },
                        onLongPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnLongPress()
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            WaveShape(
                lobes = lobes,
                depth = depth,
                light = androidx.compose.ui.graphics.lerp(colors.primary, Color.White, 0.3f),
                color = colors.primary,
                playing = playing,
                modifier = Modifier.fillMaxSize()
            )
            val corner by animateFloatAsState(
                targetValue = if (playing) 30f else 50f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
                label = "wavePlayCornerLandscape"
            )
            Surface(
                shape = RoundedCornerShape(percent = corner.roundToInt().coerceIn(0, 50)),
                color = colors.onPrimary,
                contentColor = colors.primary,
                modifier = Modifier
                    .size(size * 0.36f)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { latestOnToggle() },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestOnLongPress()
                            }
                        )
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (wave.starting) {
                        AppLoadingIndicator(
                            modifier = Modifier.size(size * 0.22f),
                            color = colors.primary
                        )
                    } else {
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) tr("Пауза") else tr("Слушать"),
                            modifier = Modifier.size(size * 0.19f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Centered frosted-glass tuning popup opened by long-pressing «Моя форма» in landscape mode.
 * Supports both Yandex Wave (mood + familiarity) and Multi-Wave v2 (source selector).
 */
@Composable
private fun BoxScope.LandscapeWaveTuningOverlay(
    visible: Boolean,
    wave: HomeWave,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val covered = LocalCovered.current
    val hidden by remember(covered) { derivedStateOf(covered) }
    BackHandler(enabled = visible && !hidden) { onDismiss() }
    val scrim by animateFloatAsState(if (visible) 1f else 0f, tween(180), label = "waveTuningScrim")
    if (!visible && scrim == 0f) return
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawBehind { drawRect(Color.Black, alpha = 0.42f * scrim) }
            .then(
                if (visible) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                } else {
                    Modifier
                }
            )
    )
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.72f, stiffness = 520f), initialScale = 0.88f),
        exit = fadeOut(tween(120)) + scaleOut(tween(140), targetScale = 0.94f),
        modifier = Modifier.align(Alignment.Center)
    ) {
        val shape = RoundedCornerShape(32.dp)
        val container = MaterialTheme.colorScheme.surfaceContainerHigh
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .glassOr(shape, container, glassAlpha = 0.78f)
                .background(glassFill(container), shape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (wave.multiMode) tr("Мультиволна") else tr("Настроить волну"),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDismiss()
                    },
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                    color = PanelColors.content.copy(alpha = 0.12f),
                    contentColor = PanelColors.content
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("Закрыть"),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (wave.multiMode) {
                WaveSourceSelector(
                    available = wave.availableSources,
                    selected = wave.selectedSources,
                    onToggle = { source ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        wave.onToggleSource(source)
                    },
                    onSelectAll = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        wave.onSelectAllSources()
                    }
                )
            } else {
                WaveChoices(
                    picks = wave.picks,
                    onPick = { key, seed ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        wave.onPick(key, seed)
                    },
                    onReset = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        wave.onReset()
                    }
                )
            }
        }
    }
}

/**
 * A service's first shelf as its hero: its covers on the stage, [size] each, the one in front's
 * name under them and the way to all of them beside it — or what stands in for them.
 */
@Composable
private fun StageHero(shelf: HomeShelf, size: Dp, onOpen: () -> Unit, landscape: Boolean = false) {
    val captionHeight = if (landscape) HeroCaptionHeightLandscape else HeroCaptionHeight
    when {
        shelf.note != null -> Box(
            modifier = Modifier.fillMaxWidth().height(size + captionHeight),
            contentAlignment = Alignment.Center
        ) { ShelfNoteView(shelf.note) }
        shelf.items.isEmpty() -> Box(
            modifier = Modifier.fillMaxWidth().height(size + captionHeight),
            contentAlignment = Alignment.Center
        ) {
            AppLoadingIndicator(modifier = Modifier.size(80.dp))
            // Loading on and on: the way to try again, under the spinner.
            val retry = shelf.onRetry
            if (retry != null) {
                var slow by remember { mutableStateOf(false) }
                var tries by remember { mutableIntStateOf(0) }
                LaunchedEffect(tries) {
                    kotlinx.coroutines.delay(SlowLoadMs)
                    slow = true
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = slow,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = androidx.compose.animation.fadeIn(tween(300)),
                    exit = androidx.compose.animation.fadeOut(tween(150))
                ) {
                    TroubleNote(
                        text = tr("Загрузка затянулась."),
                        modifier = Modifier.padding(horizontal = ShelfEdge),
                        icon = Icons.Rounded.HourglassTop,
                        onAction = {
                            slow = false
                            tries++
                            retry()
                        }
                    )
                }
            }
        }
        // A carousel of its own for each shelf: another one picked for the hero is another pager,
        // not the last one's pages counted over the new one's covers.
        else -> androidx.compose.runtime.key(shelf.key) {
            HomeHeroCarousel(
                items = shelf.items,
                cover = size,
                hero = true,
                compactCaption = landscape,
                action = if (shelf.openable) {
                    { ShelfAllButton(title = shelf.title, count = shelf.count, onClick = onOpen) }
                } else {
                    null
                }
            )
        }
    }
}

/**
 * The feed's magnet. The hero's page and the shelves are two places to rest, and between them the
 * feed never stops: let go between them it goes to the nearer, or to the one it was flung toward.
 * Among the shelves it flings as any list does. A fling up that began down among them stops at
 * their top, under the bar — a hard swipe from the bottom threw the feed all the way back to the
 * hero; from their top, the next swipe up goes on to it. Landing is a light tick under the finger.
 *
 * The last of the way, onto the hero or the shelves' top, isn't scrolled (see [glide]).
 */
private class HeroMagnet(
    private val listState: androidx.compose.foundation.lazy.LazyListState,
    private val decay: androidx.compose.animation.core.DecayAnimationSpec<Float>,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val shelvesAt: () -> Float,
    private val heroHeightPx: () -> Int,
    // How far into the hero's page the feed was as the finger came down; past it, MAX_VALUE.
    private val downAt: () -> Float,
    // Down this little from the shelves' top still counts as at it.
    private val topSlop: Float,
    private val minFling: Float,
    // This near its place the feed has landed, to the eye: the tick is felt then.
    private val landed: Float,
    private val onLanded: () -> Unit
) : androidx.compose.foundation.gestures.FlingBehavior {
    // How far into the hero's page the feed is; null once well past the hero.
    private fun position(): Float? = when (listState.firstVisibleItemIndex) {
        0 -> listState.firstVisibleItemScrollOffset.toFloat()
        1 -> heroHeightPx().takeIf { it > 0 }?.let { (it + listState.firstVisibleItemScrollOffset).toFloat() }
        else -> null
    }

    // The feed on its way to its place (see glide), while it is.
    private var gliding: kotlinx.coroutines.Job? = null

    override suspend fun androidx.compose.foundation.gestures.ScrollScope.performFling(initialVelocity: Float): Float {
        val start = position()
        val fromShelves = downAt() > shelvesAt() + topSlop
        if (start == null || start >= shelvesAt()) {
            var velocity = initialVelocity
            if (kotlin.math.abs(velocity) > 1f) {
                var last = 0f
                androidx.compose.animation.core.AnimationState(initialValue = 0f, initialVelocity = velocity).animateDecay(decay) {
                    val delta = value - last
                    val unused = delta - scrollBy(delta)
                    last = value
                    velocity = this.velocity
                    val at = position()
                    if (kotlin.math.abs(unused) > 0.5f || (this.velocity < 0f && at != null && at < shelvesAt())) cancelAnimation()
                }
            }
            val at = position() ?: return velocity
            if (at >= shelvesAt()) return velocity
            // Up from among the shelves: they stop at their top. Up from their top: on to the hero.
            if (fromShelves) glide(at, shelvesAt(), 0f) else glide(at, 0f, velocity)
            return 0f
        }
        // The end of a short feed is as far as the shelves can come.
        val shelves = if (listState.canScrollForward) shelvesAt() else minOf(start, shelvesAt())
        val target = when {
            // Dragged up from among the shelves into the hero's page: the nearer, whatever the speed.
            fromShelves -> if (start > shelves / 2f) shelves else 0f
            initialVelocity > minFling -> shelves
            initialVelocity < -minFling -> 0f
            start > shelves / 2f -> shelves
            else -> 0f
        }
        glide(start, target, initialVelocity)
        return 0f
    }

    /**
     * The feed from [from] onto [to], its place set frame by frame rather than scrolled, the fling
     * over at once. A scroll in progress takes every touch on the feed straight away, whichever way
     * it goes — to catch a fling — and a swipe sideways to another service while the feed settled
     * moved the feed instead. Set this way the feed counts as still: a swipe sideways goes to the
     * services, and one up or down takes the feed, the settle giving way to it.
     */
    private fun glide(from: Float, to: Float, velocity: Float) {
        gliding?.cancel()
        if (kotlin.math.abs(to - from) < 1f) return
        gliding = scope.launch {
            // Felt as the feed comes to its place, not once the spring has died away under a
            // pixel: that came a good while after the feed looked still.
            var ticked = false
            androidx.compose.animation.core.animate(
                initialValue = from,
                targetValue = to,
                initialVelocity = velocity,
                // Onto the hero without bouncing off the top; onto the shelves with a little give.
                animationSpec = spring(dampingRatio = if (to == 0f) 1f else 0.82f, stiffness = 420f)
            ) { value, _ ->
                // A finger has the feed, or something else scrolls it: the settle gives way.
                if (listState.isScrollInProgress) throw kotlinx.coroutines.CancellationException("The feed is scrolled")
                val heroH = heroHeightPx()
                val clamped = if (heroH > 0) value.roundToInt().coerceIn(0, (heroH - 1).coerceAtLeast(0)) else value.roundToInt().coerceAtLeast(0)
                listState.requestScrollToItem(0, clamped)
                if (!ticked && kotlin.math.abs(to - value) < landed) {
                    ticked = true
                    onLanded()
                }
            }
            if (!ticked) onLanded()
        }
    }
}

@Composable
private fun rememberHeroMagnet(
    listState: androidx.compose.foundation.lazy.LazyListState,
    shelvesAt: () -> Float,
    heroHeightPx: () -> Int,
    downAt: () -> Float
): androidx.compose.foundation.gestures.FlingBehavior {
    val decay = androidx.compose.animation.rememberSplineBasedDecay<Float>()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val minFling = with(density) { HeroMagnetFling.toPx() }
    val topSlop = with(density) { 24.dp.toPx() }
    val landed = with(density) { 8.dp.toPx() }
    val currentShelvesAt by rememberUpdatedState(shelvesAt)
    val currentHeroHeightPx by rememberUpdatedState(heroHeightPx)
    val currentDownAt by rememberUpdatedState(downAt)
    val scope = rememberCoroutineScope()
    return remember(listState, decay, scope, minFling, topSlop, landed, haptic) {
        HeroMagnet(listState, decay, scope, { currentShelvesAt() }, { currentHeroHeightPx() }, { currentDownAt() }, topSlop, minFling, landed) {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }
}

/**
 * The service over its feed, as the bar over the shelves names it upright: its name, and its own
 * line under it. Its mark in a cookie beside it went: the toolbar under the thumb shows it already.
 */
@Composable
private fun FeedHeader(service: HomeService, line: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ShelfEdge, top = 8.dp, end = ShelfEdge)
            .semantics(mergeDescendants = true) {}
    ) {
        Text(
            text = service.title,
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 34.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = line,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/**
 * A shelf's name and, when there is more than it shows, the way to all of it: the name itself, and
 * how many it holds with an arrow at the end of the line. A shelf of pages has its dots before it
 * ([pages]).
 */
@Composable
private fun ShelfHeader(
    title: String,
    count: Int?,
    live: Boolean = false,
    onOpen: (() -> Unit)? = null,
    position: ShelfPosition? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(start = ShelfEdge, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(if (onOpen != null) Modifier.clickable(onClickLabel = tr("Весь раздел"), onClick = onOpen) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // On air now, as YouTube's broadcasts are: the red of the player's «В эфире».
            if (live) Box(modifier = Modifier.size(10.dp).background(Color(0xFFFF3B30), CircleShape))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        if (position != null) ShelfDots(position)
        action?.invoke()
        if (onOpen != null) ShelfAllButton(title = title, count = count, onClick = onOpen)
    }
}

/**
 * "50 ›": a shelf whole, a tap away, with how many it holds — in the accent, with nothing around it.
 * A pill of glass with "Все · 50" stood at the end of every shelf, one more thing alike on each.
 */
@Composable
private fun ShelfAllButton(title: String, count: Int?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = tr("Весь раздел «%s»", title) }
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = if (count != null && count > 0) count.toString() else tr("Все"),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = PanelColors.accent,
            maxLines = 1
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = PanelColors.accent,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * Where a shelf's row is: how many stops it has — pages, columns, frames — and which is in view,
 * worked out as it scrolls but changing only as another stop comes in.
 */
@androidx.compose.runtime.Stable
private class ShelfPosition(val count: Int, val current: androidx.compose.runtime.State<Int>)

@Composable
private fun rememberShelfPosition(state: androidx.compose.foundation.pager.PagerState): ShelfPosition =
    remember(state) {
        // Its last page can't come to the start of the row: at the end of the row, the last is shown.
        ShelfPosition(state.pageCount, derivedStateOf { if (!state.canScrollForward) state.pageCount - 1 else state.currentPage })
    }

@Composable
private fun rememberShelfPosition(state: androidx.compose.foundation.lazy.LazyListState, count: Int): ShelfPosition =
    remember(state, count) {
        ShelfPosition(count, derivedStateOf { if (!state.canScrollForward) count - 1 else state.firstVisibleItemIndex })
    }

@Composable
private fun rememberShelfPosition(state: androidx.compose.foundation.lazy.grid.LazyGridState, items: Int, rows: Int): ShelfPosition {
    val columns = (items + rows - 1) / rows
    return remember(state, columns, rows) {
        ShelfPosition(columns, derivedStateOf { if (!state.canScrollForward) columns - 1 else state.firstVisibleItemIndex / rows })
    }
}

/**
 * Where a shelf is, by its name: a dot a stop, the one in view long. Five at most show: past that
 * they are a window going along with the row, its end dots smaller while there is more beyond them.
 */
@Composable
private fun ShelfDots(position: ShelfPosition) {
    val count = position.count
    if (count < 2) return
    val current = position.current.value.coerceIn(0, count - 1)
    val shown = minOf(count, MaxShelfDots)
    val start = (current - shown / 2).coerceIn(0, count - shown)
    Row(
        modifier = Modifier.padding(end = 4.dp).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (index in start until start + shown) {
            androidx.compose.runtime.key(index) {
                val on = index == current
                val more = (index == start && start > 0) || (index == start + shown - 1 && start + shown < count)
                val width by animateDpAsState(
                    targetValue = when {
                        on -> 18.dp
                        more -> 4.dp
                        else -> 6.dp
                    },
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    label = "shelfDot"
                )
                Box(
                    modifier = Modifier
                        .size(width = width, height = if (more && !on) 4.dp else 6.dp)
                        .background(if (on) PanelColors.accent else PanelColors.content.copy(alpha = 0.25f), CircleShape)
                )
            }
        }
    }
}

/** A shelf: its header, then its items as its kind lays them out, or what stands in for them. */
@Composable
private fun ShelfView(shelf: HomeShelf, onOpen: () -> Unit) {
    val metrics = LocalShelfMetrics.current
    val shelfTop = if (isLandscape()) ShelfTopLandscape else ShelfTop
    // Collections as pages of two (see ShelfBlocks); the stage's too, where it isn't the hero.
    val blocks = shelf.kind == ShelfKind.Stage || shelf.kind == ShelfKind.Squares || shelf.kind == ShelfKind.Circles
    // The genres' charts as pages of four (see ShelfGenrePages).
    val genres = shelf.kind == ShelfKind.Genres
    // 16:9 broadcasts as one card per page (see ShelfLivePages) so free-swipe-off always steps 1 -> 2 -> 3.
    val live = shelf.kind == ShelfKind.Live
    val shown = shelf.note == null && shelf.items.isNotEmpty()
    val pages = when {
        !shown -> null
        blocks -> rememberPagerState { (shelf.items.size + 1) / 2 }
        genres -> rememberPagerState { (shelf.items.size + 3) / 4 }
        live -> rememberPagerState { shelf.items.size }
        else -> null
    }
    // Every row's place by its name, whatever it is a row of: pages, columns of songs or genres,
    // frames of broadcasts.
    val rowState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val position = when {
        !shown -> null
        pages != null -> rememberShelfPosition(pages)
        shelf.kind == ShelfKind.Tracks -> rememberShelfPosition(gridState, shelf.items.size, rows = 3)
        else -> rememberShelfPosition(rowState, shelf.items.size)
    }
    Column(modifier = Modifier.fillMaxWidth().padding(top = shelfTop, bottom = ShelfBottom)) {
        ShelfHeader(
            title = shelf.title,
            count = shelf.count.takeIf { shelf.note == null },
            live = shelf.live,
            onOpen = if (shelf.openable) onOpen else null,
            position = position
        )
        when {
            shelf.note != null -> ShelfNoteView(shelf.note)
            shelf.items.isEmpty() -> ShelfLoading(shelf.kind)
            pages != null && live -> ShelfLivePages(shelf.items, pages)
            pages != null && genres -> ShelfGenrePages(shelf.items, pages)
            pages != null -> ShelfBlocks(shelf.items, pages, round = shelf.kind == ShelfKind.Circles)
            else -> when (shelf.kind) {
                ShelfKind.Stage, ShelfKind.Squares -> ShelfRow(shelf.items, rowState) { ShelfSquare(it) }
                ShelfKind.Circles -> ShelfRow(shelf.items, rowState) { ShelfCircle(it) }
                ShelfKind.Live -> ShelfRow(shelf.items, rowState) { ShelfLive(it) }
                ShelfKind.Tracks -> ShelfGrid(shelf.items, gridState, rows = 3, rowHeight = ShelfTrackHeight, gap = 2.dp, column = metrics.trackRow) { ShelfTrack(it, Modifier.width(metrics.trackRow)) }
                ShelfKind.Genres -> ShelfGrid(shelf.items, gridState, rows = 2, rowHeight = metrics.genreHeight, gap = ShelfGap) { ShelfGenre(it, Modifier.width(metrics.genreWidth)) }
            }
        }
    }
}

/**
 * 16:9 broadcasts as one card per page going sideways (same deliberate pager physics as
 * [ShelfBlocks] and [ShelfGenrePages]): with free swipe off, each swipe advances cleanly by
 * exactly one broadcast (1 -> 2 -> 3) and aligns it at [ShelfEdge], never splitting 50/50 or
 * jumping straight to the third stream.
 */
@Composable
private fun ShelfLivePages(items: List<HeroItem>, state: androidx.compose.foundation.pager.PagerState) {
    val metrics = LocalShelfMetrics.current
    HorizontalPager(
        state = state,
        pageSize = androidx.compose.foundation.pager.PageSize.Fixed(metrics.live),
        contentPadding = PaddingValues(start = ShelfEdge, end = metrics.liveEnd),
        pageSpacing = ShelfGap,
        key = { items.getOrNull(it)?.key ?: it },
        flingBehavior = rememberDeliberateFling(
            androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                state = state,
                pagerSnapDistance = androidx.compose.foundation.pager.PagerSnapDistance.atMost(ShelfSwipe.pages)
            ),
            state
        ),
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp)
            .nestedScroll(rememberSidewaysEdge())
    ) { page ->
        items.getOrNull(page)?.let { ShelfLive(it, fill = true) }
    }
}

/** A shelf's items in a sideways row; dragged on past its end, the services move (see SidewaysEdge). */
@Composable
private fun ShelfRow(
    items: List<HeroItem>,
    state: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    item: @Composable (HeroItem) -> Unit
) {
    LazyRow(
        state = state,
        modifier = Modifier
            .fillMaxWidth()
            .nestedScroll(rememberSidewaysEdge()),
        contentPadding = PaddingValues(start = ShelfEdge, top = 8.dp, end = ShelfEdge, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(ShelfGap),
        flingBehavior = rememberDeliberateSnapFling(state)
    ) {
        items(items, key = { it.key }, contentType = { "item" }) { item(it) }
    }
}

/**
 * Collections as pages of two going sideways: each a large cover with its name beside it, as a row
 * of songs has its own, and a tap opens it. A swipe brings the next two in, their covers looking in
 * at the edge meanwhile; a hard one no further. Every card is as tall as its cover, so a
 * name in one line or in two moves nothing under it — in a row of covers the shelf grew as a
 * two-line name scrolled in, and the shelves under it jumped.
 */
@Composable
private fun ShelfBlocks(items: List<HeroItem>, state: androidx.compose.foundation.pager.PagerState, round: Boolean) {
    val metrics = LocalShelfMetrics.current
    HorizontalPager(
        state = state,
        pageSize = androidx.compose.foundation.pager.PageSize.Fixed(metrics.blockPage),
        contentPadding = PaddingValues(start = ShelfEdge, end = metrics.blockEnd),
        pageSpacing = ShelfGap,
        // The count and the list can change apart (a row refreshed): a page past the end has no
        // cover's key to give, only its place.
        key = { items.getOrNull(it * 2)?.key ?: it },
        flingBehavior = rememberDeliberateFling(
            androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                state = state,
                pagerSnapDistance = androidx.compose.foundation.pager.PagerSnapDistance.atMost(ShelfSwipe.pages)
            ),
            state
        ),
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp)
            // A shelf of one is a page of one: no room kept for a second.
            .height(if (items.size > 1) metrics.blockCover * 2 + BlockGap else metrics.blockCover)
            .nestedScroll(rememberSidewaysEdge())
    ) { page ->
        Column(verticalArrangement = Arrangement.spacedBy(BlockGap)) {
            items.getOrNull(page * 2)?.let { ShelfBlock(it, round) }
            items.getOrNull(page * 2 + 1)?.let { ShelfBlock(it, round) }
        }
    }
}

/**
 * The genres' charts as pages of four, two over two, going sideways as the collections' pages do
 * (see ShelfBlocks): the same swipes turn them and the next page's tiles look in at the edge. A row
 * of tiles scrolling freely, they were the one shelf a swipe didn't turn by pages.
 */
@Composable
private fun ShelfGenrePages(items: List<HeroItem>, state: androidx.compose.foundation.pager.PagerState) {
    val metrics = LocalShelfMetrics.current
    val tile = (metrics.blockPage - ShelfGap) / 2
    HorizontalPager(
        state = state,
        pageSize = androidx.compose.foundation.pager.PageSize.Fixed(metrics.blockPage),
        contentPadding = PaddingValues(start = ShelfEdge, end = metrics.blockEnd),
        pageSpacing = ShelfGap,
        key = { items.getOrNull(it * 4)?.key ?: it },
        flingBehavior = rememberDeliberateFling(
            androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                state = state,
                pagerSnapDistance = androidx.compose.foundation.pager.PagerSnapDistance.atMost(ShelfSwipe.pages)
            ),
            state
        ),
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp)
            // Two or fewer: one line of them, no room kept for a second.
            .height(if (items.size > 2) metrics.genreHeight * 2 + ShelfGap else metrics.genreHeight)
            .nestedScroll(rememberSidewaysEdge())
    ) { page ->
        Column(verticalArrangement = Arrangement.spacedBy(ShelfGap)) {
            for (line in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(ShelfGap)) {
                    for (place in 0 until 2) {
                        items.getOrNull(page * 4 + line * 2 + place)?.let { ShelfGenre(it, Modifier.width(tile)) }
                    }
                }
            }
        }
    }
}


/** A collection as a card of a page: the cover, and its name and what it is beside it. */
@Composable
private fun ShelfBlock(item: HeroItem, round: Boolean) {
    val haptic = LocalHapticFeedback.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val interaction = remember { MutableInteractionSource() }
    val cover = LocalShelfMetrics.current.blockCover
    val playing = item.isPlaying || LocalNowPlaying.current.lights(item.source, item.trackId)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(cover)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    item.onClick()
                },
                onLongClick = item.track?.let { t ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        openTrackMenu(t, TrackMenuExtra())
                    }
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ShelfCover(
            item = item,
            size = cover,
            modifier = Modifier
                .size(cover)
                .pressMorph(interaction, corner = if (round) cover * 0.32f else 26.dp, pressedCorner = cover / 2)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            MarkedTitle(
                title = item.title,
                downloaded = item.trackId != null && item.trackId in LocalDownloadedIds.current,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
                color = if (playing) PanelColors.accent else MaterialTheme.colorScheme.onSurface
            )
            if (!item.subtitle.isNullOrBlank()) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** A shelf's items in [rows] going sideways, column by column: songs three to a column, genres two. */
@Composable
private fun ShelfGrid(
    items: List<HeroItem>,
    state: androidx.compose.foundation.lazy.grid.LazyGridState,
    rows: Int,
    rowHeight: Dp,
    gap: Dp,
    // Columns most of the screen wide (songs): each comes to rest at the start, the last one too —
    // left at the end of the row, a sliver of the one before stood cut off at the edge.
    column: Dp? = null,
    item: @Composable (HeroItem) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val end = if (column != null) (maxWidth - ShelfEdge - column).coerceAtLeast(ShelfEdge) else ShelfEdge
        androidx.compose.foundation.lazy.grid.LazyHorizontalGrid(
            rows = GridCells.Fixed(rows),
            state = state,
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight * rows + gap * (rows - 1) + 12.dp)
                .nestedScroll(rememberSidewaysEdge()),
            contentPadding = PaddingValues(start = ShelfEdge, top = 8.dp, end = end, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(ShelfGap),
            verticalArrangement = Arrangement.spacedBy(gap),
            // A light brush doesn't move a column of songs, a hard swipe a few on (see DeliberateFling).
            flingBehavior = rememberDeliberateSnapFling(state)
        ) {
            items(items.size, key = { items[it].key }, contentType = { "item" }) { index -> item(items[index]) }
        }
    }
}

/**
 * Pressed, a cover rounds off toward [pressedCorner] and gives a little, as Expressive's buttons do.
 * Read as it is drawn: a press moves the picture, it composes nothing.
 */
@Composable
private fun Modifier.pressMorph(interaction: MutableInteractionSource, corner: Dp, pressedCorner: Dp): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val shapeCorner = animateDpAsState(
        targetValue = if (pressed) pressedCorner else corner,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "pressCorner"
    )
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "pressScale"
    )
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        shape = RoundedCornerShape(shapeCorner.value)
        clip = true
    }
}

/** An item's cover at [size]: its picture asked for at that size, its folder's covers, or its mark. */
@Composable
private fun ShelfCover(item: HeroItem, size: Dp, modifier: Modifier = Modifier, badge: Boolean = true) {
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        val icon = item.icon
        when {
            item.collage.isNotEmpty() -> CoverCollage(urls = item.collage, cellSize = size / 2)
            !item.artworkUrl.isNullOrBlank() -> AsyncImage(
                model = artworkUrlForSize(item.artworkUrl, size) ?: item.artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            icon != null -> IconCover(icon = icon, iconSize = size * 0.38f)
        }
        if (badge && (item.isPlaying || LocalNowPlaying.current.lights(item.source, item.trackId))) {
            NowPlayingBadge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .graphicsLayer {
                        scaleX = 0.8f
                        scaleY = 0.8f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
                    }
            )
        }
        if (item.isLoading) AppContainedLoadingIndicator(modifier = Modifier.size(size * 0.4f))
    }
}

/** An item's name and the line under it, as every tile of a row has them. */
@Composable
private fun TileCaption(item: HeroItem, center: Boolean = false) {
    Column(horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
        MarkedTitle(
            title = item.title,
            downloaded = item.trackId != null && item.trackId in LocalDownloadedIds.current,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            textAlign = if (center) TextAlign.Center else TextAlign.Start
        )
        if (!item.subtitle.isNullOrBlank()) {
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (center) TextAlign.Center else TextAlign.Start
            )
        }
    }
}

/** A collection: a square cover, its name in up to two lines, and a line under it. */
@Composable
private fun ShelfSquare(item: HeroItem, modifier: Modifier = Modifier, fill: Boolean = false) {
    val haptic = LocalHapticFeedback.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val interaction = remember { MutableInteractionSource() }
    val size = LocalShelfMetrics.current.square
    Column(
        modifier = modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier.width(size))
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    item.onClick()
                },
                onLongClick = item.track?.let { t ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        openTrackMenu(t, TrackMenuExtra())
                    }
                }
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ShelfCover(
            item = item,
            size = size,
            modifier = Modifier
                .then(if (fill) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.size(size))
                .pressMorph(interaction, corner = 24.dp, pressedCorner = size / 2)
        )
        TileCaption(item)
    }
}

/**
 * A station: rounder than a collection, its name under it in the middle. Not a circle: SoundCloud
 * draws a station's cover as a square with its name in a corner, and a circle cut it off. Pressed,
 * it does round off whole.
 */
@Composable
private fun ShelfCircle(item: HeroItem, modifier: Modifier = Modifier, fill: Boolean = false) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val size = LocalShelfMetrics.current.circle
    Column(
        modifier = modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier.width(size))
            .clickable(interactionSource = interaction, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                item.onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ShelfCover(
            item = item,
            size = size,
            modifier = Modifier
                .then(if (fill) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.size(size))
                .pressMorph(interaction, corner = size * 0.32f, pressedCorner = size / 2)
        )
        TileCaption(item.copy(subtitle = null), center = true)
    }
}

/** A broadcast: its frame, as wide as video is, marked on air, and what it is under it. */
@Composable
private fun ShelfLive(item: HeroItem, modifier: Modifier = Modifier, fill: Boolean = false) {
    val haptic = LocalHapticFeedback.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val interaction = remember { MutableInteractionSource() }
    val width = LocalShelfMetrics.current.live
    Column(
        modifier = modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier.width(width))
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    item.onClick()
                },
                onLongClick = item.track?.let { t ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        openTrackMenu(t, TrackMenuExtra())
                    }
                }
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .pressMorph(interaction, corner = 24.dp, pressedCorner = 48.dp)
        ) {
            ShelfCover(item = item, size = width, modifier = Modifier.fillMaxSize())
            Text(
                text = tr("В эфире"),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .background(Color(0xFFFF3B30), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        TileCaption(item)
    }
}

/** A song: a small cover, its name and its artist, played at once when tapped; lit while it plays. */
@Composable
private fun ShelfTrack(item: HeroItem, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val interaction = remember { MutableInteractionSource() }
    val playing = item.isPlaying || LocalNowPlaying.current.lights(item.source, item.trackId)
    Row(
        modifier = modifier
            .height(ShelfTrackHeight)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    item.onClick()
                },
                onLongClick = item.track?.let { t ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        openTrackMenu(t, TrackMenuExtra())
                    }
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ShelfCover(
            item = item,
            size = ShelfTrackCover,
            badge = false,
            modifier = Modifier
                .size(ShelfTrackCover)
                .pressMorph(interaction, corner = 14.dp, pressedCorner = ShelfTrackCover / 2)
        )
        Column(modifier = Modifier.weight(1f)) {
            TrackRowTitle(
                title = item.title,
                downloaded = item.trackId != null && item.trackId in LocalDownloadedIds.current,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (playing) PanelColors.accent else MaterialTheme.colorScheme.onSurface
            )
            if (!item.subtitle.isNullOrBlank()) {
                Text(text = item.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (playing) {
            NowPlayingBadge(
                modifier = Modifier.graphicsLayer {
                    scaleX = 0.8f
                    scaleY = 0.8f
                }
            )
        }
    }
}

/** A genre's chart: a tile with its name over its cover. */
@Composable
private fun ShelfGenre(item: HeroItem, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val metrics = LocalShelfMetrics.current
    Box(
        modifier = modifier
            .height(metrics.genreHeight)
            .pressMorph(interaction, corner = 24.dp, pressedCorner = 42.dp)
            .clickable(interactionSource = interaction, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                item.onClick()
            }
    ) {
        ShelfCover(item = item, size = metrics.genreWidth, modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.12f))))
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(text = item.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!item.subtitle.isNullOrBlank()) {
                Text(text = item.subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f), maxLines = 1)
            }
        }
    }
}

/** What stands in a shelf's place while it loads: still placeholders, nothing to redraw. */
@Composable
private fun ShelfLoading(kind: ShelfKind) {
    val metrics = LocalShelfMetrics.current
    if (kind == ShelfKind.Stage) {
        Box(
            modifier = Modifier.fillMaxWidth().height(metrics.stage + StageCaptionHeight + 8.dp),
            contentAlignment = Alignment.Center
        ) {
            AppLoadingIndicator(modifier = Modifier.size(80.dp))
        }
        return
    }
    val placeholder = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    if (kind == ShelfKind.Squares || kind == ShelfKind.Circles) {
        // As tall as the page of two it stands for: the shelves under it don't move when it comes.
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = ShelfEdge, top = 8.dp, end = ShelfEdge, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(BlockGap)
        ) {
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(metrics.blockCover).background(placeholder, RoundedCornerShape(26.dp)))
                    Box(modifier = Modifier.size(width = metrics.blockCover, height = 18.dp).background(placeholder, CircleShape))
                }
            }
        }
        return
    }
    if (kind == ShelfKind.Live) {
        Box(
            modifier = Modifier
                .padding(start = ShelfEdge, top = 8.dp, end = ShelfEdge, bottom = 4.dp)
                .width(metrics.live)
                .aspectRatio(16f / 9f)
                .background(placeholder, RoundedCornerShape(24.dp))
        )
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = ShelfEdge, top = 8.dp, end = ShelfEdge, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(ShelfGap)
    ) {
        repeat(3) {
            Box(modifier = Modifier.size(metrics.square).background(placeholder, RoundedCornerShape(24.dp)))
        }
    }
}

// How long a shelf loads before it offers to try again (see HomeShelf.onRetry).
private const val SlowLoadMs = 10_000L

/** A shelf's note: what is wrong, and the button that does something about it (see TroubleNote). */
@Composable
private fun ShelfNoteView(note: ShelfNote) {
    TroubleNote(
        text = note.text,
        modifier = Modifier.padding(start = ShelfEdge, top = 8.dp, end = ShelfEdge, bottom = 8.dp),
        icon = note.mark ?: troubleIcon(note.text),
        action = note.action,
        actionIcon = note.actionIcon,
        onAction = note.onAction.takeIf { note.action != null }
    )
}

/**
 * A shelf opened whole, over its feed: every item in it at once, as a grid of covers or a list of
 * songs. Like every page over home it has no back button: pulled down it closes, as do the system's
 * back and the service tapped again on the toolbar.
 */
@Composable
private fun ShelfPage(service: HomeService, shelf: HomeShelf, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val gridState = rememberLazyGridState()
    val collapsedPx = with(LocalDensity.current) { 56.dp.roundToPx() }
    val collapsed by remember(gridState) {
        derivedStateOf { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > collapsedPx }
    }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    SizedShelves(
        modifier = Modifier
            .fillMaxSize()
            // A touch on the page stops there: none reaches the feed under it.
            .pointerInput(Unit) { }
            .pullToClose(onClose)
            .pageGlass(MaterialTheme.colorScheme.background)
    ) {
        // As many to a line as fit at about a shelf's size.
        val columns = when (shelf.kind) {
            ShelfKind.Tracks, ShelfKind.Live -> 1
            ShelfKind.Genres -> 2
            else -> ((maxWidth - ShelfEdge * 2) / (LocalShelfMetrics.current.square * 0.85f)).toInt().coerceIn(2, 6)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = ShelfEdge, top = top + 16.dp, end = ShelfEdge, bottom = bottom + FeedBottomRoom),
            horizontalArrangement = Arrangement.spacedBy(ShelfGap),
            verticalArrangement = Arrangement.spacedBy(if (shelf.kind == ShelfKind.Tracks) 2.dp else 20.dp)
        ) {
            item(key = "head", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }, contentType = "head") {
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)) {
                    Text(
                        text = shelf.title,
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 27.sp, lineHeight = 33.sp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = service.title + " · " + if (shelf.kind == ShelfKind.Tracks) {
                            plural(shelf.count, tr("трек"), tr("трека"), tr("треков"))
                        } else {
                            plural(shelf.count, tr("подборка"), tr("подборки"), tr("подборок"))
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(shelf.items.size, key = { shelf.items[it].key }, contentType = { "item" }) { index ->
                val item = shelf.items[index]
                when (shelf.kind) {
                    ShelfKind.Tracks -> ShelfTrack(item, Modifier.fillMaxWidth())
                    ShelfKind.Circles -> ShelfCircle(item, fill = true)
                    ShelfKind.Live -> ShelfLive(item, fill = true)
                    ShelfKind.Genres -> ShelfGenre(item, Modifier.fillMaxWidth())
                    else -> ShelfSquare(item, fill = true)
                }
            }
        }
        CollapsingTopBar(title = shelf.title, collapsed = collapsed)
    }
}

// A sideways swipe on home moves to the next service once it is this long — or, a flick, this fast
// and at least this long.
private val SERVICE_SWIPE_DISTANCE = 40.dp
private val SERVICE_SWIPE_VELOCITY = 300.dp
private val SERVICE_SWIPE_MIN_FLICK = 12.dp

/**
 * Responsive height for [HomeToolbar] derived from its inner width (screen width minus 32 dp
 * margins, or [LandscapePaneWidth] minus 32 dp sideways). Solves the concentric 5-service equation
 * so Pixel 9 Pro XL (>= 448 dp) stays at the exact 64 dp reference while narrower phones (320–412
 * dp) and the 400 dp landscape pane keep the pill, Search and Menu buttons strictly equal-height
 * and every active service indicator a true circle instead of a squished vertical oval.
 */
internal fun homeToolbarHeightFor(availableWidth: Dp): Dp =
    ((availableWidth + 32.dp) / 7f).coerceIn(48.dp, 64.dp)

@Composable
@androidx.compose.runtime.ReadOnlyComposable
private fun homeToolbarHeight(): Dp {
    val containerWidth = if (isLandscape()) LandscapePaneWidth else LocalConfiguration.current.screenWidthDp.dp
    return homeToolbarHeightFor((containerWidth - 32.dp).coerceAtLeast(240.dp))
}

/**
 * Material 3 Expressive's floating toolbar: the services on the panel tone, each by its own mark,
 * the chosen one an accent pill, and search beside it as its own floating button. Marks only: the
 * title above the carousel already names what is shown.
 */
@Composable
private fun HomeToolbar(
    services: List<HomeService>,
    selected: HomeService,
    onSelect: (HomeService) -> Unit,
    onSearch: () -> Unit,
    menu: AccountMenuState,
    menuItems: List<AccountMenuItem>,
    modifier: Modifier = Modifier
) {
    // The rest of the bar steps back while the avatar's menu is open; touched, it shuts the menu.
    val rest by animateFloatAsState(if (menu.open) 0.4f else 1f, tween(220), label = "toolbarRest")
    val compact = services.size >= 4
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        val barHeight = homeToolbarHeightFor(availableWidth)
        val barGap = if (availableWidth >= 372.dp) 8.dp else 6.dp
        val pillWidth = (availableWidth - barHeight * 2 - barGap * 2).coerceAtLeast(120.dp)
        val pillPadH = when {
            !compact -> if (barHeight >= 60.dp) 8.dp else 6.dp
            availableWidth >= 396.dp -> 4.dp
            availableWidth >= 316.dp -> 5.dp
            else -> 4.dp
        }
        val itemGap = when {
            !compact -> 4.dp
            availableWidth >= 352.dp -> 2.dp
            availableWidth >= 312.dp -> 1.dp
            else -> 0.dp
        }
        val preferredItemHeight = (barHeight - if (barHeight >= 62.dp) 16.dp else 12.dp).coerceIn(34.dp, 48.dp)
        val slotWidth = if (compact && services.isNotEmpty()) {
            ((pillWidth - pillPadH * 2 - itemGap * (services.size - 1)) / services.size).coerceAtLeast(28.dp)
        } else {
            preferredItemHeight
        }
        // Never taller than wide: guarantees a true circle/capsule on every screen from 320 dp up.
        val itemHeight = minOf(preferredItemHeight, slotWidth)
        val itemIconSize = when {
            itemHeight >= 44.dp -> 24.dp
            itemHeight >= 40.dp -> 22.dp
            else -> 20.dp
        }
        val actionIconSize = if (barHeight <= 52.dp) 23.dp else 26.dp

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val glass = LocalGlass.current
            Surface(
                modifier = Modifier
                    .then(if (compact) Modifier.weight(1f) else Modifier)
                    .graphicsLayer { alpha = rest }
                    .height(barHeight)
                    .glassOr(CircleShape, PanelColors.container),
                shape = CircleShape,
                color = if (glass) Color.Transparent else PanelColors.container,
                contentColor = PanelColors.content,
                shadowElevation = if (glass) 0.dp else 6.dp
            ) {
                // Where each service's mark lies across the bar, for a finger sliding along it.
                val spans = remember(services) { mutableMapOf<HomeService, ClosedFloatingPointRange<Float>>() }
                val currentSelected by rememberUpdatedState(selected)
                val currentOnSelect by rememberUpdatedState(onSelect)
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(horizontal = pillPadH)
                        // Slid along, the bar picks whatever service is under the finger, as a
                        // segmented control does.
                        .pointerInput(services) {
                            var picked: HomeService? = null
                            fun pickAt(x: Float) {
                                val under = spans.entries.firstOrNull { x in it.value }?.key ?: return
                                if (under != picked) {
                                    picked = under
                                    if (under != currentSelected) currentOnSelect(under)
                                }
                            }
                            detectHorizontalDragGestures(
                                onDragStart = { start ->
                                    picked = currentSelected
                                    pickAt(start.x)
                                },
                                onHorizontalDrag = { change, _ ->
                                    pickAt(change.position.x)
                                    change.consume()
                                }
                            )
                        },
                    horizontalArrangement = Arrangement.spacedBy(itemGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    services.forEach { service ->
                        HomeToolbarItem(
                            service = service,
                            selected = service == selected,
                            onClick = { onSelect(service) },
                            itemHeight = itemHeight,
                            iconSize = itemIconSize,
                            modifier = (if (compact) Modifier.weight(1f) else Modifier.width(itemHeight)).onGloballyPositioned { coordinates ->
                                val left = coordinates.positionInParent().x
                                spans[service] = left..(left + coordinates.size.width)
                            }
                        )
                    }
                }
            }
            if (compact) {
                Spacer(modifier = Modifier.width(barGap))
            } else {
                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(barGap))
            }
            val searchFill = androidx.compose.ui.graphics.lerp(PanelColors.container, PanelColors.content, 0.08f)
            Surface(
                onClick = onSearch,
                modifier = Modifier
                    .graphicsLayer { alpha = rest }
                    .size(barHeight)
                    .glassOr(RoundedCornerShape(20.dp), searchFill),
                shape = RoundedCornerShape(20.dp),
                color = if (glass) Color.Transparent else searchFill,
                contentColor = PanelColors.content,
                shadowElevation = if (glass) 0.dp else 6.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    // As large and as heavy as the services' marks beside it (see GlobeSearchPainter).
                    val globe = remember { GlobeSearchPainter() }
                    Icon(globe, contentDescription = tr("Поиск"), modifier = Modifier.size(actionIconSize))
                }
            }
            Spacer(modifier = Modifier.width(barGap))
            // The avatar, at the edge: the friends, the profile and the settings, in its menu, which
            // stands at the edge over it (see AccountMenu).
            AccountMenuButton(
                state = menu,
                items = menuItems,
                fill = searchFill,
                modifier = Modifier.size(barHeight)
            )
        }
    }
}

@Composable
private fun HomeToolbarItem(
    service: HomeService,
    selected: Boolean,
    onClick: () -> Unit,
    itemHeight: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier
) {
    val container by animateColorAsState(
        targetValue = if (selected) PanelColors.accent else Color.Transparent,
        animationSpec = tween(250),
        label = "toolbarItemContainer"
    )
    val content by animateColorAsState(
        targetValue = if (selected) PanelColors.onAccent else PanelColors.content,
        animationSpec = tween(250),
        label = "toolbarItemContent"
    )
    val interaction = remember { MutableInteractionSource() }
    // Full barHeight vertical touch target; inner visual pill uses non-clickable Surface so
    // Material3's 48 dp minimumInteractiveComponentSize never stretches compact indicators into
    // vertical ovals on 320-392 dp phones.
    Box(
        modifier = modifier
            .fillMaxHeight()
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight),
            shape = CircleShape,
            color = container,
            contentColor = content
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val icon = service.icon
                if (icon != null) {
                    Icon(icon(), contentDescription = service.title, modifier = Modifier.size(iconSize))
                } else {
                    Text(
                        text = service.letter.orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.semantics { contentDescription = service.title }
                    )
                }
            }
        }
    }
}

/**
 * The one bar geometry every screen uses. Search morphs out of home, so the leading control
 * and the title have to land on identical coordinates in both — sharing the primitive is what
 * guarantees that, rather than two call sites that merely look similar today.
 */
@Composable
private fun AppTopBar(
    leadingIcon: ImageVector,
    leadingDescription: String,
    onLeadingClick: () -> Unit,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeIconButton(
            icon = leadingIcon,
            contentDescription = leadingDescription,
            onClick = onLeadingClick
        )
        Spacer(modifier = Modifier.width(14.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            title()
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(14.dp))
            trailing()
        }
    }
}

/**
 * Rounded square with an accent glyph on the panel tone — the launcher's themed-icon look.
 * Separation from the backdrop comes from the container tone alone — the washes behind it are
 * held low enough for that to hold (see ExpressiveBackground).
 */
@Composable
private fun HomeIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val glass = LocalGlass.current
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .glassOr(RoundedCornerShape(16.dp), PanelColors.container),
        shape = RoundedCornerShape(16.dp),
        color = if (glass) Color.Transparent else PanelColors.container,
        contentColor = PanelColors.accent
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = PanelColors.accent,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Tracks dealt into pages you flick sideways, the same interaction the mix screen uses, so a
 * long tracklist never turns into an endless vertical scroll. Height is fixed from [perPage] so
 * this can also sit inside a LazyColumn item.
 */
@Composable
private fun PagedTrackList(
    tracks: List<SoundCloudTrack>,
    favorites: List<FavoriteTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    downloadProgress: DownloadProgressOf,
    onPlayTrack: (SoundCloudTrack) -> Unit,
    onFavoriteClick: (SoundCloudTrack) -> Unit,
    perPage: Int = 4,
    modifier: Modifier = Modifier
) {
    if (tracks.isEmpty()) return
    // Rows sit flush, each page one rounded container; every row but the first carries a
    // one-dp divider.
    val rowHeight = TrackRowHeight + 1.dp
    val rowGap = 0.dp
    val pageCount = (tracks.size + perPage - 1) / perPage
    val pagerState = rememberPagerState { pageCount }
    val favoritesMap = remember(favorites) { favorites.associateBy { it.id } }

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight * perPage + rowGap * (perPage - 1)),
            pageSpacing = 8.dp,
            // One page a swipe, however hard; a light one moves nothing (see DeliberateFling).
            flingBehavior = rememberDeliberateFling(
                androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                    state = pagerState,
                    pagerSnapDistance = androidx.compose.foundation.pager.PagerSnapDistance.atMost(ShelfSwipe.pages)
                ),
                pagerState
            )
        ) { page ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(rowGap)
            ) {
                val from = page * perPage
                val to = minOf(from + perPage, tracks.size)
                for (index in from until to) {
                    val track = tracks[index]
                    val favorite = favoritesMap[track.id]
                    TrackCard(
                        track = track,
                        isFavorite = favorite != null,
                        isSelected = track.id == currentTrackId,
                        downloadState = favorite?.downloadState,
                        progress = { downloadProgress[track.id] },
                        isPlaying = isPlaying,
                        onClick = { onPlayTrack(track) },
                        onFavoriteClick = { onFavoriteClick(track) },
                        position = groupPosition(index - from, to - from)
                    )
                }
            }
        }

        if (pageCount > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            CarouselPageIndicator(
                count = pageCount,
                currentPage = pagerState.currentPage,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

/** 45678 -> "45,7 тыс.", or "45.7K" in English. Raw six-digit follower counts are unreadable at a glance. */
private fun compactCount(value: Int): String {
    // Formatted against a fixed locale and then, in Russian, switched to a comma: the app's
    // language is its own whatever the device's, and "1.5 тыс." mixes conventions.
    val russian = !english()
    fun short(amount: Float, unit: String): String {
        val number = String.format(java.util.Locale.US, "%.1f", amount).removeSuffix(".0")
        return if (russian) number.replace('.', ',') + " " + unit else number + unit
    }
    return when {
        value >= 1_000_000 -> short(value / 1_000_000f, tr("млн"))
        value >= 10_000 -> tr("%s тыс.", value / 1000)
        value >= 1_000 -> short(value / 1000f, tr("тыс."))
        else -> value.toString()
    }
}

/**
 * "Об артисте": the bio as a card at the end of the page, three lines until tapped. Up in the
 * header it read as part of the numbers, and any "more" control next to it looked tacked on.
 */
@Composable
private fun ExpandableDescription(text: String) {
    var expanded by remember { mutableStateOf(false) }
    val chevronTurn by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "bioChevron"
    )
    Surface(
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .padding(start = 18.dp, top = 16.dp, end = 12.dp, bottom = 16.dp)
                .animateContentSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = if (expanded) tr("Свернуть") else tr("Читать полностью"),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.graphicsLayer { rotationZ = chevronTurn }
            )
        }
    }
}

/**
 * Russian needs three forms, and "1 треков" in the corner of the home screen looks broken. In
 * English, the words being translated already, [one] for one and [many] for the rest.
 */
private fun plural(count: Int, one: String, few: String, many: String): String {
    if (english()) return "$count ${if (count == 1) one else many}"
    val mod100 = count % 100
    val mod10 = count % 10
    val noun = when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
    return "$count $noun"
}

@Composable
private fun LibraryLaunchRow(
    downloadedCount: Int,
    playlistCount: Int,
    onOpenDownloads: () -> Unit,
    onOpenPlaylists: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LibraryLaunchCard(
            icon = Icons.Default.Download,
            label = tr("Скачанное"),
            caption = plural(downloadedCount, tr("трек"), tr("трека"), tr("треков")),
            onClick = onOpenDownloads,
            modifier = Modifier.weight(1f)
        )
        LibraryLaunchCard(
            icon = Icons.Default.LibraryMusic,
            label = tr("Плейлисты"),
            caption = plural(playlistCount, tr("плейлист"), tr("плейлиста"), tr("плейлистов")),
            onClick = onOpenPlaylists,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Built in the language of the settings rows — tinted icon puck, title, quiet caption — since
 * that screen is the one the app already gets right. The two cards differ only by accent
 * colour, so they read as a pair rather than as two unrelated buttons.
 */
@Composable
private fun LibraryLaunchCard(
    icon: ImageVector,
    label: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "libraryCardScale"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        shape = AppShapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** One cover in a home carousel: a mix, a station, a playlist, or an action tile. */
private data class HeroItem(
    val key: Any,
    val title: String,
    val subtitle: String?,
    val artworkUrl: String?,
    // Several covers in one, as a folder of tracks shows (see [CoverCollage]); before [artworkUrl].
    val collage: List<String> = emptyList(),
    val icon: ImageVector? = null,
    // Lit as playing (see [NowPlaying.lights]): what the card stands for, a collection by where a
    // queue is started from, or a track by its id; [isPlaying] lights it whatever they say.
    val source: String? = null,
    val trackId: Long? = null,
    val track: SoundCloudTrack? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val onClick: () -> Unit
)

/**
 * A centred hero carousel: the cover in focus always sits in the middle — the first one too — and
 * its neighbours squeeze into narrow strips on both sides as they leave, rather than sliding away
 * whole. Each cover is masked and re-centred inside its strip, never squashed.
 *
 * Built on a pager rather than Material's HorizontalCenteredHeroCarousel, which shifts its first
 * and last items to the edges, so the focused cover is not centred there. The geometry closes by
 * itself: pages are [coverWidth] wide and centred by the content padding, so a neighbour's page
 * starts exactly [HeroStrip] plus the margin from the screen edge, and the mask only has to
 * narrow from the full cover to that strip as the page moves out.
 */
/**
 * Between a sideways row (a shelf, a carousel) and the pages of services around it. A finger
 * dragging on past the row's first or last page moves the services, and let go, flings them on to
 * the next service as a swipe on them would. A fling running out at the row's end goes no
 * further: a hard swipe through a shelf turned the service too.
 */
internal class SidewaysEdge : NestedScrollConnection {
    // This touch has moved the services past the row's end.
    private var handedOn = false

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput) {
            if (available.x != 0f) handedOn = true
            return Offset.Zero
        }
        return Offset(available.x, 0f)
    }

    override suspend fun onPostFling(
        consumed: androidx.compose.ui.unit.Velocity,
        available: androidx.compose.ui.unit.Velocity
    ): androidx.compose.ui.unit.Velocity {
        val handed = handedOn
        handedOn = false
        return if (handed) androidx.compose.ui.unit.Velocity.Zero else androidx.compose.ui.unit.Velocity(available.x, 0f)
    }
}

@Composable
internal fun rememberSidewaysEdge(): SidewaysEdge = remember { SidewaysEdge() }

/**
 * What stands between the pages of services and what is in them: Compose's own, but for one
 * thing. Compose's takes whatever is left of a fling sideways inside a page — to keep a row's fling
 * from turning the pages — so a swipe off a shelf's end (see SidewaysEdge) reached the services as
 * no speed at all, and turned them only dragged past a third of the screen. The rows keep what is
 * left of their own flings themselves; what they hand on is meant for the services.
 */
@Composable
internal fun rememberServicePageConnection(state: androidx.compose.foundation.pager.PagerState): NestedScrollConnection {
    val compose = androidx.compose.foundation.pager.PagerDefaults.pageNestedScrollConnection(
        state,
        androidx.compose.foundation.gestures.Orientation.Horizontal
    )
    return remember(compose) {
        object : NestedScrollConnection by compose {
            override suspend fun onPostFling(
                consumed: androidx.compose.ui.unit.Velocity,
                available: androidx.compose.ui.unit.Velocity
            ): androidx.compose.ui.unit.Velocity = androidx.compose.ui.unit.Velocity.Zero
        }
    }
}

/**
 * Pages of services left between two of them — no finger on them, nothing moving them — come to
 * rest on the nearer one. A row dragged past its end moves the services (see SidewaysEdge), and let
 * go slowly, the pager, moved for it rather than by a swipe of its own, had no fling to settle it:
 * it stayed where the finger had left it, halfway between two services.
 */
@Composable
internal fun Modifier.settlesPages(state: androidx.compose.foundation.pager.PagerState): Modifier {
    var touched by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        snapshotFlow { !touched && !state.isScrollInProgress && state.currentPageOffsetFraction.absoluteValue > 0.001f }
            .collectLatest { stray ->
                if (!stray) return@collectLatest
                // A couple of frames for a fling of the pager's own to begin, as it does let go.
                withFrameNanos { }
                withFrameNanos { }
                if (!touched && !state.isScrollInProgress) {
                    state.animateScrollToPage(state.currentPage, animationSpec = ServicePageSpring)
                }
            }
    }
    return pointerInput(state) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            touched = true
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
            } while (event.changes.any { it.pressed })
            touched = false
        }
    }
}

// How fadeIn and fadeOut go by default, for a page faded on what it draws (see glassFade).
private val PageFadeSpring = spring<Float>(stiffness = Spring.StiffnessMediumLow)

// How a page of services settles: soft, a touch of give, no wobble.
private val ServicePageSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 320f)

private const val HeroAsideWash = 0.45f
private const val HeroAsideShade = 0.18f

@Composable
private fun HomeHeroCarousel(
    items: List<HeroItem>,
    cover: Dp,
    // As a service's hero: the caption by the cover's left edge, [action] at its right — the way
    // to all of them under the thumb. On a shelf, the caption in the middle.
    hero: Boolean = false,
    compactCaption: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    if (items.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState { items.size }
    val density = LocalDensity.current
    val coverPx = with(density) { cover.toPx() }
    val stripPx = with(density) { HeroStrip.toPx() }
    val radiusPx = with(density) { 30.dp.toPx() }

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(cover)) {
            val sidePadding = ((maxWidth - cover) / 2).coerceAtLeast(0.dp)
            HorizontalPager(
                state = pagerState,
                pageSize = androidx.compose.foundation.pager.PageSize.Fixed(cover),
                contentPadding = PaddingValues(horizontal = sidePadding),
                pageSpacing = HeroGap,
                // The count and the list can change apart (a row refreshed): a page past the end
                // has no cover's key to give, only its place.
                key = { items.getOrNull(it)?.key ?: it },
                // One cover a swipe, however hard; a light one moves nothing (see DeliberateFling).
                flingBehavior = rememberDeliberateFling(
                    androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                        state = pagerState,
                        pagerSnapDistance = androidx.compose.foundation.pager.PagerSnapDistance.atMost(ShelfSwipe.pages)
                    ),
                    pagerState
                ),
                modifier = Modifier
                    .fillMaxSize()
                    // Dragged on past its first or last cover, the services around it move; a fling
                    // running out there doesn't turn them (see SidewaysEdge).
                    .nestedScroll(rememberSidewaysEdge())
            ) { page ->
                val item = items.getOrNull(page) ?: return@HorizontalPager
                // Signed distance from the focused slot: positive to the right.
                fun distance() = page - (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                fun visibleWidth() = lerp(coverPx, stripPx, distance().absoluteValue.coerceIn(0f, 1f))
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val d = distance()
                            val w = visibleWidth()
                            // The mask keeps the side that faces the focused cover.
                            val left = if (d > 0f) 0f else coverPx - w
                            clip = true
                            shape = HeroStripShape(left, w, radiusPx)
                            // The cover in front floats above the backdrop; strips sit on it.
                            shadowElevation = (1f - d.absoluteValue.coerceIn(0f, 1f)) * 14.dp.toPx()
                        }
                        .combinedClickable(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                // A strip brings its cover to the front; the cover in front opens.
                                if (page == pagerState.currentPage) {
                                    item.onClick()
                                } else {
                                    scope.launch { pagerState.animateScrollToPage(page) }
                                }
                            },
                            onLongClick = if (page == pagerState.currentPage && item.track != null) {
                                {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    openTrackMenu(item.track, TrackMenuExtra())
                                }
                            } else {
                                null
                            }
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            // Re-centres the picture inside whatever the mask leaves visible. No blur
                            // on the covers aside any more: in a list that scrolls, a blurred layer
                            // was worked out again on every frame of the scroll, for two slivers.
                            .graphicsLayer { translationX = -kotlin.math.sign(distance()) * (coverPx - visibleWidth()) / 2f }
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        if (item.collage.isNotEmpty()) {
                            CoverCollage(urls = item.collage, cellSize = cover / 2)
                        } else if (!item.artworkUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = item.artworkUrl,
                                contentDescription = item.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else if (item.icon != null) {
                            // A glyph cut down to a strip reads as a glitch, so it fades out first.
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = (1f - distance().absoluteValue * 1.8f).coerceIn(0f, 1f)
                                    }
                            ) {
                                IconCover(icon = item.icon, iconSize = cover * 0.36f)
                            }
                        }
                        if (item.isPlaying || LocalNowPlaying.current.lights(item.source, item.trackId)) {
                            NowPlayingBadge(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(14.dp),
                                // Moving on the card in front only: aside it is a sliver.
                                running = page == pagerState.currentPage
                            )
                        }
                        if (item.isLoading) {
                            AppContainedLoadingIndicator(modifier = Modifier.size(72.dp))
                        }
                    }
                    // The theme's colour over the covers aside, and a little shade.
                    val wash = PanelColors.container
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val aside = distance().absoluteValue.coerceIn(0f, 1f)
                                if (aside > 0f) {
                                    drawRect(wash.copy(alpha = HeroAsideWash * aside))
                                    drawRect(Color.Black.copy(alpha = HeroAsideShade * aside))
                                }
                            }
                    )
                }
            }
        }

        val current = items.getOrNull(pagerState.currentPage) ?: items.first()
        if (hero) {
            Row(
                modifier = if (compactCaption) {
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = ShelfEdge)
                        .widthIn(min = cover, max = cover + 120.dp)
                        .fillMaxWidth()
                        .height(HeroCaptionHeightLandscape)
                        .padding(top = 6.dp)
                } else {
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(cover)
                        .height(HeroCaptionHeight)
                        .padding(top = 12.dp)
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedContent(
                    targetState = current,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                    contentKey = { it.key },
                    label = "heroCaption",
                    modifier = Modifier.weight(1f)
                ) { item ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!item.subtitle.isNullOrBlank()) {
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                action?.invoke()
            }
            return@Column
        }
        AnimatedContent(
            targetState = current,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            contentKey = { it.key },
            label = "heroCaption",
            modifier = Modifier.fillMaxWidth()
        ) { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(StageCaptionHeight)
                    .padding(start = 28.dp, top = 12.dp, end = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!item.subtitle.isNullOrBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Width a neighbouring cover narrows to, and the gap between covers. */
private val HeroStrip = 36.dp
private val HeroGap = 8.dp
// Sideways, the room above the covers and below their caption.
private val HeroLandscapeMargin = 24.dp

/** A rounded rectangle over [width] of the page from [left]: the part of a cover left visible. */
private class HeroStripShape(
    private val left: Float,
    private val width: Float,
    private val radius: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(
            androidx.compose.ui.geometry.RoundRect(
                left = left,
                top = 0f,
                right = left + width,
                bottom = size.height,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.coerceAtMost(width / 2f))
            )
        )
}

/**
 * What plays, for the cards of the carousels to light the one it came from: whether it plays,
 * where its queue was started ([MusicViewModel.playingFrom]) and the track.
 */
@androidx.compose.runtime.Immutable
internal data class NowPlaying(val isPlaying: Boolean, val from: String?, val trackId: Long?) {
    /** Whether a card standing for [source] (a collection) or [trackId] (a track) is what plays. */
    fun lights(source: String?, trackId: Long?): Boolean =
        isPlaying && ((source != null && source == from) || (trackId != null && trackId == this.trackId))
}

/**
 * Read only by the cards that show it: a track changing, or playing stopping, composes those
 * again, not the screens around them.
 */
internal val LocalNowPlaying = androidx.compose.runtime.compositionLocalOf { NowPlaying(false, null, null) }

/**
 * The ids of the tracks on the phone, for the cards that mark them (home's songs): as with
 * [LocalNowPlaying], a download finishing composes those again, not the screens around them.
 */
internal val LocalDownloadedIds = androidx.compose.runtime.compositionLocalOf<Set<Long>> { emptySet() }

/**
 * Animated equaliser bars — the playing cue that replaced morphing the cover itself. [running]
 * false holds them still: on a card off to the side, where a moving badge redrew the screen
 * sixty times a second for a sliver of it.
 */
@Composable
internal fun NowPlayingBadge(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    running: Boolean = true,
    glass: (@Composable BoxScope.() -> Unit)? = null
) {
    val clock = rememberLoopClock(running = running)
    val barCount = 4

    Surface(
        modifier = if (onClick != null) {
            modifier.clickable(onClick = onClick)
        } else {
            modifier
        },
        shape = CircleShape,
        // The panel accent, so in a cover-coloured player it is the cover's accent too; over a
        // video, frosted glass.
        color = if (glass != null) Color.Transparent else PanelColors.accent,
        contentColor = if (glass != null) PanelColors.content else PanelColors.onAccent
    ) {
        Box(contentAlignment = Alignment.Center) {
            glass?.invoke(this)
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val barColor = LocalContentColor.current
                repeat(barCount) { index ->
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .animatedHeight(16.dp) { loopValue(clock.longValue, 420 + index * 130, 0.3f, 1f) }
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun CarouselPageIndicator(
    count: Int,
    currentPage: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count.coerceAtMost(12)) { index ->
            val active = index == currentPage
            val width by animateDpAsState(
                targetValue = if (active) 22.dp else 6.dp,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "dotWidth"
            )
            val color by animateColorAsState(
                targetValue = if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                },
                label = "dotColor"
            )
            Box(
                modifier = Modifier
                    .height(6.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun PlaylistsScreen(
    playlists: List<Playlist>,
    yandexPlaylists: List<SoundCloudPlaylist>,
    hasYandexToken: Boolean,
    onBack: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenYandexPlaylist: (SoundCloudPlaylist) -> Unit
) {
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistNameInput by remember { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .readableSideways(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TopBar(title = tr("Плейлисты"), onBack = onBack)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Мои плейлисты"),
                    style = MaterialTheme.typography.titleLarge
                )
                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showCreatePlaylistDialog = true
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = tr("Создать плейлист"))
                }
            }
        }

        if (playlists.isEmpty() && (!hasYandexToken || yandexPlaylists.isEmpty())) {
            item {
                EmptyState(tr("Создайте свой первый плейлист, нажав кнопку выше."))
            }
        } else {
            if (playlists.isNotEmpty()) {
                items(playlists, key = { "playlist-${it.id}" }) { playlist ->
                    PlaylistCard(
                        playlist = playlist,
                        onClick = { onOpenPlaylist(playlist) },
                        onDelete = { onDeletePlaylist(playlist.id) }
                    )
                }
            }

            if (hasYandexToken && yandexPlaylists.isNotEmpty()) {
                item {
                    Text(
                        text = tr("Плейлисты Яндекс Музыки"),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                    )
                }

                items(yandexPlaylists, key = { "yandex-playlist-${it.id}" }) { playlist ->
                    YandexPlaylistCard(
                        playlist = playlist,
                        onClick = { onOpenYandexPlaylist(playlist) }
                    )
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text(tr("Создать плейлист")) },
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
                        if (playlistNameInput.isNotBlank()) {
                            onCreatePlaylist(playlistNameInput)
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

@Composable
private fun SettingsScreen(
    settingsRepository: SettingsRepository,
    likesPushStatus: LikesPushStatus,
    pushLikesToSoundCloud: () -> Unit,
    resetLikesPushStatus: () -> Unit,
    onBack: () -> Unit,
    soundCloudConnected: Boolean,
    soundCloudNeedsRelogin: Boolean,
    onSoundCloudLoginClick: () -> Unit,
    onSoundCloudLogoutClick: () -> Unit,
    onClearCache: () -> Unit,
    onYandexLoginClick: () -> Unit,
    onYandexLogoutClick: () -> Unit,
    ytMusicAccount: String?,
    spotifyAccount: String?,
    onSpotifyLogin: () -> Unit,
    onSpotifyLogout: () -> Unit,
    onYtMusicLoginClick: () -> Unit,
    onYtMusicLogoutClick: () -> Unit,
    updates: com.example.myapplication.data.UpdateRepository,
    onOpenTogether: () -> Unit = {},
    onOpenStats: () -> Unit = {}
) {
    val yandexToken by settingsRepository.yandexToken.collectAsState()
    val hasYandexToken = yandexToken.isNotEmpty()
    val context = LocalContext.current

    // A pane of glass as every page over home is: pulled down, it closes, with no back button.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pullToClose(onBack)
            .pageGlass(MaterialTheme.colorScheme.background)
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .readableSideways(),
        contentPadding = PaddingValues(start = 16.dp, top = 0.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            PageTitle(tr("Настройки"))
        }

        // Listening together: in settings too, for a guest with nothing playing yet.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("ВМЕСТЕ"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer))
                ) {
                    SettingsActionRow(
                        icon = Icons.Rounded.Groups,
                        title = tr("Слушать вместе"),
                        subtitle = tr("С друзьями рядом: одна музыка на нескольких телефонах, напрямую, без интернета между ними"),
                        onClick = onOpenTogether
                    )
                }
            }
        }

        // What has been heard: minutes, favourite artists and tracks, and a card of it to share.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("ИТОГИ"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer))
                ) {
                    SettingsActionRow(
                        icon = Icons.Rounded.BarChart,
                        title = tr("Итоги прослушиваний"),
                        subtitle = tr("Минуты, любимые артисты и треки за неделю, месяц, год — и карточка для сторис"),
                        onClick = onOpenStats
                    )
                }
            }
        }

        // Section 0: Look
        item {
            val backgroundMotion by settingsRepository.backgroundMotion.collectAsState()
            val playerCoverColors by settingsRepository.playerCoverColors.collectAsState()
            val openPlayerOnTap by settingsRepository.openPlayerOnTap.collectAsState()
            val smoothMotion by settingsRepository.smoothMotion.collectAsState()
            val freeShelfSwipe by settingsRepository.freeShelfSwipe.collectAsState()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("ОФОРМЛЕНИЕ"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer)
                    )
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        val themeMode by settingsRepository.themeMode.collectAsState()
                        val themeModes = listOf(Appearance.SYSTEM, Appearance.LIGHT, Appearance.DARK)
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Contrast,
                            title = tr("Тема"),
                            subtitle = tr("Светлая, тёмная или как в системе"),
                            items = listOf(tr("Системная"), tr("Светлая"), tr("Тёмная")),
                            selectedIndex = themeModes.indexOf(themeMode).coerceAtLeast(0),
                            onSelect = { index ->
                                val mode = themeModes[index]
                                if (mode != themeMode) {
                                    settingsRepository.setThemeMode(mode)
                                    Appearance.applyTheme(context, mode)
                                }
                            }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        // Android's to keep: read from it, as the app's own language screen may change it too.
                        var language by remember { mutableStateOf(Appearance.language(context)) }
                        val languages = listOf(Appearance.SYSTEM, Appearance.RUSSIAN, Appearance.ENGLISH)
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Translate,
                            title = tr("Язык"),
                            subtitle = tr("Язык приложения: как в системе, русский или английский"),
                            items = listOf(tr("Системный"), tr("Русский"), "English"),
                            selectedIndex = languages.indexOf(language).coerceAtLeast(0),
                            onSelect = { index ->
                                val chosen = languages[index]
                                if (chosen != language) {
                                    language = chosen
                                    Appearance.setLanguage(context, chosen)
                                }
                            }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Default.ScreenRotation,
                            title = tr("Живой фон"),
                            subtitle = tr("Объёмные фигуры на фоне наклоняются и трясутся вместе с телефоном (акселерометр)"),
                            checked = backgroundMotion,
                            onCheckedChange = settingsRepository::setBackgroundMotion
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Default.Animation,
                            title = tr("Плавность 120 Гц"),
                            subtitle = tr("Фон, «Моя форма» и индикаторы двигаются с частотой экрана. Выключите — 60 кадров в секунду, экономнее для батареи"),
                            checked = smoothMotion,
                            onCheckedChange = settingsRepository::setSmoothMotion
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Swipe,
                            title = tr("Свободная прокрутка полок"),
                            subtitle = tr("Сильный свайп по полке пролистывает сразу несколько страниц. Выключите — один свайп, одна страница"),
                            checked = freeShelfSwipe,
                            onCheckedChange = settingsRepository::setFreeShelfSwipe
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Default.Palette,
                            title = tr("Цвета плеера из обложки"),
                            subtitle = tr("Только плеер перекрашивается в оттенок обложки трека, остальное — по обоям"),
                            checked = playerCoverColors,
                            onCheckedChange = settingsRepository::setPlayerCoverColors
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Default.PlayArrow,
                            title = tr("Открывать плеер по нажатию"),
                            subtitle = tr("Нажатый в списке трек сразу открывает плеер. Выключите — трек заиграет в мини-плеере, а плеер откроется, если нажать на него"),
                            checked = openPlayerOnTap,
                            onCheckedChange = settingsRepository::setOpenPlayerOnTap
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.TouchApp,
                            title = tr("Обучение жестам"),
                            subtitle = tr("Мини-плеер, плеер, окна и «Моя форма» — показать ещё раз"),
                            onClick = { settingsRepository.setOnboardingDone(false) }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.ViewCarousel,
                            title = tr("Что на главной"),
                            subtitle = tr("Что каждый сервис открывает первым, в большой карусели"),
                            onClick = { settingsRepository.homeChoicesOpen.value = true }
                        )
                    }
                }
            }
        }

        // Section 0.25: Videos
        item {
            val playerVideos by settingsRepository.playerVideos.collectAsState()
            val videoYandex by settingsRepository.videoYandex.collectAsState()
            val videoGlowStyle by settingsRepository.videoGlowStyle.collectAsState()
            val coverGlowStyle by settingsRepository.coverGlowStyle.collectAsState()
            val videoDownload by settingsRepository.videoDownload.collectAsState()
            val videoDownloadAnyNetwork by settingsRepository.videoDownloadAnyNetwork.collectAsState()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("ВИДЕО"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer)
                    )
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        val divider: @Composable () -> Unit = {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )
                        }
                        SettingsSwitchRow(
                            icon = Icons.Default.SmartDisplay,
                            title = tr("Клипы в плеере"),
                            subtitle = tr("Видео трека вместо обложки, вертикальное — на весь плеер. Выключите, и в плеере останутся только обложки"),
                            checked = playerVideos,
                            onCheckedChange = settingsRepository::setPlayerVideos
                        )
                        divider()
                        SettingsSwitchRow(
                            icon = Icons.Default.Videocam,
                            title = tr("Видео Яндекс Музыки"),
                            subtitle = tr("Вертикальные видеошоты на весь плеер и короткие отрывки клипов"),
                            checked = videoYandex,
                            onCheckedChange = settingsRepository::setVideoYandex,
                            enabled = playerVideos
                        )
                        divider()
                        SettingsInfoRow(
                            icon = Icons.Default.AutoAwesome,
                            title = tr("Подсветка"),
                            subtitle = tr("Свет клипа или обложки заполняет фон плеера и поля при повороте")
                        )
                        GlowStyleRow(
                            title = tr("Клип"),
                            selected = videoGlowStyle,
                            onSelect = settingsRepository::setVideoGlowStyle,
                            enabled = playerVideos
                        )
                        GlowStyleRow(
                            title = tr("Обложка"),
                            selected = coverGlowStyle,
                            onSelect = settingsRepository::setCoverGlowStyle,
                            enabled = true
                        )
                        Text(
                            text = tr("Ambilight — свет от краёв расходится по экрану, как у расширения для YouTube, и легче для телефона. Копии — прежние ступени увеличенных размытых копий"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 74.dp, end = 18.dp, bottom = 12.dp)
                        )
                        divider()
                        SettingsSwitchRow(
                            icon = Icons.Default.Download,
                            title = tr("Скачивать клипы"),
                            subtitle = tr("Вместе с треками в медиатеке, чтобы играли без сети. Клип YouTube — десятки МБ"),
                            checked = videoDownload,
                            onCheckedChange = settingsRepository::setVideoDownload,
                            enabled = playerVideos
                        )
                        // Over which networks: Wi-Fi only, or mobile data too.
                        SubChoiceRow(
                            title = tr("Сеть"),
                            items = listOf("Wi-Fi", tr("Любая")),
                            selectedIndex = if (videoDownloadAnyNetwork) 1 else 0,
                            onSelect = { settingsRepository.setVideoDownloadAnyNetwork(it == 1) },
                            enabled = playerVideos && videoDownload
                        )
                        Text(
                            text = if (videoDownloadAnyNetwork) {
                                tr("Клипы скачиваются и по мобильному интернету")
                            } else {
                                tr("Только по Wi-Fi: скачанные без клипа получат его, как только телефон подключится")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(start = 74.dp, end = 18.dp, bottom = 12.dp)
                                .graphicsLayer { alpha = if (playerVideos && videoDownload) 1f else 0.38f }
                        )
                    }
                }
            }
        }

        // Section 0.5: Updates
        item {
            val autoCheck by settingsRepository.updateAutoCheck.collectAsState()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("ОБНОВЛЕНИЯ"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer)
                    )
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        UpdateSettingsRow(updates = updates)
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Default.Refresh,
                            title = tr("Проверять автоматически"),
                            subtitle = tr("Спрашивать GitHub о новой версии раз в 12 часов"),
                            checked = autoCheck,
                            onCheckedChange = settingsRepository::setUpdateAutoCheck
                        )
                    }
                }
            }
        }

        // Section 1: Sync — pushing downloaded likes back to SoundCloud only.
        if (soundCloudConnected) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("СИНХРОНИЗАЦИЯ"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 12.dp)
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(
                            containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudUpload,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tr("Лайки на SoundCloud"),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = tr("Лайкнуть на SoundCloud скачанные треки, чьи лайки туда не дошли"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            val pushBusy = likesPushStatus.state == LikesPushState.CHECKING ||
                                likesPushStatus.state == LikesPushState.SENDING
                            if (likesPushStatus.state != LikesPushState.IDLE) {
                                val statusText = when (likesPushStatus.state) {
                                    LikesPushState.CHECKING -> tr("Сверяю с лайками SoundCloud...")
                                    LikesPushState.SENDING -> tr("Отправлено %s из %s", likesPushStatus.sent, likesPushStatus.total)
                                    LikesPushState.PAUSED -> tr("Отправлено %s из %s, пауза", likesPushStatus.sent, likesPushStatus.total)
                                    LikesPushState.COMPLETED -> likesPushStatus.message
                                        ?: tr("Готово: отправлено %s из %s", likesPushStatus.sent, likesPushStatus.total)
                                    LikesPushState.FAILED -> tr("Ошибка: %s", likesPushStatus.message)
                                    LikesPushState.IDLE -> ""
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (likesPushStatus.state == LikesPushState.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                                if (likesPushStatus.state == LikesPushState.PAUSED && likesPushStatus.message != null) {
                                    Text(
                                        text = likesPushStatus.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if ((likesPushStatus.state == LikesPushState.SENDING || likesPushStatus.state == LikesPushState.PAUSED) &&
                                    likesPushStatus.total > 0
                                ) {
                                    AppLinearProgress(
                                        progress = likesPushStatus.sent.toFloat() / likesPushStatus.total,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = pushLikesToSoundCloud,
                                    enabled = !pushBusy,
                                    modifier = Modifier.weight(1f),
                                    shape = MaterialTheme.shapes.large,
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text(
                                        text = when (likesPushStatus.state) {
                                            LikesPushState.PAUSED -> tr("Продолжить")
                                            LikesPushState.COMPLETED, LikesPushState.FAILED -> tr("Проверить снова")
                                            else -> tr("Отправить лайки")
                                        }
                                    )
                                }
                                if (likesPushStatus.state == LikesPushState.COMPLETED || likesPushStatus.state == LikesPushState.FAILED) {
                                    FilledTonalButton(
                                        onClick = resetLikesPushStatus,
                                        modifier = Modifier.weight(1f),
                                        shape = MaterialTheme.shapes.large
                                    ) {
                                        Text(tr("Сбросить"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Accounts
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("АККАУНТЫ"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // SoundCloud Account
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = ServiceIcons.SoundCloud,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SoundCloud",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = when {
                                        !soundCloudConnected -> tr("Не подключен")
                                        soundCloudNeedsRelogin -> tr("Сессия истекла — войдите снова")
                                        else -> tr("Подключен")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            // Signed out of as the other services are: the app goes on without it.
                            if (soundCloudConnected) {
                                FilledTonalButton(
                                    onClick = onSoundCloudLogoutClick,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Text(tr("Выйти"))
                                }
                            } else {
                                Button(
                                    onClick = onSoundCloudLoginClick,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text(tr("Войти"))
                                }
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )

                        // Yandex.Music Account
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = ServiceIcons.YandexMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("Яндекс.Музыка"),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (hasYandexToken) tr("Подключен") else tr("Не подключен"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (hasYandexToken) {
                                FilledTonalButton(
                                    onClick = onYandexLogoutClick,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Text(tr("Выйти"))
                                }
                            } else {
                                Button(
                                    onClick = onYandexLoginClick,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text(tr("Войти"))
                                }
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )

                        // YouTube Music Account
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = ServiceIcons.YouTubeMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "YouTube Music",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = ytMusicAccount ?: tr("Не подключен"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (ytMusicAccount != null) {
                                FilledTonalButton(
                                    onClick = onYtMusicLogoutClick,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Text(tr("Выйти"))
                                }
                            } else {
                                Button(
                                    onClick = onYtMusicLoginClick,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text(tr("Войти"))
                                }
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                        SpotifyAccountRow(spotifyAccount, onSpotifyLogin, onSpotifyLogout)
                    }
                }
            }
        }

        // Everything that changes how YouTube is used, together: it was spread over the video, the
        // accounts and the debugging sections. Signing in stays with the other accounts.
        item {
            val playerVideos by settingsRepository.playerVideos.collectAsState()
            val videoYouTube by settingsRepository.videoYouTube.collectAsState()
            val ytArtistShowAll by settingsRepository.ytArtistShowAll.collectAsState()
            val ytWebSearch by settingsRepository.ytWebSearch.collectAsState()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "YOUTUBE",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer))
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        val divider: @Composable () -> Unit = {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )
                        }
                        SettingsSwitchRow(
                            icon = Icons.Default.Search,
                            title = tr("Обычный поиск YouTube"),
                            subtitle = tr("Вкладка YouTube ищет по youtube.com, а не по YouTube Music: все видео и трансляции, с их каналами"),
                            checked = ytWebSearch,
                            onCheckedChange = settingsRepository::setYtWebSearch
                        )
                        divider()
                        SettingsSwitchRow(
                            icon = Icons.Default.SmartDisplay,
                            title = tr("Вся страница автора"),
                            subtitle = tr("Все ряды: видео, синглы, плейлисты, похожие исполнители. Выключено — треки, альбомы и трансляции"),
                            checked = ytArtistShowAll,
                            onCheckedChange = settingsRepository::setYtArtistShowAll
                        )
                        divider()
                        SettingsSwitchRow(
                            icon = Icons.Default.OndemandVideo,
                            title = tr("Клипы с YouTube"),
                            subtitle = if (playerVideos && ytMusicAccount == null) {
                                // Signed out, YouTube hands yt-dlp no video: nothing would ever show.
                                tr("Нужен вход в YouTube Music в «Аккаунтах»: без него YouTube не отдаёт клипы")
                            } else if (playerVideos) {
                                tr("Клипы треков YouTube Music, а для треков Яндекса — найденные на YouTube. Тратит трафик")
                            } else {
                                tr("Включаются вместе с «Клипами в плеере» в разделе «Видео»")
                            },
                            checked = videoYouTube,
                            onCheckedChange = settingsRepository::setVideoYouTube,
                            enabled = playerVideos
                        )
                    }
                }
            }
        }

        item {
            val priority by settingsRepository.spotifyAudioPriority.collectAsState()
            val scConnected = soundCloudConnected
            val subtitle = when {
                priority == SpotifyAudioPriority.SOUNDCLOUD && !scConnected ->
                    tr("SoundCloud не подключён — треки Spotify подбираются через YouTube Music и Яндекс Музыку")
                priority == SpotifyAudioPriority.SOUNDCLOUD ->
                    tr("Сначала ищет на SoundCloud, при отсутствии — YouTube Music (ISRC) и Яндекс Музыка")
                else ->
                    tr("Параллельная гонка по ISRC в YouTube Music и Яндекс Музыке, при отсутствии — SoundCloud")
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SPOTIFY",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer))
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        SettingsChoiceRow(
                            icon = ServiceIcons.Spotify,
                            title = tr("Приоритет источника звука"),
                            subtitle = subtitle,
                            items = listOf("YouTube", "SoundCloud"),
                            selectedIndex = if (priority == SpotifyAudioPriority.SOUNDCLOUD) 1 else 0,
                            onSelect = { index ->
                                settingsRepository.setSpotifyAudioPriority(
                                    if (index == 1) SpotifyAudioPriority.SOUNDCLOUD else SpotifyAudioPriority.YOUTUBE
                                )
                            }
                        )
                    }
                }
            }
        }

        // The services' links: opened here when shared from their apps, and when Android is
        // allowed to send them here.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("ССЫЛКИ"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )
                LinksSettingsCard()
            }
        }

        // Section 3: Data & Cache
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("ХРАНИЛИЩЕ И КЭШ"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )

                BackupMigrationCard()

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .padding(18.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CleaningServices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Очистка кэша"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = tr("Аудио, клипы, обложки, страницы и подборки (скачанное останется)"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                onClearCache()
                                Toast.makeText(context, tr("Кэш очищен"), Toast.LENGTH_SHORT).show()
                            },
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(tr("Очистить"))
                        }
                    }
                }
            }
        }

        // Section 4: Sound / Equalizer
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("ЗВУК"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )

                val eqEnabled by settingsRepository.equalizerEnabled.collectAsState()
                val eqPreset by settingsRepository.equalizerPreset.collectAsState()
                EqualizerCard(
                    settingsRepository = settingsRepository,
                    eqEnabled = eqEnabled,
                    eqPreset = eqPreset
                )
                RestoreSettingsCard(settingsRepository)
                val fxButton by settingsRepository.playerFxButton.collectAsState()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer))
                ) {
                    val autoContinue by settingsRepository.autoContinue.collectAsState()
                    val multiServiceWave by settingsRepository.multiServiceWave.collectAsState()
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Tune,
                            title = tr("Эффекты в плеере"),
                            subtitle = tr("Кнопка реверба, замедления и ускорения — для каждого трека свои"),
                            checked = fxButton,
                            onCheckedChange = settingsRepository::setPlayerFxButton
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Default.Radio,
                            title = tr("Автопродолжение"),
                            subtitle = tr("Альбом, плейлист или поиск закончились — дальше играет радио от последнего трека"),
                            checked = autoContinue,
                            onCheckedChange = settingsRepository::setAutoContinue
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = tr("Мультиволна"),
                            subtitle = tr("«Моя форма» переключается на выбор сервисов и смешивает их в общий поток"),
                            checked = multiServiceWave,
                            onCheckedChange = settingsRepository::setMultiServiceWave
                        )
                    }
                }
            }
        }

        // Section 5: Debug & App
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("ОТЛАДКА"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp)
                )

                val showDebugPercentageVal by settingsRepository.showDebugPercentage.collectAsState()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.BugReport,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Дебаг информация"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = tr("Процент скачивания на экране загрузок"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = showDebugPercentageVal,
                            onCheckedChange = { settingsRepository.setShowDebugPercentage(it) }
                        )
                    }
                }
                // For when something doesn't work on a friend's phone: what the app saw, sent on.
                val reportContext = LocalContext.current
                val reportScope = rememberCoroutineScope()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer))
                ) {
                    SettingsActionRow(
                        icon = Icons.Default.BugReport,
                        title = tr("Отправить журнал"),
                        subtitle = tr("Если что-то не работает: журнал приложения и сведения о телефоне файлом — тому, кто разберётся. Ссылки, ключи и имена аккаунтов из него убраны"),
                        onClick = {
                            reportScope.launch { com.example.myapplication.data.DiagnosticsReport.share(reportContext, settingsRepository) }
                        }
                    )
                }
            }
        }
    }
    }
}

/**
 * Restoring lossy tracks: whether, and with which model — the light one in the app, or the strong
 * one, downloaded here. Choosing the strong one before it is on the phone downloads it, and it is
 * used from the moment it is.
 */
@Composable
private fun RestoreSettingsCard(settingsRepository: SettingsRepository) {
    val context = LocalContext.current
    val enabled by settingsRepository.restoreEnabled.collectAsState()
    val strong by settingsRepository.restoreStrong.collectAsState()
    val models = com.example.myapplication.player.restore.RestoreModels
    LaunchedEffect(Unit) { models.refresh(context) }
    val download by models.strong.collectAsState()
    val ready = download == com.example.myapplication.player.restore.RestoreModels.Download.Ready
    val startDownload: () -> Unit = {
        models.startStrongDownload(context) { settingsRepository.setRestoreStrong(true) }
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer))
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            SettingsSwitchRow(
                icon = Icons.Default.AutoAwesome,
                title = tr("Восстановление качества"),
                subtitle = tr("Нейросеть v2 восстанавливает верхние частоты, стерео-воздух и детали сжатых MP3, AAC и Opus. Включается сама, в плеере тогда «+AI»"),
                checked = enabled,
                onCheckedChange = settingsRepository::setRestoreEnabled
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SettingsIcon(Icons.Rounded.Memory)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr("Модель"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = when (val d = download) {
                                is com.example.myapplication.player.restore.RestoreModels.Download.Running ->
                                    tr("Скачивается мощная модель · %s%%", (d.fraction * 100).toInt())
                                is com.example.myapplication.player.restore.RestoreModels.Download.Failed ->
                                    tr("Мощная модель не скачалась. Нажмите «Мощная», чтобы попробовать ещё раз")
                                else -> if (strong && ready) {
                                    tr("Мощная v2: 72 полосы, многомасштабные свёртки и точная форма спектра. Чище стерео и атаки")
                                } else {
                                    tr("Лёгкая v2 встроена и почти не нагружает телефон. Мощная v2 точнее передаёт стерео и детали, %s МБ — скачается по нажатию", "1.6")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val running = download is com.example.myapplication.player.restore.RestoreModels.Download.Running
                if (running) {
                    val fraction = (download as com.example.myapplication.player.restore.RestoreModels.Download.Running).fraction
                    AppLinearProgress(progress = { fraction }, modifier = Modifier.padding(start = 56.dp).fillMaxWidth())
                }
                SegmentedControl(
                    items = listOf(tr("Лёгкая"), tr("Мощная")),
                    selectedIndex = if (strong && ready) 1 else 0,
                    onSelectedIndexChanged = { index ->
                        if (!enabled) return@SegmentedControl
                        when {
                            index == 0 -> settingsRepository.setRestoreStrong(false)
                            ready -> settingsRepository.setRestoreStrong(true)
                            !running -> startDownload()
                        }
                    },
                    modifier = Modifier.padding(start = 56.dp),
                    height = 44.dp,
                    textStyle = MaterialTheme.typography.labelLarge
                )
                if (ready) {
                    TextButton(
                        onClick = {
                            settingsRepository.setRestoreStrong(false)
                            models.deleteStrong(context)
                        },
                        modifier = Modifier.padding(start = 44.dp)
                    ) {
                        Text(tr("Удалить мощную модель"))
                    }
                }
            }
        }
    }
}

/** Which [com.example.myapplication.data.GlowStyle] the glow of [title] has: a small two-way pill, under the glow's switch. */
@Composable
private fun GlowStyleRow(
    title: String,
    selected: com.example.myapplication.data.GlowStyle,
    onSelect: (com.example.myapplication.data.GlowStyle) -> Unit,
    enabled: Boolean
) {
    val styles = com.example.myapplication.data.GlowStyle.entries
    SubChoiceRow(
        title = title,
        items = styles.map { if (it == com.example.myapplication.data.GlowStyle.Ambilight) "Ambilight" else tr("Копии") },
        selectedIndex = styles.indexOf(selected),
        onSelect = { onSelect(styles[it]) },
        enabled = enabled
    )
}

/** A choice of a few under a switch it belongs to: its short [title], and a small pill beside it. */
@Composable
private fun SubChoiceRow(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .padding(start = 74.dp, end = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(72.dp))
        SegmentedControl(
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChanged = { if (enabled) onSelect(it) },
            modifier = Modifier.weight(1f),
            height = 40.dp,
            textStyle = MaterialTheme.typography.labelLarge
        )
    }
}

/** A settings row with a tinted icon puck, a title, a quiet caption and a switch. */
/** A settings row that does something rather than switching something. */
/**
 * Whether the services' links open in YouCloud. Shared from their apps ("Поделиться" →
 * YouCloud) they always do. Tapped anywhere else they do once Android is allowed to send them
 * here: the domains aren't ours to verify, so it is the listener who adds them, on the app's
 * "Open by default" screen, which this opens. How many are added is read again on coming back.
 */
@Composable
private fun LinksSettingsCard() {
    val context = LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var counted by remember { mutableStateOf(linkHostsAllowed(context)) }
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) counted = linkHostsAllowed(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val (allowed, total) = counted
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceContainer))
    ) {
        SettingsActionRow(
            icon = Icons.Default.Link,
            title = tr("Открывать ссылки сервисов"),
            subtitle = when {
                total == 0 -> tr("Ссылки SoundCloud, Яндекс Музыки и YouTube открываются в YouCloud")
                allowed == 0 -> tr("Сейчас ссылки открываются в браузере. Нажмите и добавьте адреса — или делитесь ссылкой из приложения сервиса в YouCloud")
                allowed < total -> tr("Добавлено адресов: %s из %s. Нажмите, чтобы добавить остальные", allowed, total)
                else -> tr("Все ссылки SoundCloud, Яндекс Музыки и YouTube открываются в YouCloud")
            },
            onClick = {
                val intent = Intent(
                    android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                    android.net.Uri.parse("package:${context.packageName}")
                )
                runCatching { context.startActivity(intent) }
                    .onFailure {
                        context.startActivity(
                            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
                        )
                    }
            }
        )
    }
}

/** How many of the link addresses the app asks for Android sends here, of how many. */
private fun linkHostsAllowed(context: Context): Pair<Int, Int> {
    val manager = context.getSystemService(android.content.pm.verify.domain.DomainVerificationManager::class.java)
        ?: return 0 to 0
    val hosts = runCatching { manager.getDomainVerificationUserState(context.packageName)?.hostToStateMap }
        .getOrNull().orEmpty()
    val allowed = hosts.count { it.value != android.content.pm.verify.domain.DomainVerificationUserState.DOMAIN_STATE_NONE }
    return allowed to hosts.size
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsIcon(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A settings row choosing one of a few: its title over the choices, side by side. */
@Composable
private fun SettingsChoiceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsIcon(icon)
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        SegmentedControl(
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChanged = onSelect,
            modifier = Modifier.padding(start = 56.dp),
            height = 44.dp,
            textStyle = MaterialTheme.typography.labelLarge
        )
    }
}

/** A settings row's glyph, on the tinted disc every row of the settings has. */
@Composable
private fun SettingsIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(22.dp)
        )
    }
}

/** A settings row that only says what the rows under it are about: no switch, nothing to tap. */
@Composable
private fun SettingsInfoRow(icon: ImageVector, title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsIcon(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsIcon(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchScreen(
    // How far the dock has gone down out of the way, shared with the mini player over it.
    dockHidden: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    // "Поиск"; or, picking for the profile's showcase, what is being picked.
    title: String,
    allowMultiSelect: Boolean = true,
    query: String,
    tracks: List<SoundCloudTrack>,
    favorites: List<FavoriteTrack>,
    currentTrackId: Long?,
    downloadProgress: DownloadProgressOf = NoDownloadProgress,
    isPlaying: Boolean = false,
    isLoading: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onPlayTrack: (SoundCloudTrack) -> Unit,
    onFavoriteClick: (SoundCloudTrack) -> Unit,
    source: SearchSource,
    sources: List<SearchSource>,
    onSearchSourceChanged: (SearchSource) -> Unit,
    yandexQuery: String,
    yandexTracks: List<SoundCloudTrack>,
    yandexLoading: Boolean,
    yandexError: String?,
    onYandexQueryChange: (String) -> Unit,
    ytSearch: CatalogSearchState,
    onYtQueryChange: (String) -> Unit,
    spotifySearch: CatalogSearchState = CatalogSearchState(),
    onSpotifyQueryChange: (String) -> Unit = {},
    albums: List<SoundCloudPlaylist> = emptyList(),
    playlists: List<SoundCloudPlaylist> = emptyList(),
    artists: List<SoundCloudUser> = emptyList(),
    yandexAlbums: List<SoundCloudPlaylist> = emptyList(),
    yandexPlaylists: List<SoundCloudPlaylist> = emptyList(),
    yandexArtists: List<SoundCloudUser> = emptyList(),
    onOpenArtist: (SoundCloudUser) -> Unit = {},
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    openedPlaylist: SoundCloudPlaylist? = null,
    isPlaylistLoading: Boolean = false,
    playlistError: String? = null,
    onOpenPlaylist: (SoundCloudPlaylist) -> Unit = {},
    onClosePlaylist: () -> Unit = {},
    onPlayPlaylistTrack: (SoundCloudTrack, List<SoundCloudTrack>) -> Unit = { _, _ -> }
) {
    val focusRequester = remember { FocusRequester() }
    val haptic = LocalHapticFeedback.current
    // Hoisted, one per service, so that coming back from an album lands where the list was left.
    val listStates = remember { SearchSource.entries.associateWith { androidx.compose.foundation.lazy.LazyListState() } }
    val isFieldShown by rememberUpdatedState(openedPlaylist == null)

    // An album or a playlist opened from the results stands over them, and pulled down uncovers
    // them, not home: in their place it showed home under the pull, then search came in afresh.
    // Covered, the results aren't drawn; pulled, they are there under the finger.
    var setPulled by remember { mutableStateOf(false) }
    LaunchedEffect(openedPlaylist == null) { if (openedPlaylist == null) setPulled = false }
    val resultsShown = { openedPlaylist == null || setPulled }

    // A service signed out of meanwhile hands search to the first one connected.
    val activeSource = if (source in sources) source else sources.first()
    LaunchedEffect(activeSource, source) {
        if (activeSource != source) onSearchSourceChanged(activeSource)
    }
    val ytPage = ytSearch.page
    fun resultsOf(of: SearchSource) = when (of) {
        SearchSource.SOUNDCLOUD -> SearchResults(query, tracks, isLoading, errorMessage, albums, playlists, artists)
        SearchSource.YANDEX -> SearchResults(
            yandexQuery, yandexTracks, yandexLoading, yandexError, yandexAlbums, yandexPlaylists, yandexArtists
        )
        SearchSource.YOUTUBE -> SearchResults(
            ytSearch.query,
            ytPage?.tracks.orEmpty(),
            ytSearch.loading,
            ytSearch.error,
            ytPage?.albums.orEmpty(),
            ytPage?.playlists.orEmpty(),
            ytPage?.artists.orEmpty()
        )
        SearchSource.SPOTIFY -> SearchResults(
            spotifySearch.query,
            spotifySearch.page?.tracks.orEmpty(),
            spotifySearch.loading,
            spotifySearch.error,
            spotifySearch.page?.albums.orEmpty(),
            spotifySearch.page?.playlists.orEmpty(),
            spotifySearch.page?.artists.orEmpty()
        )
    }
    fun search(on: SearchSource, text: String) = when (on) {
        SearchSource.SOUNDCLOUD -> onQueryChange(text)
        SearchSource.YANDEX -> onYandexQueryChange(text)
        SearchSource.YOUTUBE -> onYtQueryChange(text)
        SearchSource.SPOTIFY -> onSpotifyQueryChange(text)
    }
    val activeQuery = resultsOf(activeSource).query
    // The keyboard comes up by itself only for a search not yet typed: opened on results — coming
    // back from an artist, or under one being pulled off — it came up over them for nothing.
    val isPageUnder = LocalPageUnder.current
    val typingFirst by rememberUpdatedState(activeQuery.isBlank())
    LaunchedEffect(Unit) {
        if (isPageUnder) return@LaunchedEffect
        kotlinx.coroutines.delay(100)
        // The field isn't composed while an album is open, and focusing a detached requester throws.
        if (isFieldShown && typingFirst) focusRequester.requestFocus()
    }
    val favoritesMap = remember(favorites) { favorites.associateBy { it.id } }

    // The services side by side, a page each; the one come to rest is the one searched.
    val sourcePager = rememberPagerState(initialPage = sources.indexOf(activeSource).coerceAtLeast(0)) { sources.size }
    val scope = rememberCoroutineScope()
    LaunchedEffect(sourcePager.settledPage, sources) {
        val settled = sources.getOrNull(sourcePager.settledPage) ?: return@LaunchedEffect
        if (settled != activeSource) onSearchSourceChanged(settled)
    }
    LaunchedEffect(activeSource, sources) {
        val index = sources.indexOf(activeSource)
        if (index >= 0 && index != sourcePager.currentPage && !sourcePager.isScrollInProgress) {
            sourcePager.scrollToPage(index)
        }
    }
    // The neighbours search what was typed too, once typing pauses, so a swipe finds their
    // results already there.
    LaunchedEffect(activeQuery, sources) {
        kotlinx.coroutines.delay(700)
        sources.filter { it != activeSource && resultsOf(it).query != activeQuery }.forEach { search(it, activeQuery) }
    }

    val backdrop = LocalFrostSources.current
    val results = rememberFrostSource()
    val tabsShown = sources.size > 1
    val playerShown = currentTrackId != null
    // Sideways the results have the left to themselves; the bar, the field, the services and the
    // mini player are in a pane on the right, under the thumb.
    val landscape = isLandscape()
    // Scrolled down the results, the dock goes down out of the way; a good stretch back up brings it
    // back. Not sideways, where it has a pane of its own, nor while the keyboard is up for typing.
    val imeVisible = WindowInsets.isImeVisible
    // The keyboard put away — by back, by the app going to the background — takes the field's
    // focus with it, and its ring. Kept, the field had the keyboard up again every time the app
    // came back to the front, a track from search long playing.
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var hadKeyboard by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (imeVisible) {
            hadKeyboard = true
        } else if (hadKeyboard) {
            hadKeyboard = false
            focusManager.clearFocus()
        }
    }
    // Gone to the background, the screen sees no more frames and the keyboard going away goes
    // unnoticed: the focus goes as the app does.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) focusManager.clearFocus(force = true)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val dockHide = rememberSearchDockHide(dockHidden)
    val multiSelect = rememberTrackMultiSelectState(resetKey = allowMultiSelect, playerOpen = LocalPlayerOpen.current || openedPlaylist != null)
    val batchPicker = LocalPlaylistBatchPicker.current
    var showBatchPlaylistSheet by remember { mutableStateOf(false) }
    val activeTracks = resultsOf(activeSource).tracks
    LaunchedEffect(multiSelect.isActive) {
        if (multiSelect.isActive) {
            focusManager.clearFocus(force = true)
            dockHide.show()
        }
    }
    val dockMayHide = !landscape && !imeVisible && !multiSelect.isActive
    androidx.compose.runtime.SideEffect { dockHide.enabled = dockMayHide }
    LaunchedEffect(Unit) { dockHidden.snapTo(0f) }
    LaunchedEffect(dockMayHide) { if (!dockMayHide) dockHide.show() }
    // Room at the bottom of each list for what floats over its end: the tabs, the mini player.
    val bottomRoom = if (landscape) {
        24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        dockedPageRoom(tabs = tabsShown, player = playerShown)
    }

    // Search stands on the moving backdrop: its fields, rows and tabs are glass, and the page is a
    // pane of glass as every page over home is — pulled down, it closes, with no back button.
    androidx.compose.runtime.CompositionLocalProvider(LocalGlass provides true) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithContent { if (resultsShown()) drawContent() }
            // Its glass not blurred on the backdrop while it isn't drawn (see glassShown).
            .glassShown { if (resultsShown()) 1f else 0f }
            .then(if (openedPlaylist != null) Modifier.clearAndSetSemantics { } else Modifier)
            .pullToClose(onBack)
            .pageGlass(MaterialTheme.colorScheme.background)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .statusBarsPadding()
                .then(if (landscape) Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start)) else Modifier)
        ) {
            if (!landscape) {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    PageTitle(title)
                }
            }
            HorizontalPager(
                state = sourcePager,
                // A swipe off a carousel's end turns the services at its own speed.
                pageNestedScrollConnection = rememberServicePageConnection(sourcePager),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .settlesPages(sourcePager)
                    // Above the keyboard: without it the last result sits under it with no way
                    // to scroll to it.
                    .imePadding()
                    // Which way the results are scrolled, for the dock to go or come back.
                    .nestedScroll(dockHide)
                    // The results, recorded for the tabs floating over their end.
                    .frostSource(results),
                key = { sources.getOrNull(it) ?: "missing-source-$it" },
                beyondViewportPageCount = 1,
                flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                    state = sourcePager,
                    snapPositionalThreshold = 0.3f,
                    snapAnimationSpec = ServicePageSpring
                )
            ) { page ->
                val pageSource = sources.getOrNull(page) ?: return@HorizontalPager
                // The service shown is composed at once; those beside it, there to be swiped to, once
                // search has come in — or as a swipe toward them begins. Composed together, search
                // came in on one frame of 35 ms; a couple of frames later, their own long frame fell
                // in the middle of its coming in.
                var composed by remember { mutableStateOf(page == sourcePager.currentPage) }
                if (!composed) {
                    LaunchedEffect(Unit) {
                        kotlinx.coroutines.withTimeoutOrNull(NeighbourServiceDelayMs) {
                            snapshotFlow { sourcePager.isScrollInProgress }.first { it }
                        }
                        composed = true
                    }
                    return@HorizontalPager
                }
                SearchResultsList(
                    source = pageSource,
                    results = resultsOf(pageSource),
                    listState = listStates.getValue(pageSource),
                    favoritesMap = favoritesMap,
                    currentTrackId = currentTrackId,
                    downloadProgress = downloadProgress,
                    isPlaying = isPlaying,
                    hasMore = hasMore && pageSource == activeSource,
                    isLoadingMore = isLoadingMore && pageSource == activeSource,
                    bottomRoom = bottomRoom,
                    allowMultiSelect = allowMultiSelect,
                    multiSelect = multiSelect,
                    onPlayTrack = onPlayTrack,
                    onFavoriteClick = onFavoriteClick,
                    onOpenArtist = onOpenArtist,
                    onOpenPlaylist = onOpenPlaylist,
                    onLoadMore = onLoadMore,
                    onRetry = { search(pageSource, resultsOf(pageSource).query) },
                    modifier = Modifier.graphicsLayer {
                        // The page going sinks back a little, the one coming rises from it.
                        val away = ((sourcePager.currentPage - page) + sourcePager.currentPageOffsetFraction)
                            .absoluteValue.coerceIn(0f, 1f)
                        val scale = 1f - 0.05f * away
                        scaleX = scale
                        scaleY = scale
                        // Off to the side, not drawn: see the pages of home.
                        alpha = if (away >= 1f) 0f else 1f - 0.4f * away
                    }
                )
            }
        }

        if (landscape) {
            Box(
                modifier = Modifier
                    .width(LandscapePaneWidth)
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                    .padding(horizontal = 16.dp)
            ) {
                PageTitle(title)
            }
        }
        }

        // The field and, when there is a choice, the services, down where the thumb is: on the
        // keyboard's top edge while it is up, at the bottom of the screen when it isn't; sideways,
        // at the foot of the pane on the right. While multi-selecting tracks, the quick-add thumb
        // action bar takes the bottom spot cleanly.
        androidx.compose.runtime.CompositionLocalProvider(LocalFrostSources provides backdrop + results) {
            AnimatedVisibility(
                visible = !multiSelect.isActive,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(200)),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(150)),
                modifier = Modifier
                    .align(if (landscape) Alignment.BottomEnd else Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                    .then(
                        if (landscape) {
                            Modifier
                                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                                .width(LandscapePaneWidth)
                        } else {
                            Modifier
                        }
                    )
                    // Gone down out of the way, as far as it stands over the foot, and faded:
                    // placed and drawn so, frame by frame, nothing composed again.
                    .offset { IntOffset(0, (searchDockHeight(tabsShown).toPx() + 24.dp.toPx()).times(dockHidden.value).roundToInt()) }
                    .graphicsLayer { alpha = 1f - dockHidden.value }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(SearchDockGap)) {
                    SearchField(
                        query = activeQuery,
                        onQueryChange = { newQuery -> search(activeSource, newQuery) },
                        focusRequester = focusRequester
                    )
                    if (tabsShown) SearchSourceTabs(
                        labels = sources.map { option ->
                            when (option) {
                                SearchSource.SOUNDCLOUD -> "SoundCloud"
                                SearchSource.YANDEX -> if (sources.size > 2) tr("Яндекс") else tr("Яндекс Музыка")
                                SearchSource.YOUTUBE -> if (sources.size > 2) "YouTube" else "YouTube Music"
                                SearchSource.SPOTIFY -> "Spotify"
                            }
                        },
                        pager = sourcePager,
                        onSelect = { index ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch { sourcePager.animateScrollToPage(index, animationSpec = ServicePageSpring) }
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = multiSelect.isActive,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
                modifier = thumbBarPlacement()
            ) {
                Box(modifier = glassFade(enter = tween(220), exit = tween(160))) {
                    MultiSelectActionBar(
                        selectedCount = multiSelect.selectedCount,
                        totalCount = activeTracks.size,
                        allSelected = multiSelect.isAllSelected(activeTracks),
                        onCancel = { multiSelect.exit() },
                        onToggleAll = { multiSelect.toggleAll(activeTracks) },
                        onAddToPlaylist = { showBatchPlaylistSheet = true }
                    )
                }
            }
        }
    }
    if (showBatchPlaylistSheet && batchPicker != null) {
        val picked = multiSelect.selectedInOrder(activeTracks)
        BatchAddToPlaylistSheet(
            selectedTracks = picked,
            playlists = batchPicker.playlists,
            onDismiss = { showBatchPlaylistSheet = false },
            onAddTracksToPlaylist = { target, tracksToAdd ->
                batchPicker.onAddTracks(target, tracksToAdd)
                multiSelect.exit()
            },
            onCreatePlaylistAndAdd = { name, tracksToAdd ->
                batchPicker.onCreateAndAdd(name, tracksToAdd)
                multiSelect.exit()
            }
        )
    }
    if (openedPlaylist != null) {
        // A touch on it stops there: none reaches the results under it. Its pull is its own, told
        // here rather than to the screens: what it uncovers is search, not home.
        Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) { }) {
            androidx.compose.runtime.CompositionLocalProvider(LocalPagePulled provides { setPulled = it }) {
                SetDetailContent(
                    playlist = openedPlaylist,
                    subtitle = openedPlaylist.user?.username.orEmpty(),
                    isLoading = isPlaylistLoading,
                    error = playlistError,
                    onRetry = { onOpenPlaylist(openedPlaylist) },
                    favorites = favorites,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    downloadProgress = downloadProgress,
                    onBack = onClosePlaylist,
                    onPlayTrack = { track -> onPlayPlaylistTrack(track, openedPlaylist.tracks) },
                    onFavoriteClick = onFavoriteClick,
                    onArtistClick = onOpenArtist
                )
            }
        }
    }
    }
}

// How long after search comes in the services beside the one shown are composed.
private const val NeighbourServiceDelayMs = 450L

/**
 * Search's dock taken out of the way of the results and brought back. Scrolled down a little, the
 * field and the services go down and fade, the mini player alone left at the foot. A flick back up
 * in passing doesn't bring them back, a good stretch up does — or the top of the list. [hidden]
 * goes 0 to 1 on a spring, and is read only as the dock and the mini player are placed and drawn.
 */
private class SearchDockHide(
    private val hidden: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val hideAfter: Float,
    private val showAfter: Float
) : NestedScrollConnection {
    var enabled = true
    private var down = 0f
    private var up = 0f
    private var target = 0f

    fun show() = go(0f)

    private fun go(to: Float) {
        down = 0f
        up = 0f
        if (target == to) return
        target = to
        scope.launch { hidden.animateTo(to, spring(dampingRatio = 1f, stiffness = 420f)) }
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        when {
            !enabled -> Unit
            // Pulled on at the top, or a fling up come to the top: all of it in view again.
            available.y > 0f -> go(0f)
            consumed.y < 0f -> {
                up = 0f
                down -= consumed.y
                if (down > hideAfter) go(1f)
            }
            consumed.y > 0f -> {
                down = 0f
                up += consumed.y
                if (up > showAfter) go(0f)
            }
        }
        return Offset.Zero
    }
}

// Down this far, the dock goes; back up this far, it comes back.
private val SearchDockHideAfter = 48.dp
private val SearchDockShowAfter = 220.dp

@Composable
private fun rememberSearchDockHide(hidden: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>): SearchDockHide {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    return remember(hidden, scope, density) {
        with(density) { SearchDockHide(hidden, scope, SearchDockHideAfter.toPx(), SearchDockShowAfter.toPx()) }
    }
}

/** One service's results, as a search page shows them. */
private class SearchResults(
    val query: String,
    val tracks: List<SoundCloudTrack>,
    val loading: Boolean,
    val error: String?,
    val albums: List<SoundCloudPlaylist>,
    val playlists: List<SoundCloudPlaylist>,
    val artists: List<SoundCloudUser>
)

/**
 * A page of search: one service's best result, artists, albums, playlists and tracks, laid out as
 * home's shelves are — each under its name with its place by it, the playlists as pages of two
 * collections, the best result a collection larger than the rest. The albums keep their carousel;
 * the tracks stay a list, the one that goes on loading as it is scrolled, each with its heart.
 */
@Composable
private fun SearchResultsList(
    source: SearchSource,
    results: SearchResults,
    listState: androidx.compose.foundation.lazy.LazyListState,
    favoritesMap: Map<Long, FavoriteTrack>,
    currentTrackId: Long?,
    downloadProgress: DownloadProgressOf,
    isPlaying: Boolean,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    bottomRoom: Dp,
    allowMultiSelect: Boolean,
    multiSelect: TrackMultiSelectState,
    onPlayTrack: (SoundCloudTrack) -> Unit,
    onFavoriteClick: (SoundCloudTrack) -> Unit,
    onOpenArtist: (SoundCloudUser) -> Unit,
    onOpenPlaylist: (SoundCloudPlaylist) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val openTrackMenu = LocalOpenTrackMenu.current
    val topResult = remember(results.query, results.albums, results.playlists) {
        pickTopResult(results.query, results.albums, results.playlists)
    }
    // The playlists as home's collections are, worked out again only when they change.
    val playlistItems = remember(results.playlists) {
        results.playlists.map { playlist ->
            HeroItem(
                key = "search-set-${playlist.id}",
                title = playlist.title ?: tr("Без названия"),
                subtitle = listOfNotNull(
                    playlist.user?.username,
                    playlist.trackCount.takeIf { it > 0 }?.let { plural(it, tr("трек"), tr("трека"), tr("треков")) }
                ).joinToString(" · ").ifEmpty { setCaption(playlist) },
                artworkUrl = playlist.displayArtworkUrl,
                icon = Icons.AutoMirrored.Filled.QueueMusic,
                source = "set-${playlist.id}",
                onClick = { onOpenPlaylist(playlist) }
            )
        }
    }
    // Shelves go edge to edge as home's do; the rest keeps to a margin of its own.
    val margin = Modifier.padding(horizontal = 16.dp)
    // Sized from the screen's width rather than measured: the results' height follows the keyboard
    // frame by frame as it comes up, and measured (see SizedShelves), the page was composed anew on
    // every one of those frames.
    val configuration = LocalConfiguration.current
    val sideways = isLandscape()
    val metrics = remember(configuration.screenWidthDp, configuration.screenHeightDp, sideways) {
        val width = configuration.screenWidthDp.dp - if (sideways) LandscapePaneWidth else 0.dp
        ShelfMetrics(width, configuration.screenHeightDp.dp)
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalShelfMetrics provides metrics) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomRoom)
    ) {
        if (results.loading) {
            item(key = "search-loading") {
                LoadingBlock(modifier = margin.padding(top = 16.dp), height = 120.dp)
            }
        }

        if (results.error != null) {
            // With nothing found over it, down by the search field: under the thumb, as the
            // field is. Over results found before, at their top.
            val alone = results.tracks.isEmpty() && results.albums.isEmpty() &&
                results.playlists.isEmpty() && results.artists.isEmpty()
            item(key = "search-error") {
                Box(
                    modifier = (if (alone) Modifier.fillParentMaxHeight() else Modifier).then(margin).padding(top = 16.dp, bottom = 8.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    TroubleNote(text = results.error, title = tr("Поиск не прошёл"), onAction = onRetry)
                }
            }
        }

        if (topResult != null) {
            item(key = "search-top-result") {
                SearchBest(set = topResult, onOpen = { onOpenPlaylist(topResult) })
            }
        }

        if (results.artists.isNotEmpty()) {
            item(key = "search-artists") {
                val row = rememberLazyListState()
                Column(modifier = Modifier.padding(top = ShelfTop)) {
                    ShelfHeader(
                        title = tr("Исполнители"),
                        count = null,
                        position = rememberShelfPosition(row, results.artists.size)
                    )
                    ArtistRow(artists = results.artists, onOpen = onOpenArtist, state = row, edge = ShelfEdge)
                }
            }
        }

        if (results.albums.isNotEmpty()) {
            item(key = "search-albums") {
                Column(modifier = Modifier.padding(top = ShelfTop)) {
                    ShelfHeader(title = tr("Альбомы"), count = null)
                    AlbumCarousel(
                        albums = results.albums.map { album ->
                            CarouselAlbum(
                                key = album.id,
                                title = album.title ?: tr("Без названия"),
                                subtitle = album.user?.username.orEmpty(),
                                caption = setCaption(album),
                                artworkUrl = album.displayArtworkUrl,
                                onClick = { onOpenPlaylist(album) }
                            )
                        },
                        modifier = margin.padding(top = 8.dp)
                    )
                }
            }
        }

        if (playlistItems.isNotEmpty()) {
            item(key = "search-playlists") {
                val pages = rememberPagerState { (playlistItems.size + 1) / 2 }
                Column(modifier = Modifier.padding(top = ShelfTop)) {
                    ShelfHeader(
                        title = tr("Плейлисты и сборники"),
                        count = null,
                        position = rememberShelfPosition(pages)
                    )
                    ShelfBlocks(playlistItems, pages, round = false)
                }
            }
        }

        if (results.tracks.isNotEmpty()) {
            val hasOtherSections = results.albums.isNotEmpty() || results.playlists.isNotEmpty() || results.artists.isNotEmpty() || topResult != null
            if (hasOtherSections || (allowMultiSelect && !multiSelect.isActive)) {
                item(key = "search-tracks-header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = if (hasOtherSections) ShelfTop else 12.dp,
                                bottom = 4.dp,
                                end = 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            ShelfHeader(title = tr("Треки"), count = null)
                        }
                        if (allowMultiSelect && !multiSelect.isActive) {
                            MultiSelectEntryButton(onClick = { multiSelect.enter() })
                        }
                    }
                }
            } else {
                item(key = "search-tracks-gap") { Spacer(modifier = Modifier.height(20.dp)) }
            }
            val showLoadMore = hasMore && !results.loading
            val rowCount = results.tracks.size + if (showLoadMore) 1 else 0
            itemsIndexed(
                results.tracks,
                key = { _, track -> "${source.name}-search-${track.id}" }
            ) { index, track ->
                val favorite = favoritesMap[track.id]
                val selecting = multiSelect.isActive
                Box(modifier = margin) {
                    TrackCard(
                        track = track,
                        isFavorite = favorite != null,
                        isSelected = track.id == currentTrackId,
                        downloadState = favorite?.downloadState,
                        progress = { downloadProgress[track.id] },
                        isPlaying = isPlaying,
                        onClick = {
                            if (selecting) multiSelect.toggle(track) else onPlayTrack(track)
                        },
                        onFavoriteClick = { onFavoriteClick(track) },
                        onLongClick = when {
                            selecting -> { { multiSelect.toggle(track) } }
                            allowMultiSelect -> {
                                {
                                    openTrackMenu(
                                        track,
                                        TrackMenuExtra(
                                            onSelectForMultiPick = { multiSelect.enter(track) },
                                            selectSubtitle = tr("Добавить несколько в плейлист")
                                        )
                                    )
                                }
                            }
                            else -> null
                        },
                        checked = if (selecting) multiSelect.isSelected(track.id) else null,
                        position = groupPosition(index, rowCount)
                    )
                }
            }
            if (showLoadMore) {
                item(key = "search-load-more") {
                    Box(modifier = margin) {
                        LoadMoreRow(
                            isLoading = isLoadingMore,
                            onClick = onLoadMore,
                            position = groupPosition(rowCount - 1, rowCount)
                        )
                    }
                }
            }
        } else if (!results.loading && results.query.isNotBlank() && results.error == null &&
            results.albums.isEmpty() && results.playlists.isEmpty() && results.artists.isEmpty()
        ) {
            item(key = "search-empty") {
                Box(modifier = margin.padding(top = 20.dp)) { EmptyState(tr("Ничего не нашлось.")) }
            }
        }
    }
    }
}

/**
 * Search's best result as a collection of home's, larger than the rest: its cover, and beside it
 * what it is — singled out by name — its title and whose it is. A tap opens it, as any cover does.
 */
@Composable
private fun SearchBest(set: SoundCloudPlaylist, onOpen: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val cover = (LocalShelfMetrics.current.blockCover * 1.25f).coerceAtMost(180.dp)
    val currentOnOpen by rememberUpdatedState(onOpen)
    val item = remember(set) {
        HeroItem(
            key = "search-best-${set.id}",
            title = set.title ?: tr("Без названия"),
            subtitle = null,
            artworkUrl = set.displayArtworkUrl,
            icon = Icons.Default.Album,
            source = "set-${set.id}",
            onClick = { currentOnOpen() }
        )
    }
    // YouTube Music doesn't say how many tracks a set has until it is opened.
    val whose = listOfNotNull(
        set.user?.username,
        set.trackCount.takeIf { it > 0 }?.let { plural(it, tr("трек"), tr("трека"), tr("треков")) }
    ).joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ShelfEdge, top = 20.dp, end = ShelfEdge)
            .clickable(interactionSource = interaction, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                item.onClick()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ShelfCover(
            item = item,
            size = cover,
            modifier = Modifier
                .size(cover)
                .pressMorph(interaction, corner = 30.dp, pressedCorner = cover / 2)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = tr("Лучший результат").uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
                color = PanelColors.accent,
                maxLines = 1
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOf(setCaption(set), whose).filter { it.isNotBlank() }.joinToString("\n"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * The services a search can ask, on a strip of glass at the bottom — over the keyboard while
 * typing. The lit pill rides along with the pages as they are swiped. The friends' dock has them
 * too, a tab with a count ([badges]) of what waits there.
 */
@Composable
internal fun SearchSourceTabs(
    labels: List<String>,
    pager: androidx.compose.foundation.pager.PagerState,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    badges: List<Int> = emptyList()
) {
    val spans = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val density = LocalDensity.current
    val accent = PanelColors.accent
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SearchTabsHeight)
            .frosted(CircleShape, PanelColors.container.copy(alpha = GlassAlpha))
            .padding(6.dp)
    ) {
        // The pill, between the tabs the pages are between.
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .drawBehind {
                    val position = (pager.currentPage + pager.currentPageOffsetFraction)
                        .coerceIn(0f, (labels.size - 1).toFloat())
                    val from = spans[kotlin.math.floor(position).toInt()] ?: return@drawBehind
                    val to = spans[kotlin.math.ceil(position).toInt()] ?: from
                    val t = position - kotlin.math.floor(position)
                    val left = from.first + (to.first - from.first) * t
                    val width = from.second + (to.second - from.second) * t
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(left, 0f),
                        size = androidx.compose.ui.geometry.Size(width, size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f)
                    )
                }
                .fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxSize()) {
            labels.forEachIndexed { index, label ->
                // Derived: read straight, the swipe's every frame composed the tabs again.
                val lit by remember(pager, index) {
                    androidx.compose.runtime.derivedStateOf {
                        kotlin.math.abs(pager.currentPage + pager.currentPageOffsetFraction - index) < 0.5f
                    }
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onGloballyPositioned { spans[index] = it.positionInParent().x to it.size.width.toFloat() }
                        .clip(CircleShape)
                        .clickable { onSelect(index) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (lit) PanelColors.onAccent else PanelColors.content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val badge = badges.getOrNull(index) ?: 0
                    if (badge > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (lit) PanelColors.onAccent else PanelColors.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = badge.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (lit) PanelColors.accent else PanelColors.onAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

internal val SearchTabsHeight = 56.dp
internal val SearchFieldHeight = 60.dp
internal val SearchDockGap = 8.dp

// The field and the tabs under it, with the gap above the keyboard (or the screen's foot). The
// friends' page has the same dock.
internal fun searchDockHeight(tabs: Boolean): Dp =
    12.dp + SearchFieldHeight + (if (tabs) SearchDockGap + SearchTabsHeight else 0.dp)

/**
 * Room under the last row of a page with search's dock at its foot (the field, the tabs) and the
 * mini player standing on it: the gesture bar under both counted in — left out, the row ended
 * exactly where the mini player began — and a gap over them.
 */
@Composable
internal fun dockedPageRoom(tabs: Boolean = true, player: Boolean = LocalNowPlaying.current.trackId != null): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        24.dp + searchDockHeight(tabs) + (if (player) MiniPlayerHeight + 12.dp else 0.dp)

// The mini player's height, with its padding, for what must leave room for it.
internal val MiniPlayerHeight = 72.dp

/** Whether the phone is on its side: the screens then put their controls in a pane on the right. */
@Composable
@androidx.compose.runtime.ReadOnlyComposable
internal fun isLandscape(): Boolean =
    LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

// Sideways, the pane on the right a screen's controls go in, under the thumb, the mini player at its
// foot; and the room kept for it there.
internal val LandscapePaneWidth = 400.dp
private val PaneMiniPlayerRoom = MiniPlayerHeight + 16.dp + 16.dp

/**
 * Sideways, a list of settings or playlists across the whole width is hard to read: it keeps to a
 * column clear of the pane on the right, where the mini player is.
 */
@Composable
private fun Modifier.readableSideways(): Modifier =
    if (isLandscape()) {
        this
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
            .padding(end = LandscapePaneWidth - 80.dp)
    } else {
        this
    }

/** Set for a collection's header drawn in the side pane rather than on top of its list. */
private val LocalHeaderPane = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * A collection's screen (an album, a playlist, a mix, an artist): upright, its [header] tops the
 * list and scrolls away with it; sideways, the list takes the left and the header stands in a pane
 * on the right, under the thumb, with the mini player at its foot.
 */
@Composable
private fun DetailFrame(
    listState: androidx.compose.foundation.lazy.LazyListState,
    bottomPadding: Dp,
    header: @Composable () -> Unit,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    if (isLandscape()) {
        Row(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start)),
                // Nothing of the bar above is over the list (its actions are over the pane); the
                // mini player is in the pane, not over the list.
                contentPadding = PaddingValues(
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp,
                    bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ),
                content = content
            )
            androidx.compose.runtime.CompositionLocalProvider(LocalHeaderPane provides true) {
                Box(modifier = Modifier.width(LandscapePaneWidth).fillMaxHeight()) { header() }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // Over the system's bar as well: the toolbar and the mini player stand on it.
            contentPadding = PaddingValues(bottom = bottomPadding + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
        ) {
            item(key = "detail-hero") { header() }
            content()
        }
    }
}

/**
 * A collection's header as a side pane: its picture filling the pane's top and fading into the
 * page, [text] over its lower edge, then [actions] on the right, where the thumb is, and room below
 * for the mini player.
 */
@Composable
private fun HeaderPane(
    picture: @Composable BoxScope.() -> Unit,
    onPictureClick: (() -> Unit)?,
    text: @Composable ColumnScope.() -> Unit,
    actions: (@Composable RowScope.() -> Unit)?,
    // Kept clear at the pane's foot: adapts smoothly to whether the mini player is actually shown.
    bottomRoom: Dp = if (LocalMiniPlayerShown.current) PaneMiniPlayerRoom else 20.dp
) {
    val animatedBottomRoom by animateDpAsState(
        targetValue = bottomRoom,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "headerPaneBottomRoom"
    )
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.8f)
                .then(if (onPictureClick != null) Modifier.clickable(onClick = onPictureClick) else Modifier)
                .fadedDownward(CoverFade)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            content = picture
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.3f), 0.18f to Color.Transparent))
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.End))
                .padding(start = 20.dp, end = 16.dp, bottom = animatedBottomRoom)
        ) {
            text()
            if (actions != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        }
    }
}

/** Artists a search found: round portraits with a name, the way people show everywhere else. */
@Composable
private fun ArtistRow(
    artists: List<SoundCloudUser>,
    onOpen: (SoundCloudUser) -> Unit,
    state: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    // From the screen's edge, as home's shelves: their margin inside the row.
    edge: Dp = 0.dp
) {
    LazyRow(
        state = state,
        modifier = if (edge > 0.dp) Modifier.fillMaxWidth().nestedScroll(rememberSidewaysEdge()) else Modifier,
        contentPadding = PaddingValues(horizontal = edge),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        flingBehavior = rememberDeliberateSnapFling(state)
    ) {
        items(artists, key = { "artist-" + (it.permalinkUrl ?: it.id.toString()) }) { artist ->
            Column(
                modifier = Modifier
                    .width(96.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpen(artist) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CoverImage(url = artworkUrlForSize(artist.avatarUrl, 96.dp), size = 84.dp, shape = CircleShape)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = artist.username.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val caption = artist.followersCount?.takeIf { it > 0 }?.let { compactCount(it) }
                    ?: artist.trackCount?.takeIf { it > 0 }?.let { plural(it, tr("трек"), tr("трека"), tr("треков")) }
                if (caption != null) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * The set to single out above the results. SoundCloud's own ranking can't be trusted for this:
 * for "persona 5 music" its first album is a lullaby compilation that merely mentions "5 hours"
 * and "music". So sets are scored on how much of the query their title carries, with a bonus
 * for containing its opening words as a phrase, and only a convincing match gets the spot.
 */
private fun pickTopResult(
    query: String,
    albums: List<SoundCloudPlaylist>,
    playlists: List<SoundCloudPlaylist>
): SoundCloudPlaylist? {
    val tokens = query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return null
    val phrase = tokens.take(2).joinToString(" ")

    fun score(set: SoundCloudPlaylist): Double {
        val title = set.title?.lowercase() ?: return 0.0
        val words = title.split(Regex("[^\\p{L}\\p{N}]+")).toSet()
        val matched = tokens.count { it in words }.toDouble() / tokens.size
        val phraseBonus = if (tokens.size >= 2 && title.contains(phrase)) 0.5 else 0.0
        return matched + phraseBonus
    }

    fun best(sets: List<SoundCloudPlaylist>): SoundCloudPlaylist? =
        sets.take(8)
            .map { it to score(it) }
            .filter { it.second >= 1.0 }
            .maxWithOrNull(compareBy<Pair<SoundCloudPlaylist, Double>> { it.second }.thenBy { it.first.trackCount })
            ?.first

    return best(albums) ?: best(playlists)
}

/** "Альбом · 2017", "EP · 2020", "Плейлист · 42 трека". */
private fun setCaption(set: SoundCloudPlaylist): String {
    val kind = when (set.setType?.lowercase()) {
        "album" -> tr("Альбом")
        "ep" -> "EP"
        "single" -> tr("Сингл")
        "compilation" -> tr("Сборник")
        else -> if (set.isAlbum == true) tr("Альбом") else tr("Плейлист")
    }
    val year = set.releaseDate?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) }
    return when {
        year != null -> "$kind · $year"
        // YouTube Music doesn't say how many tracks a set has until it is opened.
        set.trackCount <= 0 -> kind
        else -> "$kind · ${plural(set.trackCount, tr("трек"), tr("трека"), tr("треков"))}"
    }
}

@Composable
private fun DownloadsScreen(
    tracks: List<FavoriteTrack>,
    folderArtworkUri: String?,
    currentTrackId: Long?,
    // The player opened over the screen: picking ends, or the first "back" from the player
    // would unpick tracks out of sight instead of closing it.
    playerOpen: Boolean = false,
    downloadProgress: DownloadProgressOf = NoDownloadProgress,
    isPlaying: Boolean = false,
    onBack: () -> Unit,
    onChangeArtwork: (String?) -> Unit,
    onPlayTrack: (FavoriteTrack) -> Unit,
    onDeleteDownloads: (List<FavoriteTrack>) -> Unit,
    onImportTracks: (List<android.net.Uri>) -> Unit,
    onReorderGroup: (ReorderMoveRequest) -> Unit = {},
    onShuffle: () -> Unit = {},
    showDebugPercentage: Boolean = false,
    downloadedPercentages: Map<Long, Int> = emptyMap()
) {
    val context = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onChangeArtwork(uri.toString())
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportTracks(uris)
        }
    }

    val albumLibrary = LocalAlbumLibrary.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val isActive = currentTrackId != null && tracks.any { it.id == currentTrackId }
    val listState = rememberLazyListState()
    val collapsed = rememberCollapsed(listState, MixCoverHeight - 140.dp)
    // The tracks asked to be deleted, until that is confirmed or called off.
    var pendingDelete by remember { mutableStateOf<List<FavoriteTrack>?>(null) }
    // The tracks picked, to delete together; null while nothing is being picked. The last one
    // unpicked ends the picking, as Android's own lists do.
    var picked by remember { mutableStateOf<Set<Long>?>(null) }
    val reorder = rememberTrackReorderState(
        lazyListState = listState,
        tracks = tracks,
        itemKey = { "downloaded-${it.id}" },
        onMove = onReorderGroup,
        resetKey = "downloads",
        playerOpen = playerOpen
    )
    val reordering = reorder.state.isActive
    // A track still downloading is neither held nor picked: there is no file yet to delete.
    val pickable = remember(tracks) { tracks.filter { it.downloadState != DownloadState.DOWNLOADING } }
    // Deleted from elsewhere meanwhile: what's gone is no longer picked.
    LaunchedEffect(pickable) {
        val ids = pickable.mapTo(HashSet()) { it.id }
        picked = picked?.filterTo(HashSet()) { it in ids }?.ifEmpty { null }
    }
    fun togglePicked(id: Long) {
        val now = picked.orEmpty()
        picked = (if (id in now) now - id else now + id).ifEmpty { null }
    }
    LaunchedEffect(playerOpen) {
        if (playerOpen) {
            picked = null
        }
    }
    BackHandler(enabled = picked != null) { picked = null }
    val picking = picked != null && !reordering
    var showMore by remember { mutableStateOf(false) }
    val importTracks = { audioPicker.launch(arrayOf("audio/*", "video/*")) }
    val artwork: @Composable BoxScope.() -> Unit = {
        if (!folderArtworkUri.isNullOrBlank()) {
            AsyncImage(
                model = folderArtworkUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            IconCover(icon = Icons.Default.Download)
        }
    }

    // A folder, opened as an album is: its cover across the top, the tracks, and under the thumb
    // its toolbar — or, while tracks are picked, theirs.
    CollectionPage(
        onBack = onBack,
        page = {
            DetailFrame(
                listState = listState,
                // The last rows clear of the toolbar (the folder's or the picked tracks') and the mini
                // player over it.
                bottomPadding = FeedBottomRoom,
                header = {
                    CoverHeader(
                        artwork = artwork,
                        kicker = tr("Папка · на устройстве"),
                        title = tr("Скачанное"),
                        subtitle = tr("Играет без сети"),
                        // The cover opens "Ещё", where changing it is.
                        onArtworkClick = { showMore = true }
                    )
                }
            ) {
                item(key = "downloads-count") {
                    CountRule(if (tracks.isEmpty()) tr("Нет треков") else plural(tracks.size, tr("трек"), tr("трека"), tr("треков")))
                }
                if (reordering && tracks.isNotEmpty()) {
                    item(key = "downloads-reorder-hint") {
                        ReorderHintLine(selectedCount = reorder.state.selectedIds.size)
                    }
                }

                if (tracks.isEmpty()) {
                    item(key = "downloads-empty") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            EmptyState(tr("Здесь появятся треки, которые ты сохранишь на устройство."))
                        }
                    }
                } else {
                    itemsIndexed(tracks, key = { _, track -> "downloaded-${track.id}" }) { _, track ->
                        val itemKey = "downloaded-${track.id}"
                        val isDraggedAnchor = reorder.state.draggedAnchorId == track.id
                        if (reordering) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .then(if (isDraggedAnchor) Modifier else Modifier.animateItem())
                            ) {
                                ReorderTrackRow(
                                    track = track,
                                    itemKey = itemKey,
                                    controller = reorder,
                                    isCurrent = track.id == currentTrackId,
                                    isPlaying = isPlaying
                                )
                            }
                        } else {
                            val canPick = track.downloadState != DownloadState.DOWNLOADING
                            val picking = picked
                            // No bin on every row: one stray tap on it threw a download away, and a column
                            // of them was all the list showed. Holding a row offers deleting instead.
                            Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                                DownloadedTrackCard(
                                    track = track,
                                    isSelected = track.id == currentTrackId,
                                    progress = { downloadProgress[track.id] },
                                    isPlaying = isPlaying,
                                    onClick = {
                                        when {
                                            picking == null -> onPlayTrack(track)
                                            canPick -> togglePicked(track.id)
                                        }
                                    },
                                    onLongClick = when {
                                        picking != null -> if (canPick) {
                                            { togglePicked(track.id) }
                                        } else {
                                            null
                                        }
                                        else -> {
                                            {
                                                openTrackMenu(
                                                    track.toSoundCloudTrack(),
                                                    TrackMenuExtra(
                                                        remoteArtworkUrl = track.artworkUrl,
                                                        onSelectForMultiPick = if (canPick) {
                                                            {
                                                                reorder.state.exit()
                                                                picked = setOf(track.id)
                                                            }
                                                        } else {
                                                            null
                                                        },
                                                        onEnterReorderMode = if (tracks.size >= 2) {
                                                            {
                                                                picked = null
                                                                reorder.state.enter()
                                                            }
                                                        } else {
                                                            null
                                                        },
                                                        onRequestDeleteDownload = if (canPick) {
                                                            { pendingDelete = listOf(track) }
                                                        } else {
                                                            null
                                                        }
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    // One still downloading keeps its progress in the mark's place.
                                    checked = picking?.let { track.id in it },
                                    showDebugPercentage = showDebugPercentage,
                                    debugPercentage = downloadedPercentages[track.id],
                                    flat = true
                                )
                            }
                        }
                    }
                }
            }

            CollapsingTopBar(title = tr("Скачанное"), collapsed = collapsed)
        }
    ) {
        // Adding from the phone is what the folder offers next; the rest is in "Ещё".
        CollectionBar(
            step = CollectionStep(StepKind.Add),
            onStep = importTracks,
            onMore = { showMore = true },
            labelled = !collapsed,
            isActive = isActive,
            isPlaying = isPlaying,
            onPlay = if (tracks.isEmpty()) null else {
                {
                    if (isActive && albumLibrary != null) albumLibrary.onTogglePlay() else onPlayTrack(tracks.first())
                }
            },
            onShuffle = if (tracks.size < 2) null else onShuffle,
            visible = !picking && !reordering
        )

        // Picking: what to do with the picked tracks, in the folder's toolbar's place.
        // The count stays put while the toolbar slides away.
        val lastCount = remember { intArrayOf(0) }
        val shownCount = picked?.size?.also { lastCount[0] = it } ?: lastCount[0]
        AnimatedVisibility(
            visible = picking,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = thumbBarPlacement()
        ) {
            Box(modifier = glassFade(enter = tween(220), exit = tween(160))) {
                val all = picked?.size == pickable.size
                PickingToolbar(
                    count = shownCount,
                    allPicked = all,
                    onCancel = { picked = null },
                    onToggleAll = { picked = if (all) null else pickable.mapTo(HashSet()) { it.id } },
                    onDelete = {
                        val ids = picked.orEmpty()
                        pendingDelete = pickable.filter { it.id in ids }.ifEmpty { null }
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = reordering,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = thumbBarPlacement()
        ) {
            Box(modifier = glassFade(enter = tween(220), exit = tween(160))) {
                ReorderBottomBar(
                    selectedCount = reorder.state.selectedIds.size,
                    totalCount = tracks.size,
                    onClearSelection = { reorder.state.clearSelection() },
                    onToggleSelectAll = { reorder.state.toggleSelectAll(tracks.map { it.id }) },
                    onDone = { reorder.state.exit() }
                )
            }
        }
    }

    if (showMore) {
        CollectionSheet(
            artwork = artwork,
            kicker = tr("Папка · на устройстве"),
            title = tr("Скачанное"),
            subtitle = if (tracks.isEmpty()) tr("Нет треков") else plural(tracks.size, tr("трек"), tr("трека"), tr("треков")),
            tiles = listOfNotNull(
                CollectionAction(
                    icon = Icons.Default.Add,
                    label = tr("Добавить"),
                    subtitle = tr("Импортировать треки и видео с устройства"),
                    onClick = importTracks
                ),
                CollectionAction(Icons.Rounded.Shuffle, tr("Вперемешку"), onClick = onShuffle).takeIf { tracks.size >= 2 },
                CollectionAction(Icons.Default.Image, tr("Обложка"), onClick = { imagePicker.launch(arrayOf("image/*")) })
            ),
            rows = listOfNotNull(
                CollectionAction(
                    icon = Icons.Rounded.SwapVert,
                    label = tr("Изменить порядок"),
                    subtitle = tr("Перетаскивать треки по одному или группой"),
                    onClick = {
                        picked = null
                        reorder.state.enter()
                    }
                ).takeIf { tracks.size >= 2 && !reordering },
                // What holding a row offers, here where it can be found.
                CollectionAction(
                    icon = Icons.Rounded.Checklist,
                    label = tr("Выбрать треки"),
                    subtitle = tr("Чтобы удалить несколько сразу"),
                    onClick = {
                        reorder.state.exit()
                        picked = emptySet()
                    }
                ).takeIf { pickable.isNotEmpty() }
            ),
            onDismiss = { showMore = false }
        )
    }

    pendingDelete?.let { doomed ->
        val single = doomed.singleOrNull()
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(tr("Удалить с устройства?")) },
            text = {
                Text(
                    if (single != null) {
                        tr("«%s» — %s. Скачанный файл удалится с телефона, в любимых трек останется.", single.title, single.displayArtist)
                    } else {
                        plural(doomed.size, tr("трек"), tr("трека"), tr("треков")) +
                            tr(": скачанные файлы удалятся с телефона, в любимых треки останутся.")
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete = null
                        picked = null
                        onDeleteDownloads(doomed)
                    }
                ) {
                    Text(tr("Удалить"))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(tr("Отмена"))
                }
            }
        )
    }
}

/** The latest distinct covers of [tracks], as many as a [CoverCollage] shows. */
private fun recentCovers(tracks: List<SoundCloudTrack>): List<String> =
    tracks.asSequence()
        .mapNotNull { it.artworkUrl?.takeIf(String::isNotBlank) }
        .distinct()
        .take(4)
        .toList()

/**
 * A folder's cover made of the covers of what is in it: four in a square once there are four,
 * otherwise the latest alone.
 */
@Composable
private fun CoverCollage(urls: List<String>, modifier: Modifier = Modifier, cellSize: Dp? = null) {
    // Asked for at the size a cell is shown when it is known: on home's stage, four 800 px covers
    // were fetched for a square of 224 dp.
    @Composable
    fun Cover(url: String, cell: Modifier) = AsyncImage(
        model = cellSize?.let { artworkUrlForSize(url, it) } ?: ArtworkUrls.highRes(url) ?: url,
        contentDescription = null,
        modifier = cell,
        contentScale = ContentScale.Crop
    )
    if (urls.size < 4) {
        urls.firstOrNull()?.let { Cover(it, modifier.fillMaxSize()) }
        return
    }
    Column(modifier = modifier.fillMaxSize()) {
        urls.take(4).chunked(2).forEach { row ->
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                row.forEach { url -> Cover(url, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

/**
 * "История": the last [com.example.myapplication.data.ListeningHistory.LIMIT] tracks listened to,
 * newest first, opened as a folder is. A track plays on through what was heard before it.
 */
@Composable
private fun HistoryScreen(
    tracks: List<SoundCloudTrack>,
    favorites: List<FavoriteTrack>,
    currentTrackId: Long?,
    downloadProgress: DownloadProgressOf = NoDownloadProgress,
    isPlaying: Boolean = false,
    onBack: () -> Unit,
    onPlayTrack: (SoundCloudTrack) -> Unit,
    onTogglePlay: () -> Unit,
    onShuffle: () -> Unit,
    onFavoriteClick: (SoundCloudTrack) -> Unit,
    onClear: () -> Unit
) {
    val listState = rememberLazyListState()
    val collapsed = rememberCollapsed(listState, MixCoverHeight - 140.dp)
    val favoritesMap = remember(favorites) { favorites.associateBy { it.id } }
    var confirmClear by remember { mutableStateOf(false) }
    // What plays goes to the top of the history once heard: the top playing is the history
    // playing, and the big button pauses it rather than starting it over.
    val topPlaying = currentTrackId != null && tracks.firstOrNull()?.id == currentTrackId
    val covers = remember(tracks) { recentCovers(tracks) }
    var showMore by remember { mutableStateOf(false) }
    val artwork: @Composable BoxScope.() -> Unit = {
        if (covers.isEmpty()) IconCover(icon = Icons.Default.History) else CoverCollage(urls = covers)
    }

    CollectionPage(
        onBack = onBack,
        page = {
            DetailFrame(
                listState = listState,
                // The last rows clear of the toolbar and the mini player over it.
                bottomPadding = FeedBottomRoom,
                header = {
                    CoverHeader(
                        artwork = artwork,
                        kicker = tr("Папка"),
                        title = tr("История"),
                        subtitle = tr("Что ты слушал, последнее сверху"),
                        onArtworkClick = if (tracks.isEmpty()) null else {
                            { showMore = true }
                        }
                    )
                }
            ) {
                item(key = "history-count") {
                    CountRule(if (tracks.isEmpty()) tr("Пока пусто") else plural(tracks.size, tr("трек"), tr("трека"), tr("треков")))
                }

                if (tracks.isEmpty()) {
                    item(key = "history-empty") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            EmptyState(tr("Здесь появятся треки, которые ты слушал."))
                        }
                    }
                } else {
                    itemsIndexed(tracks, key = { _, track -> "history-${track.id}" }) { _, track ->
                        val favorite = favoritesMap[track.id]
                        Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                            TrackCard(
                                track = track,
                                isFavorite = favorite != null,
                                isSelected = track.id == currentTrackId,
                                downloadState = favorite?.downloadState,
                                progress = { downloadProgress[track.id] },
                                isPlaying = isPlaying,
                                onClick = { onPlayTrack(track) },
                                onFavoriteClick = { onFavoriteClick(track) },
                                flat = true
                            )
                        }
                    }
                }
            }

            CollapsingTopBar(title = tr("История"), collapsed = collapsed)
        }
    ) {
        // Nothing to keep or download: "Ещё" in words, with clearing the history in it.
        CollectionBar(
            step = if (tracks.isEmpty()) null else CollectionStep(StepKind.More),
            onStep = { showMore = true },
            onMore = null,
            labelled = !collapsed,
            isActive = topPlaying,
            isPlaying = isPlaying,
            onPlay = if (tracks.isEmpty()) null else {
                { if (topPlaying) onTogglePlay() else onPlayTrack(tracks.first()) }
            },
            onShuffle = if (tracks.size < 2) null else onShuffle
        )
    }

    if (showMore) {
        CollectionSheet(
            artwork = artwork,
            kicker = tr("Папка"),
            title = tr("История"),
            subtitle = plural(tracks.size, tr("трек"), tr("трека"), tr("треков")),
            tiles = listOfNotNull(
                CollectionAction(Icons.Rounded.Shuffle, tr("Вперемешку"), onClick = onShuffle).takeIf { tracks.size >= 2 }
            ),
            rows = listOf(
                CollectionAction(
                    icon = Icons.Default.DeleteSweep,
                    label = tr("Очистить историю"),
                    subtitle = tr("Треки, любимые и скачанное останутся"),
                    onClick = { confirmClear = true },
                    danger = true
                )
            ),
            onDismiss = { showMore = false }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(tr("Очистить историю?")) },
            text = { Text(tr("Список прослушанного удалится. Сами треки, любимые и скачанное останутся.")) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClear()
                    }
                ) {
                    Text(tr("Очистить"))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(tr("Отмена"))
                }
            }
        )
    }
}

/**
 * The tracks picked in "Скачанное" and what to do with them, as home's floating toolbar is laid
 * out: how many on the panel-tone pill, with the cross that stops picking, and on the right the
 * two actions as its floating buttons — picking them all, and deleting, in the accent.
 */
@Composable
private fun PickingToolbar(
    count: Int,
    allPicked: Boolean,
    onCancel: () -> Unit,
    onToggleAll: () -> Unit,
    onDelete: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val glass = LocalGlass.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            modifier = Modifier
                .padding(end = 8.dp)
                .height(64.dp)
                .glassOr(CircleShape, PanelColors.container),
            shape = CircleShape,
            color = if (glass) Color.Transparent else PanelColors.container,
            contentColor = PanelColors.content,
            shadowElevation = if (glass) 0.dp else 6.dp
        ) {
            Row(
                modifier = Modifier.padding(start = 8.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        Icon(Icons.Default.Close, contentDescription = tr("Отменить выбор"), modifier = Modifier.size(24.dp))
                    }
                }
                Text(
                    text = tr("Выбрано: %s", count),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        val toggleFill = androidx.compose.ui.graphics.lerp(PanelColors.container, PanelColors.content, 0.08f)
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleAll()
            },
            modifier = Modifier
                .size(64.dp)
                .glassOr(RoundedCornerShape(20.dp), toggleFill),
            shape = RoundedCornerShape(20.dp),
            color = if (glass) Color.Transparent else toggleFill,
            contentColor = PanelColors.accent,
            shadowElevation = if (glass) 0.dp else 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (allPicked) Icons.Default.Deselect else Icons.Default.SelectAll,
                    contentDescription = if (allPicked) tr("Снять выбор") else tr("Выбрать все"),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onDelete()
            },
            modifier = Modifier.size(64.dp),
            shape = RoundedCornerShape(20.dp),
            color = PanelColors.accent,
            contentColor = PanelColors.onAccent,
            shadowElevation = if (glass) 0.dp else 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Delete, contentDescription = tr("Удалить выбранные"), modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun SearchLaunchCard(onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = AppShapes.extraLargeIncreased,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(26.dp))
            Text(
                text = tr("Найти трек"),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlass.current
    val fill = MaterialTheme.colorScheme.surfaceContainerHigh
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .height(SearchFieldHeight)
            .glassOr(RoundedCornerShape(30.dp), fill)
            .focusRequester(focusRequester),
        singleLine = true,
        shape = RoundedCornerShape(30.dp),
        textStyle = MaterialTheme.typography.titleMedium,
        placeholder = { Text(tr("Трек, альбом или артист")) },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = tr("Очистить"))
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = if (glass) Color.Transparent else fill,
            unfocusedContainerColor = if (glass) Color.Transparent else fill,
            // Ringed while it has the keyboard: the one outline left on glass, there to say where the
            // typing goes.
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = Color.Transparent
        )
    )
}

/**
 * A page's name at its top, large, as the account's pages have theirs: nothing to tap beside it —
 * the page closes pulled down or by the system's back, as every page over home does (see
 * pullToClose). A back button stood here, up out of the thumb's reach.
 */
@Composable
private fun PageTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.displaySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 12.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    // Deliberately the same primitive the home screen uses: the back button has to sit exactly
    // where the search button was, or entering search reads as the whole bar jumping.
    AppTopBar(
        leadingIcon = Icons.AutoMirrored.Filled.ArrowBack,
        leadingDescription = tr("Назад"),
        onLeadingClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onBack()
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = trailing
    )
}

@Composable
private fun SectionHeader(title: String, subtitle: String? = null) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MixesSection(
    mixSection: MixSection?,
    isLoading: Boolean,
    loadingMixId: String?,
    hasOauthToken: Boolean,
    errorMessage: String?,
    playingMixId: String?,
    isPlaying: Boolean,
    onOpenMix: (SoundCloudMix) -> Unit,
    onReload: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = localizedSectionTitle(mixSection?.title),
            // Only worth a second line when there's something to act on — the routine
            // "N миксов от SoundCloud" was noise on every section.
            subtitle = when {
                !hasOauthToken -> tr("Добавь OAuth-токен в настройках, чтобы увидеть персональные миксы.")
                mixSection == null && !isLoading -> tr("Подборка пока не загрузилась.")
                else -> null
            }
        )

        if (!hasOauthToken) {
            ElevatedCard(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                    Text(
                        text = tr("Открыть настройки и вставить OAuth"),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            return
        }

        // Removed LinearProgressIndicator to prevent layout jumping

        if (errorMessage != null && mixSection == null) {
            TroubleNote(text = errorMessage, onAction = onReload)
        }

        if (mixSection == null && isLoading) {
            // Placeholder tiles keep the row's height stable while loading, instead of the
            // section popping into existence and shoving the page around.
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                userScrollEnabled = false
            ) {
                items(3) {
                    Column(
                        modifier = Modifier.width(168.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(168.dp)
                                .clip(AppShapes.largeIncreased)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(14.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                    }
                }
            }
        }

        mixSection?.mixes?.let { mixes ->
            if (mixes.isEmpty()) {
                EmptyState(tr("Подборка your-moods пуста."))
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(mixes, key = { it.id }) { mix ->
                        val isMixPlaying = isPlaying && playingMixId == mix.id
                        MixCard(
                            mix = mix,
                            isLoading = loadingMixId == mix.id,
                            isMixPlaying = isMixPlaying,
                            onClick = { onOpenMix(mix) }
                        )
                    }
                }
            }
        }
    }
}

/** SoundCloud hands these section names back in English; surface them in Russian. */
private fun localizedSectionTitle(raw: String?): String = when {
    raw.isNullOrBlank() -> tr("Миксы")
    raw.contains("Station", ignoreCase = true) -> tr("Станции")
    raw.startsWith("Mixed for", ignoreCase = true) -> tr("Твои миксы")
    raw.contains("Your Mixes", ignoreCase = true) -> tr("Твои миксы")
    else -> raw
}

/** One of SoundCloud's other home rows by its name in the app's language, where it has one. */
private fun soundCloudRowTitle(section: MoreSection): String = when (section.key) {
    "personalized-tracks" -> tr("Больше того, что нравится")
    "recently-played" -> tr("Недавно слушали")
    "made-for-you" -> tr("Для тебя")
    "personalized-albums" -> tr("Альбомы для тебя")
    "daily-drops" -> tr("Свежее каждый день")
    "personalised-curated-global" -> tr("Подборки SoundCloud")
    "buzzing" -> tr("Артисты, за которыми стоит следить")
    "charts-top" -> tr("Чарты")
    "charts-trending" -> tr("В тренде")
    else -> section.title
}

private val YourMixPattern = Regex("""^Your Mix\s*(\d+)$""", RegexOption.IGNORE_CASE)

private fun localizedGenre(raw: String): String = when (raw.trim().lowercase()) {
    "all genres", "all music genres" -> tr("Все жанры")
    else -> raw
}

private fun localizedMixTitle(raw: String): String =
    YourMixPattern.find(raw.trim())?.let { tr("Твой микс %s", it.groupValues[1]) }
        // A track's station, in «Больше того, что нравится».
        ?: raw.trim().takeIf { it.startsWith(RELATED_PREFIX, ignoreCase = true) }?.let { tr("Похоже на %s", it.substring(RELATED_PREFIX.length).trim()) }
        ?: raw

private const val RELATED_PREFIX = "Related tracks:"

/**
 * An editorial mix tile: the artwork *is* the card.
 *
 * No play button — mixes are opened, and tracks are started from inside them. Playing
 * state is carried by the artwork itself: the morphing squircle blooms into a flower
 * while the mix plays, which is the app's own expressive idiom and needs no badge,
 * ring or recolour on top of it.
 *
 * Only the title sits underneath. The old subtitle was a long comma-separated artist
 * list that added a second line of noise to every tile.
 */
@Composable
private fun MixCard(
    mix: SoundCloudMix,
    isLoading: Boolean,
    isMixPlaying: Boolean,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val tileSize = 172.dp

    Column(
        modifier = Modifier
            .width(tileSize)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.size(tileSize),
            contentAlignment = Alignment.Center
        ) {
            if (mix.artworkUrl != null) {
                TrackArtwork(
                    artworkUrl = mix.artworkUrl,
                    size = tileSize,
                    isPlaying = isMixPlaying,
                    useMorphing = true
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = AppShapes.largeIncreased,
                    modifier = Modifier.size(tileSize * 0.86f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }

            if (isLoading) {
                AppLoadingIndicator(modifier = Modifier.size(48.dp))
            }
        }

        // No label: these covers are self-labelling, so a caption under the tile just
        // said the same thing twice. The Russian section header above carries the
        // context, and the morphing artwork carries the playing state.
    }
}

/**
 * Liked albums as seen from any album screen, wherever it was opened from (artist page, search),
 * and the player as those screens' big buttons work it. Provided once at the root so those
 * screens don't each thread five more parameters through.
 */
private class AlbumLibrary(
    val likedBySource: Map<String, Playlist>,
    val onToggleLike: (album: SoundCloudPlaylist, artistName: String?) -> Unit,
    val onDownload: (Playlist) -> Unit,
    // Saves the album first when it isn't in the library yet.
    val onDownloadAlbum: (album: SoundCloudPlaylist, artistName: String?) -> Unit,
    val onTogglePlay: () -> Unit,
    // With the card it is from (see MusicViewModel.playingFrom).
    val onShuffle: (List<SoundCloudTrack>, source: String?) -> Unit,
    // A mix as it is today: kept in the library or let go of, and downloaded whole.
    val onToggleMix: (mix: SoundCloudMix, title: String, tracks: List<SoundCloudTrack>) -> Unit,
    val onDownloadMix: (mix: SoundCloudMix, title: String, tracks: List<SoundCloudTrack>) -> Unit
)

private val LocalAlbumLibrary = androidx.compose.runtime.staticCompositionLocalOf<AlbumLibrary?> { null }

/**
 * Batch add-to-playlist hook provided at root [MusicScreen] so every multi-select surface
 * (Search, Albums, Mixes, Yandex/Third-party collections, Artist pages) opens the same sheet
 * without threading extra callbacks through every intermediate composable.
 */
private class PlaylistBatchPicker(
    val playlists: List<Playlist>,
    val onAddTracks: (Playlist, List<SoundCloudTrack>) -> Unit,
    val onCreateAndAdd: (String, List<SoundCloudTrack>) -> Unit
)

private val LocalPlaylistBatchPicker = androidx.compose.runtime.staticCompositionLocalOf<PlaylistBatchPicker?> { null }

private val LocalPlayerOpen = androidx.compose.runtime.compositionLocalOf { false }

/** Whether the floating mini player currently occupies space at the bottom of the screen/pane. */
private val LocalMiniPlayerShown = androidx.compose.runtime.compositionLocalOf { false }

/**
 * The next thing to do with a collection, which its toolbar says in words: save an album to the
 * library, then download it, how far that has got, and done; add tracks from the phone (to
 * "Скачанное"); "Ещё" itself when there is nothing next (a Yandex playlist, "История"), and
 * "Готово" while tracks are being taken out of a playlist.
 */
private enum class StepKind { Save, Download, Downloading, Downloaded, Add, More, Done }

private data class CollectionStep(val kind: StepKind, val saved: Int = 0, val total: Int = 0)

/**
 * Where downloading a saved playlist or liked album stands, as its toolbar says it. The tracks
 * land on the device for this playlist only; "Скачанное" does not change. Null with nothing to
 * download (files imported from the phone are on it already).
 */
private fun downloadStep(playlist: Playlist): CollectionStep? {
    val total = playlist.tracks.count { !it.urn.startsWith("local:") }
    if (total == 0) return null
    val saved = playlist.tracks.count { it.downloadState == DownloadState.DOWNLOADED && !it.urn.startsWith("local:") }
    return when {
        playlist.tracks.any { it.downloadState == DownloadState.DOWNLOADING } -> CollectionStep(StepKind.Downloading, saved, total)
        saved == total -> CollectionStep(StepKind.Downloaded)
        else -> CollectionStep(StepKind.Download)
    }
}

private fun stepLabel(step: CollectionStep): String = when (step.kind) {
    StepKind.Save -> tr("В медиатеку")
    StepKind.Download -> tr("Скачать")
    StepKind.Downloading -> tr("%s из %s", step.saved, step.total)
    StepKind.Downloaded -> tr("Скачано")
    StepKind.Add -> tr("Добавить")
    StepKind.More -> tr("Ещё")
    StepKind.Done -> tr("Готово")
}

private fun stepDescription(step: CollectionStep): String = when (step.kind) {
    StepKind.Save -> tr("Сохранить в медиатеку")
    StepKind.Download -> tr("Скачать все треки")
    StepKind.Downloading -> tr("Скачано %s из %s", step.saved, step.total)
    StepKind.Downloaded -> tr("Все треки на устройстве")
    StepKind.Add -> tr("Импортировать треки и видео с устройства")
    StepKind.More -> tr("Ещё")
    StepKind.Done -> tr("Готово")
}

/**
 * A collection's screen: its [page] on the page's glass, pulled down to close, and its [bar]
 * floating over it. The page is recorded for the bar, as home's feed is for home's toolbar: the
 * bar's glass shows the cover and the rows under it blurred, frosted as home's buttons are, rather
 * than the backdrop alone painted over them.
 */
@Composable
private fun CollectionPage(
    onBack: () -> Unit,
    page: @Composable BoxScope.() -> Unit,
    bar: @Composable BoxScope.() -> Unit
) {
    val backdrop = LocalFrostSources.current
    val pageFrost = rememberFrostSource()
    Box(
        modifier = Modifier
            .fillMaxSize()
            // No back button: pulled down, the page closes (see pullToClose).
            .pullToClose(onBack)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .frostSource(pageFrost)
                .pageGlass(MaterialTheme.colorScheme.background),
            content = page
        )
        androidx.compose.runtime.CompositionLocalProvider(LocalFrostSources provides backdrop + pageFrost) {
            bar()
        }
    }
}

/** Where a screen's floating toolbar stands: at the bottom, under the thumb; sideways, at the foot of the pane on the right. */
@Composable
private fun BoxScope.thumbBarPlacement(): Modifier =
    if (isLandscape()) {
        Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
            .width(LandscapePaneWidth)
            .padding(16.dp)
    } else {
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(16.dp)
    }

/**
 * A collection's floating toolbar, laid out as home's, with the mini player standing on it the
 * same way: on the panel-tone pill the next step in words and "Ещё" beside it, and on the right
 * "Перемешать" and "Слушать" as its floating buttons. Everything done with an album, a playlist
 * or a mix is here, under the thumb; the top of the screen is the cover's, to look at.
 *
 * It rises in with the screen, and sinks away while another toolbar has the bottom edge
 * ([visible] false: picking tracks). The step's words show while the cover is in view and fold
 * into its icon once the list is being read, as an extended FAB does; a new step lights up in the
 * accent and settles back into the pill.
 */
@Composable
private fun BoxScope.CollectionBar(
    step: CollectionStep?,
    onStep: () -> Unit,
    onMore: (() -> Unit)?,
    labelled: Boolean,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: (() -> Unit)?,
    onShuffle: (() -> Unit)?,
    visible: Boolean = true
) {
    val settled = LocalPageSettled.current
    val shown = remember { MutableTransitionState(if (settled) visible else false) }
    LaunchedEffect(visible) { shown.targetState = visible }
    // Sideways the pane has room, and the list beside it is not under the bar.
    val words = labelled || isLandscape()
    AnimatedVisibility(
        visibleState = shown,
        enter = slideInVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) { it },
        exit = slideOutVertically { it },
        modifier = thumbBarPlacement()
    ) {
        // Faded on what it draws (see glassFade), so its frosted pills blur the list cleanly from
        // the first frame instead of bleeding sharp track text through an offscreen fadeIn() layer.
        Box(modifier = glassFade(enter = tween(220), exit = tween(160))) {
            CollectionToolbar(
                step = step,
                onStep = onStep,
                onMore = onMore,
                labelled = words,
                isActive = isActive,
                isPlaying = isPlaying,
                onPlay = onPlay,
                onShuffle = onShuffle
            )
        }
    }
}

@Composable
private fun CollectionToolbar(
    step: CollectionStep?,
    onStep: () -> Unit,
    onMore: (() -> Unit)?,
    labelled: Boolean,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: (() -> Unit)?,
    onShuffle: (() -> Unit)?
) {
    val haptic = LocalHapticFeedback.current
    val glass = LocalGlass.current
    val pop = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (step != null || onMore != null) {
            Surface(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .height(64.dp)
                    .glassOr(CircleShape, PanelColors.container),
                shape = CircleShape,
                color = if (glass) Color.Transparent else PanelColors.container,
                contentColor = PanelColors.content,
                shadowElevation = if (glass) 0.dp else 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step != null) {
                        CollectionStepButton(
                            step = step,
                            labelled = labelled,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStep()
                            }
                        )
                    }
                    // "Ещё" in words is the step itself.
                    if (onMore != null && step?.kind != StepKind.More) {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMore()
                            },
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            color = Color.Transparent,
                            contentColor = PanelColors.content
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.MoreHoriz, contentDescription = tr("Ещё"), modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        // Both spring in once there are tracks to play.
        AnimatedVisibility(
            visible = onShuffle != null,
            enter = scaleIn(pop),
            exit = scaleOut()
        ) {
            Box(modifier = glassFade(enter = tween(200), exit = tween(140))) {
                val shuffleFill = androidx.compose.ui.graphics.lerp(PanelColors.container, PanelColors.content, 0.08f)
                Surface(
                    onClick = { onShuffle?.invoke() },
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(64.dp)
                        .glassOr(RoundedCornerShape(20.dp), shuffleFill),
                    shape = RoundedCornerShape(20.dp),
                    color = if (glass) Color.Transparent else shuffleFill,
                    contentColor = PanelColors.accent,
                    shadowElevation = if (glass) 0.dp else 6.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = tr("Перемешать"), modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = onPlay != null,
            enter = scaleIn(pop),
            exit = scaleOut()
        ) {
            Box(modifier = glassFade(enter = tween(200), exit = tween(140))) {
                CollectionPlayButton(isActive = isActive, isPlaying = isPlaying, onClick = { onPlay?.invoke() })
            }
        }
    }
}

/** The pill's step: its icon, and its words beside it while there is room for them. */
@Composable
private fun CollectionStepButton(step: CollectionStep, labelled: Boolean, onClick: () -> Unit) {
    // A new step flashes the accent and fades back into the pill's tone.
    val flash = remember { Animatable(0f) }
    var shownKind by remember { mutableStateOf(step.kind) }
    LaunchedEffect(step.kind) {
        if (step.kind != shownKind) {
            shownKind = step.kind
            flash.snapTo(1f)
            flash.animateTo(0f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
        }
    }
    val bounce = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = IntSize.VisibilityThreshold
    )
    val lit = flash.value
    Surface(
        onClick = onClick,
        modifier = Modifier
            .height(48.dp)
            .semantics { contentDescription = stepDescription(step) },
        shape = CircleShape,
        color = androidx.compose.ui.graphics.lerp(PanelColors.content.copy(alpha = 0.1f), PanelColors.accent, lit),
        contentColor = androidx.compose.ui.graphics.lerp(PanelColors.content, PanelColors.onAccent, lit)
    ) {
        AnimatedContent(
            targetState = step,
            contentKey = { it.kind },
            transitionSpec = {
                (slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(180)))
                    .togetherWith(slideOutVertically(tween(160)) { -it } + fadeOut(tween(120)))
                    .using(SizeTransform(clip = false) { _, _ -> bounce })
            },
            label = "collectionStep"
        ) { shownStep ->
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tint = androidx.compose.ui.graphics.lerp(PanelColors.accent, PanelColors.onAccent, lit)
                if (shownStep.kind == StepKind.Downloading) {
                    AppCircularProgress(
                        progress = shownStep.saved.toFloat() / shownStep.total.coerceAtLeast(1),
                        modifier = Modifier.size(24.dp),
                        color = tint
                    )
                } else {
                    Icon(
                        imageVector = when (shownStep.kind) {
                            StepKind.Save -> Icons.Rounded.LibraryAdd
                            StepKind.Download -> Icons.Default.Download
                            StepKind.Downloaded -> Icons.Default.DownloadDone
                            StepKind.Add -> Icons.Default.Add
                            StepKind.More -> Icons.Rounded.MoreHoriz
                            else -> Icons.Rounded.Check
                        },
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                }
                AnimatedVisibility(
                    visible = labelled,
                    enter = expandHorizontally(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkHorizontally(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(120))
                ) {
                    Text(
                        text = stepLabel(shownStep),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp, end = 6.dp)
                    )
                }
            }
        }
    }
}

/**
 * "Слушать" on the toolbar: the call to action in the accent until the collection is playing; then
 * the player's toggle, lit and squarer while it plays, round and tonal while paused.
 */
@Composable
private fun CollectionPlayButton(isActive: Boolean, isPlaying: Boolean, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val playing = isActive && isPlaying
    val corner by animateDpAsState(
        targetValue = if (playing) 18.dp else 26.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "collectionPlayCorner"
    )
    val (toggleContainer, toggleContent) = playToggleColors(isPlaying)
    val glass = LocalGlass.current
    // Paused, it is frosted glass as the toolbar's other buttons are; lit, a solid accent.
    val frosted = glass && isActive && !isPlaying
    val shape = RoundedCornerShape(corner)
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier = Modifier
            .size(64.dp)
            .then(if (frosted) Modifier.glassOr(shape, PanelColors.container) else Modifier),
        shape = shape,
        color = when {
            !isActive -> PanelColors.accent
            frosted -> Color.Transparent
            else -> toggleContainer
        },
        contentColor = if (isActive) toggleContent else PanelColors.onAccent,
        shadowElevation = if (glass) 0.dp else 6.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (playing) tr("Пауза") else tr("Слушать"),
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

/** One action of a collection's "Ещё": a tile on top, or a row under the tiles. */
private class CollectionAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    val subtitle: String? = null,
    val selected: Boolean = false,
    // Removes something: last, and in red.
    val danger: Boolean = false
)

/**
 * A collection's "Ещё", laid out as a track's menu: the collection on top, its main actions as
 * tiles, and the rarer ones on a panel below. What used to stand at the top of the screen — the ⋮
 * menu, the cover's own button — is here, opening from the bottom where the thumb is.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollectionSheet(
    artwork: @Composable BoxScope.() -> Unit,
    kicker: String,
    title: String,
    subtitle: String?,
    tiles: List<CollectionAction>,
    rows: List<CollectionAction>,
    sharePayload: ChatSharePayload? = null,
    onExternalShare: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val social = remember { Social.get(context) }
    val session by social.session.collectAsState()
    val friendsAll by social.friends.collectAsState()
    LaunchedEffect(session?.userId) {
        if (session != null && friendsAll == null) social.reloadFriends()
    }
    val acceptedFriends = remember(friendsAll) {
        friendsAll.orEmpty().filter { it.relationKind == Relation.FRIEND }
    }
    var choosingShare by remember { mutableStateOf(false) }
    val canShareToFriend = session != null && acceptedFriends.isNotEmpty() && sharePayload != null
    // An action plays the sheet's own close, as a swipe or a scrim tap does.
    val hideAndDismiss: () -> Unit = {
        sheetScope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }
    val run: (CollectionAction) -> Unit = { action ->
        action.onClick()
        hideAndDismiss()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceContainerHigh),
                    content = artwork
                )
                Column(modifier = Modifier.weight(1f)) {
                    Kicker(text = kicker, color = PanelColors.accent)
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (tiles.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tiles.forEach { tile ->
                        val isShareToggle = canShareToFriend && tile.icon == Icons.Default.Share
                        SheetTile(
                            icon = tile.icon,
                            label = tile.label,
                            description = tile.subtitle,
                            selected = if (isShareToggle) choosingShare else tile.selected,
                            onClick = {
                                if (isShareToggle) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    choosingShare = !choosingShare
                                } else {
                                    run(tile)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // A lone tile keeps to half the width rather than a bar across the sheet.
                    if (tiles.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
            AnimatedVisibility(
                visible = choosingShare && canShareToFriend,
                enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut()
            ) {
                sharePayload?.let { payload ->
                    ShareToFriendPanel(
                        payload = payload,
                        friends = acceptedFriends,
                        social = social,
                        onSent = hideAndDismiss,
                        onExternalShare = {
                            onExternalShare?.invoke() ?: shareText(context, payload.itemUrl)
                            hideAndDismiss()
                        }
                    )
                }
            }
            if (rows.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(PanelColors.container)
                ) {
                    rows.forEachIndexed { index, row ->
                        if (index > 0) SheetDivider()
                        SheetRow(
                            leading = { SheetRowIcon(row.icon, tint = if (row.danger) colors.error else PanelColors.accent) },
                            title = row.label,
                            subtitle = row.subtitle,
                            titleColor = if (row.danger) colors.error else PanelColors.content,
                            onClick = { run(row) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * The bar over a screen that opens on a big picture: nothing while the picture is in view but the
 * screen's own actions ([trailing]), then the backdrop tone and the title once it has scrolled away.
 * There is no back button: these screens close when pulled down (see [pullToClose]).
 */
@Composable
private fun CollapsingTopBar(
    title: String,
    collapsed: Boolean,
    trailing: (@Composable () -> Unit)? = null
) {
    // Sideways the title stands in the pane beside the list: the bar never takes over.
    @Suppress("NAME_SHADOWING")
    val collapsed = collapsed && !isLandscape()
    val barColor by animateColorAsState(
        targetValue = if (collapsed) MaterialTheme.colorScheme.background else Color.Transparent,
        animationSpec = tween(220),
        label = "collapsingBar"
    )
    val glass = LocalGlass.current
    val barShownState = animateFloatAsState(if (collapsed) 1f else 0f, tween(220), label = "collapsingBarGlass")
    val barShownAmount = remember(barShownState) { { barShownState.value } }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (glass) Modifier else Modifier.background(barColor))
    ) {
        if (glass) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha = barShownState.value
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                    }
                    .drawWithContent { if (barShownState.value > 0f) drawContent() }
                    .glassShown(barShownAmount)
                    .frosted(tint = MaterialTheme.colorScheme.background.copy(alpha = PageGlassAlpha))
            )
        }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(72.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // In line with the page's own text below it.
            Box(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = collapsed,
                    enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 2 },
                    exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { it / 2 }
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing?.invoke()
        }
    }
    }
}

/** Scroll past this much of a big picture and its screen's bar takes over. */
@Composable
private fun rememberCollapsed(listState: androidx.compose.foundation.lazy.LazyListState, threshold: Dp): Boolean {
    val thresholdPx = with(LocalDensity.current) { threshold.roundToPx() }
    val collapsed by remember(listState, thresholdPx) {
        androidx.compose.runtime.derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > thresholdPx
        }
    }
    return collapsed
}

/**
 * "Слушать" and "Перемешать" as one connected Material 3 Expressive button group: the outer
 * corners fully round, the inner ones tight, the primary action in the accent.
 */
@Composable
private fun PlayShuffleGroup(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    compact: Boolean = false
) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(
            onClick = onPlay,
            modifier = Modifier.height(56.dp),
            shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 8.dp, bottomEnd = 8.dp),
            color = PanelColors.accent,
            contentColor = PanelColors.onAccent
        ) {
            Row(
                modifier = Modifier.padding(
                    start = if (compact) 16.dp else 20.dp,
                    end = if (compact) 18.dp else 26.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                Text(tr("Слушать"), style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
            }
        }
        val shuffleShape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 28.dp, bottomEnd = 28.dp)
        Surface(
            onClick = onShuffle,
            modifier = Modifier
                .size(width = if (compact) 56.dp else 64.dp, height = 56.dp)
                .glassOr(shuffleShape, PanelColors.container),
            shape = shuffleShape,
            color = glassFill(PanelColors.container),
            contentColor = PanelColors.accent
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Shuffle, contentDescription = tr("Перемешать"), modifier = Modifier.size(24.dp))
            }
        }
    }
}

/**
 * The top of an artist page: the portrait across the whole width, sinking into the backdrop, and
 * the name in large heavy type over its lower edge with the numbers and the actions.
 */
@Composable
private fun ArtistPortraitHeader(
    artist: SoundCloudUser,
    albumCount: Int,
    onPlay: (() -> Unit)?,
    onShuffle: (() -> Unit)?,
    follow: ArtistFollow? = null,
    onToggleFollow: () -> Unit = {},
    multiSelectActive: Boolean = false,
    onToggleMultiSelect: (() -> Unit)? = null
) {
    val followers = artist.followersCount ?: 0
    val trackTotal = artist.trackCount ?: 0
    val stats = buildList {
        if (followers > 0) add(compactCount(followers) + tr(" подписчиков"))
        if (trackTotal > 0) add(plural(trackTotal, tr("трек"), tr("трека"), tr("треков")))
        if (albumCount > 0) add(plural(albumCount, tr("альбом"), tr("альбома"), tr("альбомов")))
        if (follow?.following == true) add(tr("вы подписаны"))
    }.joinToString(" · ")
    val backdrop = MaterialTheme.colorScheme.background
    if (LocalHeaderPane.current) {
        HeaderPane(
            picture = {
                if (!artist.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artworkUrlForSize(artist.avatarUrl, 500.dp),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    IconCover(icon = Icons.Default.Person, iconSize = 120.dp)
                }
            },
            onPictureClick = null,
            text = {
                Kicker(
                    text = if (artist.permalinkUrl?.startsWith("yandex") == true) tr("Артист · Яндекс Музыка") else tr("Артист"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = artist.username.orEmpty(),
                    style = MaterialTheme.typography.displaySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (stats.isNotBlank()) {
                    Text(
                        text = stats,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            actions = if ((onPlay == null || onShuffle == null) && follow == null && onToggleMultiSelect == null) null else {
                {
                    // Same left-to-right order & flush alignment as portrait:
                    // Play+Shuffle on the left, spacer, then MultiSelect + Follow on the right.
                    if (onPlay != null && onShuffle != null) {
                        PlayShuffleGroup(onPlay = onPlay, onShuffle = onShuffle, compact = true)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (onToggleMultiSelect != null) {
                        MultiSelectHeroButton(active = multiSelectActive, onClick = onToggleMultiSelect)
                    }
                    if (follow != null) FollowButton(follow = follow, onToggle = onToggleFollow)
                }
            },
            bottomRoom = if (multiSelectActive) {
                (if (LocalMiniPlayerShown.current) PaneMiniPlayerRoom else 16.dp) + HomeToolbarClearance
            } else if (LocalMiniPlayerShown.current) {
                PaneMiniPlayerRoom
            } else {
                20.dp
            }
        )
        return
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ArtistPortraitHeight)
                .fadedDownward(PortraitFade)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            if (!artist.avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrlForSize(artist.avatarUrl, 500.dp),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                IconCover(icon = Icons.Default.Person, iconSize = 120.dp)
            }
            // Dark at the top for the status bar and the back button; the portrait fades into the
            // page below, so the name sits on something calm.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.35f),
                            0.18f to Color.Transparent
                        )
                    )
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, top = ArtistPortraitHeight - 120.dp, end = 20.dp)
        ) {
            Kicker(
                text = if (artist.permalinkUrl?.startsWith("yandex") == true) tr("Артист · Яндекс Музыка") else tr("Артист"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = artist.username.orEmpty(),
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp, lineHeight = 46.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (stats.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stats,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val canPlay = onPlay != null && onShuffle != null
            if (canPlay || follow != null || onToggleMultiSelect != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onPlay != null && onShuffle != null) PlayShuffleGroup(onPlay = onPlay, onShuffle = onShuffle)
                    Spacer(modifier = Modifier.weight(1f))
                    if (onToggleMultiSelect != null) {
                        MultiSelectHeroButton(active = multiSelectActive, onClick = onToggleMultiSelect)
                    }
                    if (follow != null) FollowButton(follow = follow, onToggle = onToggleFollow)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private val ArtistPortraitHeight = 420.dp

/**
 * Following the artist in its own service: a subscription on YouTube, a like on Yandex Music, a
 * follow on SoundCloud. Round and glassy until followed; then it squares off, filled with the
 * accent, the Expressive way of a toggle.
 */
@Composable
private fun FollowButton(follow: ArtistFollow, onToggle: () -> Unit) {
    val corner by animateDpAsState(if (follow.following) 18.dp else 28.dp, label = "followCorner")
    val shape = RoundedCornerShape(corner)
    Surface(
        onClick = onToggle,
        enabled = !follow.busy,
        modifier = Modifier
            .size(56.dp)
            .then(if (follow.following) Modifier else Modifier.glassOr(shape, PanelColors.container)),
        shape = shape,
        color = if (follow.following) PanelColors.accent else glassFill(PanelColors.container),
        contentColor = if (follow.following) PanelColors.onAccent else PanelColors.accent
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (follow.busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = LocalContentColor.current,
                    strokeWidth = 2.5.dp
                )
            } else {
                Icon(
                    imageVector = if (follow.following) Icons.Rounded.HowToReg else Icons.Rounded.PersonAddAlt1,
                    contentDescription = if (follow.following) tr("Отписаться") else tr("Подписаться"),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/** A mix's or station's top: its cover, "Микс" or "Станция", its name and description. */
@Composable
private fun MixCoverHeader(
    mix: SoundCloudMix,
    title: String,
    isStation: Boolean,
    kicker: String
) {
    CoverHeader(
        artwork = {
            AsyncImage(
                model = ArtworkUrls.highRes(mix.artworkUrl) ?: mix.artworkUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        },
        kicker = kicker,
        title = title,
        // Stations put "Artist station" in the description, which their title already says.
        subtitle = if (isStation) null else mix.description?.takeIf { it.isNotBlank() }
    )
}

/**
 * The top of a collection screen — a mix, an album, a playlist, a folder: its cover as the
 * backdrop of the screen's top and the title over its lower edge, across the whole width. What is
 * done with the collection is on its toolbar under the thumb (see [CollectionBar]), not here.
 */
@Composable
private fun CoverHeader(
    artwork: @Composable BoxScope.() -> Unit,
    kicker: String,
    title: String,
    subtitle: String?,
    onArtworkClick: (() -> Unit)? = null,
    // In [subtitle]'s place: the collection's artists as chips.
    byline: (@Composable () -> Unit)? = null
) {
    if (LocalHeaderPane.current) {
        val miniPlayerShown = LocalMiniPlayerShown.current
        HeaderPane(
            picture = artwork,
            onPictureClick = onArtworkClick,
            // Sideways the toolbar stands at the pane's foot; reserve extra room for the mini
            // player ONLY when a track is actually active (no awkward empty gap when idle).
            bottomRoom = if (miniPlayerShown) {
                PaneMiniPlayerRoom + HomeToolbarClearance
            } else {
                HomeToolbarClearance + 20.dp
            },
            text = {
                Kicker(text = kicker, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (byline != null) {
                    byline()
                } else if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            actions = null
        )
        return
    }
    val backdrop = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(MixCoverHeight)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (onArtworkClick != null) Modifier.clickable(onClick = onArtworkClick) else Modifier)
                // Covers often carry lettering low down (a station's name, "STATION") right where
                // the title goes, so the cover is all but gone by then or the two overprint.
                .fadedDownward(CoverFade)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            content = artwork
        )
        // The status bar and the back button stay legible on a bright cover.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.2f to Color.Transparent
                    )
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Kicker(text = kicker, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                // The track count is the rule right below.
                if (byline != null) {
                    byline()
                } else if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private val MixCoverHeight = 420.dp

// Where a picture at the top of a page is whole, and where it has faded out into the page: on the
// header's last line, under the title. It used to be gone above the title, and a short one ("Funk")
// stood alone in an empty band.
private val CoverFade = 0.42f to 1f
private val PortraitFade = 0.45f to 1f

/** Fades what this box draws out downward, between [fade]'s two fractions of its height. */
private fun Modifier.fadedDownward(fade: Pair<Float, Float>): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Black,
                fade.first to Color.Black,
                fade.second to Color.Transparent
            ),
            blendMode = BlendMode.DstIn
        )
    }

/**
 * The line between a collection's cover and its list: how many tracks, and a rule. What is done
 * with the collection as a whole is on its toolbar (see [CollectionBar]).
 */
@Composable
private fun CountRule(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 8.dp)
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}

@Composable
private fun MixDetailScreen(
    mix: SoundCloudMix,
    tracks: List<SoundCloudTrack>,
    currentTrackId: Long?,
    favorites: List<FavoriteTrack>,
    downloadProgress: DownloadProgressOf = NoDownloadProgress,
    isPlaying: Boolean = false,
    isActive: Boolean = false,
    onBack: () -> Unit,
    onPlayTrack: (SoundCloudTrack) -> Unit,
    onFavoriteClick: (SoundCloudTrack) -> Unit,
    onShuffle: () -> Unit,
    onTogglePlay: () -> Unit
) {
    // Map for O(1) favorite lookup (#37)
    val favoritesMap = remember(favorites) { favorites.associateBy { it.id } }
    val isStation = mix.permalink.contains("station") || mix.id.contains("station")
    val title = if (isStation) mix.title else localizedMixTitle(mix.title)
    val listState = rememberLazyListState()
    val collapsed = rememberCollapsed(listState, MixCoverHeight - 140.dp)
    val context = LocalContext.current
    val albumLibrary = LocalAlbumLibrary.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val batchPicker = LocalPlaylistBatchPicker.current
    val multiSelect = rememberTrackMultiSelectState(resetKey = mix.id, playerOpen = LocalPlayerOpen.current)
    LaunchedEffect(tracks) {
        multiSelect.pruneTo(tracks.mapTo(HashSet()) { it.id })
    }
    var showBatchPlaylistSheet by remember { mutableStateOf(false) }
    // Kept today: SoundCloud makes the mix anew, and a copy keeps the day's tracks.
    val key = remember(mix.id) { mix.sourceKey() }
    val saved = albumLibrary?.likedBySource?.get(key)
    val library = albumLibrary?.takeIf { tracks.isNotEmpty() }
    val link = remember(mix) { SharedLinks.linkOf(mix) }
    var showMore by remember { mutableStateOf(false) }
    val step = when {
        library == null -> null
        saved == null -> CollectionStep(StepKind.Save)
        else -> downloadStep(saved)
    }
    val kind = if (isStation) tr("Станция") else tr("Микс")
    val kicker = if (saved != null) tr("%s · в медиатеке", kind) else kind
    val artwork: @Composable BoxScope.() -> Unit = {
        AsyncImage(
            model = ArtworkUrls.highRes(mix.artworkUrl) ?: mix.artworkUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }

    // The cover is this screen's picture; the moving shapes behind a flat list only made it busy.
    CollectionPage(
        onBack = onBack,
        page = {
            DetailFrame(
                listState = listState,
                // The last rows clear of the toolbar and the mini player over it.
                bottomPadding = FeedBottomRoom,
                header = { MixCoverHeader(mix = mix, title = title, isStation = isStation, kicker = kicker) }
            ) {
                // A rule between the cover and the list, so the two never blur together.
                item(key = "mix-count") {
                    CountRule(if (tracks.isEmpty()) tr("Загружаем треки") else plural(tracks.size, tr("трек"), tr("трека"), tr("треков")))
                }

                if (tracks.isEmpty()) {
                    item(key = "mix-loading") { LoadingBlock(height = 200.dp) }
                } else {
                    itemsIndexed(tracks, key = { index, track -> "mix-${track.id}-$index" }) { _, track ->
                        val favorite = favoritesMap[track.id]
                        val selecting = multiSelect.isActive
                        Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                            TrackCard(
                                track = track,
                                isFavorite = favorite != null,
                                isSelected = track.id == currentTrackId,
                                downloadState = favorite?.downloadState,
                                progress = { downloadProgress[track.id] },
                                isPlaying = isPlaying,
                                onClick = {
                                    if (selecting) multiSelect.toggle(track) else onPlayTrack(track)
                                },
                                onFavoriteClick = { onFavoriteClick(track) },
                                onLongClick = if (selecting) {
                                    { multiSelect.toggle(track) }
                                } else {
                                    {
                                        openTrackMenu(
                                            track,
                                            TrackMenuExtra(
                                                onSelectForMultiPick = { multiSelect.enter(track) },
                                                selectSubtitle = tr("Добавить несколько в плейлист")
                                            )
                                        )
                                    }
                                },
                                checked = if (selecting) multiSelect.isSelected(track.id) else null,
                                flat = true
                            )
                        }
                    }
                }
            }

            CollapsingTopBar(title = title, collapsed = collapsed)
        }
    ) {
        // Kept as it is today, then downloaded, as an album is; shared from "Ещё".
        CollectionBar(
            step = step,
            onStep = {
                when {
                    library == null -> Unit
                    saved == null -> library.onToggleMix(mix, title, tracks)
                    step?.kind == StepKind.Download -> library.onDownload(saved)
                    else -> showMore = true
                }
            },
            onMore = if (library != null || link != null || tracks.isNotEmpty()) {
                { showMore = true }
            } else {
                null
            },
            labelled = !collapsed,
            isActive = isActive,
            isPlaying = isPlaying,
            onPlay = if (tracks.isEmpty()) null else {
                { if (isActive) onTogglePlay() else onPlayTrack(tracks.first()) }
            },
            onShuffle = if (tracks.isEmpty()) null else onShuffle,
            visible = !multiSelect.isActive
        )

        AnimatedVisibility(
            visible = multiSelect.isActive,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = thumbBarPlacement()
        ) {
            Box(modifier = glassFade(enter = tween(220), exit = tween(160))) {
                MultiSelectActionBar(
                    selectedCount = multiSelect.selectedCount,
                    totalCount = tracks.size,
                    allSelected = multiSelect.isAllSelected(tracks),
                    onCancel = { multiSelect.exit() },
                    onToggleAll = { multiSelect.toggleAll(tracks) },
                    onAddToPlaylist = { showBatchPlaylistSheet = true }
                )
            }
        }
    }

    if (showMore && (library != null || link != null || tracks.isNotEmpty())) {
        val download = saved?.let { downloadStep(it) }
        CollectionSheet(
            artwork = artwork,
            kicker = kicker,
            title = title,
            subtitle = tracks.size.takeIf { it > 0 }?.let { plural(it, tr("трек"), tr("трека"), tr("треков")) },
            tiles = listOfNotNull(
                CollectionAction(
                    icon = Icons.Rounded.LibraryAdd,
                    label = tr("В медиатеку"),
                    subtitle = tr("Сегодняшние треки"),
                    onClick = { library?.onToggleMix(mix, title, tracks) }
                ).takeIf { library != null && saved == null },
                when {
                    library == null -> null
                    // Not kept yet: downloading keeps it on the way.
                    saved == null -> CollectionAction(
                        icon = Icons.Default.Download,
                        label = tr("Скачать"),
                        subtitle = tr("Микс сохранится в медиатеку"),
                        onClick = { library.onDownloadMix(mix, title, tracks) }
                    )
                    download != null -> CollectionAction(
                        icon = if (download.kind == StepKind.Downloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        label = stepLabel(download),
                        selected = download.kind == StepKind.Downloaded,
                        onClick = { if (download.kind == StepKind.Download) library.onDownload(saved) }
                    )
                    else -> null
                },
                link?.let { url -> CollectionAction(Icons.Default.Share, tr("Поделиться"), onClick = { shareText(context, url) }) }
            ),
            rows = listOfNotNull(
                CollectionAction(
                    icon = Icons.Rounded.Checklist,
                    label = tr("Выбрать треки"),
                    subtitle = tr("Добавить несколько в плейлист"),
                    onClick = { multiSelect.enter() }
                ).takeIf { tracks.isNotEmpty() },
                CollectionAction(
                    icon = Icons.Default.Delete,
                    label = tr("Убрать из медиатеки"),
                    subtitle = if ((saved?.downloadedCount ?: 0) > 0) tr("Скачанные для него треки удалятся с телефона") else null,
                    onClick = { library?.onToggleMix(mix, title, tracks) },
                    danger = true
                ).takeIf { saved != null && library != null }
            ),
            onDismiss = { showMore = false }
        )
    }

    if (showBatchPlaylistSheet && batchPicker != null) {
        BatchAddToPlaylistSheet(
            selectedTracks = multiSelect.selectedInOrder(tracks),
            playlists = batchPicker.playlists,
            onDismiss = { showBatchPlaylistSheet = false },
            onAddTracksToPlaylist = { target, tracksToAdd ->
                batchPicker.onAddTracks(target, tracksToAdd)
                multiSelect.exit()
            },
            onCreatePlaylistAndAdd = { name, tracksToAdd ->
                batchPicker.onCreateAndAdd(name, tracksToAdd)
                multiSelect.exit()
            }
        )
    }
}

/**
 * One row of a grouped track list. Rows sit flush against each other and [position] rounds
 * the outer corners of the first and last, so a run of them reads as one container with
 * hairlines between the rows — the list style of the colour-block redesign.
 */
@Composable
private fun TrackRowFrame(
    position: GroupPosition,
    isSelected: Boolean,
    onClick: () -> Unit,
    // Straight on the backdrop, without the shared container: the mix and station screens,
    // where the cover above is the only block. Only the playing row gets a fill there.
    flat: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val shape = if (flat) RoundedCornerShape(20.dp) else position.shape()
    val fill = when {
        isSelected -> MaterialTheme.colorScheme.secondaryContainer
        flat -> Color.Transparent
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val glass = LocalGlass.current && !flat && fill != Color.Transparent
    // The surface clips to its shape, so the ripple of the clickable inside keeps to the row.
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (glass) Modifier.glassOr(shape, fill, if (isSelected) 0.8f else GlassAlpha) else Modifier),
        shape = shape,
        color = if (glass) Color.Transparent else if (flat && isSelected && LocalGlass.current) fill.copy(alpha = lightened(0.8f)) else fill,
        contentColor = if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    ) {
        Column(
            modifier = Modifier.combinedClickable(
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                },
                onLongClick = onLongClick?.let { longClick ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        longClick()
                    }
                }
            )
        ) {
            if (position.hasDividerAbove && !flat) GroupDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TrackRowHeight)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}

/** Height of a track row's content; a row with a divider above is one dp taller. */
private val TrackRowHeight = 72.dp

/** A track row's title, after a [DownloadedMark] when the track is on the phone. */
@Composable
internal fun TrackRowTitle(
    title: String,
    downloaded: Boolean,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (downloaded) {
            DownloadedMark()
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = title,
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/**
 * Downloaded: a tick on the accent's scalloped cookie, the app's own shape, before the title — as
 * a streaming app marks what plays offline, and as small as the title's capitals are tall.
 */
@Composable
private fun DownloadedMark() {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(DownloadedMarkShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = tr("Скачано"),
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(11.dp)
        )
    }
}

private val DownloadedMarkShape: Shape by lazy { PolygonShape(MaterialShapes.Cookie9Sided) }

/**
 * A title that may take more than one line (a tile's, a card's), after a [DownloadedMark] when the
 * track is on the phone: the mark set in its first line as a letter is, the rest wrapping under it.
 */
@Composable
private fun MarkedTitle(
    title: String,
    downloaded: Boolean,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxLines: Int = 2,
    textAlign: TextAlign? = null
) {
    if (!downloaded) {
        Text(title, modifier, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = textAlign)
        return
    }
    val text = remember(title) {
        buildAnnotatedString {
            appendInlineContent(DOWNLOADED_MARK, "✓")
            append(title)
        }
    }
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        inlineContent = DownloadedMarkInline
    )
}

private const val DOWNLOADED_MARK = "downloaded"

// The mark and the gap after it, as wide as in a row's title (see TrackRowTitle).
private val DownloadedMarkInline = mapOf(
    DOWNLOADED_MARK to androidx.compose.foundation.text.InlineTextContent(
        androidx.compose.ui.text.Placeholder(
            width = 22.sp,
            height = 16.sp,
            placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) { DownloadedMark() }
    }
)

/** Cover thumbnail for a row; the playing row shows moving equaliser bars over it. */
@Composable
private fun TrackRowArtwork(artworkUrl: String?, isCurrent: Boolean, isPlaying: Boolean) {
    Box(contentAlignment = Alignment.Center) {
        CoverImage(url = artworkUrl, size = 52.dp, shape = RoundedCornerShape(14.dp))
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center
            ) {
                EqualizerBars(
                    animate = isPlaying,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun EqualizerBars(animate: Boolean, color: Color, modifier: Modifier = Modifier) {
    val clock = rememberLoopClock(running = animate)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(4) { index ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .animatedHeight(18.dp) { if (animate) loopValue(clock.longValue, 420 + index * 130, 0.3f, 1f) else 0.45f }
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/**
 * Milliseconds since the loop began: the clock of the small looping animations (the playing bars,
 * the chevron under home's carousel). Moved on as often as [MotionPace] says — every frame with
 * "Плавность 120 Гц", sixty a second without — and on the same frames as the backdrop and every
 * other clock: each of their frames repaints the whole screen, backdrop and glass and all.
 */
@Composable
internal fun rememberLoopClock(running: Boolean = true): androidx.compose.runtime.MutableLongState {
    val clock = remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    // Under a page or the player it stands still: a clock that ran on there kept the window drawing
    // frames for a screen no one could see. Watched, not read: nothing composes again for it.
    val covered = LocalCovered.current
    LaunchedEffect(running, covered) {
        if (!running) return@LaunchedEffect
        snapshotFlow { covered() }.collectLatest { hidden ->
            if (hidden) return@collectLatest
            var start = 0L
            var shown = -1L
            var last = 0L
            while (true) {
                sleepToSlot(last, MotionPace.slotNanos(lively = true))
                withFrameNanos { now ->
                    last = now
                    if (start == 0L) start = now - clock.longValue * 1_000_000L
                    // As often as MotionPace says, on the frames the backdrop and every other clock
                    // move on (see frameSlot).
                    val slot = frameSlot(now, MotionPace.slotNanos(lively = true))
                    if (slot != shown) {
                        shown = slot
                        clock.longValue = (now - start) / 1_000_000L
                    }
                }
            }
        }
    }
    return clock
}

/**
 * A tick for what follows the playing track — the mini player's line, the player's bar — while
 * [running] and the screen shows: sixty a second with "Плавность 120 Гц", thirty without, on the
 * same frames as the backdrop (see [MotionPace]). Read where the thing is drawn, it redraws that
 * alone and composes nothing; paused, or under a page, no frames are asked for at all. The track's
 * position is sampled twice a second, which moved the bars in jumps.
 */
@Composable
internal fun rememberPlaybackTick(running: Boolean): androidx.compose.runtime.LongState {
    val tick = remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    val covered = LocalCovered.current
    LaunchedEffect(running, covered) {
        if (!running) return@LaunchedEffect
        snapshotFlow { covered() }.collectLatest { hidden ->
            if (hidden) return@collectLatest
            var shown = -1L
            var last = 0L
            while (true) {
                sleepToSlot(last, MotionPace.slotNanos(lively = false))
                withFrameNanos { now ->
                    last = now
                    val slot = frameSlot(now, MotionPace.slotNanos(lively = false))
                    if (slot != shown) {
                        shown = slot
                        tick.longValue = now
                    }
                }
            }
        }
    }
    return tick
}


/**
 * Whether the screen this is in is covered whole — by a page opened over it, or by the full
 * player — and not drawn meanwhile. What moves by itself there (the looping clocks, the wave's
 * turning shape) waits, and its back handling leaves the back gesture to what is on top.
 */
internal val LocalCovered = androidx.compose.runtime.staticCompositionLocalOf<() -> Boolean> { { false } }

/**
 * What `infiniteRepeatable(tween(durationMs, FastOutSlowInEasing), RepeatMode.Reverse)` from [from]
 * to [to] gives at [timeMs]: there and back, eased both ways.
 */
private fun loopValue(timeMs: Long, durationMs: Int, from: Float, to: Float): Float {
    val cycle = timeMs % (2L * durationMs)
    val t = if (cycle < durationMs) cycle / durationMs.toFloat() else (2L * durationMs - cycle) / durationMs.toFloat()
    return from + (to - from) * FastOutSlowInEasing.transform(t)
}

/**
 * `height(max * fraction())`, with the fraction read while laying out rather than while composing:
 * bars that move on every frame are measured again then, not composed again with all around them.
 */
private fun Modifier.animatedHeight(max: Dp, fraction: () -> Float): Modifier = layout { measurable, constraints ->
    val height = (max * fraction()).roundToPx().coerceAtLeast(0).coerceIn(constraints.minHeight, constraints.maxHeight)
    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
}

private fun trackServiceName(track: SoundCloudTrack): String = when {
    track.urn?.startsWith("local:") == true -> tr("С телефона")
    track.spotifyId != null -> "Spotify"
    track.liveVideoId != null -> tr("YouTube · в эфире")
    track.urn?.startsWith("yandex:") == true -> tr("Яндекс Музыка")
    track.youTubeVideoId != null -> "YouTube Music"
    else -> "SoundCloud"
}

internal fun SoundCloudTrack.artistLine(): String =
    // Was just the uploader, so a collaboration listed one name here while the player showed
    // several.
    artistNames ?: "Unknown Artist"

@Composable
private fun TrackCard(
    track: SoundCloudTrack,
    isFavorite: Boolean,
    isSelected: Boolean = false,
    downloadState: DownloadState? = null,
    progress: () -> Float? = NoProgress,
    isPlaying: Boolean = false,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    checked: Boolean? = null,
    position: GroupPosition = GroupPosition.Single,
    // Chart position, for an artist's top tracks.
    number: Int? = null,
    flat: Boolean = false
) {
    val openTrackMenu = LocalOpenTrackMenu.current
    TrackRowFrame(
        position = position,
        isSelected = checked ?: isSelected,
        onClick = onClick,
        flat = flat,
        onLongClick = onLongClick ?: if (checked == null) {
            { openTrackMenu(track, TrackMenuExtra()) }
        } else {
            null
        }
    ) {
        if (number != null) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = LocalContentColor.current.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                modifier = Modifier.width(22.dp)
            )
        }
        TrackRowArtwork(track.artworkUrl, isCurrent = isSelected, isPlaying = isPlaying)
        Column(modifier = Modifier.weight(1f)) {
            TrackRowTitle(
                title = track.title ?: "Unknown Track",
                downloaded = downloadState == DownloadState.DOWNLOADED
            )
            val duration = track.duration.takeIf { it > 0L }?.let { " · " + formatDuration(it) }.orEmpty()
            Row(verticalAlignment = Alignment.CenterVertically) {
                // A broadcast says so, where a track has its length.
                if (track.liveVideoId != null) {
                    LiveBadge()
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = track.artistLine() + duration,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (downloadState == DownloadState.DOWNLOADING) {
                Spacer(modifier = Modifier.height(4.dp))
                AppLinearProgress(progress = progress, modifier = Modifier.fillMaxWidth())
            }
        }

        if (checked != null) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                TrackSelectMark(selected = checked)
            }
        } else {
            val favoriteScale by animateFloatAsState(
                targetValue = if (isFavorite) 1.15f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy),
                label = "favoriteScale"
            )
            IconButton(
                onClick = onFavoriteClick,
                modifier = Modifier.graphicsLayer {
                    scaleX = favoriteScale
                    scaleY = favoriteScale
                }
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isFavorite) tr("Убрать из любимых") else tr("В любимые"),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = if (isFavorite) 1f else 0.6f)
                )
            }
        }
    }
}

@Composable
private fun DownloadedTrackCard(
    track: FavoriteTrack,
    isSelected: Boolean = false,
    progress: () -> Float? = NoProgress,
    isPlaying: Boolean = false,
    onClick: () -> Unit,
    // The bin at the row's end; without it the row has nothing there (see [DownloadsScreen]).
    onDeleteDownload: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    // Picking tracks: whether this one is picked, shown by a mark in the bin's place; null
    // when nothing is being picked.
    checked: Boolean? = null,
    showDebugPercentage: Boolean = false,
    debugPercentage: Int? = null,
    position: GroupPosition = GroupPosition.Single,
    flat: Boolean = false
) {
    val openTrackMenu = LocalOpenTrackMenu.current
    val downloading = track.downloadState == DownloadState.DOWNLOADING
    val trailing = downloading || checked != null || onDeleteDownload != null
    TrackRowFrame(
        position = position,
        // While tracks are picked the fill marks the picked ones; the playing one keeps its bars.
        isSelected = checked ?: isSelected,
        onClick = onClick,
        flat = flat,
        onLongClick = onLongClick ?: if (checked == null) {
            { openTrackMenu(track.toSoundCloudTrack(), TrackMenuExtra(remoteArtworkUrl = track.artworkUrl)) }
        } else {
            null
        }
    ) {
        // Cached cover when the track is downloaded, so the row still shows artwork offline.
        TrackRowArtwork(track.displayArtworkUrl, isCurrent = isSelected, isPlaying = isPlaying)
        // Nothing at the end: the text stops as far from the edge as the cover starts.
        Column(modifier = Modifier.weight(1f).then(if (trailing) Modifier else Modifier.padding(end = 8.dp))) {
            // A playlist's own entry may not know: the track downloaded as a like, not from here.
            TrackRowTitle(
                title = track.title,
                downloaded = track.downloadState == DownloadState.DOWNLOADED || track.id in LocalDownloadedIds.current
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = track.displayArtist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showDebugPercentage && debugPercentage != null) {
                    Text(
                        text = "• $debugPercentage%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (debugPercentage < 90) {
                            MaterialTheme.colorScheme.error
                        } else {
                            LocalContentColor.current.copy(alpha = 0.72f)
                        }
                    )
                }
            }
        }
        when {
            downloading -> AppCircularProgress(
                progress = progress,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(36.dp)
            )
            checked != null -> Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                TrackSelectMark(selected = checked)
            }
            onDeleteDownload != null -> IconButton(onClick = onDeleteDownload) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = tr("Удалить"),
                    tint = LocalContentColor.current.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun TrackDetailScreen(
    track: SoundCloudTrack,
    activeQueue: List<SoundCloudTrack>,
    pinnedQueueIds: Set<Long> = emptySet(),
    queueUndo: MusicViewModel.QueueUndoEvent? = null,
    waveRefilling: Boolean = false,
    activeRadioKind: ActiveRadioKind? = null,
    togetherState: com.example.myapplication.together.TogetherState = com.example.myapplication.together.TogetherState.Idle,
    castingTo: String? = null,
    playingFrom: String? = null,
    // Null when the queue's order isn't the listener's to change (e.g. Listen Together guest).
    onReorderQueue: ((Int, Int) -> Unit)?,
    onPlayTrackFromQueue: (SoundCloudTrack) -> Unit,
    onRemoveFromQueue: (Int) -> Unit = {},
    onClearUpNext: () -> Unit = {},
    onUndoQueue: () -> Unit = {},
    onDismissQueueUndo: () -> Unit = {},
    onRequestMoreWave: () -> Unit = {},
    onDisconnectCast: () -> Unit = {},
    onOpenTogether: () -> Unit = {},
    isFavorite: Boolean,
    favoriteTrack: FavoriteTrack?,
    downloadState: DownloadState?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isLoading: Boolean,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    // Read where it is shown, not here: see MusicScreen.
    positionMs: () -> Long,
    durationMs: Long,
    lyrics: List<LyricLine>?,
    video: com.example.myapplication.data.TrackVideo?,
    upcomingVideo: com.example.myapplication.data.TrackVideo?,
    livePosition: () -> Long,
    // The glow around a video or the cover, and how each is made; see [VideoBackdrop].
    videoGlowStyle: com.example.myapplication.data.GlowStyle = com.example.myapplication.data.GlowStyle.Ambilight,
    coverGlowStyle: com.example.myapplication.data.GlowStyle = com.example.myapplication.data.GlowStyle.Ambilight,
    // Swiping the cover sideways: whether there is a track that way, and moving to it.
    hasNeighbourTrack: (next: Boolean) -> Boolean = { false },
    onSwipeTrack: (next: Boolean) -> Unit = {},
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onFavoriteClick: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
    onShuffle: () -> Unit,
    onDislike: (() -> Unit)? = null,
    // The track's effects, with the button for them; null while that button is off in settings.
    trackFx: com.example.myapplication.data.TrackFx? = null,
    onTrackFxChange: (com.example.myapplication.data.TrackFx) -> Unit = {},
    // The YouTube session, which a live stream's chat reads and writes as.
    ytAuth: () -> com.example.myapplication.data.YtAuth? = { null },
    onLongPressCover: () -> Unit,
    onArtistClick: (SoundCloudUser) -> Unit,
    // The title: the album the track is from, where there is one to open.
    onAlbumClick: ((SoundCloudTrack) -> Unit)? = null,
    // Whether the player has been pulled off its place: the screen keeps the mini player ready
    // under it meanwhile, so a pull that folds the player away ends on it.
    onSelectSpotifyVariant: (String, com.example.myapplication.data.SpotifyAudio.ResolvedVariant) -> Unit = { _, _ -> },
    onPulledChange: (Boolean) -> Unit = {},
    // Whether a finger is on the player: the screen draws what lies under it again, ready for a pull.
    onTouchedChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val vibrator = remember {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        }
    }
    val haptic = LocalHapticFeedback.current
    // The queue: a sheet from below that follows the finger both ways and settles on a spring.
    // 1: out of sight, 0: all the way up. Bounded to [0f, 1f] so a fast close never overshoots past
    // 1f and bounces back below it (which previously kept the invisible scrim alive and created a
    // cooldown before the next open).
    val queueHidden = remember { Animatable(1f).apply { updateBounds(lowerBound = 0f, upperBound = 1f) } }
    var queueTargetOpen by remember { mutableStateOf(false) }
    val queueScope = rememberCoroutineScope()
    var queueHeightPx by remember { mutableFloatStateOf(1f) }
    val showQueue by remember { androidx.compose.runtime.derivedStateOf { queueHidden.value < 0.995f } }
    val flingPx = with(LocalDensity.current) { QueueFlingVelocity.toPx() }
    val openQueueFlingPx = with(LocalDensity.current) { QueueOpenFlingVelocity.toPx() }
    val closeQueueFlingPx = with(LocalDensity.current) { QueueCloseFlingVelocity.toPx() }
    // Where the sheet was when the finger took it.
    var queueDragFrom by remember { mutableFloatStateOf(1f) }
    val startQueueDrag: () -> Unit = {
        // Grabbing or swiping up mid-close immediately cancels the close and treats the pull as
        // opening from closed — zero cooldown.
        queueDragFrom = if (!queueTargetOpen && queueHidden.value > 0.5f) 1f else queueHidden.value
        queueScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { queueHidden.stop() }
    }
    // Moves the sheet by [dy] pixels (down is positive); what it could take of them.
    val dragQueue: (Float) -> Float = { dy ->
        if (dy < 0f && !queueTargetOpen) queueTargetOpen = true
        val before = queueHidden.value
        val after = (before + dy / queueHeightPx).coerceIn(0f, 1f)
        // Undispatched: moved in this very frame, not the next, or it trails the finger.
        queueScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { queueHidden.snapTo(after) }
        (after - before) * queueHeightPx
    }
    // Let go: a light upward flick or short drag opens; closing uses a critically-damped spring so
    // it finishes briskly with zero bounce or re-open cooldown.
    val releaseQueue: (Float) -> Unit = { velocity ->
        val openingFromClosed = queueDragFrom > 0.5f
        val open = when {
            velocity < -openQueueFlingPx -> true
            velocity > closeQueueFlingPx -> false
            openingFromClosed -> queueHidden.value < 1f - QueueOpenMeantFraction
            else -> queueHidden.value < QueueCloseMeantFraction
        }
        queueTargetOpen = open
        queueScope.launch {
            if (open) {
                queueHidden.animateTo(0f, QueueOpenSpring, initialVelocity = velocity / queueHeightPx)
            } else {
                queueHidden.animateTo(1f, QueueCloseSpring, initialVelocity = velocity / queueHeightPx)
                if (!queueTargetOpen) queueHidden.snapTo(1f)
            }
        }
    }
    val setQueueOpen: (Boolean) -> Unit = { open ->
        queueTargetOpen = open
        queueScope.launch {
            if (open) {
                queueHidden.animateTo(0f, QueueOpenSpring)
            } else {
                queueHidden.animateTo(1f, QueueCloseSpring)
                if (!queueTargetOpen) queueHidden.snapTo(1f)
            }
        }
    }
    // Pulled down, the whole player follows the finger — shrinking back, its corners rounding,
    // the screen it was opened from showing above it — and, let go far or fast enough, folds
    // away into the mini player; otherwise it springs back.
    val collapse = remember { Animatable(0f) }
    var playerHeightPx by remember { mutableFloatStateOf(1f) }
    val currentOnBack by rememberUpdatedState(onBack)
    val collapseProgress: () -> Float = { (collapse.value / playerHeightPx).coerceIn(0f, 1f) }
    val currentOnPulledChange by rememberUpdatedState(onPulledChange)
    LaunchedEffect(collapse) {
        snapshotFlow { collapse.value > 0f }.collect { currentOnPulledChange(it) }
    }
    val currentOnTouchedChange by rememberUpdatedState(onTouchedChange)
    DisposableEffect(Unit) {
        onDispose {
            currentOnPulledChange(false)
            currentOnTouchedChange(false)
        }
    }
    val releaseCollapse: (Float) -> Unit = { velocity ->
        val away = if (kotlin.math.abs(velocity) > flingPx) velocity > 0f else collapseProgress() > CollapseMeantFraction
        queueScope.launch {
            if (away) {
                // On at the finger's own speed: a fixed curve that set off slowly made a flick
                // stall the moment it was let go, and then the player dropped away.
                collapse.animateTo(playerHeightPx, CollapseSpring, initialVelocity = velocity)
                currentOnBack()
            } else {
                collapse.animateTo(0f, QueueSpring, initialVelocity = velocity)
            }
        }
    }
    var showLyrics by remember(track.id) { mutableStateOf(false) }
    // User can flip between video clip and static cover from the bottom capsule dock.
    var showVideo by remember(track.id) { mutableStateOf(true) }
    // Double-tapping a 16:9 clip toggles uncropped 16:9 <-> gentle ~4:5 fill.
    var clipZoomed by remember(track.id) { mutableStateOf(false) }
    // Single-tapping a 16:9 clip enters Pure Cinema Focus: controls fade out to a 2dp progress thread.
    var cinemaMode by remember(track.id) { mutableStateOf(false) }
    var fxOpen by remember(track.id) { mutableStateOf(false) }
    var signalPathOpen by remember(track.id) { mutableStateOf(false) }
    var spotifyVariantNonce by remember(track.id) { mutableIntStateOf(0) }
    var microToastText by remember(track.id) { mutableStateOf<String?>(null) }
    var microToastNonce by remember(track.id) { mutableIntStateOf(0) }
    LaunchedEffect(microToastNonce) {
        if (microToastText != null) {
            delay(1_200L)
            microToastText = null
        }
    }
    val showMicroToast: (String) -> Unit = { message ->
        microToastText = message
        microToastNonce++
    }
    // A broadcast has no lyrics; its chat is shown in their place.
    val liveId = track.liveVideoId
    val liveChat = remember(liveId) { liveId?.let { com.example.myapplication.data.YouTubeLiveChat(it, ytAuth) } }
    // A message being written: the field floats over the keyboard, the panel stays put.
    var chatComposing by remember(liveId) { mutableStateOf(false) }
    val lyricsShown = showLyrics && (!lyrics.isNullOrEmpty() || liveId != null)
    val atStart by remember(positionMs) { androidx.compose.runtime.derivedStateOf { positionMs() == 0L } }
    val showLoading = (downloadState != DownloadState.DOWNLOADED) &&
        (isBuffering || isLoading || (atStart && !isPlaying))
    // Lyrics take the cover's place: it blurs into a backdrop behind them.
    // Held, not read: the blurs read them as they draw (see lightBlur), so that while they move
    // only the blur is drawn again, not the player composed again on every frame.
    val coverBlur = animateDpAsState(
        targetValue = if (lyricsShown) 28.dp else 0.dp,
        animationSpec = tween(durationMillis = 350),
        label = "lyricsCoverBlur"
    )

    // A music video plays in the cover's place. A vertical one (Yandex's videoshots) fills the
    // whole player instead, with a single-pass frosted backdrop behind lower controls.
    // The video on screen, and the one to take over from it, buffering unseen meanwhile. Keyed by
    // stream, so the player that buffered it carries on when it takes over.
    // Pausing the hidden video decoder when the user toggles to Cover saves GPU/battery.
    val shownVideo = video ?: upcomingVideo
    var videoState: PlayerVideoState? = null
    for (candidate in listOfNotNull(shownVideo, upcomingVideo?.takeIf { it.url != shownVideo?.url })) {
        val state = androidx.compose.runtime.key(candidate.url) {
            rememberPlayerVideoState(candidate, isPlaying && showVideo, livePosition)
        }
        if (candidate === shownVideo) videoState = state
    }
    // Keep the stage toggle visible even after user switches to cover for this track.
    var videoWasReady by remember(shownVideo?.url) { mutableStateOf(false) }
    if (videoState?.showing == true) videoWasReady = true
    val videoToggleAvailable = videoState != null && (videoState.showing || videoWasReady)
    val activeVideo = videoState?.takeIf { showVideo }
    val videoShown by animateFloatAsState(
        targetValue = if (activeVideo?.showing == true) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "videoShown"
    )
    val immersiveVideo = activeVideo?.takeIf { it.isPortrait }
    // A 16:9 music video fills the whole background with Ambilight/Copies glow.
    val backdropVideo = activeVideo?.takeIf { !it.isPortrait }
    // Paused, a video blurs, as if it had stopped to wait.
    val pauseBlur = animateDpAsState(
        targetValue = if (!isPlaying && activeVideo?.showing == true) 24.dp else 0.dp,
        animationSpec = tween(durationMillis = 400),
        label = "videoPauseBlur"
    )
    // Turned sideways with a video playing: the video alone, on the whole screen.
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    val canCinema = !landscape && backdropVideo != null && videoShown > 0.5f && !lyricsShown
    LaunchedEffect(canCinema) {
        if (!canCinema && cinemaMode) cinemaMode = false
    }
    BackHandler(enabled = cinemaMode) { cinemaMode = false }
    // Held as State<Float> and read strictly in draw phase (graphicsLayer / drawBehind).
    val cinemaProgress = animateFloatAsState(
        targetValue = if (cinemaMode) 1f else 0f,
        animationSpec = tween(durationMillis = 340),
        label = "cinemaFocusProgress"
    )
    val lyricsProgress = animateFloatAsState(
        targetValue = if (lyricsShown) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "lyricsOpenProgress"
    )

    val fromPhone = track.urn?.startsWith("local:") == true
    val live = track.liveVideoId != null
    val downloaded = !fromPhone && downloadState == DownloadState.DOWNLOADED
    val restoreBadge by com.example.myapplication.player.restore.RestoreState.badge.collectAsState()
    val enhanced = restoreBadge?.let { it.restored && it.mediaId == track.id.toString() } == true
    val enhancedSlides = restoreBadge?.fromStart != false
    val spId = track.spotifyId
    var resolvedSpotifyVariant by remember(spId) {
        mutableStateOf(spId?.let { com.example.myapplication.data.SpotifyAudio.resolvedVariant(context, it) })
    }
    LaunchedEffect(spId, isPlaying, isBuffering, isLoading, durationMs, spotifyVariantNonce) {
        if (spId == null) {
            resolvedSpotifyVariant = null
            return@LaunchedEffect
        }
        val first = com.example.myapplication.data.SpotifyAudio.resolvedVariant(context, spId)
        resolvedSpotifyVariant = first
        if (first == null && (isLoading || isBuffering)) {
            delay(600L)
            val second = com.example.myapplication.data.SpotifyAudio.resolvedVariant(context, spId)
            resolvedSpotifyVariant = second
            if (second == null) {
                delay(1_200L)
                resolvedSpotifyVariant = com.example.myapplication.data.SpotifyAudio.resolvedVariant(context, spId)
            }
        }
    }

    // Without a video the cover gets the same treatment: whole, in the open viewing sanctuary,
    // its glow filling 100% of the screen behind airy floating controls.
    val coverGlowMode = !landscape
    val coverGlow = rememberCoverGlow()

    // Swiping the cover (or the video) sideways moves to the track next to this one. While it is
    // dragged it shrinks back from the edges, its glow goes out and the glass firms up; it
    // follows the finger and, let go far or fast enough, goes, and the next one comes in.
    val swipe = remember { Animatable(0f) }
    val swipeScope = rememberCoroutineScope()
    val currentTrackId by rememberUpdatedState(track.id)
    val currentHasNeighbour by rememberUpdatedState(hasNeighbourTrack)
    val currentOnSwipeTrack by rememberUpdatedState(onSwipeTrack)
    // The moment a drag starts the glow goes out, the glass firms up and the picture shrinks
    // back — not by how far it has been dragged; they return once it has settled.
    val swipeActive = remember { Animatable(0f) }
    val swipeProgress: () -> Float = { swipeActive.value }
    // Whether the picture is swiped aside at all: only changes at the start and the end of a swipe.
    val swiping by remember { derivedStateOf { swipeActive.value > 0f } }

    if (landscape && activeVideo != null && activeVideo.showing) {
        // Pulled down, the video folds away into the mini player, as the player does upright; the
        // controls' taps and the seek bar's drags are theirs still.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { playerHeightPx = it.height.toFloat() }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        currentOnTouchedChange(true)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                        } while (event.changes.any { it.pressed })
                        currentOnTouchedChange(false)
                    }
                }
                .pointerInput(Unit) {
                    val velocity = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = {
                            velocity.resetTracking()
                            queueScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { collapse.stop() }
                        },
                        onVerticalDrag = { change, dy ->
                            velocity.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                            queueScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                                collapse.snapTo((collapse.value + dy).coerceAtLeast(0f))
                            }
                        },
                        onDragEnd = { releaseCollapse(velocity.calculateVelocity().y) },
                        onDragCancel = { releaseCollapse(0f) }
                    )
                }
                .drawBehind {
                    val pulled = collapseProgress()
                    if (pulled > 0f) drawRect(Color.Black.copy(alpha = PulledScrim * (1f - pulled)))
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val pulled = collapseProgress()
                        translationY = collapse.value
                        val scale = 1f - 0.08f * pulled
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        if (pulled > 0f) {
                            shape = RoundedCornerShape(PulledCorner * (pulled / 0.15f).coerceAtMost(1f))
                            clip = true
                        }
                        alpha = 1f - ((pulled - CollapseFadeFrom) / (1f - CollapseFadeFrom)).coerceIn(0f, 1f)
                    }
            ) {
                FullScreenVideo(state = activeVideo, blur = { pauseBlur.value }, glowStyle = videoGlowStyle) {
                    LandscapeControls(
                        isPlaying = isPlaying,
                        live = track.liveVideoId != null,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        onTogglePlay = onTogglePlay,
                        onSeek = onSeek,
                        onPrevious = onPrevious,
                        onNext = onNext
                    )
                }
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged {
                queueHeightPx = it.height * QueueHeightFraction
                playerHeightPx = it.height.toFloat()
            }
            // Watches for a finger without taking anything from what it touches.
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    currentOnTouchedChange(true)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                    currentOnTouchedChange(false)
                }
            }
            // A swipe anywhere nothing else takes it: up pulls the queue after the finger, down
            // pulls the player itself down. The first movement decides which; a queue already
            // out is what a pull down moves. On a box that stays put, so that the player moving
            // under the finger doesn't eat into the finger's own movement.
            .pointerInput(Unit) {
                val velocity = VelocityTracker()
                var pulling = PlayerPull.Undecided
                var dragStartMs = 0L
                var totalDy = 0f
                var lastDy = 0f
                var sampleCount = 0
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        velocity.resetTracking()
                        dragStartMs = android.os.SystemClock.uptimeMillis()
                        velocity.addPosition(dragStartMs, startOffset)
                        totalDy = 0f
                        lastDy = 0f
                        sampleCount = 0
                        pulling = when {
                            queueTargetOpen -> PlayerPull.Queue
                            collapse.value > 0f -> PlayerPull.Player
                            else -> PlayerPull.Undecided
                        }
                        if (pulling == PlayerPull.Queue) {
                            startQueueDrag()
                        } else {
                            queueScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { collapse.stop() }
                        }
                    },
                    onVerticalDrag = { change, dy ->
                        velocity.addPosition(change.uptimeMillis, change.position)
                        totalDy += dy
                        lastDy = dy
                        sampleCount++
                        if (pulling == PlayerPull.Undecided) {
                            pulling = if (dy < 0f) {
                                startQueueDrag()
                                PlayerPull.Queue
                            } else {
                                queueScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { collapse.stop() }
                                PlayerPull.Player
                            }
                        }
                        change.consume()
                        when (pulling) {
                            PlayerPull.Queue -> dragQueue(dy)
                            PlayerPull.Player -> queueScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                                collapse.snapTo((collapse.value + dy).coerceAtLeast(0f))
                            }
                            PlayerPull.Undecided -> Unit
                        }
                    },
                    onDragEnd = {
                        var speed = velocity.calculateVelocity().y
                        val elapsedMs = (android.os.SystemClock.uptimeMillis() - dragStartMs).coerceAtLeast(16L)
                        // Fast short flicks can deliver only 1-2 samples after touch slop; guard
                        // against VelocityTracker returning 0 when movement stayed directional.
                        if (speed == 0f && sampleCount <= 2 && elapsedMs <= 180L && lastDy != 0f && (totalDy * lastDy > 0f)) {
                            speed = totalDy * 1000f / elapsedMs
                        }
                        when (pulling) {
                            PlayerPull.Queue -> releaseQueue(speed)
                            PlayerPull.Player -> releaseCollapse(speed)
                            PlayerPull.Undecided -> Unit
                        }
                    },
                    onDragCancel = {
                        when (pulling) {
                            PlayerPull.Queue -> releaseQueue(0f)
                            PlayerPull.Player -> releaseCollapse(0f)
                            PlayerPull.Undecided -> Unit
                        }
                    }
                )
            }
            // The screen it was opened from, dimmed under the player as it starts coming down and
            // clearing as it goes: a card lifted off the screen, not a hole cut in it.
            .drawBehind {
                val pulled = collapseProgress()
                if (pulled > 0f) drawRect(Color.Black.copy(alpha = PulledScrim * (1f - pulled)))
            }
    ) {
    val glowSpace = remember { GlowSpace() }
    androidx.compose.runtime.CompositionLocalProvider(LocalGlowSpace provides glowSpace) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val pulled = collapseProgress()
                translationY = collapse.value
                // Narrowing to about the mini player's width by the bottom.
                val scale = 1f - 0.08f * pulled
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 0f)
                if (pulled > 0f) {
                    // Rounded almost as soon as it moves, as a card lifted off the screen.
                    shape = RoundedCornerShape(PulledCorner * (pulled / 0.15f).coerceAtMost(1f))
                    clip = true
                }
                // The last of the way down it fades into the mini player waiting under it.
                alpha = 1f - ((pulled - CollapseFadeFrom) / (1f - CollapseFadeFrom)).coerceIn(0f, 1f)
            }
            .glowSpace(glowSpace)
            // Drawn over the app's own screens, so the player owns its whole backdrop.
            .background(MaterialTheme.colorScheme.background)
    ) {
        val lightTheme = isLightTheme()
        val panelBaseColor = PanelColors.container
        if (coverGlowMode) {
            VideoBackdrop(
                state = coverGlow,
                alpha = 1f,
                style = coverGlowStyle,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Under a video's glow, which is opaque, it isn't drawn at all: it shows
                        // only while that glow comes in, or goes out for a swipe.
                        alpha = if (backdropVideo != null && videoShown >= 1f && swipeProgress() == 0f) {
                            0f
                        } else {
                            1f - swipeProgress()
                        }
                    }
                    // Under the lyrics the glow blurs with the cover, or its near steps would
                    // stay sharper than the cover they come from.
                    .lightBlur({ coverBlur.value }),
                held = { swiping }
            )
        }
        if (backdropVideo != null) {
            VideoBackdrop(
                state = backdropVideo,
                alpha = videoShown,
                style = videoGlowStyle,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - swipeProgress() }
                    // Paused, or under the lyrics, the glow blurs with the video, or its near steps
                    // would stay sharper than the video they come from.
                    .lightBlur({ pauseBlur.value + coverBlur.value }),
                held = { swiping }
            )
        }
        if (!landscape && lightTheme && (immersiveVideo == null || videoShown < 1f)) {
            // Subtle sunlit lifting veil in light theme so dark unboxed ink pops over cover glow.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val lift = (1f - lyricsProgress.value) * (if (immersiveVideo != null) 1f - videoShown else 1f)
                        if (lift > 0f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.White.copy(alpha = 0.24f * lift),
                                    0.55f to Color.White.copy(alpha = 0.34f * lift),
                                    1f to Color.White.copy(alpha = 0.42f * lift)
                                )
                            )
                        }
                    }
            )
        }
        if (immersiveVideo != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = videoShown
                        swiped(swipe.value, swipeProgress(), rounded = false)
                    }
                    .lightBlur({ coverBlur.value + pauseBlur.value })
            ) {
                VideoSurface(state = immersiveVideo, modifier = Modifier.fillMaxSize())
                // Keeps the status bar legible over bright vertical videoshots.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent)))
                )
            }
            if (!landscape && videoShown > 0f) {
                // Single-pass downsampled progressive frost over the lower half of 9:16 videoshot:
                // zero hard card edge and zero redundant per-button blur passes.
                FrostedVideoBackdrop(
                    state = immersiveVideo,
                    blur = 28.dp,
                    topFadeFraction = 0.34f,
                    alpha = { videoShown * (1f - swipeProgress()) * (1f - lyricsProgress.value) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.58f)
                )
            }
        }
        if (!landscape) {
            // Soft bottom atmospheric luminance scrim (zero hard card edge, zero extra blur):
            // keeps unboxed text & icons crisp over bright covers and 9:16 videoshots.
            val overVideoshot = immersiveVideo != null && videoShown > 0.01f
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.62f)
                    .drawBehind {
                        val visibility = (1f - cinemaProgress.value) * (1f - lyricsProgress.value)
                        if (visibility <= 0f) return@drawBehind
                        val swipe = swipeProgress().coerceIn(0f, 1f)
                        val mid = when {
                            lightTheme -> 0.40f
                            overVideoshot -> 0.28f
                            else -> 0.16f
                        }
                        val lower = when {
                            lightTheme -> 0.74f
                            overVideoshot -> 0.56f
                            else -> 0.44f
                        }
                        val bottom = when {
                            lightTheme -> 0.88f
                            overVideoshot -> 0.76f
                            else -> 0.64f
                        }
                        val firmBoost = swipe * 0.22f
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.28f to panelBaseColor.copy(alpha = (mid + firmBoost * 0.5f).coerceAtMost(0.95f) * visibility),
                                0.62f to panelBaseColor.copy(alpha = (lower + firmBoost).coerceAtMost(0.96f) * visibility),
                                1f to panelBaseColor.copy(alpha = (bottom + firmBoost).coerceAtMost(0.98f) * visibility)
                            )
                        )
                    }
            )
        }

        val onToggleLyricsAction: () -> Unit = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            cinemaMode = false
            showLyrics = !showLyrics
        }
        val onOpenQueueAction: () -> Unit = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            setQueueOpen(true)
        }
        val onToggleVideoStage: () -> Unit = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            cinemaMode = false
            showVideo = !showVideo
            showMicroToast(if (showVideo) tr("Клип") else tr("Обложка"))
        }
        val onOpenTrackMenu: () -> Unit = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongPressCover()
        }
        val currentIndex = activeQueue.indexOfFirst { it.id == track.id }
        val nextTrack = if (currentIndex >= 0) activeQueue.getOrNull(currentIndex + 1) else null
        val lyricsAvailable = !lyrics.isNullOrEmpty() || liveId != null
        val hasAlbum = onAlbumClick != null && !live && !fromPhone &&
            (track.urn?.startsWith("yandex:track:") == true || track.youTubeVideoId != null || track.spotifyId != null)
        val swipeGestureModifier = Modifier.pointerInput(Unit) {
            val velocity = VelocityTracker()
            detectHorizontalDragGestures(
                onDragStart = {
                    velocity.resetTracking()
                    swipeScope.launch { swipe.stop() }
                    swipeScope.launch { swipeActive.animateTo(1f, tween(160)) }
                },
                onHorizontalDrag = { change, amount ->
                    velocity.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    val towardNext = swipe.value + amount < 0
                    // No track that way: it gives, but grudgingly.
                    val give = if (currentHasNeighbour(towardNext)) 1f else 0.3f
                    swipeScope.launch { swipe.snapTo(swipe.value + amount * give) }
                },
                onDragCancel = {
                    swipeScope.launch {
                        swipe.animateTo(0f, SwipeSettle)
                        swipeActive.animateTo(0f, tween(260))
                    }
                },
                onDragEnd = {
                    val offset = swipe.value
                    val speed = velocity.calculateVelocity().x
                    val width = size.width.toFloat()
                    val next = offset < 0
                    val meant = kotlin.math.abs(offset) > width * 0.25f ||
                        (kotlin.math.abs(speed) > SwipeFlingVelocity.toPx() &&
                            kotlin.math.sign(speed) == kotlin.math.sign(offset) &&
                            kotlin.math.abs(offset) > SwipeMinFling.toPx())
                    swipeScope.launch {
                        if (!meant || !currentHasNeighbour(next)) {
                            swipe.animateTo(0f, SwipeSettle)
                            swipeActive.animateTo(0f, tween(260))
                            return@launch
                        }
                        val leaving = currentTrackId
                        val side = if (next) -1f else 1f
                        swipe.animateTo(side * width, tween(170, easing = FastOutLinearInEasing))
                        currentOnSwipeTrack(next)
                        // The next track's cover comes in from the other side
                        // once the player has moved to it.
                        kotlinx.coroutines.withTimeoutOrNull(900) {
                            androidx.compose.runtime.snapshotFlow { currentTrackId }.first { it != leaving }
                        }
                        swipe.snapTo(-side * width * 0.55f)
                        swipe.animateTo(0f, SwipeSettle)
                        swipeActive.animateTo(0f, tween(260))
                    }
                }
            )
        }

        if (!landscape) {
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val dockClearance = FloatingDockHeight + FloatingDockBottomPadding + navBarBottom + 10.dp
            val cinemaShift = remember { FloatBox(0f) }
            val clipSubtitlesVisible = backdropVideo != null && videoShown > 0.5f && !lyrics.isNullOrEmpty() && !lyricsShown

            androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides PanelColors.content) {
            PortraitPlayerLayout(
                onCinemaShiftMeasured = { cinemaShift.value = it },
                sanctuary = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (!lyricsShown) swipeGestureModifier else Modifier)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                // Over a vertical video the cover gives way to it once it plays;
                                // behind open lyrics, artwork softens cleanly into the sky.
                                .graphicsLayer {
                                    val baseAlpha = if (immersiveVideo != null) 1f - videoShown else 1f
                                    alpha = baseAlpha * (1f - 0.65f * lyricsProgress.value)
                                }
                                // Unbounded: lets coverBlur spread smoothly into the open glow.
                                .lightBlur({ coverBlur.value + pauseBlur.value }, unbounded = true)
                        ) {
                            PlayerArtwork(
                                track = track,
                                isPlaying = isPlaying,
                                showLoading = showLoading,
                                vibrator = vibrator,
                                onLongPress = onLongPressCover,
                                video = activeVideo?.takeIf { immersiveVideo == null },
                                videoShown = videoShown,
                                coverGlow = coverGlow.takeIf { coverGlowMode },
                                swipeOffset = { swipe.value },
                                swipeProgress = swipeProgress,
                                portraitBorderless = true,
                                clipZoomed = clipZoomed,
                                clipBottomClearance = if (clipSubtitlesVisible) 66.dp else 12.dp,
                                cinemaShiftY = { cinemaShift.value * cinemaProgress.value },
                                onTap16x9Clip = {
                                    cinemaMode = !cinemaMode
                                },
                                onDoubleTap16x9Clip = {
                                    clipZoomed = !clipZoomed
                                    cinemaMode = false
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showMicroToast(if (clipZoomed) tr("Заполнить") else tr("16:9 Целиком"))
                                }
                            )
                        }
                        if (clipSubtitlesVisible) {
                            ClipSyncedSubtitles(
                                lines = lyrics.orEmpty(),
                                positionMs = positionMs,
                                onClick = onToggleLyricsAction,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp, vertical = 4.dp)
                                    .graphicsLayer {
                                        alpha = (1f - cinemaProgress.value) * (1f - swipeProgress())
                                        translationY = 10.dp.toPx() * cinemaProgress.value
                                    }
                            )
                        }
                    }
                },
                controls = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .graphicsLayer {
                                val hide = maxOf(cinemaProgress.value, lyricsProgress.value)
                                alpha = 1f - hide
                                translationY = 18.dp.toPx() * hide
                            }
                    ) {
                        LocalTogether.current?.let { badge ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp)
                                    .padding(bottom = 8.dp)
                            ) {
                                TogetherFloatingPill(
                                    label = badge.label,
                                    lightTheme = lightTheme,
                                    swipeProgress = swipeProgress,
                                    onClick = badge.onClick
                                )
                            }
                        }
                        PlayerIdentityBand(
                            track = track,
                            fromPhone = fromPhone,
                            hasAlbum = hasAlbum,
                            isFavorite = isFavorite,
                            onArtistClick = onArtistClick,
                            onAlbumClick = onAlbumClick,
                            onFavoriteClick = onFavoriteClick,
                            onTrackMenuClick = onOpenTrackMenu,
                            modifier = Modifier.padding(start = 22.dp, end = 14.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp)
                        ) {
                            val signalWhisper: @Composable () -> Unit = {
                                SignalPathWhisper(
                                    track = track,
                                    live = live,
                                    downloaded = downloaded,
                                    enhanced = enhanced,
                                    enhancedSlides = enhancedSlides,
                                    resolvedVariant = resolvedSpotifyVariant,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        signalPathOpen = true
                                    }
                                )
                            }
                            if (live) {
                                LiveSignalRow(
                                    color = PanelColors.content,
                                    whisper = signalWhisper
                                )
                            } else {
                                PlayerWavySeekBar(
                                    trackId = track.id,
                                    positionMs = positionMs,
                                    livePosition = livePosition,
                                    isPlaying = isPlaying,
                                    hidden = cinemaMode || lyricsShown,
                                    durationMs = durationMs,
                                    vibrator = vibrator,
                                    onSeek = onSeek,
                                    centerWhisper = signalWhisper
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        ConnectedTransportRow(
                            isPlaying = isPlaying,
                            shuffleEnabled = shuffleEnabled,
                            repeatMode = repeatMode,
                            liveChat = liveChat,
                            lyricsShown = lyricsShown,
                            lightTheme = lightTheme,
                            swipeProgress = swipeProgress,
                            onPrevious = onPrevious,
                            onTogglePlay = onTogglePlay,
                            onNext = onNext,
                            onShuffle = onShuffle,
                            onDislike = onDislike,
                            onRepeat = onRepeat,
                            onToggleChat = onToggleLyricsAction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                        )
                    }
                },
                sky = {
                    Box(modifier = Modifier.fillMaxSize()) {
                        TextShade(shown = lyricsShown, chat = liveChat != null)
                        AnimatedVisibility(
                            visible = lyricsShown,
                            enter = fadeIn(animationSpec = tween(350)),
                            exit = fadeOut(animationSpec = tween(250)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    // Swallow stray background taps while lyrics/chat sky is open so they
                                    // never reach the faded-out controls beneath.
                                    .pointerInput(Unit) { detectTapGestures { } }
                            ) {
                                if (liveChat != null) {
                                    LiveChatOverlay(
                                        chat = liveChat,
                                        composing = chatComposing,
                                        bottomClearance = dockClearance
                                    )
                                } else {
                                    LyricsOverlay(
                                        lines = lyrics.orEmpty(),
                                        positionMs = positionMs,
                                        onSeek = onSeek,
                                        bottomClearance = dockClearance
                                    )
                                }
                            }
                        }
                    }
                },
                dock = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 20.dp, end = 20.dp, bottom = FloatingDockBottomPadding)
                            .graphicsLayer {
                                alpha = 1f - cinemaProgress.value
                                translationY = 20.dp.toPx() * cinemaProgress.value
                            }
                    ) {
                        FloatingCapsuleDock(
                            nextTrack = nextTrack,
                            queueSize = activeQueue.size,
                            live = live,
                            liveChat = liveChat,
                            lyricsAvailable = lyricsAvailable,
                            lyricsShown = lyricsShown,
                            trackFx = trackFx,
                            videoAvailable = videoToggleAvailable,
                            videoActive = showVideo,
                            lightTheme = lightTheme,
                            swipeProgress = swipeProgress,
                            onOpenQueue = onOpenQueueAction,
                            onToggleLyrics = onToggleLyricsAction,
                            onOpenFx = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                fxOpen = true
                            },
                            onToggleVideo = onToggleVideoStage,
                            onChatCompose = { chatComposing = true }
                        )
                    }
                }
            )
            }
            if (cinemaMode) {
                // Single tap anywhere in Pure Cinema Focus smoothly restores player controls.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { cinemaMode = false } }
                )
            }
            if (canCinema) {
                CinemaProgressThread(
                    positionMs = positionMs,
                    livePosition = livePosition,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                    active = cinemaMode,
                    alpha = { cinemaProgress.value },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                )
            }
        } else {
            PlayerLayout(
                landscape = true,
                artwork = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (!lyricsShown) swipeGestureModifier else Modifier)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = if (immersiveVideo != null) 1f - videoShown else 1f }
                                .lightBlur({ coverBlur.value + pauseBlur.value }, unbounded = true)
                        ) {
                            PlayerArtwork(
                                track = track,
                                isPlaying = isPlaying,
                                showLoading = showLoading,
                                vibrator = vibrator,
                                onLongPress = onLongPressCover,
                                video = activeVideo?.takeIf { immersiveVideo == null },
                                videoShown = videoShown,
                                coverGlow = null,
                                swipeOffset = { swipe.value },
                                swipeProgress = swipeProgress
                            )
                        }
                        TextShade(shown = lyricsShown, chat = liveChat != null)
                        AnimatedVisibility(
                            visible = lyricsShown,
                            enter = fadeIn(animationSpec = tween(350)),
                            exit = fadeOut(animationSpec = tween(250)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (liveChat != null) {
                                LiveChatOverlay(chat = liveChat, composing = chatComposing)
                            } else {
                                LyricsOverlay(
                                    lines = lyrics.orEmpty(),
                                    positionMs = positionMs,
                                    onSeek = onSeek
                                )
                            }
                        }
                    }
                },
                panel = {
                    PlayerPanel(
                        landscape = true,
                        glass = when {
                            immersiveVideo != null && videoShown > 0f -> {
                                {
                                    FrostedVideoGlass(
                                        state = immersiveVideo,
                                        tint = PanelColors.container.copy(alpha = 0.42f)
                                    )
                                }
                            }
                            backdropVideo != null && videoShown > 0f -> {
                                {
                                    val frost = 1f - 0.58f * videoShown
                                    val panel = PanelColors.container
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .drawBehind {
                                                drawRect(panel.copy(alpha = frost + (1f - frost) * swipeProgress()))
                                            }
                                    )
                                }
                            }
                            else -> null
                        },
                        track = track,
                        activeQueue = activeQueue,
                        isFavorite = isFavorite,
                        downloadState = downloadState,
                        isPlaying = isPlaying,
                        repeatMode = repeatMode,
                        shuffleEnabled = shuffleEnabled,
                        positionMs = positionMs,
                        livePosition = livePosition,
                        durationMs = durationMs,
                        vibrator = vibrator,
                        onTogglePlay = onTogglePlay,
                        onSeek = onSeek,
                        onFavoriteClick = onFavoriteClick,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onRepeat = onRepeat,
                        onShuffle = onShuffle,
                        onDislike = onDislike,
                        trackFx = trackFx,
                        liveChat = liveChat,
                        onChatCompose = { chatComposing = true },
                        onArtistClick = onArtistClick,
                        onAlbumClick = onAlbumClick,
                        lyricsAvailable = lyricsAvailable,
                        lyricsShown = lyricsShown,
                        onToggleLyrics = onToggleLyricsAction,
                        onOpenQueue = onOpenQueueAction,
                        onTrackMenuClick = onOpenTrackMenu,
                        onOpenFx = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            fxOpen = true
                        },
                        onOpenSignalPath = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            signalPathOpen = true
                        },
                        videoAvailable = videoToggleAvailable,
                        videoActive = showVideo,
                        onToggleVideo = onToggleVideoStage,
                        enhanced = enhanced,
                        enhancedSlides = enhancedSlides,
                        resolvedSpotifyVariant = resolvedSpotifyVariant,
                        swipeProgress = swipeProgress
                    )
                }
            )
        }

        PlayerMicroToast(
            text = microToastText,
            lightTheme = lightTheme,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp)
        )

        if (fxOpen && trackFx != null) {
            TrackFxSheet(
                fx = trackFx,
                live = live,
                onChange = onTrackFxChange,
                onDismiss = { fxOpen = false }
            )
        }

        if (signalPathOpen) {
            SignalPathSheet(
                track = track,
                live = live,
                downloaded = downloaded,
                enhanced = enhanced,
                trackFx = trackFx,
                resolvedVariant = resolvedSpotifyVariant,
                onSelectSpotifyVariant = { id, variant ->
                    onSelectSpotifyVariant(id, variant)
                    resolvedSpotifyVariant = variant.copy(isManualOverride = true)
                    spotifyVariantNonce++
                    signalPathOpen = false
                },
                onOpenTrackFx = if (trackFx != null) {
                    {
                        signalPathOpen = false
                        fxOpen = true
                    }
                } else {
                    null
                },
                onDismiss = { signalPathOpen = false }
            )
        }

        if (liveChat != null && chatComposing) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                FloatingChatComposer(chat = liveChat, onDone = { chatComposing = false })
            }
        }

        if (showQueue) {
            // The player dims as the sheet comes up; only catch taps while open so closing never
            // steals taps from the player controls or creates a re-open cooldown.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = (1f - queueHidden.value).coerceIn(0f, 1f) }
                    .background(Color.Black.copy(alpha = 0.5f))
                    .then(
                        if (queueTargetOpen) {
                            Modifier.pointerInput(Unit) { detectTapGestures { setQueueOpen(false) } }
                        } else {
                            Modifier
                        }
                    )
            )
            QueueTimelinePanel(
                activeQueue = activeQueue,
                currentTrack = track,
                isPlaying = isPlaying,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                pinnedQueueIds = pinnedQueueIds,
                queueUndo = queueUndo,
                waveRefilling = waveRefilling,
                activeRadioKind = activeRadioKind,
                togetherState = togetherState,
                castingTo = castingTo,
                playingFrom = playingFrom,
                onDismiss = { setQueueOpen(false) },
                onReorder = onReorderQueue,
                onPlayTrack = onPlayTrackFromQueue,
                onRemoveTrack = onRemoveFromQueue,
                onClearUpNext = onClearUpNext,
                onUndoQueue = onUndoQueue,
                onDismissQueueUndo = onDismissQueueUndo,
                onToggleShuffle = onShuffle,
                onCycleRepeat = onRepeat,
                onRequestMoreWave = onRequestMoreWave,
                onDisconnectCast = onDisconnectCast,
                onOpenTogether = {
                    setQueueOpen(false)
                    onOpenTogether()
                },
                sheetOffset = { queueHidden.value * queueHeightPx },
                onSheetDragStart = startQueueDrag,
                onSheetDrag = dragQueue,
                onSheetRelease = releaseQueue,
                backHandlerEnabled = queueTargetOpen,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(QueueHeightFraction)
                    .graphicsLayer { translationY = queueHidden.value * size.height }
            )
        }
    }
    }
    }
}

/** What a vertical drag on the player moves, decided by its first movement. */
private enum class PlayerPull { Undecided, Queue, Player }

// Pulled down this far (of its height), or flung, the player folds away; its corners round to this.
internal const val CollapseMeantFraction = 0.22f
internal val PulledCorner = 36.dp
// Folding away: no bounce, quick, and it takes up the fling's speed.
internal val CollapseSpring = spring<Float>(dampingRatio = 1f, stiffness = 900f, visibilityThreshold = 1f)
// How dark the screen behind is as the player starts coming down.
internal const val PulledScrim = 0.45f
// From this far down the player fades into the mini player.
internal const val CollapseFadeFrom = 0.7f

/** Plain mutable float box updated during measure and read in draw phase without triggering recomposition. */
private class FloatBox(var value: Float = 0f)

/**
 * Borderless portrait layout ("Чистый воздух × M3E Connected Transport"):
 * measures the floating dock and unboxed middle controls at natural height first, hands all
 * remaining upper space to the Viewing Sanctuary (0–48% Y, zero buttons), and layers the
 * full-height Lyrics/LiveChat sky above the middle controls and beneath the floating dock.
 */
@Composable
private fun PortraitPlayerLayout(
    sanctuary: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    sky: @Composable () -> Unit,
    dock: @Composable () -> Unit,
    onCinemaShiftMeasured: (Float) -> Unit
) {
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            Box { sanctuary() }
            Box { controls() }
            Box { sky() }
            Box { dock() }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val loose = Constraints(minWidth = width, maxWidth = width, minHeight = 0, maxHeight = height)
        val dockPlaceable = measurables[3].measure(loose)
        val controlsMaxH = (height - dockPlaceable.height).coerceAtLeast(0)
        val controlsPlaceable = measurables[1].measure(
            Constraints(minWidth = width, maxWidth = width, minHeight = 0, maxHeight = controlsMaxH)
        )
        val sanctuaryHeight = (height - dockPlaceable.height - controlsPlaceable.height)
            .coerceAtLeast(120.dp.roundToPx().coerceAtMost(height))
        val sanctuaryPlaceable = measurables[0].measure(Constraints.fixed(width, sanctuaryHeight))
        val skyPlaceable = measurables[2].measure(Constraints.fixed(width, height))
        onCinemaShiftMeasured(((height - sanctuaryHeight) / 2f).coerceAtLeast(0f))
        layout(width, height) {
            sanctuaryPlaceable.place(0, 0)
            controlsPlaceable.place(0, height - dockPlaceable.height - controlsPlaceable.height)
            skyPlaceable.place(0, 0)
            dockPlaceable.place(0, height - dockPlaceable.height)
        }
    }
}

/**
 * Cover on top, panel at the bottom (landscape uses side-by-side layout).
 */
@Composable
private fun PlayerLayout(
    artwork: @Composable () -> Unit,
    panel: @Composable () -> Unit,
    // Sideways: the cover on the left, as tall as the screen, the panel beside it.
    landscape: Boolean = false
) {
    val overlap = 44.dp
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            Box { artwork() }
            Box { panel() }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if (landscape) {
            val artWidth = minOf(height, width / 2)
            val overlapPx = overlap.roundToPx()
            val artPlaceable = measurables[0].measure(Constraints.fixed(artWidth, height))
            val panelPlaceable = measurables[1].measure(Constraints.fixed(width - artWidth + overlapPx, height))
            return@Layout layout(width, height) {
                artPlaceable.place(0, 0)
                panelPlaceable.place(artWidth - overlapPx, 0)
            }
        }
        val panelPlaceable = measurables[1].measure(
            Constraints(minWidth = width, maxWidth = width, maxHeight = height)
        )
        val artHeight = (height - panelPlaceable.height + overlap.roundToPx()).coerceAtLeast(0)
        val artPlaceable = measurables[0].measure(Constraints.fixed(width, artHeight))
        layout(width, height) {
            artPlaceable.place(0, 0)
            panelPlaceable.place(0, height - panelPlaceable.height)
        }
    }
}

@Composable
private fun PlayerArtwork(
    track: SoundCloudTrack,
    isPlaying: Boolean,
    showLoading: Boolean,
    vibrator: android.os.Vibrator?,
    onLongPress: () -> Unit,
    video: PlayerVideoState? = null,
    videoShown: Float = 0f,
    // The cover whole, its glow drawn from it: see [GlowingCover].
    coverGlow: CoverGlow? = null,
    // Where a sideways swipe has the picture, and how far into it the screen is.
    swipeOffset: () -> Float = { 0f },
    swipeProgress: () -> Float = { 0f },
    portraitBorderless: Boolean = false,
    clipZoomed: Boolean = false,
    clipBottomClearance: Dp = 12.dp,
    cinemaShiftY: () -> Float = { 0f },
    onTap16x9Clip: (() -> Unit)? = null,
    onDoubleTap16x9Clip: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val pressScale = remember { Animatable(1f) }
    val playScale = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 1.04f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "artworkPlayScale"
    )
    val clipInteractive = portraitBorderless && video != null && videoShown > 0.5f
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnTapClip by rememberUpdatedState(onTap16x9Clip)
    val currentOnDoubleTapClip by rememberUpdatedState(onDoubleTap16x9Clip)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (portraitBorderless) Modifier else Modifier.clipToBounds())
            .background(
                if (coverGlow != null) {
                    Color.Transparent
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (video != null) 1f - videoShown else 1f)
                }
            )
            .pointerInput(track.permalinkUrl, clipInteractive) {
                detectTapGestures(
                    onTap = if (clipInteractive) {
                        { currentOnTapClip?.invoke() }
                    } else {
                        null
                    },
                    onDoubleTap = if (clipInteractive) {
                        { currentOnDoubleTapClip?.invoke() }
                    } else {
                        null
                    },
                    onLongPress = {
                        // Long-pressing the cover opens the track's actions, with a heavy click
                        // and a spring pulse so the gesture reads as deliberate.
                        try {
                            vibrator?.vibrate(
                                android.os.VibrationEffect.createPredefined(
                                    android.os.VibrationEffect.EFFECT_HEAVY_CLICK
                                )
                            )
                        } catch (e: Exception) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        coroutineScope.launch {
                            pressScale.animateTo(1.06f, animationSpec = tween(150))
                            pressScale.animateTo(
                                1f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                            )
                            currentOnLongPress()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (coverGlow != null) {
            // Paused, the cover settles back a little, as if set down.
            val restScale = animateFloatAsState(
                targetValue = if (isPlaying) 1f else 0.9f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                label = "coverRestScale"
            )
            GlowingCover(
                artworkUrl = track.artworkUrl,
                glow = coverGlow,
                scale = { restScale.value * pressScale.value },
                alpha = if (video != null) 1f - videoShown else 1f,
                swipeOffset = swipeOffset,
                swipeProgress = swipeProgress,
                bottomGap = if (portraitBorderless) CoverBorderlessBottomGap else PlayerPanelOverlap + CoverBottomGap
            )
            if (video != null) {
                AmbientVideo(
                    state = video,
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
                    bottom = if (portraitBorderless) clipBottomClearance else PlayerPanelOverlap + 36.dp,
                    overBackdrop = true,
                    alpha = videoShown,
                    edgeFade = { 1f - swipeProgress() },
                    fit = true,
                    zoomed = clipZoomed,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            swiped(swipeOffset(), swipeProgress(), rounded = false)
                            translationY += cinemaShiftY()
                        }
                )
            }
        } else Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    swiped(swipeOffset(), swipeProgress())
                    val s = playScale.value * pressScale.value
                    scaleX *= s
                    scaleY *= s
                }
        ) {
            AsyncImage(
                model = artworkUrlForSize(track.artworkUrl, 500.dp),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (video != null) 1f - videoShown else 1f },
                contentScale = ContentScale.Crop
            )
            if (video != null) {
                AmbientVideo(
                    state = video,
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
                    bottom = PlayerPanelOverlap + 36.dp,
                    overBackdrop = true,
                    alpha = videoShown,
                    fit = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Keeps the status bar legible on non-glow covers (landscape).
        if (coverGlow == null) Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .graphicsLayer { alpha = if (video != null) 1f - videoShown else 1f }
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent)
                    )
                )
        )

        AnimatedVisibility(
            visible = showLoading,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut()
        ) {
            AppContainedLoadingIndicator(modifier = Modifier.size(84.dp))
        }
    }
}

/**
 * The cover whole: a square as large as fits comfortably in the upper viewing sanctuary, its
 * picture recorded as [glow] for the live Ambilight/Copies backdrop filling the screen.
 */
@Composable
private fun GlowingCover(
    artworkUrl: String?,
    glow: CoverGlow,
    scale: () -> Float,
    alpha: Float,
    swipeOffset: () -> Float,
    swipeProgress: () -> Float,
    bottomGap: Dp = CoverBorderlessBottomGap
) {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val top = statusBar + CoverTopClearance
        val room = (maxHeight - top - bottomGap).coerceAtLeast(96.dp)
        val side = minOf(room, maxWidth - CoverSideMargin * 2, CoverMaxSide).coerceAtLeast(96.dp)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = top + ((room - side) / 2).coerceAtLeast(0.dp))
                .size(side)
                // Swiped, it goes with the finger; the glow, out meanwhile, is drawn from where
                // it is.
                .graphicsLayer { swiped(swipeOffset(), swipeProgress(), rounded = false) }
                .glowSource(glow, LocalGlowSpace.current)
                .graphicsLayer {
                    val s = scale()
                    scaleX = s
                    scaleY = s
                    this.alpha = alpha
                    shape = RoundedCornerShape(CoverCorner)
                    clip = true
                }
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            AsyncImage(
                model = artworkUrlForSize(artworkUrl, 500.dp),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

private val CoverTopClearance = 16.dp
private val CoverBottomGap = 16.dp
private val CoverBorderlessBottomGap = 14.dp
private val CoverSideMargin = 20.dp
private val CoverMaxSide = 368.dp
private val CoverCorner = 28.dp
private val FloatingDockHeight = 60.dp
private val FloatingDockBottomPadding = 14.dp

// The cover swiped sideways: how far it goes before it has shrunk all it will, and what a flick is.
private val SwipeFlingVelocity = 900.dp
private val SwipeMinFling = 24.dp
private val SwipeSettle = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

/** The artwork (or a video) as the swipe has it: along with the finger, shrunk back, rounded. */
private fun androidx.compose.ui.graphics.GraphicsLayerScope.swiped(offset: Float, progress: Float, rounded: Boolean = true) {
    translationX = offset
    val s = 1f - 0.14f * progress
    scaleX = s
    scaleY = s
    if (rounded && progress > 0f) {
        shape = RoundedCornerShape(32.dp * progress)
        clip = true
    }
}

/**
 * Side pane used in landscape orientation: shares the exact same editorial identity, wavy scrubber,
 * Signal Path whisper, M3E Connected Transport Group, and Floating Capsule Dock as portrait,
 * scaled neatly with [ScaleDownToFit].
 */
@Composable
private fun PlayerPanel(
    glass: (@Composable BoxScope.() -> Unit)? = null,
    landscape: Boolean = false,
    track: SoundCloudTrack,
    activeQueue: List<SoundCloudTrack>,
    isFavorite: Boolean,
    downloadState: DownloadState?,
    isPlaying: Boolean,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    positionMs: () -> Long,
    livePosition: () -> Long,
    durationMs: Long,
    vibrator: android.os.Vibrator?,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onFavoriteClick: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
    onShuffle: () -> Unit,
    onDislike: (() -> Unit)? = null,
    trackFx: com.example.myapplication.data.TrackFx? = null,
    liveChat: com.example.myapplication.data.YouTubeLiveChat? = null,
    onChatCompose: () -> Unit = {},
    onArtistClick: (SoundCloudUser) -> Unit,
    onAlbumClick: ((SoundCloudTrack) -> Unit)? = null,
    lyricsAvailable: Boolean,
    lyricsShown: Boolean,
    onToggleLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onTrackMenuClick: () -> Unit,
    onOpenFx: () -> Unit,
    onOpenSignalPath: () -> Unit,
    videoAvailable: Boolean = false,
    videoActive: Boolean = true,
    onToggleVideo: () -> Unit = {},
    enhanced: Boolean = false,
    enhancedSlides: Boolean = true,
    resolvedSpotifyVariant: com.example.myapplication.data.SpotifyAudio.ResolvedVariant? = null,
    swipeProgress: () -> Float = { 0f }
) {
    val onPanel = PanelColors.content
    val lightTheme = isLightTheme()
    val fromPhone = track.urn?.startsWith("local:") == true
    val live = track.liveVideoId != null
    val downloaded = !fromPhone && downloadState == DownloadState.DOWNLOADED
    val hasAlbum = onAlbumClick != null && !live && !fromPhone &&
        (track.urn?.startsWith("yandex:track:") == true || track.youTubeVideoId != null || track.spotifyId != null)
    val currentIndex = activeQueue.indexOfFirst { it.id == track.id }
    val nextTrack = if (currentIndex >= 0) activeQueue.getOrNull(currentIndex + 1) else null

    Surface(
        modifier = if (landscape) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
        shape = if (landscape) {
            RoundedCornerShape(topStart = 44.dp, bottomStart = 44.dp)
        } else {
            RoundedCornerShape(topStart = 44.dp, topEnd = 44.dp)
        },
        color = if (glass != null) Color.Transparent else PanelColors.container,
        contentColor = onPanel
    ) {
        BoxWithConstraints {
            glass?.invoke(this)
            ScaleDownToFit(
                enabled = landscape,
                modifier = if (landscape) {
                    Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 560.dp)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                } else {
                    Modifier
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LocalTogether.current?.let { badge ->
                        TogetherFloatingPill(
                            label = badge.label,
                            lightTheme = lightTheme,
                            swipeProgress = swipeProgress,
                            onClick = badge.onClick
                        )
                    }
                    PlayerIdentityBand(
                        track = track,
                        fromPhone = fromPhone,
                        hasAlbum = hasAlbum,
                        isFavorite = isFavorite,
                        onArtistClick = onArtistClick,
                        onAlbumClick = onAlbumClick,
                        onFavoriteClick = onFavoriteClick,
                        onTrackMenuClick = onTrackMenuClick
                    )
                    val signalWhisper: @Composable () -> Unit = {
                        SignalPathWhisper(
                            track = track,
                            live = live,
                            downloaded = downloaded,
                            enhanced = enhanced,
                            enhancedSlides = enhancedSlides,
                            resolvedVariant = resolvedSpotifyVariant,
                            onClick = onOpenSignalPath
                        )
                    }
                    if (live) {
                        LiveSignalRow(color = onPanel, whisper = signalWhisper)
                    } else {
                        PlayerWavySeekBar(
                            trackId = track.id,
                            positionMs = positionMs,
                            livePosition = livePosition,
                            isPlaying = isPlaying,
                            hidden = false,
                            durationMs = durationMs,
                            vibrator = vibrator,
                            onSeek = onSeek,
                            centerWhisper = signalWhisper
                        )
                    }
                    ConnectedTransportRow(
                        isPlaying = isPlaying,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        liveChat = liveChat,
                        lyricsShown = lyricsShown,
                        lightTheme = lightTheme,
                        swipeProgress = swipeProgress,
                        onPrevious = onPrevious,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                        onShuffle = onShuffle,
                        onDislike = onDislike,
                        onRepeat = onRepeat,
                        onToggleChat = onToggleLyrics,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FloatingCapsuleDock(
                        nextTrack = nextTrack,
                        queueSize = activeQueue.size,
                        live = live,
                        liveChat = liveChat,
                        lyricsAvailable = lyricsAvailable,
                        lyricsShown = lyricsShown,
                        trackFx = trackFx,
                        videoAvailable = videoAvailable,
                        videoActive = videoActive,
                        lightTheme = lightTheme,
                        swipeProgress = swipeProgress,
                        onOpenQueue = onOpenQueue,
                        onToggleLyrics = onToggleLyrics,
                        onOpenFx = onOpenFx,
                        onToggleVideo = onToggleVideo,
                        onChatCompose = onChatCompose
                    )
                }
            }
        }
    }
}

// How small a long title may be set to keep to its one line, before it takes two.
private val PlayerTitleOneLineMin = 22.sp
// Two lines in one line's height: this size, the lines half the full line's height apart. About
// two thirds of the full size, which keeps a long title whole and still headline-heavy, where one
// line shrunk to fit it was set too small to read.
private val PlayerTitleTwoLineSize = 17.sp

/**
 * The track's title on the player's panel, always in one full-size line's height, so that the panel
 * is as tall for every track and the cover as large. A title too long for the line is set a little
 * smaller, a step at a time, down to [PlayerTitleOneLineMin]; longer, it takes two close lines at
 * [PlayerTitleTwoLineSize] in that same height; longer still, the second is cut short, and a touch
 * shows it whole over the panel. Nothing moves meanwhile: no running text, nothing drawn on every
 * frame. [onClick]: what a tap does otherwise (the track's album).
 */
@Composable
private fun PlayerTitle(title: String, onClick: (() -> Unit)?) {
    val haptic = LocalHapticFeedback.current
    val style = MaterialTheme.typography.headlineMedium
    val color = LocalContentColor.current
    val density = LocalDensity.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer(cacheSize = 0)
    // Cut short even in two lines: the whole of it is a touch away.
    var cut by remember(title) { mutableStateOf(false) }
    var whole by remember(title) { mutableStateOf(false) }
    var width by remember { mutableIntStateOf(0) }
    val showWhole = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        whole = true
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            // One line's height at the full size, however the title is set in it.
            .height(with(density) { style.lineHeight.toDp() })
            .onSizeChanged { width = it.width },
        contentAlignment = Alignment.CenterStart
    ) {
        // Worked out once for a title and a width, before it is drawn: no frame shows it at the
        // wrong size first.
        val room = constraints.maxWidth
        val (setStyle, lines) = remember(title, room, style, density) {
            fitPlayerTitle(measurer, title, style, room)
        }
        androidx.compose.foundation.text.BasicText(
            text = title,
            style = setStyle.copy(color = color),
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout ->
                cut = layout.lineCount > 0 && layout.isLineEllipsized(layout.lineCount - 1)
            },
            modifier = Modifier
                // Free of the box's height: two half-height lines, each rounded up to whole pixels,
                // come a pixel taller than it, and held to it the second was cut away.
                .wrapContentHeight(unbounded = true)
                .clip(RoundedCornerShape(12.dp))
                .then(
                    when {
                        onClick != null -> Modifier.combinedClickable(
                            onClick = onClick,
                            onLongClick = if (cut) showWhole else null
                        )
                        cut -> Modifier.combinedClickable(onClick = showWhole, onLongClick = showWhole)
                        else -> Modifier
                    }
                )
        )
        if (whole) {
            WholeTitle(title = title, width = width, onDismiss = { whole = false })
        }
    }
}

/**
 * How [PlayerTitle] sets [title] in [width] px: the largest size from [style]'s down to
 * [PlayerTitleOneLineMin] it fits on one line at; failing that, two lines at
 * [PlayerTitleTwoLineSize], each half of [style]'s line height, so the two take the one's room.
 */
private fun fitPlayerTitle(
    measurer: androidx.compose.ui.text.TextMeasurer,
    title: String,
    style: androidx.compose.ui.text.TextStyle,
    width: Int
): Pair<androidx.compose.ui.text.TextStyle, Int> {
    val constraints = Constraints(maxWidth = width.coerceAtLeast(0))
    var size = style.fontSize.value
    while (size >= PlayerTitleOneLineMin.value) {
        val one = style.copy(fontSize = size.sp)
        if (!measurer.measure(title, one, maxLines = 1, constraints = constraints).hasVisualOverflow) {
            return one to 1
        }
        size -= 1f
    }
    return style.copy(
        fontSize = PlayerTitleTwoLineSize,
        lineHeight = (style.lineHeight.value / 2).sp,
        letterSpacing = (-0.2).sp,
        // Each line its half of the height exactly, the letters in its middle: the two sit close,
        // and together as tall as the one line was.
        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
            alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
            trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.None
        )
    ) to 2
}

/** A title cut short, whole: in a card over where it stands, as wide as its line, until let go. */
@Composable
private fun WholeTitle(title: String, width: Int, onDismiss: () -> Unit) {
    val density = LocalDensity.current
    val gap = with(density) { 8.dp.roundToPx() }
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) }
    // Over the title, or under it where there is no room above.
    val position = remember(gap) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val x = anchorBounds.left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                val above = anchorBounds.top - popupContentSize.height - gap
                return IntOffset(x, if (above >= 0) above else anchorBounds.bottom + gap)
            }
        }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true)
    ) {
        val light = isLightTheme()
        Surface(
            onClick = onDismiss,
            shape = RoundedCornerShape(24.dp),
            color = PanelColors.container.copy(alpha = if (light) 0.96f else 0.92f),
            contentColor = PanelColors.content,
            shadowElevation = 8.dp,
            modifier = Modifier
                .width(with(density) { width.toDp() })
                .graphicsLayer {
                    alpha = shown.value.coerceIn(0f, 1f)
                    val scale = 0.92f + 0.08f * shown.value
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 1f)
                }
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
            )
        }
    }
}

/**
 * Lays [content] out at its own height and, where that is more than there is room for, draws it
 * smaller, whole and centred, rather than cutting it off or making it scroll. [enabled] false: in
 * the ordinary way, as tall as it is.
 */
@Composable
private fun ScaleDownToFit(enabled: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        if (!enabled) {
            val placeable = measurables.first().measure(constraints)
            return@Layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
        val placeable = measurables.first().measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val height = constraints.maxHeight
        val scale = if (placeable.height > height) height.toFloat() / placeable.height else 1f
        val width = constraints.maxWidth
        layout(width, height) {
            placeable.placeWithLayer((width - placeable.width) / 2, (height - placeable.height) / 2) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            }
        }
    }
}

/** Thick expressive seek bar with a tick every 2% of a manual drag. */
/**
 * The controls over a video on the whole screen, as YouTube has them: previous, play and next in
 * the middle, the time and a bar to seek along at the bottom, on a shade over the picture. A tap
 * brings them up, and while it plays they go again a few seconds after the last touch; a tap on
 * them puts them away at once. Everything on the screen is taken by the video meanwhile: taps
 * used to fall through the picture to the screens under the player.
 */
@Composable
private fun BoxScope.LandscapeControls(
    isPlaying: Boolean,
    live: Boolean,
    positionMs: () -> Long,
    durationMs: Long,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    var shown by remember { mutableStateOf(true) }
    // Bumped by every touch on the controls, so they stay while being used.
    var touched by remember { mutableIntStateOf(0) }
    LaunchedEffect(shown, touched, isPlaying) {
        if (shown && isPlaying) {
            delay(LANDSCAPE_CONTROLS_HIDE_MS)
            shown = false
        }
    }
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .matchParentSize()
            .pointerInput(Unit) { detectTapGestures { shown = !shown } }
    )
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(260)),
        modifier = Modifier.matchParentSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .pointerInput(Unit) { detectTapGestures { shown = false } }
        ) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(40.dp)
            ) {
                IconButton(
                    onClick = { touched++; haptic.performHapticFeedback(HapticFeedbackType.LongPress); onPrevious() },
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = tr("Предыдущий трек"), tint = Color.White, modifier = Modifier.size(40.dp))
                }
                IconButton(
                    onClick = { touched++; haptic.performHapticFeedback(HapticFeedbackType.LongPress); onTogglePlay() },
                    modifier = Modifier
                        .size(76.dp)
                        .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) tr("Пауза") else tr("Играть"),
                        tint = Color.White,
                        modifier = Modifier.size(52.dp)
                    )
                }
                IconButton(
                    onClick = { touched++; haptic.performHapticFeedback(HapticFeedbackType.LongPress); onNext() },
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = tr("Следующий трек"), tint = Color.White, modifier = Modifier.size(40.dp))
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 16.dp)
            ) {
                if (live) {
                    LiveMark(color = Color.White)
                } else {
                    // The time as the bar draws it, and the bar itself: only these follow the
                    // track, while the controls are up.
                    var dragged by remember { mutableStateOf<Float?>(null) }
                    val duration = durationMs.coerceAtLeast(1L)
                    val position = dragged?.let { (it * duration).toLong() } ?: positionMs().coerceIn(0L, duration)
                    Text(
                        text = formatDuration(position) + " / " + formatDuration(durationMs),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                    Slider(
                        value = position.toFloat() / duration,
                        onValueChange = { touched++; dragged = it },
                        onValueChangeFinished = {
                            dragged?.let { onSeek((it * duration).toLong()) }
                            dragged = null
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = PanelColors.accent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                        )
                    )
                }
            }
        }
    }
}

private const val LANDSCAPE_CONTROLS_HIDE_MS = 3_000L

/**
 * Luminous borderless frosted glass for player floating controls (Prev/Next caps, paused Play
 * pill, active flank toggles, Capsule Dock, micro-toast). Zero 1dp decorative borders and zero
 * extra BlurEffect passes: over cover/16:9 glow, VideoBackdrop is already blurred; over 9:16
 * videoshots, a single shared FrostedVideoBackdrop blurs the lower area once per frame.
 */
private fun Modifier.playerLuminousGlass(
    shape: Shape,
    panel: Color,
    lightTheme: Boolean,
    swipeProgress: () -> Float = { 0f },
    baseAlphaDark: Float = 0.40f,
    baseAlphaLight: Float = 0.66f,
    firmAlphaDark: Float = 0.78f,
    firmAlphaLight: Float = 0.88f
): Modifier = this
    .clip(shape)
    .drawBehind {
        val swipe = swipeProgress().coerceIn(0f, 1f)
        val base = if (lightTheme) baseAlphaLight else baseAlphaDark
        val firm = if (lightTheme) firmAlphaLight else firmAlphaDark
        drawRect(panel.copy(alpha = base + (firm - base) * swipe))
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (lightTheme) 0.44f else 0.15f),
                1f to Color.White.copy(alpha = if (lightTheme) 0.10f else 0.02f)
            )
        )
    }

/** Compact borderless Listen Together pill floating directly above the identity band when active. */
@Composable
private fun TogetherFloatingPill(
    label: String,
    lightTheme: Boolean,
    swipeProgress: () -> Float,
    onClick: () -> Unit
) {
    val onPanel = PanelColors.content
    val panel = PanelColors.container
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .playerLuminousGlass(
                shape = CircleShape,
                panel = panel,
                lightTheme = lightTheme,
                swipeProgress = swipeProgress,
                baseAlphaDark = 0.44f,
                baseAlphaLight = 0.72f
            )
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(start = 10.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Groups,
            contentDescription = null,
            tint = PanelColors.accent,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = onPanel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = onPanel.copy(alpha = 0.62f),
            modifier = Modifier.size(15.dp)
        )
    }
}

/**
 * Unboxed editorial identity band in the lower thumb zone:
 * left holds fixed-height [PlayerTitle] (with [WholeTitle] popup and zero hidden album conflict)
 * above crisp inline navigable Artist links + explicit Album link; right holds unboxed 44dp Heart
 * and visible 44dp `•••` Track Menu.
 */
@Composable
private fun PlayerIdentityBand(
    track: SoundCloudTrack,
    fromPhone: Boolean,
    hasAlbum: Boolean,
    isFavorite: Boolean,
    onArtistClick: (SoundCloudUser) -> Unit,
    onAlbumClick: ((SoundCloudTrack) -> Unit)?,
    onFavoriteClick: () -> Unit,
    onTrackMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val onPanel = PanelColors.content
    val credited = remember(track) {
        track.artists?.takeIf { it.isNotEmpty() } ?: listOfNotNull(track.user)
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            PlayerTitle(
                title = track.title ?: "Unknown Track",
                onClick = null
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (credited.isEmpty()) {
                    Text(
                        text = "Unknown Artist",
                        style = MaterialTheme.typography.titleSmall,
                        color = onPanel.copy(alpha = 0.78f),
                        maxLines = 1
                    )
                }
                credited.forEachIndexed { index, artist ->
                    if (index > 0) {
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelMedium,
                            color = onPanel.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .heightIn(min = 30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .then(
                                if (!fromPhone) {
                                    Modifier.clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onArtistClick(artist)
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 3.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = artist.username ?: "Unknown Artist",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = onPanel.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!fromPhone) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = onPanel.copy(alpha = 0.56f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                if (hasAlbum && onAlbumClick != null) {
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.labelMedium,
                        color = onPanel.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    Row(
                        modifier = Modifier
                            .heightIn(min = 30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onAlbumClick(track)
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = onPanel.copy(alpha = 0.78f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = tr("Альбом"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = onPanel.copy(alpha = 0.86f),
                            maxLines = 1
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = onPanel.copy(alpha = 0.56f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            val heartScale = animateFloatAsState(
                targetValue = if (isFavorite) 1.12f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "playerHeartScale"
            )
            val heartTint by animateColorAsState(
                targetValue = if (isFavorite) PanelColors.accent else onPanel.copy(alpha = 0.88f),
                animationSpec = tween(260),
                label = "playerHeartTint"
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClick = onFavoriteClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) tr("Убрать из любимых") else tr("В любимые"),
                    tint = heartTint,
                    modifier = Modifier
                        .size(23.dp)
                        .graphicsLayer {
                            val s = heartScale.value
                            scaleX = s
                            scaleY = s
                        }
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClick = onTrackMenuClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = tr("Меню трека"),
                    tint = onPanel.copy(alpha = 0.88f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

private fun shortSourceName(source: String): String {
    val low = source.lowercase()
    return when {
        "youtube" in low -> "YouTube"
        "яндекс" in low || "yandex" in low -> tr("Яндекс")
        "soundcloud" in low -> "SoundCloud"
        else -> source
    }
}

private fun signalSourceDotColor(
    track: SoundCloudTrack,
    live: Boolean,
    resolvedSource: String?,
    fallback: Color
): Color {
    if (live) return Color(0xFFFF3B30)
    val label = (resolvedSource ?: "").lowercase()
    return when {
        "youtube" in label -> Color(0xFFFF4E45)
        "яндекс" in label || "yandex" in label -> Color(0xFFF7C92A)
        "soundcloud" in label -> Color(0xFFFF6D2E)
        track.spotifyId != null -> Color(0xFF1ED760)
        track.urn?.startsWith("yandex:") == true -> Color(0xFFF7C92A)
        track.youTubeVideoId != null -> Color(0xFFFF4E45)
        track.urn?.startsWith("local:") == true -> fallback
        else -> Color(0xFFFF6D2E)
    }
}

/**
 * Quiet centered Signal Path Whisper directly between timestamps:
 * reveals actual audio provenance (`Spotify → YouTube [OnPhone] [+AI] ›`) and opens [SignalPathSheet].
 */
@Composable
private fun SignalPathWhisper(
    track: SoundCloudTrack,
    live: Boolean,
    downloaded: Boolean,
    enhanced: Boolean,
    enhancedSlides: Boolean,
    resolvedVariant: com.example.myapplication.data.SpotifyAudio.ResolvedVariant?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onPanel = PanelColors.content
    val dotColor = signalSourceDotColor(track, live, resolvedVariant?.source, PanelColors.accent)
    val label = when {
        track.spotifyId != null && resolvedVariant != null -> "Spotify → ${shortSourceName(resolvedVariant.source)}"
        track.spotifyId != null -> "Spotify"
        else -> trackServiceName(track)
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(dotColor, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = onPanel.copy(alpha = 0.80f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (downloaded) {
            Icon(
                imageVector = ServiceIcons.OnPhone,
                contentDescription = tr("Скачан"),
                tint = onPanel.copy(alpha = 0.80f),
                modifier = Modifier.size(13.dp)
            )
        }
        var shownAi by remember { mutableStateOf(enhanced) }
        if (enhanced) shownAi = true
        AnimatedVisibility(
            visible = enhanced,
            enter = if (enhancedSlides) {
                expandHorizontally(
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                ) + fadeIn()
            } else {
                EnterTransition.None
            },
            exit = shrinkHorizontally() + fadeOut()
        ) {
            Text(
                text = if (shownAi) "· +AI" else "",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = onPanel.copy(alpha = 0.82f),
                maxLines = 1,
                modifier = Modifier.semantics { contentDescription = tr("Улучшено моделью") }
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = onPanel.copy(alpha = 0.52f),
            modifier = Modifier.size(14.dp)
        )
    }
}

/** Live broadcast row matching the wavy scrubber height cleanly, with Signal Path whisper. */
@Composable
private fun LiveSignalRow(
    color: Color,
    whisper: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(Color(0xFFFF3B30), CircleShape)
            )
            Text(
                text = tr("В эфире"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
        whisper()
    }
}

private fun formatTrackFxBrief(fx: com.example.myapplication.data.TrackFx, live: Boolean): String? {
    val speed = if (live) 1f else fx.speed
    return when {
        speed != 1f -> "${"%.2f".format(speed).trimEnd('0').trimEnd('.')}×"
        fx.volume != 100 -> "${fx.volume}%"
        fx.reverb > 0 -> tr("Реверб")
        else -> null
    }
}

/**
 * Signal Path bottom sheet ("Путь звука и источник"): replaces the generic AlertDialog with a
 * borderless cover-themed ModalBottomSheet showing catalog & match mode, 1-tap alternative
 * Spotify source switcher, Track FX & +AI status, downloaded state, and "Открыть в Spotify".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignalPathSheet(
    track: SoundCloudTrack,
    live: Boolean,
    downloaded: Boolean,
    enhanced: Boolean,
    trackFx: com.example.myapplication.data.TrackFx?,
    resolvedVariant: com.example.myapplication.data.SpotifyAudio.ResolvedVariant?,
    onSelectSpotifyVariant: (String, com.example.myapplication.data.SpotifyAudio.ResolvedVariant) -> Unit,
    onOpenTrackFx: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val onPanel = PanelColors.content
    val accent = PanelColors.accent
    val spId = track.spotifyId
    val alternatives = remember(spId, resolvedVariant?.candidateKey) {
        spId?.let { com.example.myapplication.data.SpotifyAudio.alternativeVariants(it) }.orEmpty()
    }
    val tileColor = onPanel.copy(alpha = 0.08f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = PanelColors.container,
        contentColor = onPanel,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(onPanel.copy(alpha = 0.34f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Kicker(text = tr("Путь звука"), color = accent)
                Text(
                    text = tr("Путь звука и источник"),
                    style = MaterialTheme.typography.titleLarge,
                    color = onPanel
                )
            }

            // 1. Catalog & Match Mode
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = tileColor,
                contentColor = onPanel,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Kicker(text = tr("Каталог"), color = onPanel.copy(alpha = 0.62f))
                        if (downloaded) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = ServiceIcons.OnPhone,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = tr("Скачано на устройство"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent
                                )
                            }
                        }
                    }
                    if (spId != null) {
                        if (resolvedVariant == null) {
                            Text(
                                text = "Spotify · ${tr("Вариант ещё подбирается…")}",
                                style = MaterialTheme.typography.titleSmall,
                                color = onPanel
                            )
                        } else {
                            val sec = (resolvedVariant.durationMs / 1000L).coerceAtLeast(0L)
                            val dur = "%d:%02d".format(sec / 60L, sec % 60L)
                            val modeText = when {
                                resolvedVariant.isManualOverride -> tr("Выбрано вручную")
                                resolvedVariant.matchMode == "isrc" -> tr("По ISRC (точное совпадение)")
                                resolvedVariant.matchMode == "popular" -> tr("Популярный вариант YouTube")
                                resolvedVariant.matchMode == "loose" -> tr("Свободная длительность")
                                else -> tr("Точное совпадение")
                            }
                            Text(
                                text = "Spotify → ${resolvedVariant.source}",
                                style = MaterialTheme.typography.titleMedium,
                                color = onPanel
                            )
                            Text(
                                text = resolvedVariant.title + (resolvedVariant.artist.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = onPanel.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$dur · $modeText",
                                style = MaterialTheme.typography.bodySmall,
                                color = onPanel.copy(alpha = 0.65f)
                            )
                        }
                    } else {
                        Text(
                            text = trackServiceName(track),
                            style = MaterialTheme.typography.titleMedium,
                            color = onPanel
                        )
                        Text(
                            text = when {
                                live -> tr("Прямой эфир")
                                downloaded -> tr("На устройстве")
                                else -> tr("Онлайн-поток")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = onPanel.copy(alpha = 0.68f)
                        )
                    }
                }
            }

            // 2. Active stream + 1-tap alternative Spotify source switcher
            if (spId != null && alternatives.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Kicker(
                        text = if (alternatives.size > 1) tr("Выбрать другой источник") else tr("Активный аудиопоток"),
                        color = onPanel.copy(alpha = 0.62f),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    alternatives.forEach { alt ->
                        val isCurrent = resolvedVariant?.candidateKey == alt.candidateKey
                        val altSec = (alt.durationMs / 1000L).coerceAtLeast(0L)
                        val altDur = "%d:%02d".format(altSec / 60L, altSec % 60L)
                        val altDot = signalSourceDotColor(track, live = false, resolvedSource = alt.source, fallback = accent)
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSelectSpotifyVariant(spId, alt)
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isCurrent) accent.copy(alpha = 0.16f) else tileColor,
                            contentColor = onPanel,
                            border = if (isCurrent) BorderStroke(1.5.dp, accent) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(altDot, CircleShape)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${alt.source} · $altDur",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = onPanel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = alt.title + (alt.artist.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = onPanel.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isCurrent) {
                                    Surface(
                                        shape = CircleShape,
                                        color = accent,
                                        contentColor = PanelColors.onAccent
                                    ) {
                                        Text(
                                            text = tr("Активен"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Track FX & +AI Restore status row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (trackFx != null && onOpenTrackFx != null) {
                    val fxSummary = formatTrackFxBrief(trackFx, live) ?: tr("Без эффектов")
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenTrackFx()
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = if (!trackFx.isDefault) accent.copy(alpha = 0.16f) else tileColor,
                        contentColor = onPanel,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = if (!trackFx.isDefault) accent else onPanel.copy(alpha = 0.72f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Kicker(text = tr("Эффекты"), color = onPanel.copy(alpha = 0.62f))
                            }
                            Text(
                                text = fxSummary,
                                style = MaterialTheme.typography.titleSmall,
                                color = onPanel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = tileColor,
                    contentColor = onPanel,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = onPanel.copy(alpha = if (enhanced) 0.92f else 0.56f),
                                modifier = Modifier.size(16.dp)
                            )
                            Kicker(text = tr("Восстановление +AI"), color = onPanel.copy(alpha = 0.62f))
                        }
                        Text(
                            text = if (enhanced) tr("Активно") else tr("Не активно"),
                            style = MaterialTheme.typography.titleSmall,
                            color = onPanel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 4. Open in Spotify action
            if (spId != null) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDismiss()
                        runCatching {
                            val intent = android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://open.spotify.com/track/$spId")
                            )
                            context.startActivity(intent)
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = onPanel.copy(alpha = 0.11f),
                    contentColor = onPanel,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = ServiceIcons.Spotify,
                            contentDescription = null,
                            tint = Color(0xFF1ED760),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tr("Открыть в Spotify"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = onPanel.copy(alpha = 0.65f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * A track's effects: its speed (with presets for slowed and sped up), whether its pitch stays put,
 * and its reverb. Each change is heard at once and kept for the track.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackFxSheet(
    fx: com.example.myapplication.data.TrackFx,
    // A broadcast: no speed, it goes at its own pace.
    live: Boolean,
    onChange: (com.example.myapplication.data.TrackFx) -> Unit,
    onDismiss: () -> Unit
) {
    val onPanel = PanelColors.content
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = PanelColors.container,
        contentColor = onPanel,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(onPanel.copy(alpha = 0.34f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("Эффекты трека"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        tr("Сохраняются для этого трека"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!fx.isDefault) TextButton(onClick = { onChange(com.example.myapplication.data.TrackFx()) }) { Text(tr("Сбросить")) }
            }

            if (live) {
                Text(
                    tr("Эфир идёт в реальном времени: его скорость не меняется"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Скорость"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("%.2f×".format(fx.speed), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = fx.speed,
                onValueChange = { onChange(fx.copy(speed = (Math.round(it * 20f) / 20f))) },
                valueRange = com.example.myapplication.data.TrackFx.MIN_SPEED..com.example.myapplication.data.TrackFx.MAX_SPEED,
                steps = 19
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.8f to tr("Замедлить"), 1f to tr("Обычная"), 1.25f to tr("Ускорить")).forEach { (speed, name) ->
                    FilterChip(
                        selected = fx.speed == speed,
                        onClick = { onChange(fx.copy(speed = speed)) },
                        label = { Text(if (speed == 1f) name else "$name ${"%.2f".format(speed).trimEnd('0').trimEnd('.')}×") }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("Сохранять тон"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Без этого голос ниже в замедлении и выше в ускорении, как у пластинки"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = fx.keepPitch, onCheckedChange = { onChange(fx.copy(keepPitch = it)) })
            }
            }

            // The track's own volume, apart from the phone's: a track mastered too quiet made louder.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("Громкость"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Только этого трека, отдельно от громкости телефона"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("${fx.volume}%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = fx.volume.toFloat(),
                // By fives: a finer step can't be heard, and 100 is easy to land on again.
                onValueChange = { onChange(fx.copy(volume = (Math.round(it / 5f) * 5).coerceIn(com.example.myapplication.data.TrackFx.MIN_VOLUME, com.example.myapplication.data.TrackFx.MAX_VOLUME))) },
                valueRange = com.example.myapplication.data.TrackFx.MIN_VOLUME.toFloat()..com.example.myapplication.data.TrackFx.MAX_VOLUME.toFloat()
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(100, 150, 200, 300).forEach { volume ->
                    FilterChip(
                        selected = fx.volume == volume,
                        onClick = { onChange(fx.copy(volume = volume)) },
                        label = { Text(if (volume == 100) tr("Как есть") else "$volume%") }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("Реверб"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Эхо большого зала"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = fx.reverb > 0,
                    onCheckedChange = { onChange(fx.copy(reverb = if (it) DEFAULT_REVERB else 0)) }
                )
            }
            if (fx.reverb > 0) {
                Slider(
                    value = fx.reverb.toFloat(),
                    onValueChange = { onChange(fx.copy(reverb = it.roundToInt().coerceIn(5, 100))) },
                    valueRange = 5f..100f
                )
            }
        }
    }
}

private const val DEFAULT_REVERB = 40

/** "В ЭФИРЕ" on red: marks a live stream in a list of tracks. */
@Composable
private fun LiveBadge() {
    Text(
        text = tr("В ЭФИРЕ"),
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        modifier = Modifier
            .background(Color(0xFFE5322D), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** "В эфире", with a red dot: a live stream's place for the seek bar, as tall as it. */
@Composable
private fun LiveMark(color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(Color(0xFFFF3B30), CircleShape)
        )
        Text(
            text = tr("В эфире"),
            style = MaterialTheme.typography.titleSmall,
            color = color
        )
    }
}

/**
 * Expressive M3E wavy seek bar + centered Signal Path whisper between timestamps.
 *
 * Performance invariant: reads [rememberPlaybackTick] and [livePosition] strictly inside Canvas
 * draw phase (zero per-frame recomposition, zero Path allocations per frame), and stops ticking
 * completely when paused, dragging, or [hidden] (0 idle wakeups). Timestamps use [derivedStateOf]
 * updating at most once per second.
 */
@Composable
private fun PlayerWavySeekBar(
    trackId: Long,
    positionMs: () -> Long,
    livePosition: () -> Long,
    isPlaying: Boolean,
    hidden: Boolean,
    durationMs: Long,
    vibrator: android.os.Vibrator?,
    onSeek: (Long) -> Unit,
    centerWhisper: @Composable () -> Unit
) {
    val onPanel = PanelColors.content
    val accent = PanelColors.accent
    val inactiveColor = onPanel.copy(alpha = 0.22f)
    val density = LocalDensity.current
    val currentDuration by rememberUpdatedState(durationMs)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentSampled by rememberUpdatedState(positionMs)
    val currentLive by rememberUpdatedState(livePosition)
    val currentPlaying by rememberUpdatedState(isPlaying)
    fun ratioOf(ms: Long): Float {
        val duration = currentDuration
        return if (duration > 0L) ms.coerceIn(0L, duration).toFloat() / duration.toFloat() else 0f
    }

    var dragging by remember(trackId) { mutableStateOf(false) }
    val dragFraction = remember(trackId) { mutableStateOf<Float?>(null) }
    val lastVibrated = remember(trackId) { floatArrayOf(0f) }
    val trackWidthPx = remember { FloatBox(1f) }
    val thumbPadPx = with(density) { 4.dp.toPx() }
    fun fractionAt(x: Float): Float {
        val usable = (trackWidthPx.value - thumbPadPx * 2f).coerceAtLeast(1f)
        return ((x - thumbPadPx) / usable).coerceIn(0f, 1f)
    }
    fun fireSeekTick() {
        try {
            vibrator?.vibrate(android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_TICK))
        } catch (_: Exception) {
            // No vibrator, no tick.
        }
    }

    // Stops completely when paused, dragging, or hidden in Cinema / Lyrics sky (0 idle wakeups).
    val tick = rememberPlaybackTick(running = isPlaying && !dragging && !hidden)
    // Held as State<Float> and read only inside Canvas draw phase.
    val waveAmp = animateFloatAsState(
        targetValue = if (isPlaying && !dragging && !hidden) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "wavySeekAmplitude"
    )
    val thumbGrow = animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "wavySeekThumbGrow"
    )
    val wavePath = remember { Path() }
    val waveClock = remember(trackId) {
        object {
            var lastNanos = 0L
            var phase = 0f
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .onSizeChanged { trackWidthPx.value = it.width.toFloat().coerceAtLeast(1f) }
                .semantics {
                    val f = dragFraction.value ?: ratioOf(currentSampled())
                    progressBarRangeInfo = ProgressBarRangeInfo(f, 0f..1f)
                }
                .pointerInput(trackId) {
                    detectTapGestures { offset ->
                        if (currentDuration <= 0L) return@detectTapGestures
                        val ratio = fractionAt(offset.x)
                        fireSeekTick()
                        currentOnSeek((ratio * currentDuration).toLong())
                    }
                }
                .pointerInput(trackId) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (currentDuration <= 0L) return@detectHorizontalDragGestures
                            dragging = true
                            val ratio = fractionAt(offset.x)
                            dragFraction.value = ratio
                            lastVibrated[0] = ratio
                        },
                        onHorizontalDrag = { change, _ ->
                            if (!dragging || currentDuration <= 0L) return@detectHorizontalDragGestures
                            change.consume()
                            val ratio = fractionAt(change.position.x)
                            dragFraction.value = ratio
                            if (kotlin.math.abs(ratio - lastVibrated[0]) >= 0.02f) {
                                fireSeekTick()
                                lastVibrated[0] = ratio
                            }
                        },
                        onDragEnd = {
                            if (!dragging) return@detectHorizontalDragGestures
                            val finalRatio = dragFraction.value
                            if (finalRatio != null && currentDuration > 0L) {
                                currentOnSeek((finalRatio * currentDuration).toLong())
                            }
                            dragging = false
                            dragFraction.value = null
                        },
                        onDragCancel = {
                            dragging = false
                            dragFraction.value = null
                        }
                    )
                }
        ) {
            val nowNanos = tick.longValue
            if (currentPlaying && !dragging && nowNanos > 0L) {
                val prev = waveClock.lastNanos
                if (prev > 0L) {
                    val dtSec = ((nowNanos - prev).coerceIn(0L, 100_000_000L)) / 1_000_000_000f
                    waveClock.phase = (waveClock.phase + dtSec * 4.2f) % (2f * Math.PI.toFloat())
                }
                waveClock.lastNanos = nowNanos
            } else if (!currentPlaying || dragging) {
                waveClock.lastNanos = 0L
            }

            val ratio = (dragFraction.value ?: if (currentPlaying) ratioOf(currentLive()) else ratioOf(currentSampled()))
                .coerceIn(0f, 1f)
            val centerY = size.height / 2f
            val startX = thumbPadPx
            val endX = (size.width - thumbPadPx).coerceAtLeast(startX + 1f)
            val thumbX = startX + (endX - startX) * ratio
            val strokePx = 4.dp.toPx()
            val gapPx = 6.dp.toPx()

            // Inactive track + M3E right stop dot
            val restStart = (thumbX + gapPx).coerceAtMost(endX)
            if (endX > restStart + 1f) {
                drawLine(
                    color = inactiveColor,
                    start = Offset(restStart, centerY),
                    end = Offset(endX, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
                if (endX - restStart > 10.dp.toPx()) {
                    drawCircle(
                        color = accent.copy(alpha = 0.72f),
                        radius = 2.dp.toPx(),
                        center = Offset(endX, centerY)
                    )
                }
            }

            // Active track: expressive sine wave while playing, smoothly flat when paused/dragging
            val activeEnd = (thumbX - gapPx).coerceAtLeast(startX)
            if (activeEnd > startX + 1f) {
                val ampPx = 3.dp.toPx() * waveAmp.value.coerceIn(0f, 1f)
                if (ampPx < 0.15f) {
                    drawLine(
                        color = accent,
                        start = Offset(startX, centerY),
                        end = Offset(activeEnd, centerY),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round
                    )
                } else {
                    val wavelengthPx = 28.dp.toPx()
                    val omega = (2.0 * Math.PI / wavelengthPx).toFloat()
                    val stepPx = 3.dp.toPx().coerceAtLeast(2f)
                    val taperSpan = 10.dp.toPx()
                    val span = activeEnd - startX
                    wavePath.rewind()
                    wavePath.moveTo(startX, centerY)
                    var x = startX + stepPx
                    while (x < activeEnd) {
                        val edgeIn = ((x - startX) / taperSpan).coerceIn(0f, 1f)
                        val edgeOut = ((activeEnd - x) / taperSpan).coerceIn(0f, 1f)
                        val taper = min(edgeIn, edgeOut) * (span / (taperSpan * 1.5f)).coerceIn(0f, 1f)
                        val y = centerY + sin(x * omega - waveClock.phase) * ampPx * taper
                        wavePath.lineTo(x, y)
                        x += stepPx
                    }
                    wavePath.lineTo(activeEnd, centerY)
                    drawPath(
                        path = wavePath,
                        color = accent,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }

            // Crisp vertical pill thumb
            val thumbW = 4.5.dp.toPx()
            val thumbH = (22.dp + 5.dp * thumbGrow.value).toPx()
            drawRoundRect(
                color = accent,
                topLeft = Offset(thumbX - thumbW / 2f, centerY - thumbH / 2f),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f)
            )
        }

        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Whole seconds: recomposes at most once per second, never per tick.
            val seconds by remember(trackId) {
                derivedStateOf {
                    val d = dragFraction.value
                    if (d != null) (d * currentDuration).toLong() / 1000L else currentSampled() / 1000L
                }
            }
            Text(
                text = formatDuration(seconds * 1000L),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = onPanel.copy(alpha = 0.72f)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                centerWhisper()
            }
            Text(
                text = formatDuration(durationMs),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = onPanel.copy(alpha = 0.72f)
            )
        }
    }
}

/**
 * Colours of a play/pause toggle on a panel. Kept intact for MiniPlayer and collection panels.
 */
@Composable
private fun playToggleColors(isPlaying: Boolean): Pair<Color, Color> {
    val container by animateColorAsState(
        targetValue = if (isPlaying) PanelColors.accent else PanelColors.content.copy(alpha = 0.14f),
        animationSpec = tween(300),
        label = "playToggleContainer"
    )
    val content by animateColorAsState(
        targetValue = if (isPlaying) PanelColors.onAccent else PanelColors.accent,
        animationSpec = tween(300),
        label = "playToggleContent"
    )
    return container to content
}

/**
 * Hero M3 Expressive Connected Transport Row:
 * symmetrical 44dp unboxed flanks (Shuffle/Dislike on left, Repeat/LiveChat on right) surrounding
 * the 3-part fused Connected Transport Group (`Prev 66dp | Play/Pause 92dp | Next 66dp` × `70dp`,
 * `4dp` gap, luminous borderless frosted glass caps & spring-morphing center hero).
 */
@Composable
private fun ConnectedTransportRow(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    liveChat: com.example.myapplication.data.YouTubeLiveChat?,
    lyricsShown: Boolean,
    lightTheme: Boolean,
    swipeProgress: () -> Float,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onDislike: (() -> Unit)?,
    onRepeat: () -> Unit,
    onToggleChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val onPanel = PanelColors.content
    val panel = PanelColors.container
    val accent = PanelColors.accent
    val onAccent = PanelColors.onAccent

    BoxWithConstraints(modifier = modifier) {
        val compact = maxWidth < 332.dp
        val sideW = if (compact) 58.dp else 66.dp
        val centerW = if (compact) 84.dp else 92.dp
        val groupH = 70.dp

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left flank: My Wave Dislike or Shuffle
            if (onDislike != null) {
                FlankToggleButton(
                    icon = Icons.Rounded.HeartBroken,
                    contentDescription = tr("Не нравится"),
                    selected = false,
                    lightTheme = lightTheme,
                    swipeProgress = swipeProgress,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDislike()
                    }
                )
            } else {
                FlankToggleButton(
                    icon = Icons.Rounded.Shuffle,
                    contentDescription = if (shuffleEnabled) tr("Перемешивание включено") else tr("Перемешать"),
                    selected = shuffleEnabled,
                    lightTheme = lightTheme,
                    swipeProgress = swipeProgress,
                    onClick = onShuffle
                )
            }

            // Center Hero: Connected 3-part Transport Group (Prev | Play/Pause | Next)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Prev cap
                val prevInteraction = remember { MutableInteractionSource() }
                val prevPressed by prevInteraction.collectIsPressedAsState()
                val prevInnerCorner by animateDpAsState(
                    targetValue = if (prevPressed) 22.dp else 13.dp,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    label = "connPrevCorner"
                )
                val prevScale = animateFloatAsState(
                    targetValue = if (prevPressed) 0.95f else 1f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    label = "connPrevScale"
                )
                val prevShape = RoundedCornerShape(
                    topStart = 35.dp,
                    bottomStart = 35.dp,
                    topEnd = prevInnerCorner,
                    bottomEnd = prevInnerCorner
                )
                Box(
                    modifier = Modifier
                        .size(width = sideW, height = groupH)
                        .graphicsLayer {
                            val s = prevScale.value
                            scaleX = s
                            scaleY = s
                        }
                        .playerLuminousGlass(
                            shape = prevShape,
                            panel = panel,
                            lightTheme = lightTheme,
                            swipeProgress = swipeProgress
                        )
                        .clickable(
                            interactionSource = prevInteraction,
                            indication = androidx.compose.material3.ripple(),
                            role = Role.Button,
                            onClick = onPrevious
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = tr("Предыдущий трек"),
                        tint = onPanel,
                        modifier = Modifier
                            .padding(start = 3.dp)
                            .size(30.dp)
                    )
                }

                // Play / Pause center hero
                val playInteraction = remember { MutableInteractionSource() }
                val playPressed by playInteraction.collectIsPressedAsState()
                val playCorner by animateDpAsState(
                    targetValue = when {
                        !isPlaying -> 35.dp
                        playPressed -> 22.dp
                        else -> 15.dp
                    },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "connPlayCorner"
                )
                val playScale = animateFloatAsState(
                    targetValue = if (playPressed) 0.94f else 1f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    label = "connPlayScale"
                )
                val accentMix = animateFloatAsState(
                    targetValue = if (isPlaying) 1f else 0f,
                    animationSpec = tween(300),
                    label = "connPlayAccentMix"
                )
                val playIconTint by animateColorAsState(
                    targetValue = if (isPlaying) onAccent else accent,
                    animationSpec = tween(280),
                    label = "connPlayIconTint"
                )
                val playShape = RoundedCornerShape(playCorner)
                Box(
                    modifier = Modifier
                        .size(width = centerW, height = groupH)
                        .graphicsLayer {
                            val s = playScale.value
                            scaleX = s
                            scaleY = s
                        }
                        .clip(playShape)
                        .drawBehind {
                            val mix = accentMix.value.coerceIn(0f, 1f)
                            val glassAlpha = 1f - mix
                            if (glassAlpha > 0f) {
                                val swipe = swipeProgress().coerceIn(0f, 1f)
                                val base = if (lightTheme) 0.74f else 0.44f
                                val firm = if (lightTheme) 0.90f else 0.80f
                                drawRect(panel.copy(alpha = (base + (firm - base) * swipe) * glassAlpha))
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.White.copy(alpha = (if (lightTheme) 0.52f else 0.20f) * glassAlpha),
                                        1f to Color.White.copy(alpha = (if (lightTheme) 0.14f else 0.04f) * glassAlpha)
                                    )
                                )
                            }
                            if (mix > 0f) {
                                drawRect(accent.copy(alpha = mix))
                            }
                        }
                        .clickable(
                            interactionSource = playInteraction,
                            indication = androidx.compose.material3.ripple(),
                            role = Role.Button,
                            onClick = onTogglePlay
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) tr("Пауза") else tr("Играть"),
                        tint = playIconTint,
                        modifier = Modifier.size(if (isPlaying) 34.dp else 38.dp)
                    )
                }

                // Next cap
                val nextInteraction = remember { MutableInteractionSource() }
                val nextPressed by nextInteraction.collectIsPressedAsState()
                val nextInnerCorner by animateDpAsState(
                    targetValue = if (nextPressed) 22.dp else 13.dp,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    label = "connNextCorner"
                )
                val nextScale = animateFloatAsState(
                    targetValue = if (nextPressed) 0.95f else 1f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    label = "connNextScale"
                )
                val nextShape = RoundedCornerShape(
                    topStart = nextInnerCorner,
                    bottomStart = nextInnerCorner,
                    topEnd = 35.dp,
                    bottomEnd = 35.dp
                )
                Box(
                    modifier = Modifier
                        .size(width = sideW, height = groupH)
                        .graphicsLayer {
                            val s = nextScale.value
                            scaleX = s
                            scaleY = s
                        }
                        .playerLuminousGlass(
                            shape = nextShape,
                            panel = panel,
                            lightTheme = lightTheme,
                            swipeProgress = swipeProgress
                        )
                        .clickable(
                            interactionSource = nextInteraction,
                            indication = androidx.compose.material3.ripple(),
                            role = Role.Button,
                            onClick = onNext
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = tr("Следующий трек"),
                        tint = onPanel,
                        modifier = Modifier
                            .padding(end = 3.dp)
                            .size(30.dp)
                    )
                }
            }

            // Right flank: Live Chat (on broadcast) or Repeat
            if (liveChat != null) {
                FlankToggleButton(
                    icon = Icons.Rounded.Forum,
                    contentDescription = if (lyricsShown) tr("Скрыть чат") else tr("Чат трансляции"),
                    selected = lyricsShown,
                    lightTheme = lightTheme,
                    swipeProgress = swipeProgress,
                    onClick = onToggleChat
                )
            } else {
                FlankToggleButton(
                    icon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = when (repeatMode) {
                        Player.REPEAT_MODE_ONE -> tr("Повтор трека")
                        Player.REPEAT_MODE_ALL -> tr("Повтор очереди")
                        else -> tr("Повтор выключен")
                    },
                    selected = repeatMode != Player.REPEAT_MODE_OFF,
                    lightTheme = lightTheme,
                    swipeProgress = swipeProgress,
                    onClick = onRepeat
                )
            }
        }
    }
}

/** Unboxed 44dp flank toggle that gently illuminates into a soft frosted squircle with accent dot when active. */
@Composable
private fun FlankToggleButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    lightTheme: Boolean,
    swipeProgress: () -> Float,
    onClick: () -> Unit
) {
    val onPanel = PanelColors.content
    val panel = PanelColors.container
    val accent = PanelColors.accent
    val activeMix = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(260),
        label = "flankActiveMix"
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 16.dp else 22.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "flankCorner"
    )
    val scale = animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "flankScale"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) accent else onPanel.copy(alpha = 0.78f),
        animationSpec = tween(260),
        label = "flankTint"
    )
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = Modifier
            .size(44.dp)
            .graphicsLayer {
                val s = scale.value
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .drawBehind {
                val mix = activeMix.value.coerceIn(0f, 1f)
                if (mix > 0f) {
                    val swipe = swipeProgress().coerceIn(0f, 1f)
                    val base = if (lightTheme) 0.72f else 0.44f
                    val firm = if (lightTheme) 0.88f else 0.76f
                    drawRect(panel.copy(alpha = (base + (firm - base) * swipe) * mix))
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = (if (lightTheme) 0.44f else 0.16f) * mix),
                            1f to Color.White.copy(alpha = (if (lightTheme) 0.12f else 0.04f) * mix)
                        )
                    )
                }
            }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 5.dp)
                .size(4.dp)
                .graphicsLayer {
                    val m = activeMix.value
                    alpha = m
                    scaleX = m
                    scaleY = m
                }
                .background(accent, CircleShape)
        )
    }
}

/**
 * Single luminous floating frosted glass Capsule Dock (`height = 60.dp`, `CircleShape`, ZERO 1dp borders):
 * - Left: 40dp next-track cover (`14.dp` radius) + "Далее" kicker + next track title (`onOpenQueue`),
 *   or embedded [ChatComposerButton] while live stream chat is open.
 * - Right: 42dp concentric actions — Lyrics toggle, Track FX (expands into accent value pill when active),
 *   and Video/Cover stage toggle (shown only when a video is available).
 */
@Composable
private fun FloatingCapsuleDock(
    nextTrack: SoundCloudTrack?,
    queueSize: Int,
    live: Boolean,
    liveChat: com.example.myapplication.data.YouTubeLiveChat?,
    lyricsAvailable: Boolean,
    lyricsShown: Boolean,
    trackFx: com.example.myapplication.data.TrackFx?,
    videoAvailable: Boolean,
    videoActive: Boolean,
    lightTheme: Boolean,
    swipeProgress: () -> Float,
    onOpenQueue: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenFx: () -> Unit,
    onToggleVideo: () -> Unit,
    onChatCompose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onPanel = PanelColors.content
    val panel = PanelColors.container
    val accent = PanelColors.accent
    val onAccent = PanelColors.onAccent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(FloatingDockHeight)
            .playerLuminousGlass(
                shape = CircleShape,
                panel = panel,
                lightTheme = lightTheme,
                swipeProgress = swipeProgress
            )
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (liveChat != null && lyricsShown) {
            ChatComposerButton(
                chat = liveChat,
                onCompose = onChatCompose,
                embedded = true,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onToggleLyrics,
                shape = RoundedCornerShape(16.dp),
                color = accent,
                contentColor = onAccent,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Forum,
                        contentDescription = tr("Скрыть чат"),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenQueue)
                    .padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (nextTrack != null) {
                    CoverImage(
                        url = nextTrack.artworkUrl,
                        size = 40.dp,
                        shape = RoundedCornerShape(14.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(onPanel.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = null,
                            tint = onPanel,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Kicker(
                        text = if (nextTrack != null) tr("Далее") else tr("Очередь"),
                        color = onPanel.copy(alpha = 0.66f)
                    )
                    Text(
                        text = nextTrack?.title ?: plural(queueSize, tr("трек"), tr("трека"), tr("треков")),
                        style = MaterialTheme.typography.titleSmall,
                        color = onPanel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val showLyricsBtn = lyricsAvailable && liveChat == null
                if (showLyricsBtn) {
                    CapsuleDockIconButton(
                        icon = Icons.Rounded.Lyrics,
                        contentDescription = if (lyricsShown) tr("Скрыть текст") else tr("Текст песни"),
                        selected = lyricsShown,
                        onClick = onToggleLyrics
                    )
                }
                if (trackFx != null) {
                    val activeLabel = formatTrackFxBrief(trackFx, live)
                    val fxActive = activeLabel != null
                    val fxBg by animateColorAsState(
                        targetValue = if (fxActive) accent else Color.Transparent,
                        animationSpec = tween(250),
                        label = "dockFxBg"
                    )
                    val fxFg by animateColorAsState(
                        targetValue = if (fxActive) onAccent else onPanel.copy(alpha = 0.88f),
                        animationSpec = tween(250),
                        label = "dockFxFg"
                    )
                    Box(
                        modifier = Modifier
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                            .height(if (fxActive) 36.dp else 42.dp)
                            .widthIn(min = 42.dp)
                            .clip(if (fxActive) CircleShape else RoundedCornerShape(21.dp))
                            .background(fxBg)
                            .clickable(role = Role.Button, onClick = onOpenFx)
                            .padding(horizontal = if (fxActive) 11.dp else 0.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (activeLabel != null) {
                            Text(
                                text = activeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = fxFg,
                                maxLines = 1
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = tr("Эффекты трека"),
                                tint = fxFg,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
                if (videoAvailable) {
                    CapsuleDockIconButton(
                        icon = Icons.Rounded.SmartDisplay,
                        contentDescription = if (videoActive) tr("Показать обложку") else tr("Показать клип"),
                        selected = videoActive,
                        onClick = onToggleVideo
                    )
                }
                if (!showLyricsBtn && trackFx == null && !videoAvailable) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenQueue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = tr("Открыть очередь"),
                            tint = onPanel.copy(alpha = 0.72f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CapsuleDockIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val onPanel = PanelColors.content
    val bg by animateColorAsState(
        targetValue = if (selected) PanelColors.accent else Color.Transparent,
        animationSpec = tween(250),
        label = "dockBtnBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) PanelColors.onAccent else onPanel.copy(alpha = 0.88f),
        animationSpec = tween(250),
        label = "dockBtnFg"
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 16.dp else 21.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "dockBtnCorner"
    )
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(21.dp)
        )
    }
}

/**
 * 2-line floating synced lyrics in the warm light corridor beneath a 16:9 music video.
 * Keyed strictly by active line index via [derivedStateOf] so it recomposes only when the line
 * changes (every few seconds), never per playback tick. Tapping opens the full lyrics sky.
 */
@Composable
private fun ClipSyncedSubtitles(
    lines: List<LyricLine>,
    positionMs: () -> Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentIndex by remember(lines, positionMs) {
        derivedStateOf { lines.indexOfLast { it.timeMs <= positionMs() + 300 } }
    }
    val onPanel = PanelColors.content
    val light = isLightTheme()
    val shadow = if (light) null else androidx.compose.ui.graphics.Shadow(
        color = Color.Black.copy(alpha = 0.45f),
        offset = Offset(0f, 2f),
        blurRadius = 10f
    )
    val displayIndex = currentIndex.coerceAtLeast(0)
    val activeLine = lines.getOrNull(displayIndex)?.text?.ifBlank { "♪" } ?: return
    val nextLine = lines.getOrNull(displayIndex + 1)?.text?.takeIf { it.isNotBlank() }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = displayIndex to (activeLine to nextLine),
            transitionSpec = {
                fadeIn(tween(240)) togetherWith fadeOut(tween(180))
            },
            label = "clipSubtitlesLine"
        ) { (idx, pair) ->
            val (lineNow, lineAfter) = pair
            val intro = currentIndex < 0 && idx == 0
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = lineNow,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        shadow = shadow
                    ),
                    color = onPanel.copy(alpha = if (intro) 0.72f else 0.96f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (lineAfter != null) {
                    Text(
                        text = lineAfter,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            shadow = shadow
                        ),
                        color = onPanel.copy(alpha = 0.64f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Delicate 2dp glowing progress thread shown at the bottom in Pure Cinema Focus.
 * Reads [rememberPlaybackTick] and [livePosition] strictly in draw phase; 0 ticks when inactive/paused.
 */
@Composable
private fun CinemaProgressThread(
    positionMs: () -> Long,
    livePosition: () -> Long,
    durationMs: Long,
    isPlaying: Boolean,
    active: Boolean,
    alpha: () -> Float,
    modifier: Modifier = Modifier
) {
    val accent = PanelColors.accent
    val trackBg = PanelColors.content.copy(alpha = 0.22f)
    val currentDuration by rememberUpdatedState(durationMs)
    val currentSampled by rememberUpdatedState(positionMs)
    val currentLive by rememberUpdatedState(livePosition)
    val currentPlaying by rememberUpdatedState(isPlaying)
    val tick = rememberPlaybackTick(running = isPlaying && active)

    Box(
        modifier = modifier
            .height(2.dp)
            .drawBehind {
                val a = alpha().coerceIn(0f, 1f)
                if (a <= 0f) return@drawBehind
                // Subscribe to tick in draw phase when running.
                if (tick.longValue < 0L) return@drawBehind
                val dur = currentDuration
                val pos = if (currentPlaying) currentLive() else currentSampled()
                val frac = if (dur > 0L) (pos.coerceIn(0L, dur).toFloat() / dur.toFloat()) else 0f
                val r = size.height / 2f
                drawRoundRect(
                    color = trackBg.copy(alpha = trackBg.alpha * a),
                    cornerRadius = CornerRadius(r, r)
                )
                val fillW = (size.width * frac).coerceAtLeast(0f)
                if (fillW > 0.5f) {
                    drawRoundRect(
                        color = accent.copy(alpha = a),
                        size = Size(fillW, size.height),
                        cornerRadius = CornerRadius(r, r)
                    )
                }
            }
    )
}

/** 1.2s auto-fading borderless frosted micro-toast pill (16:9 Fit <-> Fill, Clip <-> Cover). */
@Composable
private fun PlayerMicroToast(
    text: String?,
    lightTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val onPanel = PanelColors.content
    val panel = PanelColors.container
    var lastText by remember { mutableStateOf("") }
    if (text != null) lastText = text
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)),
        exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.95f, animationSpec = tween(220)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .playerLuminousGlass(
                    shape = CircleShape,
                    panel = panel,
                    lightTheme = lightTheme,
                    baseAlphaDark = 0.54f,
                    baseAlphaLight = 0.80f
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = lastText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = onPanel,
                maxLines = 1
            )
        }
    }
}

/**
 * A live stream's chat over its blurred picture, where a track's lyrics go, and faded at both ends
 * as they are: newest at the bottom, over the panel's edge, the list staying on it unless scrolled
 * back. YouTube's own emoji are their pictures, inline. Read only while shown: opening it starts
 * the reading, closing it (or the app going to the background) stops it.
 *
 * Kept light for a weak phone: the fade is one mask over the whole list, drawn again only when a
 * message comes (every few seconds at most); no animation per message; emoji pictures decoded at
 * the size of a line of text, and only the lines on screen composed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveChatOverlay(
    chat: com.example.myapplication.data.YouTubeLiveChat,
    composing: Boolean = false,
    bottomClearance: Dp = PlayerPanelOverlap
) {
    val state = remember(chat) {
        chat.messages
            .map<List<com.example.myapplication.data.LiveChatMessage>, LiveChatState> { LiveChatState.Messages(it) }
            .catch { emit(LiveChatState.Failed(it.message ?: tr("Чат недоступен"))) }
    }.collectAsStateWithLifecycle(initialValue = LiveChatState.Loading).value
    val onPanel = PanelColors.content
    val accent = PanelColors.accent
    val anchor = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 24.dp
    val ground = MaterialTheme.colorScheme.background
    // While a message is written the newest lines rise over the field above the keyboard: by the
    // keyboard's final height, read once as it starts to open rather than on every frame of it.
    val density = LocalDensity.current
    val keyboard = WindowInsets.imeAnimationTarget.getBottom(density)
    val screenHeight = LocalWindowInfo.current.containerSize.height
    var overlayBottom by remember { mutableIntStateOf(0) }
    val liftPx = if (composing && keyboard > 0) {
        val fieldTop = screenHeight - keyboard - with(density) { (ComposerBarHeight + 16.dp).roundToPx() }
        (overlayBottom - fieldTop).coerceAtLeast(0)
    } else {
        0
    }
    val lift = with(density) { liftPx.toDp() }
    val listState = rememberLazyListState()
    // It stands on the player's shade (see TextShade), the same however many messages there are.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayBottom = it.boundsInWindow().bottom.toInt() }
    ) {
        when (state) {
            LiveChatState.Loading -> Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(32.dp), color = accent, strokeWidth = 3.dp)
                Text(tr("Подключаюсь к чату…"), style = MaterialTheme.typography.bodyMedium, color = onPanel.copy(alpha = 0.8f))
            }
            is LiveChatState.Failed -> Text(
                text = state.reason,
                style = MaterialTheme.typography.bodyLarge,
                color = onPanel.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp)
            )
            is LiveChatState.Messages -> if (state.list.isEmpty()) {
                Text(
                    tr("В чате пока тихо"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = onPanel.copy(alpha = 0.8f),
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                // Upside down: the newest is item 0, at the bottom, where the list rests.
                val newestFirst = remember(state.list) { state.list.asReversed() }
                val scope = rememberCoroutineScope()
                // Following the newest, as YouTube's chat does: settled at the bottom, the list
                // keeps to each new message; read back, it stays put, then returns by itself a few
                // seconds after the last touch. Decided only when a scroll ends.
                var following by remember { mutableStateOf(true) }
                var settled by remember { mutableIntStateOf(0) }
                LaunchedEffect(listState) {
                    androidx.compose.runtime.snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
                        if (!scrolling) {
                            following = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 24
                            settled++
                        }
                    }
                }
                val newestId = newestFirst.firstOrNull()?.id
                LaunchedEffect(newestId) {
                    if (following && !listState.isScrollInProgress) listState.scrollToItem(0)
                }
                LaunchedEffect(following, settled) {
                    if (!following) {
                        delay(CHAT_RETURN_MS)
                        if (!listState.isScrollInProgress) listState.animateScrollToItem(0)
                    }
                }
                val effectiveBottom = if (lift > 0.dp) maxOf(bottomClearance, lift) else bottomClearance
                val effectiveBottomPx = with(density) { effectiveBottom.toPx() }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        // Faded at both ends, as the lyrics are: the top over the status bar's
                        // way, the bottom just short of the dock/composer, the newest above it clear.
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val h = size.height
                            if (h <= 1f) return@drawWithContent
                            val topClear = (anchor - 16.dp).toPx().coerceIn(0f, h)
                            val topSolid = (topClear + LyricsFade.toPx()).coerceIn(topClear, h)
                            val bottomClear = (h - effectiveBottomPx).coerceIn(topSolid, h)
                            val bottomSolid = (bottomClear - ChatBottomFade.toPx()).coerceIn(topSolid, bottomClear)
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    topClear / h to Color.Transparent,
                                    topSolid / h to Color.Black,
                                    bottomSolid / h to Color.Black,
                                    bottomClear / h to Color.Transparent,
                                    1f to Color.Transparent
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        },
                    reverseLayout = true,
                    contentPadding = PaddingValues(
                        start = 24.dp,
                        end = 24.dp,
                        top = anchor,
                        bottom = effectiveBottom + ChatBottomFade
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(newestFirst, key = { it.id }) { message -> ChatLine(message, accent, onPanel, ground) }
                }
                // Read back: the way to the newest, a tap away.
                androidx.compose.animation.AnimatedVisibility(
                    visible = !following,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = effectiveBottom + 12.dp)
                ) {
                    Surface(
                        onClick = { scope.launch { listState.animateScrollToItem(0) } },
                        shape = CircleShape,
                        color = accent,
                        contentColor = PanelColors.onAccent,
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(tr("Новые сообщения"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

// How long after the last touch a chat read back returns to the newest by itself.
private const val CHAT_RETURN_MS = 4_000L

/** A message: its author in the accent, a paid one's amount, then the words and emoji pictures. */
@Composable
private fun ChatLine(message: com.example.myapplication.data.LiveChatMessage, accent: Color, onPanel: Color, ground: Color) {
    val emojis = message.parts.filterIsInstance<com.example.myapplication.data.LiveChatPart.Emoji>()
    val text = remember(message) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) {
                append(message.author.removePrefix("@"))
            }
            message.paid?.let { amount -> withStyle(SpanStyle(color = accent)) { append("  $amount") } }
            append("  ")
            withStyle(SpanStyle(color = onPanel)) {
                message.parts.forEach { part ->
                    when (part) {
                        is com.example.myapplication.data.LiveChatPart.Text -> append(part.text)
                        is com.example.myapplication.data.LiveChatPart.Emoji -> appendInlineContent(part.url, part.key)
                    }
                }
            }
        }
    }
    val inline = remember(message) {
        emojis.distinctBy { it.url }.associate { emoji ->
            emoji.url to androidx.compose.foundation.text.InlineTextContent(
                androidx.compose.ui.text.Placeholder(
                    width = 1.35.em,
                    height = 1.35.em,
                    placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter
                )
            ) {
                AsyncImage(model = emoji.url, contentDescription = emoji.key, modifier = Modifier.fillMaxSize())
            }
        }
    }
    // A soft shadow of the theme's ground around the letters, so they stand off any picture.
    val style = MaterialTheme.typography.bodyLarge.copy(
        shadow = androidx.compose.ui.graphics.Shadow(color = ground.copy(alpha = 0.9f), blurRadius = 8f)
    )
    Text(text = text, inlineContent = inline, style = style)
}

private sealed interface LiveChatState {
    data object Loading : LiveChatState
    data class Failed(val reason: String) : LiveChatState
    data class Messages(val list: List<com.example.myapplication.data.LiveChatMessage>) : LiveChatState
}

// The bottom fade of the chat: short, so the newest message is read whole just above the panel.
private val ChatBottomFade = 18.dp

/**
 * In place of "Далее" while a live chat is open: what a message would be written in. A tap opens
 * the field over the keyboard ([FloatingChatComposer]); where no message can be sent, it says why,
 * in YouTube's words.
 */
@Composable
private fun ChatComposerButton(
    chat: com.example.myapplication.data.YouTubeLiveChat,
    onCompose: () -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false
) {
    val onPanel = PanelColors.content
    val canSend by chat.canSend.collectAsState()
    val blocked by chat.sendBlocked.collectAsState()
    val subscribersOnly by chat.subscribersOnly.collectAsState()
    val subscribed by chat.subscribed.collectAsState()
    val detail by chat.blockedDetail.collectAsState()
    val wrongSubscription by chat.wrongSubscription.collectAsState()
    var subscribing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    // Subscribed but not let in yet (YouTube may want the subscription a few minutes old): asked
    // again once a minute, only while the chat is open.
    val waiting = !canSend && subscribersOnly && subscribed == true
    // The subscription as YouTube holds it won't do: made again, it will.
    val resubscribe = !canSend && subscribed == true && wrongSubscription
    LaunchedEffect(waiting && !resubscribe) {
        while (waiting && !resubscribe) {
            delay(CHAT_RECHECK_MS)
            chat.recheck()
        }
    }
    val reason = when {
        canSend -> tr("Сообщение в чат…")
        subscribing -> tr("Оформляю подписку…")
        resubscribe -> tr("YouTube считает, что подписка оформлена на детском видео — оформим заново")
        waiting -> tr("Вы подписаны. ") + (detail ?: tr("YouTube пустит в чат чуть позже"))
        blocked != null -> blocked!!
        else -> tr("Подключаюсь к чату…")
    }
    Surface(
        // Blocked, a tap shows the reason whole, with YouTube's explanation.
        onClick = {
            if (canSend) {
                onCompose()
            } else {
                val full = listOfNotNull(blocked, detail).distinct().joinToString("\n").ifBlank { reason }
                android.widget.Toast.makeText(context, full, android.widget.Toast.LENGTH_LONG).show()
            }
        },
        modifier = modifier.height(if (embedded) 48.dp else 64.dp),
        shape = if (embedded) CircleShape else RoundedCornerShape(22.dp),
        color = if (embedded) Color.Transparent else onPanel.copy(alpha = 0.12f),
        contentColor = onPanel
    ) {
        Row(
            modifier = Modifier.padding(start = if (embedded) 12.dp else 18.dp, end = if (embedded) 8.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = reason,
                style = if (canSend) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                color = onPanel.copy(alpha = if (canSend) 0.6f else 0.75f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (canSend) Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
            // Only subscribers may write: subscribing is a tap away.
            if (!canSend && ((subscribersOnly && subscribed != true) || resubscribe)) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        subscribing = true
                        val again = resubscribe
                        scope.launch {
                            val done = chat.subscribe(again = again)
                            android.widget.Toast.makeText(
                                context,
                                when {
                                    !done -> tr("Не удалось подписаться")
                                    again -> tr("Подписка оформлена заново")
                                    else -> tr("Вы подписались на канал")
                                },
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                            subscribing = false
                        }
                    },
                    enabled = !subscribing,
                    shape = RoundedCornerShape(16.dp),
                    color = PanelColors.accent,
                    contentColor = PanelColors.onAccent,
                    modifier = Modifier.height(40.dp)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        if (subscribing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = PanelColors.onAccent,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(if (resubscribe) tr("Заново") else tr("Подписаться"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

// How often a chat the account is subscribed to but not yet let into is asked again.
private const val CHAT_RECHECK_MS = 60_000L

/**
 * The field a message to a live chat is written in: across the whole width, just over the
 * keyboard, while the player stays where it is and the chat above stays in sight. It goes when the
 * keyboard does.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FloatingChatComposer(
    chat: com.example.myapplication.data.YouTubeLiveChat,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onPanel = PanelColors.content
    var draft by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    // Put away with the keyboard, however it went (back, the keyboard's own button).
    val imeVisible = WindowInsets.isImeVisible
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (imeVisible) opened = true else if (opened) onDone()
    }
    BackHandler(onBack = onDone)
    fun send() {
        val text = draft.trim()
        if (text.isEmpty() || sending) return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        sending = true
        scope.launch {
            if (chat.send(text)) {
                draft = ""
            } else {
                android.widget.Toast.makeText(context, tr("Сообщение не отправилось"), android.widget.Toast.LENGTH_SHORT).show()
            }
            sending = false
        }
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .height(ComposerBarHeight),
        shape = RoundedCornerShape(26.dp),
        color = PanelColors.container,
        contentColor = onPanel,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (draft.isEmpty()) {
                    Text(tr("Сообщение в чат…"), style = MaterialTheme.typography.bodyLarge, color = onPanel.copy(alpha = 0.55f))
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = draft,
                    onValueChange = { draft = it.take(200) },
                    enabled = !sending,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = onPanel),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(PanelColors.accent),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { send() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                )
            }
            val ready = draft.isNotBlank() && !sending
            Surface(
                onClick = { send() },
                enabled = ready,
                shape = CircleShape,
                color = if (ready) PanelColors.accent else onPanel.copy(alpha = 0.1f),
                contentColor = if (ready) PanelColors.onAccent else onPanel.copy(alpha = 0.5f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = tr("Отправить"), modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

// The floating field's height, which the chat above keeps clear of.
private val ComposerBarHeight = 60.dp

/**
 * Synced lyrics over the blurred cover, in the player's colours. The line being sung is lit,
 * grows and thickens, and sits right under the buttons at the top; the lines already sung
 * dissolve into a fade above it, and the lines to come fade out the same way at the bottom,
 * where the panel begins. A tap on a line seeks to it. Scrolling by hand pauses the following
 * for a few seconds, so reading ahead isn't yanked back.
 */
@Composable
private fun LyricsOverlay(
    lines: List<LyricLine>,
    positionMs: () -> Long,
    onSeek: (Long) -> Unit,
    bottomClearance: Dp = PlayerPanelOverlap
) {
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    // The position arrives twice a second; leading it a little keeps lines from lighting late.
    // Derived, so the lyrics are composed again only when the line changes, not on every tick.
    val current by remember(lines, positionMs) {
        androidx.compose.runtime.derivedStateOf { lines.indexOfLast { it.timeMs <= positionMs() + 300 } }
    }
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var lastUserScrollAt by remember { mutableStateOf(0L) }
    LaunchedEffect(isDragged) {
        if (isDragged || lastUserScrollAt != 0L) lastUserScrollAt = System.currentTimeMillis()
    }

    // Where the lit line's top sits: a little below the status bar. The list's top padding is
    // exactly this, so scrolling a line to the list's start puts it here.
    val anchor = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 24.dp

    // Opens on the current line rather than scrolling there from the top.
    LaunchedEffect(Unit) {
        snapshotFlow { listState.layoutInfo.viewportSize.height }.first { it > 0 }
        if (current > 0) listState.scrollToItem(current)
    }
    LaunchedEffect(current) {
        if (current < 0 || isDragged) return@LaunchedEffect
        if (System.currentTimeMillis() - lastUserScrollAt < 3_000) return@LaunchedEffect
        listState.animateScrollToItem(current)
    }

    val lit = MaterialTheme.colorScheme.onSurface
    val lineStyle = MaterialTheme.typography.headlineSmall
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = LocalDensity.current
    // The lines stand on the player's shade (see TextShade).
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // How wide a line wraps: the list's width inside its side padding, short of the edge by
        // what the lit line grows (see below). A pixel or two less, so that a line broken to fit
        // it here fits the line it is laid out in too, whatever the rounding.
        val wrapWidth = with(density) {
            ((maxWidth - LyricsSidePadding * 2).toPx() / LyricsLitScale).toInt() - 2
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                // Fades the text out at both ends: drawn offscreen, then masked by a gradient
                // that is clear above the fade, solid between the two fades, and clear again
                // where the panel covers the cover.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val h = size.height
                    if (h <= 1f) return@drawWithContent
                    val topSolid = (anchor - 6.dp).toPx().coerceIn(0f, h)
                    val topClear = (topSolid - LyricsFade.toPx()).coerceIn(0f, topSolid)
                    val bottomClear = (h - bottomClearance.toPx()).coerceIn(topSolid, h)
                    val bottomSolid = (bottomClear - LyricsFade.toPx()).coerceIn(topSolid, bottomClear)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            topClear / h to Color.Transparent,
                            topSolid / h to Color.Black,
                            bottomSolid / h to Color.Black,
                            bottomClear / h to Color.Transparent,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                },
            contentPadding = PaddingValues(
                start = LyricsSidePadding,
                end = LyricsSidePadding,
                top = anchor,
                // Enough room below the last line for it, too, to be scrolled up to the anchor.
                bottom = (maxHeight - anchor - 48.dp).coerceAtLeast(bottomClearance + LyricsFade)
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(lines, key = { index, _ -> index }) { index, line ->
                val color by animateColorAsState(
                    targetValue = when {
                        index == current -> lit
                        index < current -> lit.copy(alpha = 0.32f)
                        else -> lit.copy(alpha = 0.5f)
                    },
                    animationSpec = tween(300),
                    label = "lyricLineColor"
                )
                // 0 → 1 as the line becomes the sung one; the spring lets it settle with a slight
                // overshoot, and it eases back as the next line takes over.
                val emphasis by animateFloatAsState(
                    targetValue = if (index == current) 1f else 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "lyricLineEmphasis"
                )
                // Broken into its lines as the boldest weight breaks it, once: lighter, every line
                // is narrower and stays as it is. Left to wrap by itself, a long line lit up and
                // bolder took a line more — three became four — and the lines after it jumped down,
                // and up again as it went back.
                val text = remember(line.text, wrapWidth, lineStyle) {
                    brokenLikeBoldest(measurer, line.text.ifBlank { "♪" }, lineStyle, wrapWidth)
                }
                Text(
                    text = text,
                    style = lineStyle,
                    // Medium to extra bold, in hundreds: the system font has a weight per
                    // hundred and nothing between, so finer steps would only re-lay the text out
                    // each frame for nothing. The scale below is what reads as smooth.
                    fontWeight = FontWeight(500 + 100 * (3 * emphasis.coerceIn(0f, 1f)).roundToInt()),
                    color = color,
                    modifier = Modifier
                        // Wraps short of the edge: the lit line grows by LyricsLitScale to the
                        // right, and a full-width one would run off the screen.
                        .fillMaxWidth(1f / LyricsLitScale)
                        .graphicsLayer {
                            val scale = 1f + (LyricsLitScale - 1f) * emphasis
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSeek(line.timeMs)
                        }
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}

// How much bigger the lit lyric line is than the rest.
private const val LyricsLitScale = 1.16f

// The lyrics' margins at the sides.
private val LyricsSidePadding = 28.dp

// The boldest a lyric line is drawn at: lit (see LyricsOverlay).
private val LyricsBoldest = FontWeight(800)

/**
 * [text] with a line break wherever it wraps in [width] pixels at its boldest, [LyricsBoldest]: at
 * any lighter weight each of those lines is narrower, so it breaks in the same places, and the line
 * is as tall lit as it is unlit.
 */
private fun brokenLikeBoldest(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    width: Int
): String {
    if (width <= 0 || '\n' in text) return text
    val layout = measurer.measure(
        text = text,
        style = style.copy(fontWeight = LyricsBoldest),
        constraints = Constraints(maxWidth = width)
    )
    if (layout.lineCount <= 1) return text
    return (0 until layout.lineCount).joinToString("\n") { line ->
        text.substring(layout.getLineStart(line), layout.getLineEnd(line, visibleEnd = true)).trimStart()
    }
}

// Height of the fades lyrics dissolve into, above the lit line and above the panel.
private val LyricsFade = 64.dp

/**
 * The shade lyrics or a broadcast's chat stand on: the whole player dimmed evenly — the cover, the
 * glow around it, and on under the panel, whose glass shows it — fading in and out with the text.
 * It was only around the lines, so a lighter band stayed above the panel and in its corners.
 * Drawn from the cover's box past its edges to the player's: the box ends a little way under the
 * panel, and a shade stopping there drew a hard line across the glass. Thicker under a chat:
 * small text over whatever the broadcast shows. Only drawn again as it fades, never composed.
 */
@Composable
private fun TextShade(shown: Boolean, chat: Boolean) {
    val shade = animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = if (shown) 350 else 250),
        label = "textShade"
    )
    val color = MaterialTheme.colorScheme.background.copy(alpha = if (chat) 0.62f else 0.38f)
    // The cover's box starts at the player's corner, upright or sideways: the window's size from
    // there reaches every edge, and the player cuts it to its own.
    val window = LocalWindowInfo.current.containerSize
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val amount = shade.value
                if (amount > 0f) {
                    drawRect(
                        color = color.copy(alpha = color.alpha * amount),
                        size = Size(
                            maxOf(size.width, window.width.toFloat()),
                            maxOf(size.height, window.height.toFloat())
                        )
                    )
                }
            }
    )
}

// How far the player's panel reaches up over the cover (see PlayerLayout).
private val PlayerPanelOverlap = 44.dp

// The queue sheet: how much of the screen it takes, how fast a flick of it has to be to count,
// and how it settles — with the flick's speed carried in, a little give, no wobble.
private const val QueueHeightFraction = 0.9f
private const val QueueOpenMeantFraction = 0.10f
private const val QueueCloseMeantFraction = 0.18f
private val QueueOpenFlingVelocity = 340.dp
private val QueueCloseFlingVelocity = 480.dp
private val QueueOpenSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 520f, visibilityThreshold = 0.002f)
private val QueueCloseSpring = spring<Float>(dampingRatio = 1f, stiffness = 900f, visibilityThreshold = 0.005f)
internal val QueueFlingVelocity = 700.dp
internal val QueueSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 360f)

@Composable
private fun FolderArtwork(artworkUri: String?, size: Dp) {
    if (artworkUri.isNullOrBlank()) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = if (size > 100.dp) AppShapes.extraLargeIncreased else MaterialTheme.shapes.large,
            modifier = Modifier.size(size)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Folder,
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.46f),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    } else {
        SubcomposeAsyncImage(
            model = artworkUri,
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(if (size > 100.dp) 36.dp else 18.dp)),
            contentScale = ContentScale.Crop,
            loading = {
                Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(size * 0.55f),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    )
                }
            },
            error = {
                Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(size * 0.55f),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )
    }
}

class MorphingArtworkShape(
    private val progress: Float,
    private val rotationPhase: Float = 0f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        val width = size.width
        val height = size.height
        val centerX = width / 2f
        val centerY = height / 2f
        val maxRadius = minOf(width, height) / 2f

        val steps = 72  // Reduced from 120 for performance (#15)
        for (i in 0..steps) {
            val theta = (i * 2f * Math.PI / steps).toFloat()

            // 1. Calculate squircle radius at theta (representing rounded square).
            val cosT = kotlin.math.cos(theta)
            val sinT = kotlin.math.sin(theta)
            val cosT4 = cosT.absoluteValue.pow(8f)
            val sinT4 = sinT.absoluteValue.pow(8f)
            val rSquare = 1f / (cosT4 + sinT4).pow(1f / 8f)

            // 2. Calculate flower radius at theta (representing an 8-petaled flower).
            val rFlower = 1f + 0.08f * kotlin.math.cos(8f * (theta - rotationPhase))

            // 3. Interpolate between squircle and flower based on progress
            val rRaw = (1f - progress) * rSquare + progress * rFlower

            // A superellipse already peaks at exactly 1.0 on the axes and stays inside the box
            // everywhere else, so the square state needs no shrinking — the old flat 0.90 factor
            // was cutting ~10% off every edge and slicing the lettering burnt into mix covers.
            // Only the flower state overshoots (by its 0.08 petal amplitude), so compensate for
            // just that, in proportion to how far the morph has progressed.
            val rNormalized = rRaw * (1f - 0.075f * progress)

            val x = centerX + rNormalized * maxRadius * cosT
            val y = centerY + rNormalized * maxRadius * sinT

            if (i == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }
        path.close()
        return Outline.Generic(path)
    }
}

@Composable
internal fun TrackArtwork(
    artworkUrl: String?,
    size: Dp,
    isPlaying: Boolean = false,
    useMorphing: Boolean = true,
    fallbackShape: Shape? = null
) {
    val stillShape = fallbackShape ?: RoundedCornerShape(if (size > 100.dp) 36.dp else 18.dp)
    // Read as the cover is drawn, not composed: its morph and its turn moved on every frame of the
    // screen, 120 a second on some, and each composed the row again. The turn is a loop clock's
    // (sixty a second at most), from nought whenever playing starts, as it was.
    val morphProgress = if (useMorphing) {
        animateFloatAsState(
            targetValue = if (isPlaying) 1f else 0f,
            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            label = "morphProgress"
        )
    } else {
        null
    }
    val clock = rememberLoopClock(running = useMorphing && isPlaying)
    LaunchedEffect(isPlaying) { if (!isPlaying) clock.longValue = 0L }

    AsyncImage(
        model = artworkUrlForSize(artworkUrl, size),
        contentDescription = null,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                val progress = morphProgress?.value ?: 0f
                // Not morphing — so don't pay for a morphing shape. MorphingArtworkShape builds a
                // 72-segment path each time, and with useMorphing defaulting to true that ran for
                // every row of every list, playing or not.
                shape = if (progress <= 0.001f) {
                    stillShape
                } else {
                    val phase = if (isPlaying) (clock.longValue % 16_000L) / 16_000f * (2f * Math.PI.toFloat()) else 0f
                    MorphingArtworkShape(progress, phase)
                }
                clip = true
            }
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentScale = ContentScale.Crop
    )
}


@Composable
private fun DownloadBadge(state: DownloadState) {
    Surface(
        color = when (state) {
            DownloadState.DOWNLOADED -> MaterialTheme.colorScheme.primaryContainer
            DownloadState.DOWNLOADING -> MaterialTheme.colorScheme.secondaryContainer
            DownloadState.FAILED -> MaterialTheme.colorScheme.errorContainer
            DownloadState.NONE -> MaterialTheme.colorScheme.surfaceVariant
        },
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state == DownloadState.DOWNLOADING) {
                AppLoadingIndicator(modifier = Modifier.size(20.dp))
            }
            Text(
                text = when (state) {
                    DownloadState.DOWNLOADED -> tr("Загружено")
                    DownloadState.DOWNLOADING -> tr("Загрузка")
                    DownloadState.FAILED -> tr("Ошибка")
                    DownloadState.NONE -> tr("Онлайн")
                },
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun EmptyState(text: String) {
    val glass = LocalGlass.current
    Surface(
        color = if (glass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier
            .fillMaxWidth()
            .glassOr(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(20.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MessageCard(message: String) {
    TroubleNote(text = message)
}

/**
 * The player's colour-block panel, collapsed: same colours, so opening it reads as the bar
 * growing into the full player.
 *
 * It follows the finger as the full player's cover does: swiped sideways its track slides with it
 * and, let go far or fast enough, gives way to the next one (to the left) or the previous one; swiped
 * up, it opens the player. The bar itself only moves while dragged — a translation, nothing redrawn.
 */
@Composable
internal fun PlayerBar(
    title: String,
    artist: String,
    artworkUrl: String?,
    isPlaying: Boolean,
    // Read by the indicator as it draws: the bar isn't composed again as the track plays.
    progress: () -> Float,
    onTogglePlay: () -> Unit,
    onOpen: () -> Unit,
    // A sideways swipe: towards the next track (to the left) or the previous one. Null, no swipe.
    onSwipe: ((next: Boolean) -> Unit)? = null,
    // Whether there is a track that way; a swipe towards none gives, grudgingly, and springs back.
    canSwipe: (next: Boolean) -> Boolean = { true }
) {
    val haptic = LocalHapticFeedback.current
    val onPanel = PanelColors.content
    val glass = LocalGlass.current
    val tick = rememberPlaybackTick(running = isPlaying)
    val slide = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }
    val swipeScope = rememberCoroutineScope()
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    val currentCanSwipe by rememberUpdatedState(canSwipe)
    val currentOnOpen by rememberUpdatedState(onOpen)
    Surface(
        onClick = onOpen,
        color = if (glass) Color.Transparent else PanelColors.container,
        contentColor = onPanel,
        shape = RoundedCornerShape(32.dp),
        // A shadow shows through glass as a smudge.
        shadowElevation = if (glass) 0.dp else 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = lift.value }
            .pointerInput(Unit) {
                val velocity = VelocityTracker()
                // Which way this drag goes, decided by its first movement: sideways the track,
                // upward the player.
                var sideways: Boolean? = null
                detectDragGestures(
                    onDragStart = {
                        velocity.resetTracking()
                        sideways = null
                    },
                    onDrag = { change, amount ->
                        velocity.addPosition(change.uptimeMillis, change.position)
                        change.consume()
                        val horizontal = sideways ?: (kotlin.math.abs(amount.x) >= kotlin.math.abs(amount.y)).also { sideways = it }
                        swipeScope.launch {
                            if (horizontal && currentOnSwipe != null) {
                                val next = slide.value + amount.x < 0
                                val give = if (currentCanSwipe(next)) 1f else 0.3f
                                slide.snapTo(slide.value + amount.x * give)
                            } else if (!horizontal) {
                                // Up follows the finger; down only a little, there is nowhere to go.
                                val y = lift.value + amount.y
                                lift.snapTo(if (y > 0f) y * 0.3f else y)
                            }
                        }
                    },
                    onDragCancel = {
                        swipeScope.launch { slide.animateTo(0f, SwipeSettle) }
                        swipeScope.launch { lift.animateTo(0f, SwipeSettle) }
                    },
                    onDragEnd = {
                        val speed = velocity.calculateVelocity()
                        val width = size.width.toFloat()
                        if (sideways == true) {
                            val offset = slide.value
                            val next = offset < 0
                            val meant = kotlin.math.abs(offset) > width * 0.25f ||
                                (kotlin.math.abs(speed.x) > SwipeFlingVelocity.toPx() &&
                                    kotlin.math.sign(speed.x) == kotlin.math.sign(offset) &&
                                    kotlin.math.abs(offset) > SwipeMinFling.toPx())
                            swipeScope.launch {
                                if (!meant || !currentCanSwipe(next) || currentOnSwipe == null) {
                                    slide.animateTo(0f, SwipeSettle)
                                    return@launch
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val side = if (next) -1f else 1f
                                slide.animateTo(side * width, tween(150, easing = FastOutLinearInEasing))
                                currentOnSwipe?.invoke(next)
                                // The next track comes in from the other side.
                                slide.snapTo(-side * width * 0.5f)
                                slide.animateTo(0f, SwipeSettle)
                            }
                        } else {
                            val opened = lift.value < -MiniPlayerOpenDistance.toPx() ||
                                speed.y < -SwipeFlingVelocity.toPx()
                            if (opened) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnOpen()
                            }
                            swipeScope.launch { lift.animateTo(0f, SwipeSettle) }
                        }
                    }
                )
            }
            .glassOr(RoundedCornerShape(32.dp), PanelColors.container)
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer {
                    translationX = slide.value
                    alpha = 1f - (kotlin.math.abs(slide.value) / size.width.coerceAtLeast(1f) * 0.8f).coerceIn(0f, 0.8f)
                }
                .padding(10.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverImage(url = artworkUrl, size = 52.dp, shape = RoundedCornerShape(18.dp))

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artist.ifBlank { if (isPlaying) tr("Сейчас играет") else tr("На паузе") },
                    style = MaterialTheme.typography.labelMedium,
                    color = onPanel.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Waves while playing, lies flat while paused.
                LinearWavyProgressIndicator(
                    // Read as it draws, the tick with it: on its own layer, only the line redraws.
                    progress = {
                        tick.longValue
                        progress().coerceIn(0f, 1f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .graphicsLayer { },
                    color = PanelColors.accent,
                    trackColor = onPanel.copy(alpha = 0.22f),
                    amplitude = { if (isPlaying) 1f else 0f }
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            val corner by animateDpAsState(
                targetValue = if (isPlaying) 16.dp else 26.dp,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                label = "miniPlayCorner"
            )
            val (playContainer, playContent) = playToggleColors(isPlaying)
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTogglePlay()
                },
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(corner),
                color = playContainer,
                contentColor = playContent
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) tr("Пауза") else tr("Играть"),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

// How far up the mini player has to be pulled for the player to open.
private val MiniPlayerOpenDistance = 48.dp

private fun formatDuration(milliseconds: Long): String {
    val totalSeconds = milliseconds.coerceAtLeast(0L) / 1_000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

@Composable
private fun ClientIdWarningCard(onOpenSettings: () -> Unit) {
    TroubleNote(
        title = tr("Не указан SoundCloud client_id"),
        text = tr("Без рабочего ключа не будут работать поиск и воспроизведение."),
        icon = Icons.Rounded.Key,
        action = tr("Открыть настройки"),
        actionIcon = Icons.Rounded.Settings,
        onAction = onOpenSettings
    )
}

@Composable
private fun ReloginRequiredCard(onRelogin: () -> Unit) {
    TroubleNote(
        title = tr("Сессия SoundCloud истекла"),
        text = tr("Обновить её автоматически не вышло — войдите в аккаунт заново."),
        icon = Icons.Rounded.AccountCircle,
        action = tr("Войти заново"),
        actionIcon = Icons.AutoMirrored.Rounded.Login,
        onAction = onRelogin
    )
}

@Composable
private fun ClientIdExpiredWarningCard(onOpenSettings: () -> Unit, onAutoRefresh: () -> Unit) {
    TroubleNote(
        title = tr("SoundCloud client_id устарел"),
        text = tr("Текущий ключ SoundCloud больше недействителен. Попробуйте обновить его автоматически или укажите рабочий вручную."),
        icon = Icons.Rounded.Key,
        action = tr("Обновить"),
        onAction = onAutoRefresh,
        other = tr("Настройки"),
        onOther = onOpenSettings
    )
}

@Composable
private fun EqualizerPresetChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.padding(end = 8.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun EqualizerCard(
    settingsRepository: SettingsRepository,
    eqEnabled: Boolean,
    eqPreset: String
) {
    val eqInfo = remember { settingsRepository.getEqualizerInfo() }
    var bandLevels by remember(eqPreset) {
        mutableStateOf(
            (0 until eqInfo.numBands).map { band ->
                settingsRepository.getBandLevel(band)
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Эквалайзер"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = tr("Настройка звуковых частот и пресетов"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = eqEnabled,
                    onCheckedChange = { settingsRepository.setEqualizerEnabled(it) }
                )
            }

            if (eqEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = tr("Пресеты"),
                    style = MaterialTheme.typography.titleSmall
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val presetList = listOf("Flat", "Bass Boost", "Rock", "Pop", "Classical", "Jazz", "Vocal")
                    items(presetList) { preset ->
                        val isSelected = eqPreset == preset
                        EqualizerPresetChip(
                            text = preset,
                            selected = isSelected,
                            onClick = {
                                settingsRepository.setEqualizerPreset(preset)
                                val presetBands = when (preset) {
                                    "Bass Boost" -> listOf(600, 400, 0, 0, 0)
                                    "Rock" -> listOf(500, 300, -300, 200, 500)
                                    "Pop" -> listOf(-200, -100, 300, 200, -200)
                                    "Classical" -> listOf(500, 300, -200, 400, 400)
                                    "Jazz" -> listOf(400, 200, -200, 200, 500)
                                    "Vocal" -> listOf(-200, 0, 500, 400, 0)
                                    else -> listOf(0, 0, 0, 0, 0) // Flat
                                }
                                for (i in 0 until eqInfo.numBands) {
                                    val level = presetBands.getOrNull(i) ?: 0
                                    settingsRepository.setBandLevel(i, level)
                                }
                                bandLevels = (0 until eqInfo.numBands).map { band ->
                                    settingsRepository.getBandLevel(band)
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = tr("Полосы частот"),
                    style = MaterialTheme.typography.titleSmall
                )
                
                for (i in 0 until eqInfo.numBands) {
                    val frequency = eqInfo.frequencies.getOrNull(i) ?: 0
                    val currentLevel = bandLevels.getOrNull(i) ?: 0
                    
                    val minVal = eqInfo.minLevel.toFloat()
                    val maxVal = eqInfo.maxLevel.toFloat()

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (frequency >= 1000) "${frequency / 1000} kHz" else "$frequency Hz",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "${currentLevel / 100} dB",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = currentLevel.toFloat(),
                            onValueChange = { newValue ->
                                val levelInt = newValue.toInt()
                                settingsRepository.setBandLevel(i, levelInt)
                                if (eqPreset != "Custom") {
                                    settingsRepository.setEqualizerPreset("Custom")
                                }
                                bandLevels = bandLevels.toMutableList().apply {
                                    this[i] = levelInt
                                }
                            },
                            valueRange = minVal..maxVal,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Signing in to SoundCloud on its own site, in a window over the app as Yandex's and YouTube's
 * sign-ins are — closed with its cross or "back" at any moment, signed in or not: SoundCloud is a
 * service like the others, and the app no longer waits behind it. The first request the page
 * sends signed carries the session: its client_id and OAuth token (see onCredentialsCaptured).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SoundCloudLoginDialog(
    viewModel: MusicViewModel,
    onDismiss: () -> Unit
) {
    val isLoggingIn by viewModel.isLoggingIn.collectAsState()
    val loginError by viewModel.loginError.collectAsState()
    var isWebViewLoading by remember { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = tr("Закрыть"))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = tr("Вход в SoundCloud"), style = MaterialTheme.typography.titleLarge)
                    }
                    loginError?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp)
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(
                            factory = { ctx ->
                                val container = FrameLayout(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                                val client = soundCloudSignInClient(
                                    onLoading = { isWebViewLoading = it },
                                    onCaptured = viewModel::onCredentialsCaptured
                                )
                                val mainWebView = soundCloudSignInWebView(ctx, client, userAgent = SoundCloudSignInUserAgent)
                                var popupWebView: WebView? = null
                                mainWebView.webChromeClient = object : WebChromeClient() {
                                    // Google's and Apple's sign-ins open in a window of their own:
                                    // laid over the page, signed requests from it count too.
                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?
                                    ): Boolean {
                                        popupWebView?.let { container.removeView(it) }
                                        val popup = soundCloudSignInWebView(ctx, client, userAgent = mainWebView.settings.userAgentString)
                                        popup.webChromeClient = object : WebChromeClient() {
                                            override fun onCloseWindow(window: WebView?) {
                                                container.removeView(window)
                                                popupWebView = null
                                            }
                                        }
                                        popupWebView = popup
                                        container.addView(popup)
                                        val transport = resultMsg?.obj as? WebView.WebViewTransport
                                        transport?.webView = popup
                                        resultMsg?.sendToTarget()
                                        return true
                                    }

                                    override fun onCloseWindow(window: WebView?) {
                                        container.removeView(window)
                                        if (window == popupWebView) popupWebView = null
                                    }
                                }
                                mainWebView.loadUrl("https://soundcloud.com/signin")
                                container.addView(mainWebView)
                                container
                            },
                            onRelease = { container ->
                                for (index in 0 until container.childCount) {
                                    (container.getChildAt(index) as? WebView)?.destroy()
                                }
                                container.removeAllViews()
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (isWebViewLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background),
                                contentAlignment = Alignment.Center
                            ) {
                                AppLoadingIndicator()
                            }
                        }
                    }
                }

                // Signed in on the page: the profile is being fetched with the session.
                if (isLoggingIn) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.92f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppLoadingIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = tr("Авторизация в SoundCloud..."),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

// The page as a phone's Chrome asks for it: SoundCloud's sign-in works there.
private const val SoundCloudSignInUserAgent =
    "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Mobile Safari/537.36"

/** A WebView for SoundCloud's sign-in: scripts, storage and windows of its own, cookies kept. */
@SuppressLint("SetJavaScriptEnabled")
private fun soundCloudSignInWebView(context: Context, client: WebViewClient, userAgent: String): WebView =
    WebView(context).apply {
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            userAgentString = userAgent
        }
        // Cookies, third-party ones too, so that a Google or SoundCloud sign-in persists.
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(this, true)
        webViewClient = client
    }

/**
 * Watches SoundCloud's sign-in pages: whether one is loading, and the first request sent signed —
 * a client_id in its address, an OAuth token in its header — handed to [onCaptured] on the main
 * thread.
 */
private fun soundCloudSignInClient(
    onLoading: (Boolean) -> Unit,
    onCaptured: (clientId: String, token: String) -> Unit
): WebViewClient = object : WebViewClient() {
    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
        super.onPageStarted(view, url, favicon)
        onLoading(true)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        onLoading(false)
        CookieManager.getInstance().flush()
    }

    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
        if (request != null) {
            val clientId = request.url.getQueryParameter("client_id")
            val headers = request.requestHeaders
            val authHeader = headers["Authorization"] ?: headers["authorization"]
            if (!clientId.isNullOrBlank() && !authHeader.isNullOrBlank() && authHeader.startsWith("OAuth ", ignoreCase = true)) {
                val token = authHeader.removePrefix("OAuth ").trim()
                if (token.isNotEmpty()) view?.post { onCaptured(clientId, token) }
            }
        }
        return super.shouldInterceptRequest(view, request)
    }
}

/**
 * A sliding-pill selector.
 *
 * M3's stock [SegmentedButton] is the utilitarian choice — outlined cells with a check
 * mark on the selected one. This keeps the app's springier take: a single pill that
 * travels to the selection. It's built entirely from M3 color roles and a full-round
 * shape, so it still moves with the palette; only the motion is bespoke.
 */
@Composable
fun SegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
        ) {
            val cellWidth = maxWidth / items.size

            val offset by animateDpAsState(
                targetValue = cellWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "segmentedOffset"
            )

            Box(
                modifier = Modifier
                    .offset(x = offset)
                    .width(cellWidth)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { index, text ->
                    val isSelected = index == selectedIndex
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(220),
                        label = "segmentedTextColor"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSelectedIndexChanged(index)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = text,
                            style = textStyle,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistCard(playlist: Playlist, onClick: () -> Unit, onDelete: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "playlistScale"
    )

    Card(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = AppShapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (playlist.artworkUrl != null) {
                FolderArtwork(playlist.artworkUrl, 82.dp)
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.size(82.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = tr("%s треков", playlist.tracks.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
            }
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete()
                }
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun PlaylistDetailScreen(
    playlist: Playlist,
    currentTrackId: Long?,
    downloadProgress: DownloadProgressOf = NoDownloadProgress,
    isPlaying: Boolean = false,
    onBack: () -> Unit,
    onPlayTrack: (FavoriteTrack) -> Unit,
    onRemoveTrack: (FavoriteTrack) -> Unit,
    onRenamePlaylist: (String) -> Unit = {},
    onReorderGroup: (ReorderMoveRequest) -> Unit = {},
    onChangeArtwork: (String?) -> Unit,
    onMoveDownloadedToDownloads: () -> Unit,
    onDeletePlaylist: () -> Unit = {},
    onShuffle: () -> Unit = {},
    onDownloadAll: () -> Unit = {}
) {
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onChangeArtwork(uri.toString())
        }
    }

    val albumLibrary = LocalAlbumLibrary.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val tracks = playlist.tracks
    val isActive = currentTrackId != null && tracks.any { it.id == currentTrackId }
    val listState = rememberLazyListState()
    val collapsed = rememberCollapsed(listState, MixCoverHeight - 140.dp)
    var showMore by remember { mutableStateOf(false) }
    var showRenameDialog by remember(playlist.id) { mutableStateOf(false) }
    // Taking tracks out one by one: only then has each row its bin, and the toolbar says "Готово".
    var removing by remember(playlist.id) { mutableStateOf(false) }
    val reorder = rememberTrackReorderState(
        lazyListState = listState,
        tracks = tracks,
        itemKey = { "playlist-${playlist.id}-${it.id}" },
        onMove = onReorderGroup,
        resetKey = playlist.id,
        playerOpen = LocalPlayerOpen.current
    )
    val reordering = reorder.state.isActive
    val download = downloadStep(playlist)
    val kicker = if (playlist.isLikedAlbum) tr("Альбом · в медиатеке") else tr("Плейлист")
    val context = LocalContext.current
    // Original album URL ONLY while no foreign track has been added; converted/regular playlists
    // fall back to playlist share text via SharedLinks.shareTextOf(playlist).
    val albumLink = remember(playlist) { SharedLinks.linkOf(playlist) }
    val shareContent = remember(playlist) { SharedLinks.shareTextOf(playlist) }
    val artwork: @Composable BoxScope.() -> Unit = {
        if (playlist.artworkUrl != null) {
            AsyncImage(
                model = playlist.artworkUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            IconCover(icon = if (playlist.isLikedAlbum) Icons.Default.Album else Icons.AutoMirrored.Filled.QueueMusic)
        }
    }

    CollectionPage(
        onBack = onBack,
        page = {
            DetailFrame(
                listState = listState,
                // The last rows clear of the toolbar and the mini player over it.
                bottomPadding = FeedBottomRoom,
                header = {
                    CoverHeader(
                        artwork = artwork,
                        kicker = kicker,
                        title = playlist.name,
                        subtitle = playlist.artist?.takeIf { playlist.isLikedAlbum && it.isNotBlank() },
                        // The cover opens "Ещё", where changing it is.
                        onArtworkClick = { showMore = true }
                    )
                }
            ) {
                item(key = "playlist-count") {
                    CountRule(
                        text = listOfNotNull(
                            if (tracks.isEmpty()) tr("Нет треков") else plural(tracks.size, tr("трек"), tr("трека"), tr("треков")),
                            playlist.downloadedCount.takeIf { it > 0 }?.let { tr("%s на устройстве", it) }
                        ).joinToString(" · ")
                    )
                }
                if (reordering && tracks.isNotEmpty()) {
                    item(key = "playlist-reorder-hint") {
                        ReorderHintLine(selectedCount = reorder.state.selectedIds.size)
                    }
                }

                if (tracks.isEmpty()) {
                    item(key = "playlist-empty") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            EmptyState(tr("Здесь пока нет треков. Зажмите обложку трека в плеере, чтобы добавить его."))
                        }
                    }
                } else {
                    itemsIndexed(tracks, key = { _, track -> "playlist-${playlist.id}-${track.id}" }) { _, track ->
                        val itemKey = "playlist-${playlist.id}-${track.id}"
                        val isDraggedAnchor = reorder.state.draggedAnchorId == track.id
                        if (reordering) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .then(if (isDraggedAnchor) Modifier else Modifier.animateItem())
                            ) {
                                ReorderTrackRow(
                                    track = track,
                                    itemKey = itemKey,
                                    controller = reorder,
                                    isCurrent = track.id == currentTrackId,
                                    isPlaying = isPlaying
                                )
                            }
                        } else {
                            Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                                DownloadedTrackCard(
                                    track = track,
                                    isSelected = track.id == currentTrackId,
                                    progress = { downloadProgress[track.id] },
                                    isPlaying = isPlaying,
                                    onClick = { onPlayTrack(track) },
                                    onDeleteDownload = if (removing) {
                                        { onRemoveTrack(track) }
                                    } else {
                                        null
                                    },
                                    onLongClick = {
                                        openTrackMenu(
                                            track.toSoundCloudTrack(),
                                            TrackMenuExtra(
                                                remoteArtworkUrl = track.artworkUrl,
                                                onEnterReorderMode = if (tracks.size >= 2) {
                                                    {
                                                        removing = false
                                                        reorder.state.enter()
                                                    }
                                                } else {
                                                    null
                                                },
                                                removeLabel = if (playlist.isLikedAlbum) tr("Убрать из подборки") else tr("Убрать из плейлиста"),
                                                onRemoveFromCollection = { onRemoveTrack(track) }
                                            )
                                        )
                                    },
                                    flat = true
                                )
                            }
                        }
                    }
                }
            }

            CollapsingTopBar(title = playlist.name, collapsed = collapsed)
        }
    ) {
        CollectionBar(
            step = when {
                removing -> CollectionStep(StepKind.Done)
                else -> download
            },
            onStep = {
                when {
                    removing -> removing = false
                    download?.kind == StepKind.Download -> onDownloadAll()
                    else -> showMore = true
                }
            },
            onMore = { showMore = true },
            labelled = !collapsed,
            isActive = isActive,
            isPlaying = isPlaying,
            onPlay = if (tracks.isEmpty()) null else {
                {
                    if (isActive && albumLibrary != null) albumLibrary.onTogglePlay() else onPlayTrack(tracks.first())
                }
            },
            onShuffle = if (tracks.size < 2) null else onShuffle,
            visible = !reordering
        )

        AnimatedVisibility(
            visible = reordering,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = thumbBarPlacement()
        ) {
            Box(modifier = glassFade(enter = tween(220), exit = tween(160))) {
                ReorderBottomBar(
                    selectedCount = reorder.state.selectedIds.size,
                    totalCount = tracks.size,
                    onClearSelection = { reorder.state.clearSelection() },
                    onToggleSelectAll = { reorder.state.toggleSelectAll(tracks.map { it.id }) },
                    onDone = { reorder.state.exit() }
                )
            }
        }
    }

    if (showMore) {
        val hasDownloaded = tracks.any { it.downloadState == DownloadState.DOWNLOADED }
        CollectionSheet(
            artwork = artwork,
            kicker = kicker,
            title = playlist.name,
            subtitle = if (tracks.isEmpty()) tr("Нет треков") else plural(tracks.size, tr("трек"), tr("трека"), tr("треков")),
            tiles = listOfNotNull(
                download?.let { step ->
                    CollectionAction(
                        icon = if (step.kind == StepKind.Downloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        label = stepLabel(step),
                        selected = step.kind == StepKind.Downloaded,
                        onClick = { if (step.kind == StepKind.Download) onDownloadAll() }
                    )
                },
                // Share sends the original album link ONLY while unmodified; otherwise shares as a playlist.
                shareContent?.let { content ->
                    CollectionAction(Icons.Default.Share, tr("Поделиться"), onClick = { shareText(context, content) })
                } ?: CollectionAction(Icons.Rounded.Shuffle, tr("Вперемешку"), onClick = onShuffle).takeIf { tracks.size >= 2 },
                CollectionAction(Icons.Default.Image, tr("Обложка"), onClick = { imagePicker.launch(arrayOf("image/*")) })
            ),
            rows = listOfNotNull(
                CollectionAction(
                    icon = Icons.Rounded.Edit,
                    label = tr("Переименовать"),
                    onClick = { showRenameDialog = true }
                ),
                CollectionAction(
                    icon = Icons.Rounded.SwapVert,
                    label = tr("Изменить порядок"),
                    subtitle = tr("Перетаскивать треки по одному или группой"),
                    onClick = {
                        removing = false
                        reorder.state.enter()
                    }
                ).takeIf { tracks.size >= 2 && !reordering },
                CollectionAction(
                    icon = Icons.Rounded.RemoveCircleOutline,
                    label = tr("Убрать треки по одному"),
                    subtitle = tr("У каждого трека появится корзина"),
                    onClick = {
                        reorder.state.exit()
                        removing = true
                    }
                ).takeIf { tracks.isNotEmpty() && !removing },
                CollectionAction(
                    icon = Icons.Default.Download,
                    label = tr("Переместить скачанные в «Скачанное»"),
                    onClick = onMoveDownloadedToDownloads
                ).takeIf { hasDownloaded },
                CollectionAction(
                    icon = Icons.Default.Delete,
                    label = if (playlist.isLikedAlbum) tr("Убрать из медиатеки") else tr("Удалить плейлист"),
                    subtitle = if (hasDownloaded) tr("Скачанные для него треки удалятся с телефона") else null,
                    onClick = onDeletePlaylist,
                    danger = true
                )
            ),
            sharePayload = albumLink?.let { url ->
                SharedLinks.serviceOf(url)?.let { service ->
                    ChatSharePayload(
                        kind = "album",
                        service = service,
                        itemUrl = url,
                        title = playlist.name,
                        artist = tracks.firstNotNullOfOrNull { it.artist.takeIf(String::isNotBlank) }.orEmpty(),
                        coverUrl = playlist.artworkUrl,
                        trackCount = tracks.size.takeIf { it > 0 }
                    )
                }
            },
            onExternalShare = shareContent?.let { content -> { shareText(context, content) } },
            onDismiss = { showMore = false }
        )
    }

    if (showRenameDialog) {
        RenameCollectionDialog(
            currentName = playlist.name,
            isAlbum = playlist.isLikedAlbum,
            onRename = onRenamePlaylist,
            onDismiss = { showRenameDialog = false }
        )
    }
}

@Composable
private fun YandexPlaylistCard(
    playlist: SoundCloudPlaylist,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "playlistScale"
    )

    Card(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = AppShapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isLikedPlaylist = playlist.id == -100L
            if (playlist.artworkUrl != null) {
                FolderArtwork(playlist.artworkUrl, 82.dp)
            } else {
                val containerColor = MaterialTheme.colorScheme.primaryContainer
                val tintColor = MaterialTheme.colorScheme.onPrimaryContainer
                val icon = if (isLikedPlaylist) Icons.Default.Favorite else Icons.AutoMirrored.Filled.QueueMusic
                Surface(
                    color = containerColor,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.size(82.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = tintColor,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.title ?: tr("Без названия"),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = tr("%s треков", playlist.trackCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun YandexPlaylistDetailScreen(
    playlist: SoundCloudPlaylist,
    isLoading: Boolean,
    currentTrackId: Long?,
    downloadProgress: DownloadProgressOf = NoDownloadProgress,
    isPlaying: Boolean = false,
    favorites: List<FavoriteTrack>,
    onBack: () -> Unit,
    onPlayTrack: (SoundCloudTrack) -> Unit,
    onFavoriteClick: (SoundCloudTrack) -> Unit,
    onChangeArtwork: (String?) -> Unit
) {
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onChangeArtwork(uri.toString())
        }
    }

    val albumLibrary = LocalAlbumLibrary.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val batchPicker = LocalPlaylistBatchPicker.current
    val tracks = playlist.tracks
    val multiSelect = rememberTrackMultiSelectState(resetKey = playlist.id, playerOpen = LocalPlayerOpen.current)
    LaunchedEffect(tracks) {
        multiSelect.pruneTo(tracks.mapTo(HashSet()) { it.id })
    }
    var showBatchPlaylistSheet by remember { mutableStateOf(false) }
    val title = playlist.title ?: tr("Без названия")
    val isLikedPlaylist = playlist.id == -100L
    val isActive = currentTrackId != null && tracks.any { it.id == currentTrackId }
    val favoritesMap = remember(favorites) { favorites.associateBy { it.id } }
    val listState = rememberLazyListState()
    val collapsed = rememberCollapsed(listState, MixCoverHeight - 140.dp)
    var showMore by remember { mutableStateOf(false) }
    val artwork: @Composable BoxScope.() -> Unit = {
        if (playlist.artworkUrl != null) {
            AsyncImage(
                model = playlist.artworkUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            IconCover(
                icon = if (isLikedPlaylist) Icons.Default.Favorite else Icons.AutoMirrored.Filled.QueueMusic
            )
        }
    }
    val shuffle: (() -> Unit)? = if (tracks.size < 2 || albumLibrary == null) null else {
        { albumLibrary.onShuffle(tracks, "set-${playlist.id}") }
    }
    val context = LocalContext.current
    val link = if (isLikedPlaylist) null else remember(playlist.permalinkUrl) { SharedLinks.linkOf(playlist) }

    CollectionPage(
        onBack = onBack,
        page = {
            DetailFrame(
                listState = listState,
                // The last rows clear of the toolbar and the mini player over it.
                bottomPadding = FeedBottomRoom,
                header = {
                    CoverHeader(
                        artwork = artwork,
                        kicker = tr("Плейлист · Яндекс Музыка"),
                        title = title,
                        subtitle = null,
                        // The cover opens "Ещё", where changing it is.
                        onArtworkClick = { showMore = true }
                    )
                }
            ) {
                item(key = "yandex-playlist-count") {
                    CountRule(
                        text = when {
                            playlist.trackCount > 0 -> plural(playlist.trackCount, tr("трек"), tr("трека"), tr("треков"))
                            isLoading -> tr("Загружаем треки")
                            else -> tr("Нет треков")
                        }
                    )
                }

                if (isLoading) {
                    item(key = "yandex-playlist-loading") { LoadingBlock(height = 200.dp) }
                } else if (tracks.isEmpty()) {
                    item(key = "yandex-playlist-empty") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) { EmptyState(tr("Здесь пока нет треков.")) }
                    }
                } else {
                    itemsIndexed(
                        tracks,
                        key = { _, track -> "yandex-playlist-detail-${playlist.id}-${track.id}" }
                    ) { _, track ->
                        val favorite = favoritesMap[track.id]
                        val selecting = multiSelect.isActive
                        Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                            TrackCard(
                                track = track,
                                isFavorite = favorite != null,
                                isSelected = track.id == currentTrackId,
                                downloadState = favorite?.downloadState,
                                progress = { downloadProgress[track.id] },
                                isPlaying = isPlaying,
                                onClick = {
                                    if (selecting) multiSelect.toggle(track) else onPlayTrack(track)
                                },
                                onFavoriteClick = { onFavoriteClick(track) },
                                onLongClick = if (selecting) {
                                    { multiSelect.toggle(track) }
                                } else {
                                    {
                                        openTrackMenu(
                                            track,
                                            TrackMenuExtra(
                                                onSelectForMultiPick = { multiSelect.enter(track) },
                                                selectSubtitle = tr("Добавить несколько в плейлист")
                                            )
                                        )
                                    }
                                },
                                checked = if (selecting) multiSelect.isSelected(track.id) else null,
                                flat = true
                            )
                        }
                    }
                }
            }

            CollapsingTopBar(title = title, collapsed = collapsed)
        }
    ) {
        // An account's playlist is neither saved nor downloaded from here: "Ещё" in words is the
        // whole of the pill.
        CollectionBar(
            step = CollectionStep(StepKind.More),
            onStep = { showMore = true },
            onMore = { showMore = true },
            labelled = !collapsed,
            isActive = isActive,
            isPlaying = isPlaying,
            onPlay = if (tracks.isEmpty()) null else {
                {
                    if (isActive && albumLibrary != null) albumLibrary.onTogglePlay() else onPlayTrack(tracks.first())
                }
            },
            onShuffle = shuffle,
            visible = !multiSelect.isActive
        )

        AnimatedVisibility(
            visible = multiSelect.isActive,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = thumbBarPlacement()
        ) {
            Box(modifier = glassFade(enter = tween(220), exit = tween(160))) {
                MultiSelectActionBar(
                    selectedCount = multiSelect.selectedCount,
                    totalCount = tracks.size,
                    allSelected = multiSelect.isAllSelected(tracks),
                    onCancel = { multiSelect.exit() },
                    onToggleAll = { multiSelect.toggleAll(tracks) },
                    onAddToPlaylist = { showBatchPlaylistSheet = true }
                )
            }
        }
    }

    if (showMore) {
        CollectionSheet(
            artwork = artwork,
            kicker = tr("Плейлист · Яндекс Музыка"),
            title = title,
            subtitle = playlist.trackCount.takeIf { it > 0 }?.let { plural(it, tr("трек"), tr("трека"), tr("треков")) },
            tiles = listOfNotNull(
                link?.let { url -> CollectionAction(Icons.Default.Share, tr("Поделиться"), onClick = { shareText(context, url) }) }
                    ?: shuffle?.let { CollectionAction(Icons.Rounded.Shuffle, tr("Вперемешку"), onClick = it) },
                CollectionAction(Icons.Default.Image, tr("Обложка"), onClick = { imagePicker.launch(arrayOf("image/*")) })
            ),
            rows = listOfNotNull(
                CollectionAction(
                    icon = Icons.Rounded.Checklist,
                    label = tr("Выбрать треки"),
                    subtitle = tr("Добавить несколько в плейлист"),
                    onClick = { multiSelect.enter() }
                ).takeIf { tracks.isNotEmpty() }
            ),
            sharePayload = link?.let { url ->
                SharedLinks.serviceOf(url)?.let { service ->
                    ChatSharePayload(
                        kind = "album",
                        service = service,
                        itemUrl = url,
                        title = title,
                        artist = tracks.firstNotNullOfOrNull { it.user?.username?.takeIf(String::isNotBlank) }.orEmpty(),
                        coverUrl = playlist.artworkUrl,
                        trackCount = maxOf(playlist.trackCount, tracks.size).takeIf { it > 0 }
                    )
                }
            },
            onExternalShare = link?.let { url -> { shareText(context, url) } },
            onDismiss = { showMore = false }
        )
    }

    if (showBatchPlaylistSheet && batchPicker != null) {
        BatchAddToPlaylistSheet(
            selectedTracks = multiSelect.selectedInOrder(tracks),
            playlists = batchPicker.playlists,
            onDismiss = { showBatchPlaylistSheet = false },
            onAddTracksToPlaylist = { target, tracksToAdd ->
                batchPicker.onAddTracks(target, tracksToAdd)
                multiSelect.exit()
            },
            onCreatePlaylistAndAdd = { name, tracksToAdd ->
                batchPicker.onCreateAndAdd(name, tracksToAdd)
                multiSelect.exit()
            }
        )
    }
}

@Composable
private fun ArtistDetailScreen(
    artist: SoundCloudUser,
    tracks: List<SoundCloudTrack>,
    playlists: List<SoundCloudPlaylist>,
    isLoading: Boolean,
    error: String?,
    currentTrackId: Long?,
    downloadProgress: DownloadProgressOf = NoDownloadProgress,
    isPlaying: Boolean = false,
    favorites: List<FavoriteTrack>,
    onBack: () -> Unit,
    onPlayTrack: (SoundCloudTrack) -> Unit,
    onFavoriteClick: (SoundCloudTrack) -> Unit,
    onPlaylistClick: (SoundCloudPlaylist) -> Unit,
    selectedPlaylist: SoundCloudPlaylist? = null,
    // Its tracks on the way: the album's own loading, not the page's.
    isAlbumLoading: Boolean = false,
    onDeselectPlaylist: () -> Unit = {},
    isAllTracksLoaded: Boolean = false,
    onLoadAllTracks: () -> Unit = {},
    onShuffle: () -> Unit = {},
    follow: ArtistFollow? = null,
    onToggleFollow: () -> Unit = {},
    lives: List<SoundCloudTrack> = emptyList(),
    shelves: List<YtShelf> = emptyList(),
    onPlayFrom: (SoundCloudTrack, List<SoundCloudTrack>) -> Unit = { track, _ -> onPlayTrack(track) },
    onOpenArtist: (SoundCloudUser) -> Unit = {},
    onRetry: (() -> Unit)? = null,
    tracksTitle: String = tr("Популярные треки"),
    onMultiSelectActiveChange: (Boolean) -> Unit = {}
) {
    // An album opened on the artist's page lies over the page, which stays as it was left under
    // it: pulled down, the album shows the page there, and closing it lands where the page was
    // scrolled, its albums' carousel where it was turned to. Covered by the album that has come
    // in, the page isn't drawn, and nothing on it moves by itself.
    var albumPulled by remember { mutableStateOf(false) }
    val albums = androidx.compose.animation.core.updateTransition(selectedPlaylist, label = "artistAlbum")
    val pageHidden by remember {
        derivedStateOf { albums.currentState != null && albums.targetState != null && !albumPulled }
    }
    val outerCovered = LocalCovered.current
    val pageCovered = remember(outerCovered) { { pageHidden || outerCovered() } }
    Box(modifier = Modifier.fillMaxSize()) {
        UnderPages(hidden = { pageHidden }) {
            androidx.compose.runtime.CompositionLocalProvider(LocalCovered provides pageCovered) {
                ArtistPage(
                artist = artist,
                tracks = tracks,
                playlists = playlists,
                isLoading = isLoading,
                error = error,
                currentTrackId = currentTrackId,
                downloadProgress = downloadProgress,
                isPlaying = isPlaying,
                favorites = favorites,
                onBack = onBack,
                onPlayTrack = onPlayTrack,
                onFavoriteClick = onFavoriteClick,
                onPlaylistClick = onPlaylistClick,
                isAllTracksLoaded = isAllTracksLoaded,
                onLoadAllTracks = onLoadAllTracks,
                onShuffle = onShuffle,
                follow = follow,
                onToggleFollow = onToggleFollow,
                lives = lives,
                shelves = shelves,
                onPlayFrom = onPlayFrom,
                onOpenArtist = onOpenArtist,
                onRetry = onRetry,
                tracksTitle = tracksTitle,
                albumOpen = selectedPlaylist != null,
                onMultiSelectActiveChange = onMultiSelectActiveChange
                )
            }
        }
        albums.AnimatedContent(
            transitionSpec = {
                // Faded on what they draw (see glassFade).
                (scaleIn(initialScale = 0.97f, animationSpec = tween(240)) togetherWith
                    scaleOut(targetScale = 1.02f, animationSpec = tween(160))) using null
            },
            // The same album filled in as its tracks arrive is the same page, not a new one.
            contentKey = { it?.id }
        ) { album ->
            val fade = glassFade(enter = tween(240), exit = tween(160))
            if (album != null) Box(modifier = Modifier.fillMaxSize().then(fade)) {
                // Its pull shows the artist's page under it, not home: told here, not to the screen.
                androidx.compose.runtime.CompositionLocalProvider(LocalPagePulled provides { albumPulled = it }) {
                    Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) { }) {
                        SetDetailContent(
                            playlist = album,
                            subtitle = artist.username.orEmpty(),
                            isLoading = isAlbumLoading,
                            favorites = favorites,
                            currentTrackId = currentTrackId,
                            isPlaying = isPlaying,
                            downloadProgress = downloadProgress,
                            onBack = onDeselectPlaylist,
                            onPlayTrack = onPlayTrack,
                            onFavoriteClick = onFavoriteClick,
                            artistName = artist.username
                        )
                    }
                }
            }
        }
    }
}

/** The artist's own page, under whatever album is opened on it (see [ArtistDetailScreen]). */
@Composable
private fun ArtistPage(
    artist: SoundCloudUser,
    tracks: List<SoundCloudTrack>,
    playlists: List<SoundCloudPlaylist>,
    isLoading: Boolean,
    error: String?,
    currentTrackId: Long?,
    downloadProgress: DownloadProgressOf = NoDownloadProgress,
    isPlaying: Boolean = false,
    favorites: List<FavoriteTrack>,
    onBack: () -> Unit,
    onPlayTrack: (SoundCloudTrack) -> Unit,
    onFavoriteClick: (SoundCloudTrack) -> Unit,
    onPlaylistClick: (SoundCloudPlaylist) -> Unit,
    isAllTracksLoaded: Boolean = false,
    onLoadAllTracks: () -> Unit = {},
    onShuffle: () -> Unit = {},
    follow: ArtistFollow? = null,
    onToggleFollow: () -> Unit = {},
    lives: List<SoundCloudTrack> = emptyList(),
    shelves: List<YtShelf> = emptyList(),
    onPlayFrom: (SoundCloudTrack, List<SoundCloudTrack>) -> Unit = { track, _ -> onPlayTrack(track) },
    onOpenArtist: (SoundCloudUser) -> Unit = {},
    onRetry: (() -> Unit)? = null,
    tracksTitle: String = tr("Популярные треки"),
    albumOpen: Boolean = false,
    onMultiSelectActiveChange: (Boolean) -> Unit = {}
) {
    val listState = rememberLazyListState()
    val collapsed = rememberCollapsed(listState, ArtistPortraitHeight - 160.dp)
    val openTrackMenu = LocalOpenTrackMenu.current
    val batchPicker = LocalPlaylistBatchPicker.current
    val multiSelect = rememberTrackMultiSelectState(
        resetKey = artist.id to artist.username,
        playerOpen = LocalPlayerOpen.current || albumOpen
    )
    var showBatchPlaylistSheet by remember { mutableStateOf(false) }
    LaunchedEffect(multiSelect.isActive) {
        onMultiSelectActiveChange(multiSelect.isActive)
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onMultiSelectActiveChange(false) }
    }
    // Five tracks until asked for the rest, then the whole list — loading it if only the
    // highlights are in.
    var showAllTracks by remember(artist.id, artist.username) { mutableStateOf(false) }
    val shownTracks = if (showAllTracks) tracks else tracks.take(TOP_TRACKS)
    val totalTracks = maxOf(artist.trackCount ?: 0, tracks.size)
    // YouTube Music doesn't say how many songs an artist has, only where to find them all.
    val countKnown = artist.trackCount != null
    val canShowMore = !showAllTracks &&
        (tracks.size > TOP_TRACKS || (!isAllTracksLoaded && (totalTracks > TOP_TRACKS || !countKnown)))
    val backdrop = LocalFrostSources.current
    val pageFrost = rememberFrostSource()

    // The portrait is this screen's picture; it gets a quiet backdrop rather than the shapes.
    Box(
        modifier = Modifier
            .fillMaxSize()
            // No back button: pulled down, the page closes (see pullToClose).
            .pullToClose(onBack)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .frostSource(pageFrost)
                .pageGlass(MaterialTheme.colorScheme.background)
        ) {
        DetailFrame(
            listState = listState,
            bottomPadding = if (multiSelect.isActive) FeedBottomRoom else 120.dp,
            header = {
                ArtistPortraitHeader(
                    artist = artist,
                    albumCount = playlists.size,
                    onPlay = tracks.firstOrNull()?.let { first -> { onPlayTrack(first) } },
                    onShuffle = if (tracks.isEmpty()) null else onShuffle,
                    follow = follow,
                    onToggleFollow = onToggleFollow,
                    multiSelectActive = multiSelect.isActive,
                    onToggleMultiSelect = if (tracks.isEmpty()) null else {
                        {
                            if (multiSelect.isActive) multiSelect.exit() else multiSelect.enter()
                        }
                    }
                )
            }
        ) {
            if (isLoading) {
                item(key = "artist-loading") { LoadingBlock() }
            } else if (error != null) {
                item(key = "artist-error") {
                    TroubleNote(text = error, modifier = Modifier.padding(16.dp), onAction = onRetry)
                }
            } else {
                if (tracks.isNotEmpty()) {
                    item(key = "artist-tracks-title") {
                        SectionTitle(
                            text = tracksTitle,
                            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
                            actionLabel = when {
                                canShowMore -> if (countKnown) tr("Все %s", totalTracks) else tr("Все")
                                showAllTracks && tracks.size > TOP_TRACKS -> tr("Свернуть")
                                else -> null
                            },
                            onAction = {
                                if (showAllTracks) {
                                    showAllTracks = false
                                } else {
                                    showAllTracks = true
                                    if (!isAllTracksLoaded) onLoadAllTracks()
                                }
                            }
                        )
                    }
                    itemsIndexed(shownTracks, key = { index, track -> "artist-track-${track.id}-$index" }) { index, track ->
                        val favorite = favorites.firstOrNull { it.id == track.id }
                        val selecting = multiSelect.isActive
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            TrackCard(
                                track = track,
                                isFavorite = favorite != null,
                                isSelected = track.id == currentTrackId,
                                downloadState = favorite?.downloadState,
                                progress = { downloadProgress[track.id] },
                                isPlaying = isPlaying,
                                onClick = {
                                    if (selecting) multiSelect.toggle(track) else onPlayTrack(track)
                                },
                                onFavoriteClick = { onFavoriteClick(track) },
                                onLongClick = if (selecting) {
                                    { multiSelect.toggle(track) }
                                } else {
                                    {
                                        openTrackMenu(
                                            track,
                                            TrackMenuExtra(
                                                onSelectForMultiPick = { multiSelect.enter(track) },
                                                selectSubtitle = tr("Добавить несколько в плейлист")
                                            )
                                        )
                                    }
                                },
                                checked = if (selecting) multiSelect.isSelected(track.id) else null,
                                position = groupPosition(index, shownTracks.size),
                                number = index + 1
                            )
                        }
                    }
                }

                val isYandexArtist = artist.permalinkUrl?.startsWith("yandex") == true
                // What the channel is broadcasting now.
                if (lives.isNotEmpty()) {
                    item(key = "artist-lives-title") {
                        SectionTitle(
                            tr("Трансляции"),
                            modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp)
                        )
                    }
                    item(key = "artist-lives") {
                        VideoTileRow(tracks = lives, currentTrackId = currentTrackId, onPlay = { onPlayFrom(it, lives) })
                    }
                }

                if (shelves.isNotEmpty()) {
                    // The page whole, row by row as YouTube lays it out.
                    shelves.forEachIndexed { index, shelf ->
                        item(key = "artist-shelf-title-$index") {
                            SectionTitle(
                                shelf.title,
                                modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp)
                            )
                        }
                        item(key = "artist-shelf-$index") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (shelf.tracks.isNotEmpty()) {
                                    VideoTileRow(
                                        tracks = shelf.tracks,
                                        currentTrackId = currentTrackId,
                                        onPlay = { onPlayFrom(it, shelf.tracks) }
                                    )
                                }
                                if (shelf.sets.isNotEmpty()) {
                                    ArtistSetsCarousel(shelf.sets, isYandexArtist, onPlaylistClick)
                                }
                                if (shelf.artists.isNotEmpty()) {
                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        ArtistRow(artists = shelf.artists, onOpen = onOpenArtist)
                                    }
                                }
                            }
                        }
                    }
                } else if (playlists.isNotEmpty()) {
                    item(key = "artist-sets-title") {
                        SectionTitle(
                            tr("Альбомы и плейлисты"),
                            modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp)
                        )
                    }
                    item(key = "artist-sets") {
                        ArtistSetsCarousel(playlists, isYandexArtist, onPlaylistClick)
                    }
                }

                if (!artist.description.isNullOrBlank()) {
                    item(key = "artist-about-title") {
                        SectionTitle(
                            tr("Об артисте"),
                            modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp)
                        )
                    }
                    item(key = "artist-about") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            ExpandableDescription(text = artist.description)
                        }
                    }
                }
            }
        }

        CollapsingTopBar(title = artist.username.orEmpty(), collapsed = collapsed)
        }

        androidx.compose.runtime.CompositionLocalProvider(LocalFrostSources provides backdrop + pageFrost) {
            AnimatedVisibility(
                visible = multiSelect.isActive,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
                modifier = thumbBarPlacement()
            ) {
                Box(modifier = glassFade(enter = tween(220), exit = tween(160))) {
                    MultiSelectActionBar(
                        selectedCount = multiSelect.selectedCount,
                        totalCount = shownTracks.size,
                        allSelected = multiSelect.isAllSelected(shownTracks),
                        onCancel = { multiSelect.exit() },
                        onToggleAll = { multiSelect.toggleAll(shownTracks) },
                        onAddToPlaylist = { showBatchPlaylistSheet = true }
                    )
                }
            }
        }
    }

    if (showBatchPlaylistSheet && batchPicker != null) {
        BatchAddToPlaylistSheet(
            selectedTracks = multiSelect.selectedInOrder(shownTracks),
            playlists = batchPicker.playlists,
            onDismiss = { showBatchPlaylistSheet = false },
            onAddTracksToPlaylist = { target, tracksToAdd ->
                batchPicker.onAddTracks(target, tracksToAdd)
                multiSelect.exit()
            },
            onCreatePlaylistAndAdd = { name, tracksToAdd ->
                batchPicker.onCreateAndAdd(name, tracksToAdd)
                multiSelect.exit()
            }
        )
    }
}

/** How many of an artist's tracks show before "Все". */
private const val TOP_TRACKS = 5

/** A collection's artists as chips, each opening the artist's page, as the player's do. */
@Composable
private fun ArtistPills(artists: List<SoundCloudUser>, onClick: (SoundCloudUser) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .padding(top = 6.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        artists.forEach { artist ->
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick(artist)
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Text(
                    text = artist.username.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** An artist's albums and playlists in the multi-browse carousel. */
@Composable
private fun ArtistSetsCarousel(
    playlists: List<SoundCloudPlaylist>,
    isYandexArtist: Boolean,
    onPlaylistClick: (SoundCloudPlaylist) -> Unit
) {
    AlbumCarousel(
        albums = playlists.map { playlist ->
            val isAlbum = isYandexArtist || playlist.permalinkUrl?.startsWith("yandex:album:") == true
            CarouselAlbum(
                key = playlist.id,
                title = playlist.title ?: tr("Альбом"),
                subtitle = "",
                caption = if (isAlbum) {
                    tr("Альбом · ") + plural(playlist.trackCount, tr("трек"), tr("трека"), tr("треков"))
                } else {
                    setCaption(playlist)
                },
                artworkUrl = playlist.displayArtworkUrl,
                source = "set-${playlist.id}",
                onClick = { onPlaylistClick(playlist) }
            )
        },
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

/**
 * A row of a channel's videos, as its page shows them: wide pictures with the title beneath, a
 * broadcast marked "В ЭФИРЕ", the one playing ringed. Songs keep their square covers.
 */
@Composable
private fun VideoTileRow(
    tracks: List<SoundCloudTrack>,
    currentTrackId: Long?,
    onPlay: (SoundCloudTrack) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val openTrackMenu = LocalOpenTrackMenu.current
    // A video's picture is YouTube's own, wide; a song's cover is square.
    val wide = tracks.firstOrNull()?.artworkUrl?.contains("/vi/") == true
    val width = if (wide) 216.dp else 148.dp
    val downloadedIds = LocalDownloadedIds.current
    val shape = RoundedCornerShape(20.dp)
    val state = rememberLazyListState()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val endPadding = if (wide) (maxWidth - 16.dp - width).coerceAtLeast(16.dp) else 16.dp
        LazyRow(
            state = state,
            contentPadding = PaddingValues(start = 16.dp, end = endPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            flingBehavior = rememberDeliberateSnapFling(state)
        ) {
            items(tracks, key = { it.id }) { track ->
                Column(
                    modifier = Modifier
                        .width(width)
                        .clip(shape)
                        .combinedClickable(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPlay(track)
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                openTrackMenu(track, TrackMenuExtra())
                            }
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (wide) 16f / 9f else 1f)
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .then(
                                if (track.id == currentTrackId) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
                            )
                    ) {
                        AsyncImage(
                            model = artworkUrlForSize(track.artworkUrl, width),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        if (track.kind == "live") {
                            Box(modifier = Modifier.padding(8.dp)) { LiveBadge() }
                        }
                    }
                    MarkedTitle(
                        title = track.title.orEmpty(),
                        downloaded = track.id in downloadedIds,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp, bottom = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * Album or playlist opened from the artist page or from search: laid out as a mix is, the cover
 * across the top with the title over it and the big play button, then the tracks.
 */
@Composable
private fun SetDetailContent(
    playlist: SoundCloudPlaylist,
    subtitle: String,
    isLoading: Boolean,
    favorites: List<FavoriteTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    downloadProgress: DownloadProgressOf,
    onBack: () -> Unit,
    onPlayTrack: (SoundCloudTrack) -> Unit,
    onFavoriteClick: (SoundCloudTrack) -> Unit,
    error: String? = null,
    // Tries the tracks again after they failed to come.
    onRetry: (() -> Unit)? = null,
    artistName: String? = null,
    // Its artists' chips open their pages; null, a plain name (the artist's own page opened it).
    onArtistClick: ((SoundCloudUser) -> Unit)? = null
) {
    val isYandex = playlist.permalinkUrl?.contains("yandex") == true
    val albumLibrary = LocalAlbumLibrary.current
    val openTrackMenu = LocalOpenTrackMenu.current
    val batchPicker = LocalPlaylistBatchPicker.current
    val liked = albumLibrary?.likedBySource?.get(playlist.sourceKey())
    val tracks = playlist.knownTracks
    val multiSelect = rememberTrackMultiSelectState(resetKey = playlist.id to playlist.permalinkUrl, playerOpen = LocalPlayerOpen.current)
    LaunchedEffect(tracks) {
        multiSelect.pruneTo(tracks.mapTo(HashSet()) { it.id })
    }
    var showBatchPlaylistSheet by remember { mutableStateOf(false) }
    // Until the full list arrives only a few tracks are known; the set's own count is closer
    // to what's about to appear.
    val trackCount = if (isLoading) maxOf(playlist.trackCount, tracks.size) else tracks.size
    val favoritesMap = remember(favorites) { favorites.associateBy { it.id } }
    val title = playlist.title ?: tr("Без названия")
    // Playing from this set: the big button pauses and resumes rather than starting over.
    val isActive = currentTrackId != null && tracks.any { it.id == currentTrackId }
    val listState = rememberLazyListState()
    val collapsed = rememberCollapsed(listState, MixCoverHeight - 140.dp)
    // Who it is by, with a page each: the set's owner where it links one; an album's artists, as
    // its tracks name them, otherwise.
    val setArtists = remember(playlist.user, tracks) {
        val owner = playlist.user?.takeIf { !it.permalinkUrl.isNullOrBlank() }
        val album = playlist.isAlbum == true || playlist.permalinkUrl?.startsWith("yandex:album:") == true
        when {
            owner != null -> listOf(owner)
            album -> tracks.firstOrNull()
                ?.let { first -> first.artists?.takeIf { it.isNotEmpty() } ?: listOfNotNull(first.user) }
                ?.filter { !it.permalinkUrl.isNullOrBlank() }
                .orEmpty()
            else -> emptyList()
        }
    }

    var showMore by remember { mutableStateOf(false) }
    val isSoundCloudLiked = playlist.isSoundCloudLiked
    val kicker = when {
        isSoundCloudLiked -> tr("Альбом · SoundCloud")
        liked != null -> tr("%s · в медиатеке", if (isYandex) tr("Альбом") else setCaption(playlist))
        isYandex -> tr("Альбом")
        else -> setCaption(playlist)
    }
    val artworkUrl = ArtworkUrls.highRes(playlist.displayArtworkUrl) ?: playlist.displayArtworkUrl
    val isSpotifyLiked = playlist.permalinkUrl == SPOTIFY_LIKED
    val collage = remember(playlist.permalinkUrl, playlist.artworkUrl, tracks) {
        if (playlist.artworkUrl == null && (isSpotifyLiked || isSoundCloudLiked)) recentCovers(tracks) else emptyList()
    }
    val artwork: @Composable BoxScope.() -> Unit = {
        when {
            playlist.artworkUrl != null -> AsyncImage(
                model = ArtworkUrls.highRes(playlist.artworkUrl) ?: playlist.artworkUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            collage.isNotEmpty() -> CoverCollage(urls = collage)
            isSpotifyLiked || isSoundCloudLiked -> IconCover(icon = Icons.Default.Favorite)
            artworkUrl != null -> AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            else -> IconCover(icon = Icons.Default.Album)
        }
    }
    // Saving the album keeps it as a playlist next to "Скачанное"; from then on it downloads as a
    // whole. Both say what they do in words now, under the thumb, and the heart stays the tracks'.
    val library = albumLibrary?.takeIf { tracks.isNotEmpty() }
    val byName = artistName ?: subtitle
    val step = when {
        library == null -> null
        liked == null -> CollectionStep(StepKind.Save)
        else -> downloadStep(liked)
    }
    val shuffle: (() -> Unit)? = if (tracks.size < 2 || albumLibrary == null) null else {
        { albumLibrary.onShuffle(tracks, "set-${playlist.id}") }
    }
    val context = LocalContext.current
    // Its page on its service, to share.
    val link = remember(playlist.permalinkUrl) { SharedLinks.linkOf(playlist) }

    CollectionPage(
        onBack = onBack,
        page = {
            DetailFrame(
                listState = listState,
                // The last rows clear of the toolbar and the mini player over it.
                bottomPadding = FeedBottomRoom,
                header = {
                    CoverHeader(
                        artwork = artwork,
                        kicker = kicker,
                        title = title,
                        subtitle = subtitle.takeIf { it.isNotBlank() },
                        byline = setArtists.takeIf { it.isNotEmpty() && onArtistClick != null }?.let { artists ->
                            { ArtistPills(artists = artists, onClick = { onArtistClick?.invoke(it) }) }
                        },
                        onArtworkClick = if (library != null) {
                            { showMore = true }
                        } else {
                            null
                        }
                    )
                }
            ) {
                item(key = "set-count") {
                    CountRule(
                        text = when {
                            trackCount > 0 -> plural(trackCount, tr("трек"), tr("трека"), tr("треков"))
                            isLoading -> tr("Загружаем треки")
                            else -> tr("Нет треков")
                        }
                    )
                }

                if (error != null) {
                    item(key = "set-error") {
                        TroubleNote(text = error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), onAction = onRetry)
                    }
                }

                if (tracks.isEmpty()) {
                    if (isLoading) {
                        item(key = "set-loading") { LoadingBlock(height = 200.dp) }
                    } else if (error == null) {
                        item(key = "set-empty") {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) { EmptyState(tr("Здесь пока нет треков.")) }
                        }
                    }
                } else {
                    itemsIndexed(tracks, key = { index, track -> "set-${track.id}-$index" }) { _, track ->
                        val favorite = favoritesMap[track.id]
                        val selecting = multiSelect.isActive
                        Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                            TrackCard(
                                track = track,
                                isFavorite = favorite != null,
                                isSelected = track.id == currentTrackId,
                                downloadState = favorite?.downloadState,
                                progress = { downloadProgress[track.id] },
                                isPlaying = isPlaying,
                                onClick = {
                                    if (selecting) multiSelect.toggle(track) else onPlayTrack(track)
                                },
                                onFavoriteClick = { onFavoriteClick(track) },
                                onLongClick = if (selecting) {
                                    { multiSelect.toggle(track) }
                                } else {
                                    {
                                        openTrackMenu(
                                            track,
                                            TrackMenuExtra(
                                                onSelectForMultiPick = { multiSelect.enter(track) },
                                                selectSubtitle = tr("Добавить несколько в плейлист")
                                            )
                                        )
                                    }
                                },
                                checked = if (selecting) multiSelect.isSelected(track.id) else null,
                                flat = true
                            )
                        }
                    }
                    // The first few are in; the rest are on their way.
                    if (isLoading) {
                        item(key = "set-loading-more") { LoadingBlock(height = 120.dp) }
                    }
                }
            }

            CollapsingTopBar(title = title, collapsed = collapsed)
        }
    ) {
        CollectionBar(
            step = step,
            onStep = {
                when {
                    library == null -> Unit
                    liked == null -> library.onToggleLike(playlist, byName)
                    step?.kind == StepKind.Download -> library.onDownload(liked)
                    else -> showMore = true
                }
            },
            onMore = if (library != null || link != null || tracks.isNotEmpty()) {
                { showMore = true }
            } else {
                null
            },
            labelled = !collapsed,
            isActive = isActive,
            isPlaying = isPlaying,
            onPlay = if (tracks.isEmpty()) null else {
                {
                    if (isActive && albumLibrary != null) albumLibrary.onTogglePlay() else onPlayTrack(tracks.first())
                }
            },
            onShuffle = shuffle,
            visible = !multiSelect.isActive
        )

        AnimatedVisibility(
            visible = multiSelect.isActive,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = thumbBarPlacement()
        ) {
            Box(modifier = glassFade(enter = tween(220), exit = tween(160))) {
                MultiSelectActionBar(
                    selectedCount = multiSelect.selectedCount,
                    totalCount = tracks.size,
                    allSelected = multiSelect.isAllSelected(tracks),
                    onCancel = { multiSelect.exit() },
                    onToggleAll = { multiSelect.toggleAll(tracks) },
                    onAddToPlaylist = { showBatchPlaylistSheet = true }
                )
            }
        }
    }

    if (showMore && (library != null || link != null || tracks.isNotEmpty())) {
        val download = liked?.let { downloadStep(it) }
        CollectionSheet(
            artwork = artwork,
            kicker = kicker,
            title = title,
            subtitle = trackCount.takeIf { it > 0 }?.let { plural(it, tr("трек"), tr("трека"), tr("треков")) },
            tiles = listOfNotNull(
                CollectionAction(
                    icon = Icons.Rounded.LibraryAdd,
                    label = tr("В медиатеку"),
                    onClick = { library?.onToggleLike(playlist, byName) }
                ).takeIf { library != null && liked == null },
                when {
                    library == null -> null
                    // Not saved yet: downloading saves it on the way.
                    liked == null -> CollectionAction(
                        icon = Icons.Default.Download,
                        label = tr("Скачать"),
                        subtitle = tr("Альбом сохранится в медиатеку"),
                        onClick = { library.onDownloadAlbum(playlist, byName) }
                    )
                    download != null -> CollectionAction(
                        icon = if (download.kind == StepKind.Downloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        label = stepLabel(download),
                        selected = download.kind == StepKind.Downloaded,
                        onClick = { if (download.kind == StepKind.Download) library.onDownload(liked) }
                    )
                    else -> null
                },
                // Shuffling is on the toolbar too: sharing takes its tile where there is a link.
                link?.let { url -> CollectionAction(Icons.Default.Share, tr("Поделиться"), onClick = { shareText(context, url) }) }
                    ?: shuffle?.let { CollectionAction(Icons.Rounded.Shuffle, tr("Вперемешку"), onClick = it) }
            ),
            rows = listOfNotNull(
                CollectionAction(
                    icon = Icons.Rounded.Checklist,
                    label = tr("Выбрать треки"),
                    subtitle = tr("Добавить несколько в плейлист"),
                    onClick = { multiSelect.enter() }
                ).takeIf { tracks.isNotEmpty() },
                CollectionAction(
                    icon = Icons.Default.Delete,
                    label = tr("Убрать из медиатеки"),
                    subtitle = if ((liked?.downloadedCount ?: 0) > 0) tr("Скачанные для него треки удалятся с телефона") else null,
                    onClick = { library?.onToggleLike(playlist, byName) },
                    danger = true
                ).takeIf { liked != null && library != null }
            ),
            sharePayload = link?.let { url ->
                ChatSharePayload.fromSet(playlist, link = url, artistFallback = byName.orEmpty())
            },
            onExternalShare = link?.let { url -> { shareText(context, url) } },
            onDismiss = { showMore = false }
        )
    }

    if (showBatchPlaylistSheet && batchPicker != null) {
        BatchAddToPlaylistSheet(
            selectedTracks = multiSelect.selectedInOrder(tracks),
            playlists = batchPicker.playlists,
            onDismiss = { showBatchPlaylistSheet = false },
            onAddTracksToPlaylist = { target, tracksToAdd ->
                batchPicker.onAddTracks(target, tracksToAdd)
                multiSelect.exit()
            },
            onCreatePlaylistAndAdd = { name, tracksToAdd ->
                batchPicker.onCreateAndAdd(name, tracksToAdd)
                multiSelect.exit()
            }
        )
    }
}


/**
 * What can be done with a track: the menu a held cover or clip opens. In the app's own look — the
 * backdrop's tone with panels on it, the accent only where something is on — as a Material 3
 * Expressive sheet: the track on top, its three actions as tiles, what concerns its file below.
 *
 * "В плейлист" opens the playlists right under the tiles, lit while they are open, instead of a
 * second page with a back arrow: a tap on the tile again folds them away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsDialog(
    track: SoundCloudTrack,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onAddToPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onShare: () -> Unit,
    onRedownload: (() -> Unit)? = null,
    // Only for a track downloaded to the phone.
    onDeleteDownload: (() -> Unit)? = null,
    // Only for tracks with a radio to start — YouTube Music's.
    onRadio: (() -> Unit)? = null,
    radioDescription: String = tr("Трек и то, что YouTube Music поставит за ним"),
    // "Слушать вместе", opened from here.
    onTogether: (() -> Unit)? = null,
    // The crossfade between tracks, in seconds, and setting it. Null: neither it nor the sleep
    // timer is offered.
    crossfadeSeconds: Int = 0,
    onCrossfade: ((Int) -> Unit)? = null,
    // The onboarding's demo menu: the sleep timer it shows is one of its own, which stops nothing.
    demo: Boolean = false
) {
    // A real M3 modal bottom sheet rather than a Dialog imitating one: this brings the
    // spec scrim, drag handle, swipe-to-dismiss, predictive back and inset handling.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    // Actions taken inside the sheet should play the same close animation as a swipe or a
    // scrim tap, so hide the sheet first and only then tear down the composition.
    val dismissSheet: () -> Unit = {
        sheetScope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }
    var choosingPlaylist by remember { mutableStateOf(false) }
    // The sleep timer's and the crossfade's choices; one open at a time, with the playlists.
    var choosingSleep by remember { mutableStateOf(false) }
    var choosingCrossfade by remember { mutableStateOf(false) }
    // Where the music is heard: the phone, a Bluetooth speaker, a TV.
    var choosingOutput by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistNameInput by remember { mutableStateOf("") }
    val shareContext = LocalContext.current
    val social = remember { Social.get(shareContext) }
    val session by social.session.collectAsState()
    val friendsAll by social.friends.collectAsState()
    LaunchedEffect(demo, session?.userId) {
        if (!demo && session != null && friendsAll == null) social.reloadFriends()
    }
    val acceptedFriends = remember(friendsAll) {
        friendsAll.orEmpty().filter { it.relationKind == Relation.FRIEND }
    }
    val sharePayload = remember(track) { ChatSharePayload.fromTrack(track) }
    val canShareToFriend = !demo && session != null && acceptedFriends.isNotEmpty() && sharePayload != null
    var choosingShare by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // The track: where it is from over its name, as the player's chip says it.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TrackArtwork(artworkUrl = track.artworkUrl, size = 64.dp, useMorphing = false)
                Column(modifier = Modifier.weight(1f)) {
                    val actionCtx = LocalContext.current
                    val actionHaptic = LocalHapticFeedback.current
                    val spId = track.spotifyId
                    Kicker(
                        text = trackServiceName(track),
                        color = PanelColors.accent,
                        modifier = if (spId != null) {
                            Modifier.combinedClickable(
                                onClick = {
                                    actionHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val summary = com.example.myapplication.data.SpotifyAudio.resolvedVariantSummary(actionCtx, spId)
                                    android.widget.Toast.makeText(actionCtx, summary, android.widget.Toast.LENGTH_LONG).show()
                                },
                                onLongClick = {
                                    actionHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val summary = com.example.myapplication.data.SpotifyAudio.resolvedVariantSummary(actionCtx, spId)
                                    android.widget.Toast.makeText(actionCtx, summary, android.widget.Toast.LENGTH_LONG).show()
                                }
                            )
                        } else {
                            Modifier
                        }
                    )
                    Text(
                        text = track.title ?: tr("Без названия"),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artistLine(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetTile(
                    icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                    label = tr("В плейлист"),
                    selected = choosingPlaylist,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        choosingPlaylist = !choosingPlaylist
                        choosingShare = false
                        choosingSleep = false
                        choosingCrossfade = false
                        choosingOutput = false
                    },
                    modifier = Modifier.weight(1f)
                )
                SheetTile(
                    icon = Icons.Default.Share,
                    label = tr("Поделиться"),
                    selected = choosingShare && canShareToFriend,
                    onClick = {
                        if (canShareToFriend) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            choosingShare = !choosingShare
                            choosingPlaylist = false
                            choosingSleep = false
                            choosingCrossfade = false
                            choosingOutput = false
                        } else {
                            onShare()
                            dismissSheet()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                if (onRadio != null) {
                    SheetTile(
                        icon = Icons.Default.Radio,
                        label = tr("Радио"),
                        description = radioDescription,
                        onClick = {
                            onRadio()
                            dismissSheet()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (onTogether != null) {
                    SheetTile(
                        icon = Icons.Rounded.Groups,
                        label = tr("Вместе"),
                        description = tr("Слушать вместе с друзьями рядом"),
                        onClick = onTogether,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // How the music goes on: the sleep timer and the crossfade between tracks. For all of it,
            // not this track alone, but where the hand already is.
            if (onCrossfade != null) {
                val realTimer by com.example.myapplication.player.SleepTimer.state.collectAsState()
                var demoTimer by remember { mutableStateOf<com.example.myapplication.player.SleepTimer.State>(com.example.myapplication.player.SleepTimer.State.Off) }
                val timer = if (demo) demoTimer else realTimer
                val setTimer: (com.example.myapplication.player.SleepTimer.State) -> Unit = { state ->
                    if (demo) {
                        demoTimer = state
                    } else {
                        when (state) {
                            is com.example.myapplication.player.SleepTimer.State.At -> com.example.myapplication.player.SleepTimer.set(state.minutes)
                            com.example.myapplication.player.SleepTimer.State.EndOfTrack -> com.example.myapplication.player.SleepTimer.endOfTrack()
                            com.example.myapplication.player.SleepTimer.State.Off -> com.example.myapplication.player.SleepTimer.cancel()
                        }
                    }
                }
                var minutesLeft by remember { mutableStateOf(com.example.myapplication.player.SleepTimer.minutesLeft()) }
                LaunchedEffect(timer) {
                    while (timer is com.example.myapplication.player.SleepTimer.State.At) {
                        minutesLeft = if (demo) timer.minutes else com.example.myapplication.player.SleepTimer.minutesLeft()
                        delay(5_000)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetTile(
                        icon = Icons.Rounded.Bedtime,
                        label = when (timer) {
                            is com.example.myapplication.player.SleepTimer.State.At -> tr("Сон · %s мин", minutesLeft ?: 0)
                            com.example.myapplication.player.SleepTimer.State.EndOfTrack -> tr("Сон · трек")
                            com.example.myapplication.player.SleepTimer.State.Off -> tr("Таймер сна")
                        },
                        description = tr("Музыка плавно стихнет и остановится"),
                        selected = choosingSleep || timer != com.example.myapplication.player.SleepTimer.State.Off,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            choosingSleep = !choosingSleep
                            choosingShare = false
                            choosingCrossfade = false
                            choosingPlaylist = false
                            choosingOutput = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SheetTile(
                        icon = Icons.AutoMirrored.Rounded.CallMerge,
                        label = if (crossfadeSeconds > 0) tr("Кроссфейд · %s с", crossfadeSeconds) else tr("Кроссфейд"),
                        description = tr("Треки плавно перетекают друг в друга"),
                        selected = choosingCrossfade || crossfadeSeconds > 0,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            choosingCrossfade = !choosingCrossfade
                            choosingShare = false
                            choosingSleep = false
                            choosingPlaylist = false
                            choosingOutput = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (!demo) {
                        val castingTo by com.example.myapplication.player.AudioOutputs.castingTo.collectAsState()
                        val preferred by com.example.myapplication.player.AudioOutputs.preferredDeviceId.collectAsState()
                        val outputContext = LocalContext.current
                        val here = remember(preferred, castingTo, choosingOutput) {
                            com.example.myapplication.player.AudioOutputs.current(
                                com.example.myapplication.player.AudioOutputs.connected(outputContext, tr("Телефон"))
                            )
                        }
                        SheetTile(
                            icon = outputIcon(if (castingTo != null) com.example.myapplication.player.AudioOutputs.Kind.Cast else here?.kind),
                            label = castingTo ?: here?.name ?: tr("Звук"),
                            description = tr("Куда идёт звук: телефон, Bluetooth или телевизор"),
                            selected = choosingOutput,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                choosingOutput = !choosingOutput
                                choosingShare = false
                                choosingSleep = false
                                choosingCrossfade = false
                                choosingPlaylist = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                AnimatedVisibility(
                    visible = choosingSleep,
                    enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut()
                ) {
                    val at = timer as? com.example.myapplication.player.SleepTimer.State.At
                    SheetChoices(
                        caption = when (timer) {
                            is com.example.myapplication.player.SleepTimer.State.At -> tr("Остановится через %s мин — последние полминуты музыка стихает", minutesLeft ?: 0)
                            com.example.myapplication.player.SleepTimer.State.EndOfTrack -> tr("Остановится, когда закончится этот трек")
                            com.example.myapplication.player.SleepTimer.State.Off -> tr("Через сколько остановить музыку. Последние полминуты она плавно стихает")
                        },
                        choices = SLEEP_MINUTES.map { minutes ->
                            SheetChoice(tr("%s мин", minutes), selected = at?.minutes == minutes) {
                                setTimer(com.example.myapplication.player.SleepTimer.State.At(android.os.SystemClock.elapsedRealtime() + minutes * 60_000L, minutes))
                                dismissSheet()
                            }
                        } + SheetChoice(tr("Конец трека"), selected = timer == com.example.myapplication.player.SleepTimer.State.EndOfTrack) {
                            setTimer(com.example.myapplication.player.SleepTimer.State.EndOfTrack)
                            dismissSheet()
                        } + listOfNotNull(
                            SheetChoice(tr("Выключить"), selected = false) {
                                setTimer(com.example.myapplication.player.SleepTimer.State.Off)
                                choosingSleep = false
                            }.takeIf { timer != com.example.myapplication.player.SleepTimer.State.Off }
                        )
                    )
                }
                AnimatedVisibility(
                    visible = choosingOutput,
                    enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut()
                ) {
                    OutputChoices(onPicked = dismissSheet)
                }
                AnimatedVisibility(
                    visible = choosingCrossfade,
                    enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut()
                ) {
                    SheetChoices(
                        caption = if (crossfadeSeconds > 0) {
                            tr("Конец трека стихает, а следующий уже начинается — %s с одновременно", crossfadeSeconds)
                        } else {
                            tr("Конец трека стихает, а следующий уже начинается. Для всех треков")
                        },
                        choices = CROSSFADE_SECONDS.map { seconds ->
                            SheetChoice(if (seconds == 0) tr("Выкл") else tr("%s с", seconds), selected = crossfadeSeconds == seconds) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCrossfade(seconds)
                            }
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = choosingPlaylist,
                enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(PanelColors.container)
                ) {
                    item(key = "new-playlist") {
                        SheetRow(
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(PanelColors.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = PanelColors.onAccent)
                                }
                            },
                            title = tr("Новый плейлист"),
                            subtitle = tr("С этим треком в нём"),
                            onClick = { showCreatePlaylistDialog = true }
                        )
                    }
                    itemsIndexed(playlists, key = { _, playlist -> "playlist-${playlist.id}" }) { _, playlist ->
                        val countText = plural(playlist.tracks.size, tr("трек"), tr("трека"), tr("треков"))
                        SheetDivider()
                        SheetRow(
                            leading = {
                                if (!playlist.artworkUrl.isNullOrBlank()) {
                                    FolderArtwork(playlist.artworkUrl, size = 44.dp)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(PanelColors.content.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (playlist.isLikedAlbum) Icons.Rounded.Album else Icons.AutoMirrored.Filled.QueueMusic,
                                            contentDescription = null,
                                            tint = PanelColors.accent,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            },
                            title = playlist.name,
                            subtitle = if (playlist.isLikedAlbum) "${tr("Альбом")} · $countText" else countText,
                            onClick = {
                                onAddToPlaylist(playlist)
                                dismissSheet()
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = choosingShare && canShareToFriend,
                enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut()
            ) {
                sharePayload?.let { payload ->
                    ShareToFriendPanel(
                        payload = payload,
                        friends = acceptedFriends,
                        social = social,
                        onSent = dismissSheet,
                        onExternalShare = {
                            onShare()
                            dismissSheet()
                        }
                    )
                }
            }

            // What concerns the file on the phone, apart from what is done with the track.
            if (onRedownload != null || onDeleteDownload != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(PanelColors.container)
                ) {
                    if (onRedownload != null) {
                        SheetRow(
                            leading = { SheetRowIcon(Icons.Default.Refresh) },
                            title = tr("Перескачать"),
                            subtitle = tr("Скачать файл заново на устройство"),
                            onClick = {
                                onRedownload()
                                dismissSheet()
                            }
                        )
                    }
                    if (onRedownload != null && onDeleteDownload != null) SheetDivider()
                    if (onDeleteDownload != null) {
                        SheetRow(
                            leading = { SheetRowIcon(Icons.Default.Delete, tint = colors.error) },
                            title = tr("Удалить с устройства"),
                            subtitle = tr("Файл удалится с телефона, в любимых трек останется"),
                            titleColor = colors.error,
                            onClick = {
                                onDeleteDownload()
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
                            if (playlistNameInput.isNotBlank()) {
                                onCreatePlaylist(playlistNameInput)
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

/**
 * One of the sheet's three actions: the accent glyph over its name on a panel-tone tile — the
 * launcher's themed-icon look. A tile that opens something (the playlists) is lit while it is
 * open, and rounds out, as the app's toggles do.
 */
@Composable
private fun SheetTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    description: String? = null
) {
    val container by animateColorAsState(
        if (selected) PanelColors.accent else PanelColors.container,
        tween(250),
        label = "sheetTileContainer"
    )
    val content by animateColorAsState(
        if (selected) PanelColors.onAccent else PanelColors.accent,
        tween(250),
        label = "sheetTileContent"
    )
    val corner by animateDpAsState(
        if (selected) 32.dp else 22.dp,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "sheetTileCorner"
    )
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(88.dp)
            .semantics { if (description != null) contentDescription = "$label. $description" },
        shape = RoundedCornerShape(corner),
        color = container,
        contentColor = content
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) PanelColors.onAccent else PanelColors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val SLEEP_MINUTES = listOf(15, 30, 45, 60, 90)
private val CROSSFADE_SECONDS = listOf(0, 3, 5, 8, 12)

private class SheetChoice(val label: String, val selected: Boolean, val onClick: () -> Unit)

/** A line of what it does over pills to choose from, on a panel of the sheet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetChoices(caption: String, choices: List<SheetChoice>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(PanelColors.container)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(caption, style = MaterialTheme.typography.bodySmall, color = PanelColors.content.copy(alpha = 0.75f))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.forEach { choice ->
                Surface(
                    onClick = choice.onClick,
                    shape = CircleShape,
                    color = if (choice.selected) PanelColors.accent else PanelColors.content.copy(alpha = 0.1f),
                    contentColor = if (choice.selected) PanelColors.onAccent else PanelColors.content
                ) {
                    Text(
                        choice.label,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

/** A row of the sheet's panels: a picture or icon, a name and a line under it. */
@Composable
private fun SheetRow(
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
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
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
private fun SheetRowIcon(icon: ImageVector, tint: Color = PanelColors.accent) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(PanelColors.content.copy(alpha = 0.1f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** The glyph of where the sound goes. */
private fun outputIcon(kind: com.example.myapplication.player.AudioOutputs.Kind?): ImageVector = when (kind) {
    com.example.myapplication.player.AudioOutputs.Kind.Bluetooth -> Icons.Rounded.Bluetooth
    com.example.myapplication.player.AudioOutputs.Kind.Wired -> Icons.Rounded.Headphones
    com.example.myapplication.player.AudioOutputs.Kind.Usb -> Icons.Rounded.Usb
    com.example.myapplication.player.AudioOutputs.Kind.HearingAid -> Icons.Rounded.Hearing
    com.example.myapplication.player.AudioOutputs.Kind.Cast -> Icons.Rounded.Cast
    else -> Icons.Rounded.PhoneAndroid
}

/**
 * Where the music is heard, picked in the track's menu: as Android has it, the phone itself, each
 * device connected now, the speakers paired before (connected through the phone's own switcher —
 * Android lets no app do it), and the TVs and speakers with Google Cast on this Wi-Fi, found while
 * it is open.
 */
@Composable
private fun OutputChoices(onPicked: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val outputs = com.example.myapplication.player.AudioOutputs
    val phoneName = tr("Этот телефон")
    var connected by remember { mutableStateOf(outputs.connected(context, phoneName)) }
    var canListPaired by remember { mutableStateOf(outputs.canListPaired(context)) }
    val paired = remember(connected, canListPaired) { outputs.paired(context, connected.map { it.key }.toSet()) }
    val preferred by outputs.preferredDeviceId.collectAsState()
    val castingTo by outputs.castingTo.collectAsState()
    val current = remember(connected, preferred) { outputs.current(connected) }
    val askPaired = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { canListPaired = outputs.canListPaired(context) }

    // Devices coming and going while it is open.
    DisposableEffect(Unit) {
        val audio = context.getSystemService(android.media.AudioManager::class.java)
        val callback = object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out android.media.AudioDeviceInfo>?) {
                connected = outputs.connected(context, phoneName)
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out android.media.AudioDeviceInfo>?) {
                connected = outputs.connected(context, phoneName)
            }
        }
        audio?.registerAudioDeviceCallback(callback, android.os.Handler(android.os.Looper.getMainLooper()))
        onDispose { audio?.unregisterAudioDeviceCallback(callback) }
    }

    // Cast devices on the network, looked for while this is open.
    val router = remember { runCatching { androidx.mediarouter.media.MediaRouter.getInstance(context) }.getOrNull() }
    val selector = remember {
        androidx.mediarouter.media.MediaRouteSelector.Builder()
            .addControlCategory(
                com.google.android.gms.cast.CastMediaControlIntent.categoryForCast(
                    com.google.android.gms.cast.CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID
                )
            )
            .build()
    }
    var castRoutes by remember { mutableStateOf(emptyList<androidx.mediarouter.media.MediaRouter.RouteInfo>()) }
    DisposableEffect(router) {
        if (router == null) return@DisposableEffect onDispose { }
        // The Cast framework starts a session when a route is picked, once it is set up.
        runCatching {
            com.google.android.gms.cast.framework.CastContext.getSharedInstance(context, androidx.core.content.ContextCompat.getMainExecutor(context))
        }
        fun refresh() {
            castRoutes = router.routes.filter { !it.isDefault && !it.isBluetooth && it.isEnabled && it.matchesSelector(selector) }
        }
        val callback = object : androidx.mediarouter.media.MediaRouter.Callback() {
            override fun onRouteAdded(router: androidx.mediarouter.media.MediaRouter, route: androidx.mediarouter.media.MediaRouter.RouteInfo) = refresh()
            override fun onRouteRemoved(router: androidx.mediarouter.media.MediaRouter, route: androidx.mediarouter.media.MediaRouter.RouteInfo) = refresh()
            override fun onRouteChanged(router: androidx.mediarouter.media.MediaRouter, route: androidx.mediarouter.media.MediaRouter.RouteInfo) = refresh()
        }
        router.addCallback(selector, callback, androidx.mediarouter.media.MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
        refresh()
        onDispose { router.removeCallback(callback) }
    }
    val stopCasting: () -> Unit = {
        runCatching {
            com.google.android.gms.cast.framework.CastContext.getSharedInstance()?.sessionManager?.endCurrentSession(true)
        }
    }
    val selectedMark: @Composable () -> Unit = {
        Icon(Icons.Rounded.CheckCircle, contentDescription = tr("Выбрано"), tint = PanelColors.accent, modifier = Modifier.size(22.dp))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 380.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(PanelColors.container)
            .verticalScroll(rememberScrollState())
    ) {
        SheetRow(
            leading = { SheetRowIcon(Icons.Rounded.SettingsSuggest) },
            title = tr("Как в системе"),
            subtitle = tr("Последние подключённые наушники или колонка, без них — телефон"),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (castingTo != null) stopCasting()
                outputs.preferredDeviceId.value = null
                onPicked()
            },
            trailing = if (preferred == null && castingTo == null) selectedMark else null
        )
        connected.forEach { output ->
            SheetDivider()
            val chosen = castingTo == null && preferred != null && output.deviceId == preferred
            SheetRow(
                leading = { SheetRowIcon(outputIcon(output.kind)) },
                title = output.name,
                subtitle = when {
                    castingTo == null && current?.key == output.key -> tr("Сейчас звук здесь")
                    output.kind == com.example.myapplication.player.AudioOutputs.Kind.Phone -> tr("Только динамик телефона, даже с наушниками")
                    output.kind == com.example.myapplication.player.AudioOutputs.Kind.Bluetooth -> tr("Bluetooth · подключено")
                    output.kind == com.example.myapplication.player.AudioOutputs.Kind.Wired -> tr("Наушники по проводу")
                    output.kind == com.example.myapplication.player.AudioOutputs.Kind.Usb -> "USB"
                    else -> tr("Слуховой аппарат")
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (castingTo != null) stopCasting()
                    outputs.preferredDeviceId.value = output.deviceId
                    onPicked()
                },
                trailing = if (chosen) selectedMark else null
            )
        }
        if (!canListPaired) {
            SheetDivider()
            SheetRow(
                leading = { SheetRowIcon(Icons.Rounded.BluetoothSearching) },
                title = tr("Показать колонки Bluetooth"),
                subtitle = tr("Сопряжённые с телефоном: нужно разрешение на устройства рядом"),
                onClick = { askPaired.launch(android.Manifest.permission.BLUETOOTH_CONNECT) }
            )
        }
        paired.forEach { output ->
            SheetDivider()
            SheetRow(
                leading = { SheetRowIcon(Icons.Rounded.BluetoothDisabled, tint = PanelColors.content.copy(alpha = 0.6f)) },
                title = output.name,
                subtitle = tr("Не подключено · подключить в системном меню"),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    outputs.openSystemSwitcher(context)
                    onPicked()
                }
            )
        }
        castRoutes.forEach { route ->
            SheetDivider()
            val playing = route.isSelected || castingTo == route.name
            SheetRow(
                leading = { SheetRowIcon(if (route.deviceType == androidx.mediarouter.media.MediaRouter.RouteInfo.DEVICE_TYPE_TV) Icons.Rounded.Tv else Icons.Rounded.Cast) },
                title = route.name,
                subtitle = if (playing) tr("Играет здесь · нажмите, чтобы вернуть на телефон") else tr("Google Cast · в этой сети Wi-Fi"),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (playing) stopCasting() else router?.selectRoute(route)
                    onPicked()
                },
                trailing = if (playing) selectedMark else null
            )
        }
        if (castRoutes.isEmpty() && castingTo == null) {
            SheetDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SheetRowIcon(Icons.Rounded.Cast, tint = PanelColors.content.copy(alpha = 0.6f))
                Text(
                    tr("Телевизоры и колонки с Google Cast появятся здесь, если они в той же сети Wi-Fi"),
                    style = MaterialTheme.typography.bodySmall,
                    color = PanelColors.content.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun SheetDivider() {
    Box(
        modifier = Modifier
            .padding(start = 72.dp, end = 14.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(PanelColors.content.copy(alpha = 0.08f))
    )
}

/**
 * The captcha SoundCloud's bot protection (DataDome) answers a like with from a network it
 * distrusts. The page is DataDome's own: once solved it calls `window.android.onCaptchaSuccess`
 * with the cookie that lets further requests through — the hook DataDome's Android SDK uses.
 */
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun AntiBotCaptchaDialog(
    captchaUrl: String,
    onSolved: (cookie: String) -> Unit,
    onDismiss: () -> Unit
) {
    var isWebViewLoading by remember { mutableStateOf(true) }
    val currentOnSolved by rememberUpdatedState(onSolved)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close"
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr("Проверка SoundCloud"),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Text(
                    text = tr("SoundCloud не принимает лайки с этого адреса, пока не пройдена проверка. " +
                        "После неё лайк отправится сам."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                // The user agent is left alone: DataDome binds the solved
                                // captcha to this browser, and the likes that follow go out from
                                // another WebView of the same app, which must look identical.
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                }
                                var delivered = false
                                addJavascriptInterface(
                                    object {
                                        @JavascriptInterface
                                        fun onCaptchaSuccess(cookie: String) {
                                            // Called on a WebView thread.
                                            post {
                                                if (!delivered && cookie.isNotBlank()) {
                                                    delivered = true
                                                    currentOnSolved(cookie)
                                                }
                                            }
                                        }
                                    },
                                    "android"
                                )
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        isWebViewLoading = false
                                    }
                                }
                                loadUrl(captchaUrl)
                            }
                        },
                        onRelease = { it.destroy() },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (isWebViewLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            AppLoadingIndicator()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Signing in to YouTube Music on its own site, as Metrolist does it: Google's sign-in page, then
 * music.youtube.com. Once there with a session, its cookies and the page's visitor id and account
 * index are what [com.example.myapplication.data.YouTubeMusicClient] signs requests with. The
 * WebView keeps its own user agent: Google refuses sign-ins from browsers pretending to be others.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YtMusicLoginDialog(
    onCaptured: (YtAuth) -> Unit,
    onDismiss: () -> Unit
) {
    var isWebViewLoading by remember { mutableStateOf(true) }
    val currentOnCaptured by rememberUpdatedState(onCaptured)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = tr("Вход в YouTube Music"), style = MaterialTheme.typography.titleLarge)
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                val cookies = CookieManager.getInstance()
                                cookies.setAcceptCookie(true)
                                cookies.setAcceptThirdPartyCookies(this, true)
                                var delivered = false
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        isWebViewLoading = false
                                        val page = view ?: return
                                        if (delivered || android.net.Uri.parse(url.orEmpty()).host != "music.youtube.com") return
                                        val cookie = cookies.getCookie("https://music.youtube.com").orEmpty()
                                        if ("SAPISID=" !in cookie) return
                                        page.evaluateJavascript(
                                            "(function(){var c=window.yt&&window.yt.config_;" +
                                                "return JSON.stringify({v:c?c.VISITOR_DATA:null,u:c?String(c.SESSION_INDEX||0):'0'});})()"
                                        ) { result ->
                                            if (delivered) return@evaluateJavascript
                                            delivered = true
                                            cookies.flush()
                                            // The value comes back JSON-encoded: a string holding the object.
                                            val config = runCatching {
                                                com.google.gson.JsonParser.parseString(
                                                    com.google.gson.JsonParser.parseString(result).asString
                                                ).asJsonObject
                                            }.getOrNull()
                                            currentOnCaptured(
                                                YtAuth(
                                                    cookie = cookie,
                                                    visitorData = config?.get("v")?.takeUnless { it.isJsonNull }?.asString,
                                                    authUser = config?.get("u")?.takeUnless { it.isJsonNull }?.asString
                                                        ?.filter(Char::isDigit)?.ifBlank { null } ?: "0"
                                                )
                                            )
                                        }
                                    }
                                }
                                loadUrl("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com")
                            }
                        },
                        onRelease = { it.destroy() },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (isWebViewLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            AppLoadingIndicator()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun YandexLoginDialog(
    loginUrl: String,
    onTokenCaptured: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var isWebViewLoading by remember { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close"
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr("Вход в Яндекс Музыку"),
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                // WebView Container
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                        super.onPageStarted(view, url, favicon)
                                        isWebViewLoading = true
                                        url?.let { checkUrl(it) }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        isWebViewLoading = false
                                        url?.let { checkUrl(it) }
                                    }

                                    private fun checkUrl(url: String) {
                                        if (url.contains("access_token=")) {
                                            val token = url.substringAfter("access_token=").substringBefore("&")
                                            if (token.isNotEmpty()) {
                                                onTokenCaptured(token)
                                            }
                                        }
                                    }
                                }
                                loadUrl(loginUrl)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (isWebViewLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            AppLoadingIndicator()
                        }
                    }
                }
            }
        }
    }
}



private fun effectivePlaybackDurationMs(
    trackDurationMs: Long,
    playerDurationMs: Long,
    isCasting: Boolean
): Long = when {
    isCasting && trackDurationMs >= 30_000L && playerDurationMs in 1L..25_000L -> trackDurationMs
    playerDurationMs > 0L -> playerDurationMs
    else -> trackDurationMs
}
