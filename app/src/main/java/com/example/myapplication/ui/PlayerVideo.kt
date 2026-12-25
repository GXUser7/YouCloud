package com.example.myapplication.ui

import android.os.SystemClock
import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.myapplication.data.GlowStyle
import com.example.myapplication.data.TrackVideo
import com.example.myapplication.data.VideoCache
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "PlayerVideo"

// A music video follows the track: drift is made up by running a little fast or slow, in
// proportion to it; only a large one is seeked away, which stalls the picture for a moment.
// Lips out of step with words show from about 50 ms.
private const val IN_STEP_MS = 30L
private const val SPEED_PER_MS = 1f / 800f
private const val MAX_SPEED_CHANGE = 0.25f
private const val SEEK_DRIFT_MS = 1_000L
private const val SEEK_COOLDOWN_MS = 2_000L
private const val SEEK_LEAD_MS = 200L
private const val FIRST_SEEK_LEAD_MS = 500L
private const val CAUGHT_UP_MS = 150L
private const val MAX_SEEK_LEAD_MS = 6_000L
private const val MAX_HOLD_MS = 4_000L
private const val SYNC_INTERVAL_MS = 100L

/**
 * The player's own frame, in which the pictures glow is drawn from, the glow and the glass are all
 * placed. It moves as a whole when the player is pulled down: measured on the screen instead, the
 * picture's place changed on every frame of the pull, and every step of the glow was blurred again
 * each time — the pull crawled on a phone of a few years ago — and drawn off to one side at that.
 */
@Stable
class GlowSpace {
    internal var coordinates: LayoutCoordinates? = null
}

val LocalGlowSpace = androidx.compose.runtime.staticCompositionLocalOf<GlowSpace?> { null }

/** The player's frame: what [LocalGlowSpace] places glow in. */
fun Modifier.glowSpace(space: GlowSpace): Modifier = onPlaced { space.coordinates = it }

/** Where this is in [space], or on the screen where there is none; null if detached. */
private fun LayoutCoordinates.positionIn(space: GlowSpace?): Offset? {
    if (!isAttached) return null
    val frame = space?.coordinates?.takeIf { it.isAttached } ?: return runCatching { positionInRoot() }.getOrNull()
    return runCatching { frame.localPositionOf(this, Offset.Zero) }
        .getOrElse { runCatching { positionInRoot() }.getOrNull() }
}

private fun GlowSource.activeFrameLayer(): GraphicsLayer? =
    frameLayer?.takeIf { !it.isReleased }

internal fun safeVideoIntSize(width: Int, height: Int, pixelWidthHeightRatio: Float): IntSize? {
    if (width <= 0 || height <= 0) return null
    val ratio = if (pixelWidthHeightRatio.isFinite() && pixelWidthHeightRatio > 0f) pixelWidthHeightRatio else 1f
    val scaledWidth = (width * ratio).roundToInt()
    if (scaledWidth <= 0) return null
    return IntSize(scaledWidth, height)
}

/**
 * A picture the player's glow and glass are drawn from: its layer as last drawn, and where in the
 * player (see [GlowSpace]) it was drawn. A music video, or the cover.
 */
interface GlowSource {
    val frameLayer: GraphicsLayer?
    val frameOrigin: Offset?
    /**
     * The picture's size, as state: the glow is scaled about the picture's middle, and read off the
     * layer instead it could be read before the picture was first drawn — nought, the glow scaled
     * about its corner — and, nothing else changing, kept so, off to the right and below.
     */
    val frameSize: IntSize?
}

/** The cover as a [GlowSource]: its picture, recorded where [glowSource] draws it. */
@Stable
class CoverGlow internal constructor(override val frameLayer: GraphicsLayer) : GlowSource {
    override var frameOrigin: Offset? by mutableStateOf(null)
        internal set
    override var frameSize: IntSize? by mutableStateOf(null)
        internal set
}

@Composable
fun rememberCoverGlow(): CoverGlow {
    val layer = rememberGraphicsLayer()
    return remember(layer) { CoverGlow(layer) }
}

/** Records what this box draws as [glow]'s picture, for the glow and the glass around it. */
fun Modifier.glowSource(glow: CoverGlow, space: GlowSpace?): Modifier = this
    .onGloballyPositioned {
        glow.frameOrigin = it.positionIn(space)
        glow.frameSize = it.size
    }
    .drawWithContent {
        if (glow.frameLayer.isReleased) {
            drawContent()
        } else {
            glow.frameLayer.record { this@drawWithContent.drawContent() }
            drawLayer(glow.frameLayer)
        }
    }

