@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.example.myapplication.ui

import com.example.myapplication.i18n.tr
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateTo
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myapplication.ui.theme.AppTheme
import kotlin.math.roundToInt

/*
 * The shared vocabulary of the colour-block redesign.
 *
 * Every collection screen (downloads, playlists, albums, mixes, artists) opens with the same
 * hero: a big cover with a panel in the scheme's accent tone laid over its lower edge,
 * carrying the title in heavy type. The player uses the same idea at full height, and the mini
 * player is that panel collapsed. Lists below sit in one rounded container per group.
 *
 * All colour comes from the Material You scheme; nothing here is a fixed brand hue.
 */

// region Loading

/** Google's Material 3 Expressive loading indicator; the one spinner used across the app. */
@Composable
internal fun AppLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    LoadingIndicator(modifier = modifier, color = color)
}

/** The same indicator on its own container, for laying over artwork of any colour. */
@Composable
internal fun AppContainedLoadingIndicator(modifier: Modifier = Modifier) {
    ContainedLoadingIndicator(modifier = modifier)
}

/** Wavy linear progress: determinate when [progress] is known, indeterminate otherwise. */
@Composable
internal fun AppLinearProgress(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = 0.24f)
) {
    if (progress == null) {
        LinearWavyProgressIndicator(modifier = modifier, color = color, trackColor = trackColor)
    } else {
        LinearWavyProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = modifier,
            color = color,
            trackColor = trackColor
        )
    }
}

/**
 * [AppLinearProgress] with the fraction read as the bar is drawn: a download moving on redraws
 * the bar alone, rather than composing again every screen and row it passes through.
 */
@Composable
internal fun AppLinearProgress(
    progress: () -> Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = 0.24f)
) {
    val known by remember(progress) { derivedStateOf { progress() != null } }
    if (!known) {
        LinearWavyProgressIndicator(modifier = modifier, color = color, trackColor = trackColor)
    } else {
        LinearWavyProgressIndicator(
            progress = { (progress() ?: 0f).coerceIn(0f, 1f) },
            modifier = modifier,
            color = color,
            trackColor = trackColor
        )
    }
}

/** [AppCircularProgress] with the fraction read as it is drawn; see the linear one. */
@Composable
internal fun AppCircularProgress(
    progress: () -> Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val known by remember(progress) { derivedStateOf { progress() != null } }
    if (!known) {
        LoadingIndicator(modifier = modifier, color = color)
    } else {
        CircularWavyProgressIndicator(
            progress = { (progress() ?: 0f).coerceIn(0f, 1f) },
            modifier = modifier,
            color = color,
            trackColor = color.copy(alpha = 0.24f)
        )
    }
}

/**
 * How far each track's download has got, looked up where it is shown. Handed down instead of the
 * map itself, which changes many times a second while anything downloads: read at the top, it
 * composed the whole app again each time.
 */
@Stable
internal fun interface DownloadProgressOf {
    operator fun get(trackId: Long): Float?
}

internal val NoDownloadProgress = DownloadProgressOf { null }

/** A row's download progress when there is none. */
internal val NoProgress: () -> Float? = { null }

/** Wavy circular progress for a known fraction; the loading indicator when it isn't known. */
@Composable
internal fun AppCircularProgress(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    if (progress == null) {
        LoadingIndicator(modifier = modifier, color = color)
    } else {
        CircularWavyProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = modifier,
            color = color,
            trackColor = color.copy(alpha = 0.24f)
        )
    }
}

/** A centred loading indicator for a list slot or an empty page. */
@Composable
internal fun LoadingBlock(modifier: Modifier = Modifier, height: Dp = 160.dp) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        contentAlignment = Alignment.Center
    ) {
        AppLoadingIndicator(modifier = Modifier.size(64.dp))
    }
}

// endregion

// region Grouped lists

/** Where a row sits in its group, which decides which corners are rounded. */
internal enum class GroupPosition { Single, First, Middle, Last }

