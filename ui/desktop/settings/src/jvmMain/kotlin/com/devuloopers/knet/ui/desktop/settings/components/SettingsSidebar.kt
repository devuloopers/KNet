package com.devuloopers.knet.ui.desktop.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.components.badge.KNetIndicatorDot
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.core.components.scrollbar.KNetVerticalScrollbar
import com.devuloopers.knet.ui.core.foundation.pointer.handCursor
import com.devuloopers.knet.ui.desktop.settings.model.SettingsTab

/**
 * Left category navigation sidebar for SettingsScreen.
 *
 * @param activeTab Selected settings category.
 * @param tabs Categories available in this host, in display order.
 * @param onTabSelected Called when a user chooses a category.
 * @param modifier Modifier applied to the sidebar.
 * @param updatesIndicatorDescription Accessible description of the pending update shown on the Updates tab.
 */
@Composable
fun SettingsSidebar(
    activeTab: SettingsTab,
    tabs: List<SettingsTab>,
    onTabSelected: (SettingsTab) -> Unit,
    modifier: Modifier = Modifier,
    updatesIndicatorDescription: String? = null,
) {
    val themeColors = KNetTheme.colors
    val typography = KNetTheme.typography
    val sidebarScrollState = rememberScrollState()

    Box(
        modifier = modifier
            .width(KNetTheme.dimensions.sidebarWidth)
            .fillMaxHeight()
            .background(themeColors.surface)
            .border(1.dp, themeColors.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .selectableGroup()
                .verticalScroll(sidebarScrollState)
                .padding(vertical = 16.dp, horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Settings",
                style = typography.titleSmall.copy(color = themeColors.textPrimary),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
            )

            tabs.forEach { tab ->
                SidebarNavItem(
                    label = tab.displayName,
                    icon = when (tab) {
                        SettingsTab.NETWORK_PROXY -> Icons.Default.Router
                        SettingsTab.TRAFFIC_STORAGE -> Icons.AutoMirrored.Filled.List
                        SettingsTab.SCRIPTING -> Icons.Default.Code
                        SettingsTab.UPDATES -> Icons.Default.Update
                    },
                    isSelected = activeTab == tab,
                    onClick = { onTabSelected(tab) },
                    indicatorDescription = updatesIndicatorDescription.takeIf { tab == SettingsTab.UPDATES },
                )
            }
        }
        KNetVerticalScrollbar(
            scrollState = sidebarScrollState,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}

@Composable
private fun SidebarNavItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    indicatorDescription: String?,
) {
    val themeColors = KNetTheme.colors
    val typography = KNetTheme.typography

    val background = if (isSelected) themeColors.accent.copy(alpha = 0.12f) else themeColors.surface
    val contentColor = if (isSelected) themeColors.accent else themeColors.textSecondary
    val indicatorSemantics = if (indicatorDescription == null) Modifier else {
        Modifier.semantics { stateDescription = indicatorDescription }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(KNetTheme.shapes.small)
            .background(background)
            .selectable(
                selected = isSelected,
                role = Role.Tab,
                onClick = onClick,
            )
            .then(indicatorSemantics)
            .handCursor()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = typography.bodySmall.copy(color = contentColor),
            maxLines = 1,
            softWrap = false
        )
        if (indicatorDescription != null) {
            KNetIndicatorDot(Modifier.padding(start = KNetTheme.spacing.sm))
        }
    }
}