/** A muted player for [video], and what the screen needs to know about its picture. */
@Stable
class PlayerVideoState internal constructor(video: TrackVideo, internal val player: ExoPlayer) : GlowSource {
    /**
     * The video as last known: the same stream, first while it is being lined up with the track,
     * then with its map. Swapped in place, so the player keeps what it has buffered.
     */
    var video by mutableStateOf(video)
        internal set

    /** The picture's size, once the decoder knows it. */
    var size by mutableStateOf(IntSize.Zero)
        internal set

    // A frame is up, and the video hasn't run out or failed.
    internal var rendering by mutableStateOf(false)

    // Caught up with the track at least once. Until then the cover stays: a music video that is
    // still catching up (loading, seeking, held) is better not seen.
    internal var caughtUp by mutableStateOf(video.loop)

    /** On screen: rendering, lined up with the track, and caught up with it. */
    val showing: Boolean
        get() = rendering && video.ready && caughtUp

    internal var firstFrame = false

    // Frames by the time since the one before, as the file has them: under 50 ms, under 100,
    // under 150, longer. For the log.
    internal val frameGaps = java.util.concurrent.atomic.AtomicIntegerArray(4)
    internal var lastFrameUs = -1L

    // The picture as drawn, for the glass to draw again; and where on screen it is drawn.
    override var frameLayer: GraphicsLayer? = null
    override var frameOrigin: Offset? by mutableStateOf(null)
    override var frameSize: IntSize? by mutableStateOf(null)

    @Volatile
    internal var released: Boolean = false

    private var attachedView: java.lang.ref.WeakReference<TextureView>? = null

    internal fun attachTextureView(view: TextureView) {
        if (released) return
        attachedView = java.lang.ref.WeakReference(view)
        runCatching { player.setVideoTextureView(view) }
            .onFailure { Log.w(TAG, "Failed to attach TextureView", it) }
    }

    internal fun detachTextureView(view: TextureView) {
        if (released) return
        val current = attachedView?.get()
        if (current != null && current !== view) return
        attachedView = null
        // Pause before clearing the surface so hardware codecs stop queueing buffers before swap/teardown.
        runCatching {
            player.playWhenReady = false
            player.clearVideoTextureView(view)
        }.onFailure { Log.w(TAG, "Failed to detach TextureView", it) }
    }

    /**
     * Taller than wide: Yandex's videoshots. Played behind the whole player rather than in the
     * cover's place. Before the size is known, the video's own hint decides.
     */
    val isPortrait: Boolean
        get() = if (size == IntSize.Zero) video.vertical == true else size.height > size.width
}

/**
 * Plays [video] without sound, alongside the track: a music video keeps to the track's position
 * (through its segment map, when YouTube gave one), a loop just runs while the track plays. Stops
 * while the app is in the background.
 */