internal fun groupPosition(index: Int, count: Int): GroupPosition = when {
    count <= 1 -> GroupPosition.Single
    index == 0 -> GroupPosition.First
    index == count - 1 -> GroupPosition.Last
    else -> GroupPosition.Middle
}

internal val GroupPosition.hasDividerAbove: Boolean
    get() = this == GroupPosition.Middle || this == GroupPosition.Last

internal fun GroupPosition.shape(outer: Dp = 28.dp): Shape = when (this) {
    GroupPosition.Single -> RoundedCornerShape(outer)
    GroupPosition.First -> RoundedCornerShape(topStart = outer, topEnd = outer)
    GroupPosition.Middle -> RoundedCornerShape(0.dp)
    GroupPosition.Last -> RoundedCornerShape(bottomStart = outer, bottomEnd = outer)
}

/** Hairline between rows of a group, inset past the artwork like a list divider. */
@Composable
internal fun GroupDivider(startInset: Dp = 78.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startInset, end = 16.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    )
}

/**
 * The last row of a group when there is more to load: a quiet text action inside the same
 * container, rather than a separate button floating under the list.
 */
@Composable
internal fun LoadMoreRow(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    position: GroupPosition = GroupPosition.Last
) {
    val glass = LocalGlass.current
    Surface(
        onClick = onClick,
        enabled = !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .glassOr(position.shape(), MaterialTheme.colorScheme.surfaceContainer),
        shape = position.shape(),
        color = if (glass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.primary
    ) {
        Column {
            if (position.hasDividerAbove) GroupDivider(startInset = 16.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    AppLoadingIndicator(modifier = Modifier.size(40.dp))
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(tr("Показать ещё"), style = MaterialTheme.typography.titleSmall)
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

// endregion

// region Headings

@Composable
internal fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Small spaced capitals above a block: "ЛУЧШИЙ РЕЗУЛЬТАТ", "АЛЬБОМ · 2017". */
@Composable
internal fun Kicker(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.2.sp
        ),
        color = color,
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

// endregion

// region Colour-block hero

/**
 * Colours of the colour-block panels, from [AppTheme.panel]. They are large surfaces, so in a
 * dark theme they sit on the same deep tone the launcher's widgets use rather than on
 * `primaryContainer`, which lit up half the screen. The accent itself is kept for the one
 * control on a panel that should pop.
 */
internal object PanelColors {
    val container: Color
        @Composable @ReadOnlyComposable get() = AppTheme.panel.container
    val content: Color
        @Composable @ReadOnlyComposable get() = AppTheme.panel.content
    val accent: Color
        @Composable @ReadOnlyComposable get() = AppTheme.panel.accent
    val onAccent: Color
        @Composable @ReadOnlyComposable get() = AppTheme.panel.onAccent
}

/**
 * The opening block of every collection screen: a large cover, with a colour-block panel laid
 * over its bottom edge that carries the kicker, the title in heavy type, a subtitle and the
 * actions.
 */
@Composable
internal fun CollectionHero(
    title: String,
    modifier: Modifier = Modifier,
    kicker: String? = null,
    subtitle: String? = null,
    artworkAspectRatio: Float = 1f,
    onArtworkClick: (() -> Unit)? = null,
    artwork: @Composable BoxScope.() -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    val overlap = 44.dp
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(44.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .then(
                        if (onArtworkClick != null) Modifier.clickable(onClick = onArtworkClick)
                        else Modifier
                    ),
                content = artwork
            )
            Surface(
                shape = RoundedCornerShape(36.dp),
                color = PanelColors.container,
                contentColor = PanelColors.content
            ) {
                Column(modifier = Modifier.padding(start = 22.dp, top = 20.dp, end = 22.dp, bottom = 22.dp)) {
                    if (kicker != null) {
                        OnPanelChip(text = kicker)
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = PanelColors.content.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (actions != null) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            content = actions
                        )
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val artHeight = (width / artworkAspectRatio).roundToInt()
        val overlapPx = overlap.roundToPx()
        val art = measurables[0].measure(Constraints.fixed(width, artHeight))
        val panel = measurables[1].measure(Constraints(minWidth = width, maxWidth = width))
        val height = artHeight - overlapPx + panel.height
        layout(width, height) {
            art.place(0, 0)
            panel.place(0, artHeight - overlapPx)
        }
    }
}

/**
 * Small tinted label on a colour-block panel; [trailingIcon] after its text and a dot, said by
 * [trailingIconDescription] (the player's source chip: the service, and that the track is downloaded).
 */
@Composable
internal fun OnPanelChip(
    text: String,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    trailingIconDescription: String? = null,
    // A word after it all — "+AI" — that comes with a track, sliding in when [badgeSlides].
    badge: String? = null,
    badgeDescription: String? = null,
    badgeSlides: Boolean = true
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = PanelColors.content.copy(alpha = 0.12f),
        contentColor = PanelColors.content
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The text gives way first: the icon and the badge stay whole.
            Kicker(
                text = if (trailingIcon != null) "$text ·" else text,
                color = PanelColors.content,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(5.dp))
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = trailingIconDescription,
                    tint = PanelColors.content,
                    modifier = Modifier.size(PanelChipIconSize)
                )
            }
            // Kept while it slides out, when there is no longer one to show.
            var shownBadge by remember { mutableStateOf(badge) }
            if (badge != null) shownBadge = badge
            androidx.compose.animation.AnimatedVisibility(
                visible = badge != null,
                enter = if (badgeSlides) {
                    androidx.compose.animation.expandHorizontally(
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                    ) + androidx.compose.animation.fadeIn()
                } else {
                    androidx.compose.animation.EnterTransition.None
                },
                exit = androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.fadeOut()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Kicker(
                        // Set off by the same dot as the source is from the icon.
                        text = "· ${shownBadge.orEmpty()}",
                        color = PanelColors.content,
                        modifier = Modifier.semantics { badgeDescription?.let { contentDescription = it } }
                    )
                }
            }
        }
    }
}

// An icon in a panel chip: as tall as the chip's text.
internal val PanelChipIconSize = 16.dp

/** The main action on a panel, in the scheme's accent so it is the one thing that pops. */
@Composable
internal fun PanelPrimaryButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(20.dp),
        color = PanelColors.accent,
        contentColor = PanelColors.onAccent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/**
 * An icon action on a colour-block panel. Toggles (like, shuffle, repeat) switch on loudly:
 * the accent fill, a squarer shape and a small spring, the way the player's controls always
 * did, so their state reads at a glance.
 */
@Composable
internal fun PanelIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    size: Dp = 56.dp,
    iconSize: Dp = 24.dp
) {
    val container by animateColorAsState(
        targetValue = if (selected) PanelColors.accent else PanelColors.content.copy(alpha = 0.12f),
        animationSpec = tween(300),
        label = "panelButtonContainer"
    )
    val content by animateColorAsState(
        targetValue = if (selected) PanelColors.onAccent else PanelColors.content,
        animationSpec = tween(300),
        label = "panelButtonContent"
    )
    val corner by animateDpAsState(
        targetValue = if (selected) size * 0.3f else size / 2,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "panelButtonCorner"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "panelButtonScale"
    )
    Surface(
        onClick = onClick,
        modifier = modifier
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

/** Placeholder cover for collections that have no artwork of their own. */
@Composable
internal fun IconCover(icon: ImageVector, modifier: Modifier = Modifier, iconSize: Dp = 96.dp) {
    // Panel tone with the accent glyph: how the launcher draws its themed icons.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PanelColors.container),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = PanelColors.accent,
            modifier = Modifier.size(iconSize)
        )
    }
}

