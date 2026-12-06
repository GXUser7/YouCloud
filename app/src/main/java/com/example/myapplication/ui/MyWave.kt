package com.example.myapplication.ui

import com.example.myapplication.data.WaveSource
import com.example.myapplication.i18n.tr
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** What Yandex's wave can be tuned by (when Multi-Wave is off), and each value's seed for Rotor. */
internal object WaveTuning {
    const val MOOD = "mood"
    const val MODE = "mode"

    val moods = listOf(
        WaveChoice("settingMoodEnergy:active", "Бодрое", lobes = 12, depth = 0.085f, color = Color(0xFFFF7A4D)),
        WaveChoice("settingMoodEnergy:fun", "Весёлое", lobes = 6, depth = 0.15f, color = Color(0xFFFFC53D)),
        WaveChoice("settingMoodEnergy:calm", "Спокойное", lobes = 9, depth = 0.06f, color = Color(0xFF3DD3B0)),
        WaveChoice("settingMoodEnergy:sad", "Грустное", lobes = 5, depth = 0.04f, color = Color(0xFF9D8CFF))
    )

    val modes = listOf(
        WaveChoice("settingDiversity:favorite", "Любимое"),
        WaveChoice("settingDiversity:discover", "Незнакомое"),
        WaveChoice("settingDiversity:popular", "Популярное")
    )
}

/** One value to tune Yandex's wave by; a mood also has its own shape and colour. */
internal class WaveChoice(
    val seed: String,
    private val ru: String,
    val lobes: Int = DEFAULT_LOBES,
    val depth: Float = DEFAULT_DEPTH,
    val color: Color = Color.Unspecified
) {
    val title: String get() = tr(ru)
}

/** Expressive shape parameters (`lobes` and ripple `depth`) driven by the active Multi-Wave sources. */
internal fun waveShapeForSources(selected: List<WaveSource>): Pair<Int, Float> = when (selected.size) {
    0 -> DEFAULT_LOBES to DEFAULT_DEPTH
    1 -> when (selected.first()) {
        WaveSource.YANDEX -> 8 to 0.07f
        WaveSource.SOUNDCLOUD -> 10 to 0.085f
        WaveSource.YOUTUBE -> 6 to 0.11f
        WaveSource.SPOTIFY -> 7 to 0.075f
    }
    2 -> 9 to 0.085f
    3 -> 11 to 0.09f
    else -> 12 to 0.095f
}

internal fun waveSourceMark(source: WaveSource): ImageVector = when (source) {
    WaveSource.YANDEX -> ServiceIcons.YandexMusic
    WaveSource.SOUNDCLOUD -> ServiceIcons.SoundCloud
    WaveSource.YOUTUBE -> ServiceIcons.YouTubeMusic
    WaveSource.SPOTIFY -> ServiceIcons.Spotify
}

internal fun waveSourceTitle(source: WaveSource): String = when (source) {
    WaveSource.YANDEX -> tr("Яндекс Музыка")
    WaveSource.SOUNDCLOUD -> "SoundCloud"
    WaveSource.YOUTUBE -> "YouTube Music"
    WaveSource.SPOTIFY -> "Spotify"
}

internal fun waveSourceShortLabel(source: WaveSource, totalCount: Int): String = when (source) {
    WaveSource.YANDEX -> tr("Яндекс")
    WaveSource.SOUNDCLOUD -> if (totalCount >= 4) "SC" else "SoundCloud"
    WaveSource.YOUTUBE -> "YouTube"
    WaveSource.SPOTIFY -> "Spotify"
}

/**
 * "Моя форма": one large expressive shape in the theme's colours, turning slowly by itself and
 * faster while the wave plays, with its play button in the middle (round, squaring while it plays).
 *
 * - When [multiMode] is false (pure Yandex Wave): shows Variant A frosted-glass Mood & Familiarity
 *   Connected Button Groups beneath the shape.
 * - When [multiMode] is true (Multi-Wave v2): replaces Mood & Familiarity with Variant A
 *   frosted-glass Service Selector so the listener picks which connected services feed the wave.
 */