@OptIn(UnstableApi::class)
@Composable
fun rememberPlayerVideoState(video: TrackVideo?, isPlaying: Boolean, trackPosition: () -> Long): PlayerVideoState? {
    if (video == null) return null
    val context = LocalContext.current
    val state = remember(video.url) {
        // A downloaded track's video is a file of its own, read as it is.
        val dataSource = if (video.url.startsWith("file:")) {
            androidx.media3.datasource.DefaultDataSource.Factory(context)
        } else if ("m3u8" in video.url || "hls_playlist" in video.url) {
            // A live stream's picture: its playlist changes under the same address as it airs, and
            // kept in the cache it would be read stale; its pieces are only seen once.
            com.example.myapplication.data.StreamCache.slowNetworkHttp(video.userAgent)
        } else {
            VideoCache.dataSourceFactory(context, video.userAgent)
        }
        val player = ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            // Off again after a second rather than the default two and a half: it is a picture,
            // and the sync loop makes up for a stall.
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(15_000, 30_000, 1_000, 2_000)
                    .build()
            )
            .build()
        player.volume = 0f
        // A clip may carry its own sound; the track is what's heard.
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .build()
        player.repeatMode = if (video.loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        // A live stream's picture is an HLS playlist, which its address doesn't always say.
        player.setMediaItem(
            MediaItem.Builder()
                .setUri(video.url)
                .apply { if ("m3u8" in video.url || "hls_playlist" in video.url) setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8) }
                .build()
        )
        if (!video.loop) player.seekTo(video.videoPositionFor(trackPosition()).coerceAtLeast(0L))
        player.prepare()
        PlayerVideoState(video, player)
    }
    state.video = video

    state.frameLayer = rememberGraphicsLayer()

    DisposableEffect(state) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                safeVideoIntSize(videoSize.width, videoSize.height, videoSize.pixelWidthHeightRatio)?.let {
                    state.size = it
                }
            }

            override fun onRenderedFirstFrame() {
                if (state.released) return
                state.firstFrame = true
                state.rendering = true
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (state.released) return
                state.rendering = playbackState != Player.STATE_ENDED && state.firstFrame
            }

            override fun onPlayerError(error: PlaybackException) {
                if (state.released) return
                Log.w(TAG, "${state.video.url}: ${error.errorCodeName}", error)
                state.rendering = false
                // A phone that said it decodes VP9 and doesn't: the video is looked up again in
                // H.264, and every one after it. Left so, it never showed a music video at all.
                val decoding = error.errorCode in PlaybackException.ERROR_CODE_DECODER_INIT_FAILED..PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
                val vp9 = state.video.codec?.startsWith("vp") == true ||
                    state.player.videoFormat?.sampleMimeType == androidx.media3.common.MimeTypes.VIDEO_VP9
                if (decoding && vp9) com.example.myapplication.data.VideoDecoders.vp9Failed(context)
            }
        }
        state.player.addListener(listener)
        val frames = androidx.media3.exoplayer.video.VideoFrameMetadataListener { presentationTimeUs, _, _, _ ->
            val last = state.lastFrameUs
            state.lastFrameUs = presentationTimeUs
            val gap = presentationTimeUs - last
            if (last >= 0 && gap > 0 && gap < 1_000_000) {
                state.frameGaps.incrementAndGet(min(3, (gap / 50_000).toInt()))
            }
        }
        state.player.setVideoFrameMetadataListener(frames)
        onDispose {
            state.released = true
            state.rendering = false
            state.frameLayer = null
            runCatching {
                state.player.playWhenReady = false
                state.player.clearVideoFrameMetadataListener(frames)
                state.player.removeListener(listener)
                state.player.release()
            }.onFailure { Log.w(TAG, "Failed to release video player cleanly", it) }
        }
    }

    var foreground by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> foreground = true
                Lifecycle.Event.ON_STOP -> foreground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val playing by rememberUpdatedState(isPlaying && foreground)
    val position by rememberUpdatedState(trackPosition)

    LaunchedEffect(state) {
        val player = state.player
        var lastLogAt = 0L
        var speed = 1f
        // The first load isn't measured: it opens the connection too, and seeks come quicker.
        var lastSeekAt = 0L
        var seekPending = false
        var lead = FIRST_SEEK_LEAD_MS
        var measuredLoads = 0
        // Ahead of the track, the picture waits for it rather than going back and loading again.
        var holdUntil = 0L
        while (isActive && !state.released) {
            val now = SystemClock.elapsedRealtime()
            player.playWhenReady = playing && now >= holdUntil
            if (!state.video.loop) {
                val loading = player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_IDLE
                if (seekPending && !loading) {
                    // A stream that loads slowly is sent further ahead, so it arrives where the
                    // track is by then rather than where it was. Averaged, so that one slow load
                    // doesn't send the next one far past the track.
                    val took = (now - lastSeekAt).coerceIn(SEEK_LEAD_MS, MAX_SEEK_LEAD_MS)
                    lead = if (measuredLoads++ == 0) took else (lead + took) / 2
                    seekPending = false
                }
                val target = state.video.videoPositionFor(position()).coerceAtLeast(0L)
                val drift = target - player.currentPosition.coerceAtLeast(0L)
                if (!state.caughtUp && !loading && now >= holdUntil && abs(drift) < CAUGHT_UP_MS) state.caughtUp = true
                val wanted = when {
                    // Still loading where it was last sent. Seeking again would only start the
                    // load over, and a slow stream would never play, stuck on one frame.
                    loading || now < holdUntil -> 1f
                    playing && -drift in SEEK_DRIFT_MS..MAX_HOLD_MS -> {
                        Log.d(TAG, "drift $drift ms: holding the picture")
                        holdUntil = now - drift
                        player.playWhenReady = false
                        1f
                    }
                    abs(drift) > SEEK_DRIFT_MS && now - lastSeekAt > SEEK_COOLDOWN_MS -> {
                        val ahead = if (playing) lead else 0L
                        Log.d(TAG, "drift $drift ms: seeking $ahead ms ahead")
                        player.seekTo((target + ahead).coerceAtLeast(0L))
                        lastSeekAt = now
                        seekPending = true
                        1f
                    }
                    playing && abs(drift) > IN_STEP_MS ->
                        1f + (drift * SPEED_PER_MS).coerceIn(-MAX_SPEED_CHANGE, MAX_SPEED_CHANGE)
                    else -> 1f
                }
                if (wanted != speed) {
                    speed = wanted
                    player.setPlaybackSpeed(wanted)
                }
                if (now - lastLogAt > 10_000L && playing) {
                    lastLogAt = now
                    val gaps = (0 until 4).map { state.frameGaps.getAndSet(it, 0) }
                    Log.d(TAG, "drift ${drift} ms, speed $speed; ${frameCounts(player)}; frame gaps <50/<100/<150/more ms: $gaps")
                }
            }
            delay(SYNC_INTERVAL_MS)
        }
    }
    return state
}