// endregion

// region Cards

/** One album in an [AlbumCarousel]. */
internal data class CarouselAlbum(
    val key: Any,
    val title: String,
    val subtitle: String,
    val caption: String,
    val artworkUrl: String?,
    // Where a queue started from it is said to come from, to light it while it plays (see
    // NowPlaying).
    val source: String? = null,
    val onClick: () -> Unit
)

/**
 * [fling] a page at a time. A light flick, slower than [minVelocity], is no fling at all: a row of
 * pages, or a carousel, lets go where the finger left it and settles by position — on the page it
 * was on unless dragged past half of it. Any swipe faster turns one page, however hard: a hard one
 * flung on freely went past a dozen, and where it stopped had to be looked for. Further is a few
 * swipes, each taking up the turn under way, or the shelf opened whole.
 *
 * A row of items rather than pages turns by [pageDistance], its width, then settles as [fling]
 * snaps: its items' own steps were a single portrait or frame a swipe.
 *
 * [ShelfSwipe.free] picked in settings, the old way instead: up to a hard swipe, slower than
 * [ManyPagesFlingVelocity], one page; a hard one flung as [fling] flings, no faster than
 * [MaxRowFlingVelocity] — a few pages on, not the whole row.
 *
 * At the row's end, with nowhere to go the way the swipe went, none of this: the swipe is left
 * whole for what is around the row — home's or search's pages of services, which a drag past the
 * end has already moved (see SidewaysEdge). Tamed here first, it reached them as next to nothing,
 * and a service took a drag of a third of the screen to turn from a shelf.
 */
