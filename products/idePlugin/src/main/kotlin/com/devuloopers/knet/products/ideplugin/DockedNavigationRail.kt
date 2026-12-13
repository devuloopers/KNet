package com.devuloopers.knet.products.ideplugin

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.devuloopers.knet.ui.core.components.badge.KNetIndicatorDot
import com.devuloopers.knet.ui.core.components.scrollbar.KNetVerticalScrollbar
import com.devuloopers.knet.ui.core.components.tooltip.KNetTooltipHost
import com.devuloopers.knet.ui.core.components.tooltip.KNetTooltipPlacement
import com.devuloopers.knet.ui.core.foundation.elevation.KNetLayers
import com.devuloopers.knet.ui.core.foundation.pointer.handCursor
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.app.navigation.DesktopDestination
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationBrandingFooter
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationDestinationInfo
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationPresentation
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationState
import com.devuloopers.knet.ui.desktop.app.navigation.rememberNavigationPresentation
import com.devuloopers.knet.ui.desktop.app.navigation.settingsNavigationItem
import com.devuloopers.knet.ui.desktop.app.navigation.setupNavigationItems
import com.devuloopers.knet.ui.desktop.app.navigation.workspaceNavigationGroups

/** Expands over the docked workspace on hover using Desktop's shared navigation transition. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DockedNavigationRail(
    navigation: NavigationState,
    collapsedWidth: Dp,
    topPadding: Dp,
    pluginVersion: String?,
    onShowTraffic: () -> Unit,
    onConnectDevice: (() -> Unit)?,
    onApiStudio: (() -> Unit)?,
    currentDestination: DesktopDestination = DesktopDestination.Traffic,
    additionalDestinations: Map<DesktopDestination, () -> Unit> = emptyMap(),
    updateIndicatorDescription: String? = null,
) {
    val dimensions = KNetTheme.dimensions
    val colors = KNetTheme.colors
    val spacing = KNetTheme.spacing
    val scroll = rememberScrollState()
    val presentation = rememberNavigationPresentation(
        navigation,
        collapsedWidth = collapsedWidth,
        expandedWidth = dimensions.expandedNavigationWidth + dimensions.dividerThickness,
    )
    Row(
        Modifier.width(presentation.overlayWidth).fillMaxHeight()
            .zIndex(KNetLayers.Navigation)
            .onPointerEvent(PointerEventType.Enter) { navigation.onPointerEnter() }
            .onPointerEvent(PointerEventType.Exit) { navigation.onPointerExit() }
            .shadow(if (navigation.isExpanded) KNetTheme.elevation.level2 else 0.dp)
            .clipToBounds()
            .background(colors.surface),
    ) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    Modifier.fillMaxHeight().fillMaxWidth().verticalScroll(scroll).padding(top = topPadding),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        workspaceNavigationGroups.forEachIndexed { index, group ->
                            if (index > 0) {
                                HorizontalDivider(
                                    Modifier.padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                    thickness = dimensions.dividerThickness,
                                    color = colors.border,
                                )
                            }
                            group.forEach { item ->
                                val onActivate = when (item.destination) {
                                    DesktopDestination.Traffic -> onShowTraffic
                                    DesktopDestination.ApiStudio -> onApiStudio
                                    else -> additionalDestinations[item.destination]
                                }
                                DockedRailItem(
                                    item = item,
                                    navigation = navigation,
                                    presentation = presentation,
                                    selected = item.destination == currentDestination,
                                    onActivate = onActivate,
                                )
                            }
                        }
                    }
                    Column {
                        setupNavigationItems.forEach { item ->
                            DockedRailItem(
                                item = item,
                                navigation = navigation,
                                presentation = presentation,
                                selected = item.destination == currentDestination,
                                onActivate = if (item.destination == DesktopDestination.ConnectDevice) {
                                    onConnectDevice
                                } else {
                                    additionalDestinations[item.destination]
                                },
                            )
                        }
                    }
                }
                KNetVerticalScrollbar(scroll, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
            }
            DockedRailItem(
                item = settingsNavigationItem,
                navigation = navigation,
                presentation = presentation,
                selected = currentDestination == DesktopDestination.Settings,
                onActivate = additionalDestinations[DesktopDestination.Settings],
                indicatorDescription = updateIndicatorDescription,
            )
            Spacer(Modifier.height(topPadding))
            NavigationBrandingFooter(
                presentation = presentation,
                iconRailWidth = dimensions.navigationWidth,
                version = pluginVersion,
                showVersionTooltip = true,
            )
        }
        Box(Modifier.fillMaxHeight().width(dimensions.dividerThickness).background(colors.border))
    }
}

@Composable
private fun DockedRailItem(
    item: NavigationDestinationInfo,
    navigation: NavigationState,
    presentation: NavigationPresentation,
    onActivate: (() -> Unit)?,
    selected: Boolean,
    indicatorDescription: String? = null,
) {
    val colors = KNetTheme.colors
    val spacing = KNetTheme.spacing
    val dimensions = KNetTheme.dimensions
    val motion = KNetTheme.motion
    val shape = KNetTheme.shapes.small
    val label = item.label
    val enabled = onActivate != null
    val description = if (enabled) label else "$label · Unavailable in this build"
    val visibleIndicator = indicatorDescription.takeIf { enabled }
    KNetTooltipHost(
        description = visibleIndicator?.let { "$description · $it" } ?: description,
        enabled = !enabled || presentation.labelAlpha == 0f,
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.xs, vertical = spacing.xxs),
        placement = KNetTooltipPlacement.Beside,
    ) { interactions ->
        val hovered by interactions.collectIsHoveredAsState()
        val focused by interactions.collectIsFocusedAsState()
        val targetColor = when {
            selected -> colors.interaction.selectedOverlay
            enabled && hovered -> colors.interaction.hoverOverlay
            else -> Color.Transparent
        }
        val background by animateColorAsState(
            targetValue = targetColor,
            animationSpec = tween(
                durationMillis = if (motion.animationsEnabled) motion.durationFast else motion.durationInstant,
                easing = motion.easingStandard,
            ),
        )
        val foreground = when {
            selected -> colors.accent
            enabled -> colors.textSecondary
            else -> colors.textMuted.copy(alpha = 0.55f)
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(dimensions.toolbarHeight).clip(shape)
                .background(background)
                .then(
                    if (focused) Modifier.border(dimensions.borderWidth, colors.interaction.focusRing, shape)
                    else Modifier,
                )
                .clickable(
                    interactionSource = interactions,
                    indication = null,
                    enabled = enabled,
                    role = Role.Tab,
                    onClick = {
                        navigation.onItemClick()
                        onActivate?.invoke()
                    },
                )
                .handCursor(enabled)
                .semantics {
                    contentDescription = description
                    this.selected = selected
                    if (visibleIndicator != null) stateDescription = visibleIndicator
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.width(dimensions.navigationWidth - spacing.xs * 2).height(dimensions.toolbarHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(item.icon, contentDescription = null, tint = foreground, modifier = Modifier.size(dimensions.iconSizeLarge))
                    if (visibleIndicator != null) {
                        KNetIndicatorDot(Modifier.align(Alignment.TopEnd).padding(top = spacing.xxs, end = spacing.xxs))
                    }
                }
                if (presentation.labelAlpha > 0f) {
                    Text(
                        text = label,
                        modifier = Modifier.offset(x = presentation.labelOffset).alpha(presentation.labelAlpha)
                            .padding(end = spacing.sm),
                        style = KNetTheme.typography.labelMedium,
                        color = if (selected) colors.textPrimary else foreground,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (selected) {
                Box(Modifier.size(dimensions.dividerThickness, dimensions.iconSizeLarge).background(colors.accent))
            }
        }
    }
}