// How many of the video's frames were shown, and how many the player threw away as late.
@OptIn(UnstableApi::class)
private fun frameCounts(player: ExoPlayer): String {
    val counters = player.videoDecoderCounters ?: return "no decoder"
    counters.ensureUpdated()
    val format = player.videoFormat
    return "rendered ${counters.renderedOutputBufferCount}, dropped ${counters.droppedBufferCount} " +
        "(${counters.maxConsecutiveDroppedBufferCount} in a row), skipped ${counters.skippedOutputBufferCount}; " +
        "${format?.width}x${format?.height} ${format?.frameRate} fps ${format?.codecs}"
}

/**
 * The video's picture, cropped to fill [modifier]'s bounds as a cover is — or, with [fit], whole
 * and centred, leaving the rest empty. It is drawn through the state's layer, which
 * [FrostedVideoGlass] draws a second time, blurred.
 */
@Composable
fun VideoSurface(state: PlayerVideoState, modifier: Modifier = Modifier, fit: Boolean = false) {
    val space = LocalGlowSpace.current
    BoxWithConstraints(
        modifier = modifier
            .clipToBounds()
            .onGloballyPositioned {
                state.frameOrigin = it.positionIn(space)
                state.frameSize = it.size
            }
            .drawWithContent {
                val layer = state.activeFrameLayer()
                if (layer == null) {
                    drawContent()
                } else {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val size = state.size
        val density = LocalDensity.current
        val viewModifier = if (size.width <= 0 || size.height <= 0 || !constraints.hasBoundedWidth || !constraints.hasBoundedHeight) {
            Modifier.fillMaxSize()
        } else {
            val widthScale = constraints.maxWidth.toFloat() / size.width
            val heightScale = constraints.maxHeight.toFloat() / size.height
            val scale = if (fit) min(widthScale, heightScale) else max(widthScale, heightScale)
            with(density) { Modifier.requiredSize((size.width * scale).toDp(), (size.height * scale).toDp()) }
        }
        // A view of its own per player: the factory runs once per view, so a player taking over
        // from another (a clip's loop giving way to the whole video) would find the view still
        // bound to the one before, and draw nowhere.
        key(state) {
            AndroidView(
                factory = { context -> TextureView(context).also(state::attachTextureView) },
                onRelease = state::detachTextureView,
                modifier = viewModifier
            )
        }
    }
}

/**
 * A music video in the cover's place, between [top] and [bottom], with its own light around it,
 * behind it and up under the status bar — YouTube's "ambient mode". By default ([fit] = true,
 * [zoomed] = false), widescreen 16:9 clips display whole and uncropped at full width with
 * [VIDEO_EDGE_FADE] top/bottom dissolve into the live backdrop glow; double-tapping toggles
 * [zoomed] to spring into a taller ~4:5 cinema fill frame.
 */
@Composable
fun AmbientVideo(
    state: PlayerVideoState,
    top: androidx.compose.ui.unit.Dp,
    bottom: androidx.compose.ui.unit.Dp,
    alpha: Float,
    modifier: Modifier = Modifier,
    // A [VideoBackdrop] lies behind and draws the glow, over the whole screen: here only the
    // video itself.
    overBackdrop: Boolean = false,
    // How much the video's top and bottom dissolve, 1 fully: they fade into its glow, and while
    // the glow is out (the video swiped aside) they are drawn whole, not fading into black.
    edgeFade: () -> Float = { 1f },
    // True: preserve full uncropped 16:9 frame; false: fill the available vertical bounds.
    fit: Boolean = true,
    // True: spring-zoom a 16:9 clip into a taller ~4:5 cinema fill frame.
    zoomed: Boolean = false
) {
    val density = LocalDensity.current
    val topPx = with(density) { top.toPx() }
    val bottomPx = with(density) { bottom.toPx() }
    val edgeFadePx = with(density) { VIDEO_EDGE_FADE.toPx() }
    BoxWithConstraints(modifier = modifier.graphicsLayer { this.alpha = alpha }) {
        val availableHeight = (maxHeight - top - bottom).coerceAtLeast(96.dp)
        val naturalAspect = if (state.size.width > 0 && state.size.height > 0) {
            (state.size.width.toFloat() / state.size.height.toFloat()).coerceIn(1.25f, 2.4f)
        } else {
            16f / 9f
        }
        val uncroppedHeight = (maxWidth / naturalAspect).coerceAtMost(availableHeight)
        val fillHeight = minOf(availableHeight, maxWidth * 0.80f).coerceAtLeast(uncroppedHeight)
        val targetHeight = when {
            zoomed -> fillHeight
            fit -> uncroppedHeight
            else -> availableHeight
        }
        val frameHeight by animateDpAsState(
            targetValue = targetHeight,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "ambientVideoHeight"
        )
        val topPad = top + ((availableHeight - frameHeight) / 2).coerceAtLeast(0.dp)
        // Keep fit continuous throughout the zoom spring so no black letterbox bars flash while shrinking.
        val surfaceFit = fit && !zoomed && frameHeight <= uncroppedHeight + 1.dp

        // Darkness to glow in: the cover goes out as the video comes in.
        if (!overBackdrop) Box(
            modifier = Modifier
                .matchParentSize()
                .ambientGlow(BackdropSpread) { size ->
                    val layer = state.activeFrameLayer() ?: return@ambientGlow false
                    show(layer, Offset(0f, topPx), Rect(0f, topPx, size.width, size.height - bottomPx))
                }
        )
        VideoSurface(
            state = state,
            fit = surfaceFit,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = topPad)
                .fillMaxWidth()
                .height(frameHeight)
                // The video's edges dissolve into its glow instead of ending on a line. The
                // layer the glow is drawn from is recorded inside, whole.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fade = edgeFade().coerceIn(0f, 1f)
                    if (fade > 0f && size.height > 1f) {
                        val fadeSpan = min(edgeFadePx, size.height * 0.28f)
                        val stop = (fadeSpan / size.height).coerceIn(0.01f, 0.45f)
                        val edge = Color.Black.copy(alpha = 1f - fade)
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to edge,
                                stop to Color.Black,
                                1f - stop to Color.Black,
                                1f to edge
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
        )
    }
}

private val VIDEO_EDGE_FADE = 64.dp

/**
 * The whole player's background while a music video or the cover is up: its glow, carried out to
 * the edges of the screen, so that the panel stands on it as on frosted glass. Drawn from the
 * picture's own layer, it moves with every frame. As [style] has it: the picture's light spread
 * out as Ambilight spreads it, or steps of larger and softer copies of it, out past the bottom.
 */
@Composable
fun VideoBackdrop(
    state: GlowSource,
    alpha: Float,
    modifier: Modifier = Modifier,
    style: GlowStyle = GlowStyle.Ambilight,
    // While true the glow stays where the picture last was: swiped aside, the picture moves on
    // every frame with the finger, and the glow, going out meanwhile, was blurred all over again
    // on each of them — the swipe crawled on a phone of a few years ago.
    held: () -> Boolean = { false }
) {
    val hold = remember { GlowHold() }
    when (style) {
        GlowStyle.Ambilight -> Box(
            modifier = modifier
                .graphicsLayer {
                    this.alpha = alpha
                    // One opaque layer is all there is: fading it needs no screen-sized copy.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .ambientGlow(BackdropSpread) {
                    val layer = state.activeFrameLayer() ?: return@ambientGlow false
                    if (!hold.follow(state, held())) return@ambientGlow false
                    val origin = hold.origin ?: return@ambientGlow false
                    val frame = hold.size ?: return@ambientGlow false
                    show(layer, origin, Rect(origin, Size(frame.width.toFloat(), frame.height.toFloat())))
                }
        )
        GlowStyle.Copies -> Box(
            modifier = modifier.graphicsLayer {
                this.alpha = alpha
                // All the steps in one layer, made again only when the video's frame changes: the
                // panel over them moves on every frame (the progress, the visualiser), and laying
                // eight screens of glow on the screen again each time kept the GPU busy all through.
                compositingStrategy = CompositingStrategy.Offscreen
            }
        ) {
            Box(modifier = Modifier.matchParentSize().drawBehind { drawRect(Color.Black) })
            for (glow in BACKDROP_GLOWS) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .blurredDrawing(glow.blur, alpha = glow.opacity) {
                            val layer = state.activeFrameLayer() ?: return@blurredDrawing
                            if (!hold.follow(state, held())) return@blurredDrawing
                            val origin = hold.origin ?: return@blurredDrawing
                            val frame = hold.size ?: return@blurredDrawing
                            translate(origin.x, origin.y) {
                                scale(glow.scale, glow.scale, pivot = Offset(frame.width / 2f, frame.height / 2f)) {
                                    drawLayer(layer)
                                }
                            }
                        }
                )
            }
        }
    }
}