internal class DeliberateFling(
    private val fling: androidx.compose.foundation.gestures.TargetedFlingBehavior,
    private val state: androidx.compose.foundation.gestures.ScrollableState,
    private val minVelocity: Float,
    // What a swipe of one page is handed on as: over what [fling] takes for a fling at all, with
    // too little left to decay past the next page.
    private val onePageVelocity: Float,
    private val pageDistance: (() -> Float)? = null,
    private val free: Boolean = false,
    private val manyVelocity: Float = Float.POSITIVE_INFINITY,
    private val maxVelocity: Float = Float.POSITIVE_INFINITY
) : androidx.compose.foundation.gestures.TargetedFlingBehavior {
    override suspend fun androidx.compose.foundation.gestures.ScrollScope.performFling(
        initialVelocity: Float,
        onRemainingDistanceUpdated: (Float) -> Unit
    ): Float = with(fling) {
        val onward = if (initialVelocity > 0f) state.canScrollForward else state.canScrollBackward
        if (initialVelocity != 0f && !onward) return initialVelocity
        val speed = kotlin.math.abs(initialVelocity)
        if (speed < minVelocity) return performFling(0f, onRemainingDistanceUpdated)
        if (free) {
            val velocity = if (speed < manyVelocity) onePageVelocity else speed.coerceAtMost(maxVelocity)
            return performFling(kotlin.math.sign(initialVelocity) * velocity, onRemainingDistanceUpdated)
        }
        val distance = pageDistance
        if (distance == null) return performFling(kotlin.math.sign(initialVelocity) * onePageVelocity, onRemainingDistanceUpdated)
        val stepDistance = distance()
        if (stepDistance <= 0f) return performFling(kotlin.math.sign(initialVelocity) * onePageVelocity, onRemainingDistanceUpdated)
        // Its width on, from the finger's speed, then onto an item's start.
        var moved = 0f
        androidx.compose.animation.core.AnimationState(0f, initialVelocity)
            .animateTo(kotlin.math.sign(initialVelocity) * stepDistance, spring(stiffness = Spring.StiffnessMediumLow)) {
                val step = value - moved
                val taken = scrollBy(step)
                moved += taken
                if (kotlin.math.abs(step - taken) > 0.5f) cancelAnimation()
            }
        performFling(0f, onRemainingDistanceUpdated)
    }
}

// Slower than this, a swipe on a row of pages or a carousel is let go of, not flung. At 600 dp/s
// an ordinary swipe was too often taken for none.
internal val DeliberateFlingVelocity = 350.dp

// A swipe of one page handed on as this: over the 400 dp/s a pager and a snapping row take for a
// fling, and decaying well short of a page.
private val OnePageFlingVelocity = 600.dp

// Swiped freely (see ShelfSwipe): slower than this, one page; faster, flung on past several.
private val ManyPagesFlingVelocity = 2500.dp

