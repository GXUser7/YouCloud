@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.myapplication.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.i18n.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

private const val QueuedNoticeAutoDismissMs = 4_500L
private const val RejectedNoticeAutoDismissMs = 6_000L

/**
 * Distinguishes the two Exception-Based UI states for the Smart Offline Action Queue:
 * - [QUEUED_FOR_NETWORK]: transient/offline failure saved locally and auto-retried on reconnect.
 * - [REJECTED_BY_SERVICE]: permanent refusal from the remote service (not retried).
 */
internal enum class PendingNoticeKind {
    QUEUED_FOR_NETWORK,
    REJECTED_BY_SERVICE
}

@Immutable
internal data class PendingNoticeUiState(
    val id: Long = 0L,
    val kind: PendingNoticeKind,
    val title: String,
    val detail: String? = null,
    val queuedCount: Int = 0,
    val retrying: Boolean = false
)

/**
 * Subtle frosted M3 Expressive notice for the Smart Offline Action Queue.
 *
 * Exception-Based UI:
 * - Completely absent during normal online operation (zero green "online/active/synced" dots).
 * - Uses calm frosted glass with zero 1dp borders (no red error slab).
 * - Visually differentiates transient offline queuing (accent cloud-off puck + optional retry)
 *   from permanent service rejection (error-tinted icon puck, no futile retry button).
 * - Supports horizontal swipe-to-dismiss and thumb-accessible dismiss/retry controls.
 */
@Composable
internal fun PendingQueueNoticeBanner(
    notice: PendingNoticeUiState?,
    onRetryNow: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var lastShown by remember { mutableStateOf(notice) }
    if (notice != null) lastShown = notice

    val latestOnDismiss by rememberUpdatedState(onDismiss)

    // Auto-dismiss transient notices when idle so they never clutter the screen permanently.
    LaunchedEffect(notice?.id, notice?.kind, notice?.retrying) {
        if (notice == null || notice.retrying) return@LaunchedEffect
        val timeout = when (notice.kind) {
            PendingNoticeKind.QUEUED_FOR_NETWORK -> QueuedNoticeAutoDismissMs
            PendingNoticeKind.REJECTED_BY_SERVICE -> RejectedNoticeAutoDismissMs
        }
        delay(timeout)
        latestOnDismiss()
    }

    AnimatedVisibility(
        visible = notice != null,
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { it / 2 }
        ) + fadeIn(tween(200)),
        exit = slideOutVertically(
            animationSpec = tween(180),
            targetOffsetY = { it / 2 }
        ) + fadeOut(tween(150)),
        modifier = modifier
    ) {
        val shown = lastShown ?: return@AnimatedVisibility
        Box(modifier = glassFade(enter = tween(200), exit = tween(150))) {
            PendingQueueNoticeCard(
                notice = shown,
                onRetryNow = if (shown.kind == PendingNoticeKind.QUEUED_FOR_NETWORK) onRetryNow else null,
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun PendingQueueNoticeCard(
    notice: PendingNoticeUiState,
    onRetryNow: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val glass = LocalGlass.current
    val colors = MaterialTheme.colorScheme

    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    val flyOutPx = with(density) { 320.dp.toPx() }
    val dragX = remember(notice.id) { Animatable(0f) }
    val latestDismiss by rememberUpdatedState(onDismiss)

    val isRejected = notice.kind == PendingNoticeKind.REJECTED_BY_SERVICE
    val shape = RoundedCornerShape(24.dp)
    val surfaceColor = PanelColors.container
    val iconTint = if (isRejected) colors.error else PanelColors.accent
    val iconPuckBg = iconTint.copy(alpha = 0.16f)

    val subtitleLine = remember(notice.detail, notice.queuedCount, notice.kind) {
        val parts = buildList {
            notice.detail?.takeIf(String::isNotBlank)?.let(::add)
            if (notice.kind == PendingNoticeKind.QUEUED_FOR_NETWORK && notice.queuedCount > 1) {
                add(tr("В очереди: %s", notice.queuedCount))
            }
        }
        parts.joinToString(" · ").ifEmpty { null }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = dragX.value
                alpha = (1f - abs(dragX.value) / (dismissThresholdPx * 2.4f)).coerceIn(0.35f, 1f)
            }
            .glassOr(shape, surfaceColor, glassAlpha = 0.72f)
            .pointerInput(notice.id) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch { dragX.snapTo(dragX.value + dragAmount) }
                    },
                    onDragEnd = {
                        scope.launch {
                            if (abs(dragX.value) >= dismissThresholdPx) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val direction = if (dragX.value == 0f) 1f else sign(dragX.value)
                                dragX.animateTo(direction * flyOutPx, tween(130))
                                latestDismiss()
                            } else {
                                dragX.animateTo(
                                    0f,
                                    spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            dragX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                        }
                    }
                )
            },
        shape = shape,
        color = if (glass) Color.Transparent else surfaceColor,
        contentColor = PanelColors.content,
        shadowElevation = if (glass) 0.dp else 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(iconPuckBg),
                contentAlignment = Alignment.Center
            ) {
                if (notice.retrying && !isRejected) {
                    AppLoadingIndicator(
                        modifier = Modifier.size(22.dp),
                        color = PanelColors.accent
                    )
                } else {
                    Icon(
                        imageVector = if (isRejected) Icons.Rounded.ErrorOutline else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = PanelColors.content,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitleLine != null) {
                    Text(
                        text = subtitleLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = PanelColors.content.copy(alpha = 0.74f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onRetryNow != null && !notice.retrying) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onRetryNow()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = PanelColors.accent.copy(alpha = 0.18f),
                    contentColor = PanelColors.accent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr("Повторить"),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDismiss()
                    }
                    .semantics { contentDescription = tr("Закрыть") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = PanelColors.content.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