/** Where a [VideoBackdrop] last drew its glow from: plain fields, read and written while drawing. */
private class GlowHold {
    var origin: Offset? = null
    var size: IntSize? = null

    /**
     * Takes the picture's place from [state] — unless [held], when the place it last had is kept
     * and the state isn't read, so the picture moving draws nothing again. False while it has none.
     */
    fun follow(state: GlowSource, held: Boolean): Boolean {
        if (!held || origin == null || size == null) {
            origin = state.frameOrigin ?: return false
            size = state.frameSize ?: return false
        }
        return true
    }
}

// The steps around the video, and more beyond them, larger and softer each, out past the bottom
// of the screen. Widest first, so each nearer one lies over it.
// Lazy: the steps around the video are declared further down, and top-level values are made in
// the order they are written.
private val BACKDROP_GLOWS by lazy {
    listOf(
        Glow(scale = 4.8f, blur = 48.dp, opacity = 1f),
        Glow(scale = 3.3f, blur = 40.dp, opacity = 1f),
        Glow(scale = 2.4f, blur = 32.dp, opacity = 1f),
        Glow(scale = 1.75f, blur = 26.dp, opacity = 1f)
    ) + AMBIENT_GLOWS
}

/**
 * The phone turned sideways with a video playing: the video alone on the whole screen, whole and
 * centred, with the system bars out of the way. Where it doesn't reach the edges (a 20:9 screen
 * around a 16:9 video) its glow fills in, of the [glowStyle] the player's has.
 */
