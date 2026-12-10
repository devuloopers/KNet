package com.devuloopers.knet.ui.core.components.dropdown

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.devuloopers.knet.ui.core.components.menu.AnchoredActionMenuPosition
import com.devuloopers.knet.ui.core.components.menu.ContextMenuEntry
import com.devuloopers.knet.ui.core.components.menu.ContextMenuItem
import com.devuloopers.knet.ui.core.components.menu.ContextMenuScrollSection
import com.devuloopers.knet.ui.core.components.menu.ContextMenuSeparator
import com.devuloopers.knet.ui.core.components.menu.KNetMenuPopup
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.flow.first

/**
 * A compact dropdown sized to its [label], with [highlighted] indicating an applied choice.
 * The caller owns [expanded] so an open menu can replace a loading state with live entries.
 * [onExpandedChange] handles click, keyboard, and outside-click dismissal.
 * [header] and [footer] remain visible while [items] scroll within the available window height.
 */
@Composable
fun KNetActionDropdown(
    label: String,
    items: List<ContextMenuEntry>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    header: ContextMenuItem? = null,
    footer: List<ContextMenuItem> = emptyList(),
    highlighted: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val density = LocalDensity.current
    val gap = with(density) { KNetTheme.spacing.xs.roundToPx() }
    val minimumHeight = with(density) { KNetTheme.dimensions.actionDropdownMinimumHeight.roundToPx() }
    val windowHeight = LocalWindowInfo.current.containerSize.height
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium
    val labelStyle = KNetTheme.typography.labelMedium.copy(fontWeight = fontWeight)
    val measurer = rememberTextMeasurer()
    val size = KNetDropdownSize.Compact
    val targetWidth = remember(label, labelStyle, density, measurer) {
        KNetDropdownDefaults.contentWidth(measurer.measure(label, labelStyle, maxLines = 1, softWrap = false).size.width, size, density)
    }
    val motion = KNetTheme.motion
    val width by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = tween(if (motion.animationsEnabled) motion.durationFast else motion.durationInstant, easing = motion.easingStandard),
        label = "actionDropdownWidth",
    )
    val revealAnchor = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted, label, targetWidth) {
        if (highlighted) {
            // Wait for the selected label's final size before revealing it in a scrollable toolbar.
            snapshotFlow { width }.first { it == targetWidth }
            withFrameNanos { }
            revealAnchor.bringIntoView()
        }
    }
    Box(modifier.width(width).bringIntoViewRequester(revealAnchor).onGloballyPositioned { anchorBounds = it.boundsInWindow() }) {
        KNetDropdownAnchor(
            text = label,
            animateSelection = false,
            expanded = expanded,
            enabled = true,
            size = size,
            textColor = if (highlighted) KNetTheme.colors.textPrimary else KNetTheme.colors.textSecondary,
            fontWeight = fontWeight,
            onToggle = { onExpandedChange(!expanded) },
            onOpen = { onExpandedChange(true) },
            onClose = { onExpandedChange(false) },
            interactionSource = interaction,
            highlighted = highlighted,
        )
        if (expanded && items.isNotEmpty()) {
            val leading = if (header == null) emptyList() else listOf(header, ContextMenuSeparator)
            val trailing = if (footer.isEmpty()) emptyList() else listOf(ContextMenuSeparator) + footer
            val menu = leading + items + trailing
            val above = floor(anchorBounds.top).toInt() - gap
            val below = windowHeight - ceil(anchorBounds.bottom).toInt() - gap
            val room = maxOf(above, below, minimumHeight).coerceAtMost(windowHeight)
            val maximumHeight = if (room > 0) with(density) { room.toDp() } else Dp.Unspecified
            val section = ContextMenuScrollSection(leading.size until (leading.size + items.size), maximumHeight)
            KNetMenuPopup(menu, remember(gap) { AnchoredActionMenuPosition(gap) }, scrollSection = section) {
                onExpandedChange(false)
            }
        }
    }
}