@Composable
internal fun MyWaveShelf(
    waveOn: Boolean,
    isPlaying: Boolean,
    starting: Boolean,
    multiMode: Boolean,
    picks: Map<String, String>,
    availableSources: List<WaveSource>,
    selectedSources: List<WaveSource>,
    onToggle: () -> Unit,
    onPick: (key: String, seed: String) -> Unit,
    onToggleSource: (WaveSource) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = WaveShelfSize,
    onReset: (() -> Unit)? = null,
    onSelectAllSources: (() -> Unit)? = null
) {
    val playing = waveOn && isPlaying
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val mood = if (!multiMode) WaveTuning.moods.firstOrNull { it.seed == picks[WaveTuning.MOOD] } else null
    val (lobes, depth) = if (multiMode) {
        waveShapeForSources(selectedSources)
    } else {
        (mood?.lobes ?: DEFAULT_LOBES) to (mood?.depth ?: DEFAULT_DEPTH)
    }
    val side = size

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(side)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = if (playing) tr("Пауза") else tr("Слушать"),
                    onClick = onToggle
                ),
            contentAlignment = Alignment.Center
        ) {
            WaveShape(
                lobes = lobes,
                depth = depth,
                light = lerp(colors.primary, Color.White, 0.3f),
                color = colors.primary,
                playing = playing,
                modifier = Modifier.fillMaxSize()
            )
            val corner by animateFloatAsState(
                targetValue = if (playing) 30f else 50f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
                label = "wavePlayCorner"
            )
            Surface(
                onClick = onToggle,
                shape = RoundedCornerShape(percent = corner.roundToInt().coerceIn(0, 50)),
                color = colors.onPrimary,
                contentColor = colors.primary,
                modifier = Modifier.size(side * 0.36f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (starting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(side * 0.14f),
                            strokeWidth = 3.dp,
                            color = colors.primary
                        )
                    } else {
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) tr("Пауза") else tr("Слушать"),
                            modifier = Modifier.size(side * 0.19f)
                        )
                    }
                }
            }
        }
        if (multiMode) {
            if (availableSources.isNotEmpty()) {
                WaveSourceSelector(
                    available = availableSources,
                    selected = selectedSources,
                    onToggle = { source ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleSource(source)
                    },
                    onSelectAll = onSelectAllSources?.let { selectAll ->
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectAll()
                        }
                    },
                    modifier = Modifier.padding(start = 20.dp, top = 12.dp, end = 20.dp)
                )
            }
        } else {
            WaveChoices(
                picks = picks,
                onReset = onReset,
                onPick = { key, seed ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPick(key, seed)
                },
                modifier = Modifier.padding(start = 20.dp, top = 8.dp, end = 20.dp)
            )
        }
    }
}

/** The shape on home's shelf: about as large as the other services' first covers. */
internal val WaveShelfSize = 236.dp

/**
 * Yandex Wave mood & familiarity tuning in Variant A («Стеклянная лента») style:
 * real 28dp frosted glass connected button groups matching HomeToolbar (no 1dp borders,
 * no raw transparent 8% tints); selected options swell with a spring into solid accent pills.
 */
@Composable
internal fun WaveChoices(
    picks: Map<String, String>,
    onPick: (key: String, seed: String) -> Unit,
    modifier: Modifier = Modifier,
    onReset: (() -> Unit)? = null,
    compact: Boolean = false
) {
    val type = MaterialTheme.typography
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 22.dp else 26.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PaneLabel(tr("Настроение"), compact = compact, modifier = Modifier.weight(1f))
            if (onReset != null && picks.isNotEmpty()) {
                TextButton(
                    onClick = onReset,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(if (compact) 22.dp else 26.dp)
                ) {
                    Text(
                        text = tr("Сбросить"),
                        style = if (compact) type.labelSmall else type.labelMedium
                    )
                }
            }
        }
        ChoiceGroup(
            choices = WaveTuning.moods,
            picked = picks[WaveTuning.MOOD],
            onPick = { onPick(WaveTuning.MOOD, it) },
            textStyle = if (compact) type.labelSmall else type.labelMedium,
            height = if (compact) 34.dp else 44.dp,
            compact = compact
        )
        PaneLabel(
            text = tr("Знакомство"),
            compact = compact,
            modifier = Modifier.padding(start = 4.dp, top = if (compact) 2.dp else 4.dp)
        )
        ChoiceGroup(
            choices = WaveTuning.modes,
            picked = picks[WaveTuning.MODE],
            onPick = { onPick(WaveTuning.MODE, it) },
            textStyle = if (compact) type.labelSmall else type.labelMedium,
            height = if (compact) 32.dp else 42.dp,
            compact = compact
        )
    }
}