@Composable
fun FullScreenVideo(
    state: PlayerVideoState,
    blur: () -> Dp,
    glow: Boolean = true,
    glowStyle: GlowStyle = GlowStyle.Ambilight,
    // Over the picture, unblurred: the controls, as YouTube lays them over a video.
    controls: @Composable BoxScope.() -> Unit = {}
) {
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view) {
        val activity = generateSequence(view.context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<android.app.Activity>()
            .firstOrNull()
        val controller = activity?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
    }
    Box(modifier = Modifier.fillMaxSize()) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black) }
            .lightBlur(blur)
    ) {
        // Without its glow the sides stay black.
        if (glow && glowStyle == GlowStyle.Ambilight) Box(
            modifier = Modifier
                .matchParentSize()
                .ambientGlow(SidesSpread) { size ->
                    val layer = state.activeFrameLayer() ?: return@ambientGlow false
                    // The layer is the whole screen, with the picture whole in its middle.
                    val video = state.size.takeIf { it.width > 0 && it.height > 0 } ?: return@ambientGlow false
                    val fit = min(size.width / video.width, size.height / video.height)
                    val picture = Size(video.width * fit, video.height * fit)
                    val at = Offset((size.width - picture.width) / 2, (size.height - picture.height) / 2)
                    show(layer, Offset.Zero, Rect(at, picture))
                }
        )
        for (step in if (glow && glowStyle == GlowStyle.Copies) FULL_SCREEN_GLOWS else emptyList()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .blurredDrawing(step.blur, alpha = step.opacity) { size ->
                        val layer = state.activeFrameLayer() ?: return@blurredDrawing
                        // The layer is the whole screen with the picture in its middle.
                        scale(step.scale, step.scale, pivot = Offset(size.width / 2, size.height / 2)) {
                            drawLayer(layer)
                        }
                    }
            )
        }
        VideoSurface(state = state, modifier = Modifier.fillMaxSize(), fit = true)
    }
    controls()
    }
}

// Widest and softest first. Enough to fill the sides a 16:9 video leaves on a 20:9 screen. None
// nearer than 1.12: a copy hugging the picture reads as its edges blurred, not as its light.
private val FULL_SCREEN_GLOWS = listOf(
    Glow(scale = 1.6f, blur = 28.dp, opacity = 1f),
    Glow(scale = 1.3f, blur = 18.dp, opacity = 1f),
    Glow(scale = 1.12f, blur = 10.dp, opacity = 1f)
)

private class Glow(val scale: Float, val blur: androidx.compose.ui.unit.Dp, val opacity: Float)

/**
 * Fills the box with [draw] (given the box's size), blurred by [blur] — the blur made at a
 * fraction of the screen's resolution and stretched back over the box. A picture blurred that
 * much loses nothing by it, and it is what lets the glow keep up with the video: blurring every
 * step at full resolution, on every frame, took the GPU longer than a frame lasts, and the video
 * stuttered along at under 20 frames a second.
 */
