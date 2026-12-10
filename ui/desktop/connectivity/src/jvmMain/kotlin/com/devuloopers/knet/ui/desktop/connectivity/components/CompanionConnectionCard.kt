package com.devuloopers.knet.ui.desktop.connectivity.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.components.surface.KNetSurface
import com.devuloopers.knet.ui.core.components.workspace.KNetWorkspaceEntryCard
import com.devuloopers.knet.ui.core.components.workspace.WorkspaceEntry
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceUiState

/** Entry card for the Connect Companion App flow. */
@Composable
internal fun CompanionConnectionCard(state: ConnectDeviceUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    KNetWorkspaceEntryCard(
        WorkspaceEntry(
            title = "Connect Companion App",
            description = "Connect a phone securely to this desktop",
            icon = Icons.Default.Devices,
            action = "Open connection",
            actionIcon = Icons.Default.QrCode2,
        ),
        onOpen = onClick,
        modifier = modifier,
        status = { CompanionConnectionStatus(state) },
    )
}

@Composable
private fun CompanionConnectionStatus(state: ConnectDeviceUiState) {
    val colors = KNetTheme.colors
    val (label, color) = when {
        state.isCompanionReady -> "Ready to create an invitation" to colors.semantic.success
        state.activeSharing != null -> "Waiting for the Companion service" to colors.semantic.warning
        state.isProxyRunning -> "Waiting for a local network" to colors.semantic.warning
        else -> "Proxy is stopped" to colors.textMuted
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        KNetSurface(Modifier.size(7.dp), color = color, shape = KNetTheme.shapes.pill) {}
        Text(
            text = label,
            style = KNetTheme.typography.caption.copy(color = colors.textSecondary),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
