package com.devuloopers.knet.ui.desktop.app.navigation

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme

/**
 * Owns hover and dismissal for the navigation rails in Desktop and the IDE.
 *
 * Owns expansion state, overlay presentation animations, and keyboard shortcut event routing.
 */
class NavigationState {
    /**
     * Single source of truth expansion state.
     * True while hover is showing the expanded navigation overlay.
     */
    var isExpanded: Boolean by mutableStateOf(false)
        private set

    private var suppressExpansionUntilExit: Boolean = false

    /**
     * Triggers pointer entry into the navigation hover region.
     */
    fun onPointerEnter() {
        if (!suppressExpansionUntilExit) {
            isExpanded = true
        }
    }

    /**
     * Triggers pointer exit from the entire navigation hover region.
     */
    fun onPointerExit() {
        suppressExpansionUntilExit = false
        isExpanded = false
    }

    /**
     * Triggers automatic collapse when a navigation menu item is clicked.
     * Suppresses re-expansion until mouse pointer exits the navigation rail.
     */
    fun onItemClick() {
        suppressExpansionUntilExit = true
        isExpanded = false
    }

    /**
     * Collapses on Escape until the pointer exits the hover region.
     *
     * @param keyEvent Key press event.
     * @return True if key event was consumed.
     */
    fun handleKeyEvent(keyEvent: KeyEvent): Boolean {
        if (keyEvent.type != KeyEventType.KeyDown || keyEvent.key != Key.Escape || !isExpanded) return false
        onItemClick()
        return true
    }
}

/**
 * Creates and remembers a [NavigationState] instance.
 */
@Composable
fun rememberNavigationState(): NavigationState {
    return remember { NavigationState() }
}

/**
 * Animated presentation of the navigation rail.
 *
 * @property overlayWidth Width of the rail and its expanded hover region.
 * @property labelAlpha Opacity of the destination labels.
 * @property labelOffset Horizontal offset of the destination labels.
 */
data class NavigationPresentation(
    val overlayWidth: Dp,
    val labelAlpha: Float,
    val labelOffset: Dp
)

/**
 * Animates the hover region and its labels using the shared Desktop transition.
 *
 * @param state Current hover and dismissal state.
 * @param collapsedWidth Space reserved for the icon rail.
 * @param expandedWidth Width of the hover overlay.
 * @return The current animated width, label opacity, and label offset.
 */
@Composable
fun rememberNavigationPresentation(
    state: NavigationState,
    collapsedWidth: Dp = 64.dp,
    expandedWidth: Dp = 240.dp,
): NavigationPresentation {
    val motion = KNetTheme.motion
    val widthDuration = if (motion.animationsEnabled) 200 else motion.durationInstant
    val labelDuration = if (motion.animationsEnabled) 180 else motion.durationInstant
    val animationSpec: AnimationSpec<Dp> = tween(durationMillis = widthDuration, easing = FastOutSlowInEasing)
    val floatSpec: AnimationSpec<Float> = tween(durationMillis = labelDuration, easing = FastOutSlowInEasing)

    val overlayWidth by animateDpAsState(
        targetValue = if (state.isExpanded) expandedWidth else collapsedWidth,
        animationSpec = animationSpec,
        label = "NavigationOverlayWidth"
    )

    val labelAlpha by animateFloatAsState(
        targetValue = if (state.isExpanded) 1f else 0f,
        animationSpec = floatSpec,
        label = "NavigationLabelAlpha"
    )

    val labelOffset by animateDpAsState(
        targetValue = if (state.isExpanded) 0.dp else (-6).dp,
        animationSpec = animationSpec,
        label = "NavigationLabelOffset"
    )

    return NavigationPresentation(overlayWidth, labelAlpha, labelOffset)
}