private fun Modifier.blurredDrawing(
    blur: Dp,
    alpha: Float = 1f,
    tileMode: TileMode = TileMode.Decal,
    draw: DrawScope.(Size) -> Unit
): Modifier = this
    // Laid out small, and scaled up to the box's size as it is drawn.
    .layout { measurable, constraints ->
        if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight) {
            val placeable = measurable.measure(constraints)
            return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
        val shrink = shrinkFor(blur)
        val placeable = measurable.measure(
            Constraints.fixed(
                (constraints.maxWidth + shrink - 1) / shrink,
                (constraints.maxHeight + shrink - 1) / shrink
            )
        )
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
    }
    .graphicsLayer {
        val shrink = shrinkFor(blur).toFloat()
        scaleX = shrink
        scaleY = shrink
        transformOrigin = TransformOrigin(0f, 0f)
        val radius = blur.toPx() / shrink
        renderEffect = if (radius.isFinite() && radius > 0.05f) BlurEffect(radius, radius, tileMode) else null
        this.alpha = alpha
        clip = tileMode == TileMode.Clamp
    }
    .drawBehind {
        val shrink = shrinkFor(blur).toFloat()
        scale(1f / shrink, 1f / shrink, pivot = Offset.Zero) {
            draw(Size(size.width * shrink, size.height * shrink))
        }
    }

/**
 * `blur(radius())`, made at a fraction of the resolution once the radius is large, and blurred by as
 * much less there: a picture blurred by tens of pixels has nothing finer to lose. The radius is
 * read as it draws, so while it changes — the video pausing, the lyrics coming up — only the blur
 * is drawn again, not the player; and that at full resolution, on every frame of it, was what made
 * pausing a video stutter on a phone of a few years ago. [unbounded]: as `BlurredEdgeTreatment.
 * Unbounded`, spreading past the box; otherwise cut at its edges, as the default.
 */
internal fun Modifier.lightBlur(radius: () -> Dp, unbounded: Boolean = false): Modifier =
    this then LightBlurElement(radius, unbounded)

private data class LightBlurElement(val radius: () -> Dp, val unbounded: Boolean) :
    ModifierNodeElement<LightBlurNode>() {
    override fun create() = LightBlurNode(radius, unbounded)

    override fun update(node: LightBlurNode) {
        node.radius = radius
        node.unbounded = unbounded
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "lightBlur"
    }
}

private class LightBlurNode(var radius: () -> Dp, var unbounded: Boolean) :
    Modifier.Node(), DrawModifierNode {
    private var layer: GraphicsLayer? = null
    private var effectPx = -1f
    private var effectShrink = 0
    private var effectUnbounded = false

    override fun onAttach() {
        layer = requireGraphicsContext().createGraphicsLayer()
    }

    override fun onDetach() {
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
        effectPx = -1f
    }

    override fun ContentDrawScope.draw() {
        val px = radius().toPx()
        val layer = layer
        if (!px.isFinite() || px < 0.05f || layer == null || size.width <= 0f || size.height <= 0f) {
            if (unbounded) drawContent() else clipRect { this@draw.drawContent() }
            return
        }
        // Whole steps, so that the picture is made again at a new size only three times on the way
        // to a large blur rather than on every frame; at full size only for the faintest.
        val shrink = when {
            px < 1.5f -> 1
            px < 16f -> 2
            px < 32f -> 4
            else -> 8
        }
        if (px != effectPx || shrink != effectShrink || unbounded != effectUnbounded) {
            layer.renderEffect = BlurEffect(px / shrink, px / shrink, if (unbounded) TileMode.Decal else TileMode.Clamp)
            layer.clip = !unbounded
            effectPx = px
            effectShrink = shrink
            effectUnbounded = unbounded
        }
        val small = IntSize(
            kotlin.math.ceil(size.width / shrink).toInt().coerceAtLeast(1),
            kotlin.math.ceil(size.height / shrink).toInt().coerceAtLeast(1)
        )
        layer.record(small) {
            scale(1f / shrink, 1f / shrink, pivot = Offset.Zero) { this@draw.drawContent() }
        }
        scale(shrink.toFloat(), shrink.toFloat(), pivot = Offset.Zero) { drawLayer(layer) }
    }
}

/**
 * How many times smaller a blur of [blur] is made: as small as leaves it a few pixels still, so
 * that stretched back it stays smooth.
 */
private fun Density.shrinkFor(blur: Dp): Int =
    (blur.toPx() / MIN_SHRUNK_BLUR_PX).toInt().coerceIn(MIN_BLUR_SHRINK, MAX_BLUR_SHRINK)

private const val MIN_SHRUNK_BLUR_PX = 6f
private const val MAX_BLUR_SHRINK = 8
// Even the sharpest step at half the screen's resolution: blurred by eleven pixels there is nothing
// finer than two for the full one to keep, and the sharpest step (then 4 dp), blurred at full size
// on every frame of the video, was as much work as all the others. On a phone of a few years ago
// the player with a video went from stuttering on half its frames to smooth.
private const val MIN_BLUR_SHRINK = 2

