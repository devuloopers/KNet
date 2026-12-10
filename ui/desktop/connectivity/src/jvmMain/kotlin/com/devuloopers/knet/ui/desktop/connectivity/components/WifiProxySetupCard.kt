package com.devuloopers.knet.ui.desktop.connectivity.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.connectivity.model.WifiSharingState
import com.devuloopers.knet.ui.core.components.surface.KNetSurface
import com.devuloopers.knet.ui.core.components.workspace.KNetWorkspaceEntryCard
import com.devuloopers.knet.ui.core.components.workspace.WorkspaceEntry
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceUiState

/** Entry card for the Wi-Fi Proxy Setup flow. */
@Composable
internal fun WifiProxySetupCard(state: ConnectDeviceUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    KNetWorkspaceEntryCard(
        WorkspaceEntry(
            title = "Wi-Fi Proxy Setup",
            description = "Connect Android, iPhone, or iPad",
            icon = Icons.Default.Wifi,
            action = "Open setup",
            actionIcon = Icons.Default.QrCode2,
        ),
        onOpen = onClick,
        modifier = modifier,
        status = { WifiSetupStatus(state) },
    )
}

@Composable
private fun WifiSetupStatus(state: ConnectDeviceUiState) {
    val colors = KNetTheme.colors
    val (label, color) = if (state.failureCode != null) {
        "Setup needs attention" to colors.semantic.error
    } else when (val sharing = state.sharingState) {
        is WifiSharingState.Active ->
            "Ready at ${sharing.session.proxyEndpoint.host}:${sharing.session.proxyEndpoint.port}" to colors.semantic.success
        WifiSharingState.Enabling -> "Preparing Wi-Fi access" to colors.semantic.info
        is WifiSharingState.Recovering -> "Reconnecting Wi-Fi access" to colors.semantic.info
        WifiSharingState.Disabling -> "Closing Wi-Fi access" to colors.textMuted
        is WifiSharingState.Failed -> "Setup needs attention" to colors.semantic.warning
        is WifiSharingState.Disabled -> if (state.isProxyRunning) {
            "Waiting for a local network" to colors.semantic.warning
        } else {
            "Proxy is stopped" to colors.textMuted
        }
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