@Composable
private fun PaneLabel(text: String, compact: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).copy(
            letterSpacing = 0.8.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun ChoiceGroup(
    choices: List<WaveChoice>,
    picked: String?,
    onPick: (String) -> Unit,
    textStyle: androidx.compose.ui.text.TextStyle,
    height: Dp = 46.dp,
    compact: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
    ) {
        choices.forEachIndexed { index, choice ->
            val selected = choice.seed == picked
            val weight by animateFloatAsState(
                targetValue = if (selected) 1.28f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
                label = "modeWeight"
            )
            val inner by animateFloatAsState(
                targetValue = if (selected) 50f else 18f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
                label = "modeCorner"
            )
            val innerPercent = inner.roundToInt().coerceIn(0, 50)
            val start = if (index == 0) 50 else innerPercent
            val end = if (index == choices.lastIndex) 50 else innerPercent
            val shape = RoundedCornerShape(
                topStartPercent = start,
                topEndPercent = end,
                bottomEndPercent = end,
                bottomStartPercent = start
            )
            val content by animateColorAsState(
                targetValue = if (selected) PanelColors.onAccent else PanelColors.content.copy(alpha = 0.84f),
                animationSpec = tween(220),
                label = "modeContent"
            )
            Surface(
                onClick = { onPick(choice.seed) },
                shape = shape,
                color = if (selected) PanelColors.accent else glassFill(PanelColors.container),
                contentColor = content,
                modifier = Modifier
                    .weight(weight)
                    .fillMaxHeight()
                    .then(if (selected) Modifier else Modifier.glassOr(shape, PanelColors.container))
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                    Text(
                        text = choice.title,
                        style = textStyle.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Variant A («Стеклянная лента») for Multi-Wave mode: frosted-glass Material 3 Expressive connected
 * button group for picking which connected services feed Multi-Wave v2. Inactive segments use the
 * same 28dp frosted glass as HomeToolbar (no 1dp borders); active segments swell with a spring and
 * round off into warm accent pills. Always keeps at least one service active.
 */
@Composable
internal fun WaveSourceSelector(
    available: List<WaveSource>,
    selected: List<WaveSource>,
    onToggle: (WaveSource) -> Unit,
    modifier: Modifier = Modifier,
    onSelectAll: (() -> Unit)? = null,
    compact: Boolean = false
) {
    if (available.isEmpty()) return
    val allActive = selected.size >= available.size
    val height = if (compact) 42.dp else 54.dp
    val iconSize = if (compact) 15.dp else 18.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        if (available.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 22.dp else 28.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Источники · %s из %s", selected.size, available.size).uppercase(),
                    style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).copy(
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!allActive && onSelectAll != null) {
                    TextButton(
                        onClick = onSelectAll,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(if (compact) 22.dp else 28.dp)
                    ) {
                        Text(
                            text = tr("Выбрать все"),
                            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
                        )
                    }
                } else if (allActive) {
                    Text(
                        text = tr("Все активны"),
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                        color = PanelColors.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
        ) {
            available.forEachIndexed { index, source ->
                val isSelected = source in selected
                val weight by animateFloatAsState(
                    targetValue = if (isSelected && available.size > 1) 1.24f else 1f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
                    label = "waveSourceWeight"
                )
                val inner by animateFloatAsState(
                    targetValue = if (isSelected) 50f else 18f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
                    label = "waveSourceCorner"
                )
                val innerPercent = inner.roundToInt().coerceIn(0, 50)
                val start = if (index == 0) 50 else innerPercent
                val end = if (index == available.lastIndex) 50 else innerPercent
                val shape = RoundedCornerShape(
                    topStartPercent = start,
                    topEndPercent = end,
                    bottomEndPercent = end,
                    bottomStartPercent = start
                )
                val content by animateColorAsState(
                    targetValue = if (isSelected) PanelColors.onAccent else PanelColors.content.copy(alpha = 0.80f),
                    animationSpec = tween(220),
                    label = "waveSourceContent"
                )
                val label = waveSourceShortLabel(source, available.size)
                Surface(
                    onClick = { onToggle(source) },
                    shape = shape,
                    color = if (isSelected) PanelColors.accent else glassFill(PanelColors.container),
                    contentColor = content,
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .then(if (isSelected) Modifier else Modifier.glassOr(shape, PanelColors.container))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp, Alignment.CenterVertically)
                    ) {
                        Icon(
                            imageVector = waveSourceMark(source),
                            contentDescription = waveSourceTitle(source),
                            modifier = Modifier.size(iconSize)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (compact) 9.sp else 10.5.sp,
                                lineHeight = if (compact) 10.sp else 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * The page's shape: [lobes] ripples [depth] deep around a circle, [light] at its top left to
 * [color], with a paler one inside; both turn slowly, in opposite directions, while turning. A new
 * mood's or source mix's form is flowed into with a little overshoot. Only drawn again while it
 * moves, no more than 60 times a second.
 */
@Composable
internal fun WaveShape(
    lobes: Int,
    depth: Float,
    light: Color,
    color: Color,
    playing: Boolean,
    modifier: Modifier = Modifier
) {
    var from by remember { mutableStateOf(lobes to depth) }
    var to by remember { mutableStateOf(lobes to depth) }
    val morph = remember { Animatable(1f) }
    LaunchedEffect(lobes, depth) {
        if (to == lobes to depth) return@LaunchedEffect
        from = to
        to = lobes to depth
        morph.snapTo(0f)
        morph.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
    }
    val turn = remember { mutableFloatStateOf(0f) }
    val covered = LocalCovered.current
    LaunchedEffect(playing, covered) {
        snapshotFlow { covered() }.collectLatest { hidden ->
            if (hidden) return@collectLatest
            BackdropShake.take()
            var angle = turn.floatValue
            var spin = 0f
            var last = 0L
            var shown = -1L
            while (true) {
                sleepToSlot(last, MotionPace.slotNanos(lively = playing || kotlin.math.abs(spin) > 0.05f))
                androidx.compose.runtime.withFrameNanos { now ->
                    val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                    last = now
                    spin = (spin + BackdropShake.take() * SHAKE_SPIN).coerceIn(-MAX_SPIN, MAX_SPIN)
                    spin *= kotlin.math.exp(-SPIN_DAMPING * dt)
                    angle += ((if (playing) PLAYING_TURN else IDLE_TURN) + spin) * dt
                    val slot = frameSlot(now, MotionPace.slotNanos(lively = playing || kotlin.math.abs(spin) > 0.05f))
                    if (slot != shown) {
                        shown = slot
                        turn.floatValue = angle
                    }
                }
            }
        }
    }
    val outline = remember { Path() }
    Canvas(modifier = modifier) {
        val t = morph.value
        val curTurn = turn.floatValue
        val radius = size.minDimension * 0.44f
        outline.traceMorph(center, radius, from, to, t, curTurn)
        drawPath(
            path = outline,
            brush = Brush.radialGradient(
                colors = listOf(light, color),
                center = center + Offset(-radius * 0.3f, -radius * 0.35f),
                radius = radius * 1.6f
            )
        )
        outline.traceMorph(center, radius * 0.72f, from, to, t, -curTurn * 1.6f)
        drawPath(path = outline, color = Color.White.copy(alpha = 0.14f))
    }
}

/** Part way, [t], from one rippled circle to another: the radii blended, angle by angle. */
private fun Path.traceMorph(
    center: Offset,
    radius: Float,
    from: Pair<Int, Float>,
    to: Pair<Int, Float>,
    t: Float,
    rotation: Float
) {
    reset()
    for (i in 0..SHAPE_STEPS) {
        val a = i.toFloat() / SHAPE_STEPS * 2f * PI.toFloat()
        val r0 = 1f + from.second * cos(from.first * (a + rotation))
        val r1 = 1f + to.second * cos(to.first * (a + rotation))
        val r = radius * (r0 + (r1 - r0) * t)
        val x = center.x + r * cos(a)
        val y = center.y + r * sin(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private const val SHAPE_STEPS = 180
private const val IDLE_TURN = 0.12f
private const val PLAYING_TURN = 0.35f
private const val SHAKE_SPIN = 3f
private const val MAX_SPIN = 14f
private const val SPIN_DAMPING = 1.1f
private const val DEFAULT_LOBES = 8
private const val DEFAULT_DEPTH = 0.07f