// Widest and softest first, so each nearer one lies over it. Close steps in size, so that over
// the line each shows as a band of its own, softer the further out — at the video's own
// brightness, not dimmed.
private val AMBIENT_GLOWS = listOf(
    // Large enough to reach the top of the screen, so no black shows above the glow, yet only
    // moderately blurred: the top of the screen is where it shows alone.
    Glow(scale = 1.42f, blur = 22.dp, opacity = 1f),
    Glow(scale = 1.26f, blur = 15.dp, opacity = 1f),
    // The nearest: no closer. One at 1.05, blurred by 4 dp, lay almost on the picture itself and
    // showed as its edges blurred — round the cover, and through the video's fading top and bottom.
    Glow(scale = 1.14f, blur = 9.dp, opacity = 1f)
)

/**
 * Frosted glass: the part of the video behind this box, blurred, under a wash of [tint]. What a
 * panel stands on over a vertical video, in place of its solid colour.
 *
 * The video is drawn here a second time from the same layer, not copied: the glass moves with
 * every frame, and nothing is read back from the GPU.
 */
@Composable
fun BoxScope.FrostedVideoGlass(state: GlowSource, tint: Color) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val space = LocalGlowSpace.current
    Box(
        modifier = Modifier
            .matchParentSize()
            .onGloballyPositioned { it.positionIn(space)?.let { pos -> origin = pos } }
            .blurredDrawing(32.dp, tileMode = TileMode.Clamp) {
                val layer = state.activeFrameLayer() ?: return@blurredDrawing
                val at = state.frameOrigin ?: return@blurredDrawing
                translate(at.x - origin.x, at.y - origin.y) { drawLayer(layer) }
            }
    )
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawBehind { drawRect(tint) }
    )
}

@Stable
private class VideoBackdropOrigin {
    var value by mutableStateOf(Offset.Zero)
}

/**
 * Single-pass progressive frosted video backdrop for borderless portrait controls over a 9:16
 * vertical videoshot: blurs [state]'s frame once at 1/shrink resolution and applies a smooth
 * vertical top dissolve inside that tiny offscreen layer so floating transport caps and the
 * capsule dock share one live blurred layer with zero hard edge and zero redundant blur passes.
 */
@Composable
fun FrostedVideoBackdrop(
    state: GlowSource,
    modifier: Modifier = Modifier,
    blur: Dp = 28.dp,
    topFadeFraction: Float = 0.34f,
    alpha: () -> Float = { 1f }
) {
    val origin = remember { VideoBackdropOrigin() }
    val space = LocalGlowSpace.current
    Box(
        modifier = modifier
            .clipToBounds()
            .onGloballyPositioned { it.positionIn(space)?.let { pos -> origin.value = pos } }
            .drawWithCache {
                val blurPx = blur.toPx()
                val shrink = shrinkFor(blur)
                val small = IntSize(
                    kotlin.math.ceil(size.width / shrink).toInt().coerceAtLeast(1),
                    kotlin.math.ceil(size.height / shrink).toInt().coerceAtLeast(1)
                )
                val blurRadius = blurPx / shrink
                val blurred = obtainGraphicsLayer().apply {
                    renderEffect = if (blurRadius.isFinite() && blurRadius > 0.05f) {
                        BlurEffect(blurRadius, blurRadius, TileMode.Clamp)
                    } else {
                        null
                    }
                    clip = true
                }
                val masked = obtainGraphicsLayer().apply {
                    compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
                }
                val fadeStop = topFadeFraction.coerceIn(0.05f, 0.9f)
                val maskBrush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    fadeStop to Color.Black,
                    1f to Color.Black
                )
                onDrawBehind {
                    val a = alpha().coerceIn(0f, 1f)
                    if (a <= 0f || size.width <= 0f || size.height <= 0f) return@onDrawBehind
                    val srcLayer = state.activeFrameLayer() ?: return@onDrawBehind
                    val srcAt = state.frameOrigin ?: return@onDrawBehind
                    val at = origin.value
                    blurred.record(small) {
                        scale(1f / shrink, 1f / shrink, pivot = Offset.Zero) {
                            translate(srcAt.x - at.x, srcAt.y - at.y) {
                                drawLayer(srcLayer)
                            }
                        }
                    }
                    masked.record(small) {
                        drawLayer(blurred)
                        drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                    }
                    masked.alpha = a
                    scale(shrink.toFloat(), shrink.toFloat(), pivot = Offset.Zero) {
                        drawLayer(masked)
                    }
                }
            }
    )
}