// Swiped freely, the most a row is flung with: a few pages on, not the whole row.
private val MaxRowFlingVelocity = 5000.dp

/** How shelves and carousels turn, as picked in settings: freely, or one page a swipe. */
internal object ShelfSwipe {
    var free by androidx.compose.runtime.mutableStateOf(false)

    /** As many pages as one swipe may turn a row of pages. */
    val pages: Int get() = if (free) 6 else 1
}

@Composable
internal fun rememberDeliberateFling(
    fling: androidx.compose.foundation.gestures.TargetedFlingBehavior,
    // The row [fling] moves, for whether it can go on the way a swipe goes.
    state: androidx.compose.foundation.gestures.ScrollableState,
    // A row of items: how far one swipe turns it (see DeliberateFling).
    pageDistance: (() -> Float)? = null
): androidx.compose.foundation.gestures.TargetedFlingBehavior {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val free = ShelfSwipe.free
    return remember(fling, state, density, free) {
        with(density) {
            DeliberateFling(
                fling, state, DeliberateFlingVelocity.toPx(), OnePageFlingVelocity.toPx(), pageDistance,
                free = free, manyVelocity = ManyPagesFlingVelocity.toPx(), maxVelocity = MaxRowFlingVelocity.toPx()
            )
        }
    }
}

/**
 * A sideways row of items — not pages — turned as the rows of pages are (see DeliberateFling):
 * its width a swipe, onto an item's start, a light brush moving nothing. Let to fling
 * freely, these rows went on as far as any swipe took them while every shelf around them turned
 * by pages.
 */
@Composable
internal fun rememberDeliberateSnapFling(
    state: androidx.compose.foundation.lazy.LazyListState
): androidx.compose.foundation.gestures.TargetedFlingBehavior {
    val decay = androidx.compose.animation.rememberSplineBasedDecay<Float>()
    val snap = remember(state, decay) {
        androidx.compose.foundation.gestures.snapping.snapFlingBehavior(
            snapLayoutInfoProvider = androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider(
                state,
                androidx.compose.foundation.gestures.snapping.SnapPosition.Start
            ),
            decayAnimationSpec = decay,
            snapAnimationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        )
    }
    return rememberDeliberateFling(snap, state) {
        val info = state.layoutInfo
        val viewport = (info.viewportSize.width - info.beforeContentPadding - info.afterContentPadding).toFloat()
        val itemWidth = info.visibleItemsInfo.firstOrNull()?.size?.toFloat() ?: 0f
        // Wide items (such as 16:9 broadcasts/videos >= half the viewport): one card is one page.
        // Adding a full viewport on top of the finger's drag skips cards and lands between them;
        // returning 0f hands off to the snap fling for a clean one-item step.
        if (itemWidth >= viewport * 0.5f) 0f else (viewport - itemWidth).coerceAtLeast(0f)
    }
}

/** [rememberDeliberateSnapFling] for a grid going sideways: a column of songs a swipe. */
@Composable
internal fun rememberDeliberateSnapFling(
    state: androidx.compose.foundation.lazy.grid.LazyGridState
): androidx.compose.foundation.gestures.TargetedFlingBehavior {
    val decay = androidx.compose.animation.rememberSplineBasedDecay<Float>()
    val snap = remember(state, decay) {
        androidx.compose.foundation.gestures.snapping.snapFlingBehavior(
            snapLayoutInfoProvider = androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider(
                state,
                androidx.compose.foundation.gestures.snapping.SnapPosition.Start
            ),
            decayAnimationSpec = decay,
            snapAnimationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        )
    }
    return rememberDeliberateFling(snap, state)
}

/**
 * Material 3's multi-browse carousel: one large cover and smaller ones shrinking toward the
 * edge. The caption under it follows whichever album is in front.
 */
