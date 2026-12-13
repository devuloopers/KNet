package com.devuloopers.knet.ui.desktop.traffic.toolbar

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.devuloopers.knet.application.contract.traffic.TrafficSource
import com.devuloopers.knet.ui.core.foundation.icons.KNetIcons
import com.devuloopers.knet.ui.core.foundation.pointer.handCursor
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shows progress and completion in the Clear icon's fixed slot.
 * @param source Workspace owning the local feedback.
 * @param hasTraffic Whether the current workspace has any retained traffic.
 * @param clearing Whether the host already has a traffic mutation in progress.
 * @param onClear Runs the deletion immediately and reports success after the list is updated.
 */
@Composable
internal fun TrafficClearButton(
    source: TrafficSource,
    hasTraffic: Boolean,
    clearing: Boolean,
    onClear: suspend (TrafficSource) -> Boolean,
) {
    val colors = KNetTheme.colors
    val dimensions = KNetTheme.dimensions
    val spacing = KNetTheme.spacing
    val shape = KNetTheme.shapes.small
    val motion = KNetTheme.motion
    val scope = rememberCoroutineScope()
    val feedback = remember(source) { mutableStateOf<ClearFeedback>(ClearFeedback.Idle) }
    val phase = feedback.value
    val enabled = hasTraffic && !clearing && !phase.pending
    val contentColor = if (hasTraffic || phase != ClearFeedback.Idle) colors.textSecondary else colors.textMuted
    val fadeDuration = if (motion.animationsEnabled) motion.durationNormal else motion.durationInstant

    LaunchedEffect(source, phase) {
        when (phase) {
            is ClearFeedback.Waiting -> {
                delay(motion.durationSlow.toLong())
                if (feedback.value === phase) feedback.value = ClearFeedback.Clearing
            }
            is ClearFeedback.Cleared -> {
                delay((motion.durationConfirmation - fadeDuration).coerceAtLeast(0).toLong())
                if (feedback.value === phase) feedback.value = ClearFeedback.Idle
            }
            else -> Unit
        }
    }

    Row(
        modifier = Modifier
            .clip(shape)
            .background(colors.border)
            .semantics {
                when {
                    phase.pending -> stateDescription = "Clearing traffic"
                    phase is ClearFeedback.Cleared -> stateDescription = "Traffic cleared"
                }
            }
            .clickable(enabled = enabled, role = Role.Button) {
                if (!enabled || feedback.value.pending) return@clickable
                feedback.value = ClearFeedback.Waiting()
                scope.launch {
                    var cleared = false
                    try {
                        cleared = onClear(source)
                    } finally {
                        feedback.value = if (cleared) ClearFeedback.Cleared() else ClearFeedback.Idle
                    }
                }
            }
            .padding(horizontal = spacing.sm, vertical = spacing.xs)
            .handCursor(enabled),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Box(Modifier.size(dimensions.iconSizeSmall)) {
            Crossfade(
                targetState = phase.icon,
                modifier = Modifier.fillMaxSize(),
                animationSpec = tween(fadeDuration, easing = motion.easingStandard),
                label = "Clear traffic icon",
            ) { icon ->
                if (icon == ClearIcon.Progress && motion.animationsEnabled) {
                    CircularProgressIndicator(
                        modifier = Modifier.fillMaxSize(),
                        color = colors.textSecondary,
                        strokeWidth = dimensions.borderWidth * 2,
                    )
                } else {
                    Icon(
                        imageVector = when (icon) {
                            ClearIcon.Trash -> KNetIcons.Delete
                            ClearIcon.Progress -> KNetIcons.History
                            ClearIcon.Check -> KNetIcons.Check
                        },
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        tint = if (icon == ClearIcon.Check) colors.semantic.success else contentColor,
                    )
                }
            }
        }
        Text("Clear", color = contentColor, style = KNetTheme.typography.bodySmall,
            maxLines = 1, softWrap = false)
    }
}

private enum class ClearIcon { Trash, Progress, Check }

private sealed class ClearFeedback(val icon: ClearIcon, val pending: Boolean = false) {
    data object Idle : ClearFeedback(ClearIcon.Trash)
    class Waiting : ClearFeedback(ClearIcon.Trash, pending = true)
    data object Clearing : ClearFeedback(ClearIcon.Progress, pending = true)
    class Cleared : ClearFeedback(ClearIcon.Check)
}
