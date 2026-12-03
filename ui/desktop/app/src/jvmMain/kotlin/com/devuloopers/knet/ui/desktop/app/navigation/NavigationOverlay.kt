package com.devuloopers.knet.ui.desktop.app.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.devuloopers.knet.ui.core.foundation.elevation.KNetLayers
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme

/**
 * Independent Floating Overlay Panel composable rendered in [KNetLayers.Navigation] layer (z = 100).
 *
 * Workspace, traffic controls and connection setup share one grouped order in expanded and collapsed modes.
 * Inset dividers separate those groups, while KNet branding remains in a passive footer below Settings.
 *
 * @param navigationState Single source of truth navigation interaction state.
 * @param presentation Animated presentation values (width, alpha, offset).
 * @param currentDestination Currently active screen destination.
 * @param onDestinationSelected Callback when a destination is selected.
 * @param modifier Layout modifier.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun NavigationOverlay(
    navigationState: NavigationState,
    presentation: NavigationPresentation,
    currentDestination: DesktopDestination,
    onDestinationSelected: (DesktopDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val themeColors = KNetTheme.colors
    val spacing = KNetTheme.spacing

    Column(
        modifier = modifier
            .width(presentation.overlayWidth)
            .fillMaxHeight()
            .zIndex(KNetLayers.Navigation)
            .onPointerEvent(PointerEventType.Enter) { navigationState.onPointerEnter() }
            .onPointerEvent(PointerEventType.Exit) { navigationState.onPointerExit() }
            .onKeyEvent(navigationState::handleKeyEvent)
            .shadow(
                elevation = if (navigationState.isExpanded) 8.dp else 0.dp,
                shape = RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)
            )
            .background(
                color = themeColors.surface,
                shape = RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)
            )
            .border(
                border = BorderStroke(1.dp, themeColors.border),
                shape = RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)
            )
            .padding(top = spacing.sm),
        horizontalAlignment = Alignment.Start
    ) {
        listOf(primaryNavigationItems, trafficControlNavigationItems, setupNavigationItems)
            .forEachIndexed { index, items ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.sm),
                        thickness = 1.dp,
                        color = themeColors.border
                    )
                }
                items.forEach { info ->
                    NavigationRailRowItem(
                        info = info,
                        isSelected = currentDestination == info.destination,
                        isExpanded = navigationState.isExpanded,
                        labelAlpha = presentation.labelAlpha,
                        labelOffset = presentation.labelOffset,
                        onSelect = {
                            navigationState.onItemClick()
                            onDestinationSelected(info.destination)
                        }
                    )
                }
            }

        Spacer(modifier = Modifier.weight(1f))

        // Bottom Section (Settings)
        utilityNavigationItems.forEach { info ->
            NavigationRailRowItem(
                info = info,
                isSelected = currentDestination == info.destination,
                isExpanded = navigationState.isExpanded,
                labelAlpha = presentation.labelAlpha,
                labelOffset = presentation.labelOffset,
                onSelect = {
                    navigationState.onItemClick()
                    onDestinationSelected(info.destination)
                }
            )
        }

        NavigationBrandingFooter(presentation = presentation)
    }
}