@Composable
internal fun AlbumCarousel(
    albums: List<CarouselAlbum>,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp
) {
    if (albums.isEmpty()) return
    val state = rememberCarouselState { albums.size }
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalMultiBrowseCarousel(
            state = state,
            preferredItemWidth = 220.dp,
            itemSpacing = 8.dp,
            // A hard swipe goes on past several covers and settles on one, rather than the default
            // that moves one cover a swipe whatever the swipe was, a magnet under the finger.
            flingBehavior = rememberDeliberateFling(androidx.compose.material3.carousel.CarouselDefaults.multiBrowseFlingBehavior(state), state),
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                // Dragged on past its first or last cover, search's pages of services move; a fling
                // running out there doesn't turn them (see SidewaysEdge).
                .nestedScroll(rememberSidewaysEdge())
        ) { index ->
            val album = albums[index]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .maskClip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = album.onClick)
            ) {
                if (album.artworkUrl != null) {
                    AsyncImage(
                        model = artworkUrlForSize(album.artworkUrl, 240.dp),
                        contentDescription = album.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    IconCover(icon = Icons.Default.Album, iconSize = 48.dp)
                }
                if (LocalNowPlaying.current.lights(album.source, null)) {
                    NowPlayingBadge(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        // Moving on the large cover only; the narrow ones beside it hold still.
                        running = index == state.currentItem
                    )
                }
            }
        }
        val current = albums.getOrNull(state.currentItem) ?: albums.first()
        AnimatedContent(
            targetState = current,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentKey = { it.key },
            label = "albumCaption"
        ) { album ->
            Column(modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp)) {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (album.subtitle.isNotBlank()) {
                        Text(
                            text = album.subtitle + " · ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Text(
                        text = album.caption,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Rounded cover image at a size-appropriate resolution, with a tonal placeholder. */
@Composable
internal fun CoverImage(
    url: String?,
    size: Dp,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (url != null) {
            AsyncImage(
                model = artworkUrlForSize(url, size),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                Icons.Default.Album,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.42f)
            )
        }
    }
}

// endregion

// region Artwork URLs

private val SizedPathPattern = Regex("\\d{2,4}x\\d{2,4}")
// Google's image servers (YouTube Music's covers) take the size after "=": "=w544-h544-…" or "=s544".
private val GoogleSizePattern = Regex("=w\\d{2,4}-h\\d{2,4}")
private val GoogleSquarePattern = Regex("=s\\d{2,4}(?=[-&]|$)")

/**
 * SoundCloud serves several artwork sizes. Asking for t500x500 everywhere meant a 50dp queue
 * thumbnail downloaded and decoded a 500x500 JPEG, which is pure cost on every row that scrolls
 * into view. Thresholds are generous — these are dp against a ~3x screen.
 */
internal fun artworkUrlForSize(url: String?, size: Dp): String? {
    if (url == null) return null
    // A download's cover is on the phone: shown from there, whatever list the track is in.
    com.example.myapplication.data.ArtworkUrls.local(url)?.let { return it }
    if (url.contains("avatars.yandex.net") || url.contains("music-content")) {
        // Yandex encodes the dimensions in the path itself, so the SoundCloud "large" swap
        // never matched and every Yandex cover stayed at the 200x200 the mapper asked for.
        val yandexSize = when {
            size <= 64.dp -> "200x200"
            size <= 120.dp -> "400x400"
            size <= 260.dp -> "800x800"
            else -> "1000x1000"
        }
        return SizedPathPattern.replace(url, yandexSize)
    }
    if (url.contains("googleusercontent.com") || url.contains("ggpht.com")) {
        // A 100 dp tile of home's shelves fetched YouTube's 544 px cover, a row of them at a time.
        val px = (size.value * 3f).toInt().coerceIn(120, 1200)
        return when {
            GoogleSizePattern.containsMatchIn(url) -> GoogleSizePattern.replace(url, "=w$px-h$px")
            GoogleSquarePattern.containsMatchIn(url) -> GoogleSquarePattern.replace(url, "=s$px")
            else -> url
        }
    }
    val variant = when {
        size <= 64.dp -> "t200x200"
        size <= 120.dp -> "t300x300"
        else -> "t500x500"
    }
    return url.replace("large", variant)
}

// endregion
