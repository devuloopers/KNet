package com.devuloopers.knet.ui.desktop.app.workspace

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.devuloopers.knet.application.contract.device.DeviceWorkspaceEntry
import com.devuloopers.knet.application.contract.traffic.TrafficSource
import com.devuloopers.knet.identity.RegisteredDeviceId

/**
 * Adapts Desktop's device workspace state to the shared title-bar tabs.
 *
 * @param showBottomDivider Draws the tab strip's divider when the host supplies none.
 */
@Composable
fun DeviceWorkspaceTabs(
    state: DeviceWorkspaceState,
    onSelect: (TrafficSource) -> Unit,
    modifier: Modifier = Modifier,
    onInteractiveBoundsChanged: (List<Rect>) -> Unit = {},
    onClose: (RegisteredDeviceId) -> Unit = {},
    closeInProgress: Boolean = false,
    showBottomDivider: Boolean = true,
) {
    DeviceWorkspaceTabStrip(
        devices = state.devices.map(DeviceWorkspaceEntry::toTab),
        source = state.source,
        onSelect = onSelect,
        modifier = modifier,
        pendingCounts = state.pendingCounts,
        onInteractiveBoundsChanged = onInteractiveBoundsChanged,
        onClose = onClose,
        closeInProgress = closeInProgress,
        showBottomDivider = showBottomDivider,
    )
}

internal fun deviceWorkspaceLabels(entries: List<DeviceWorkspaceEntry>): Map<RegisteredDeviceId, String> =
    deviceWorkspaceTabLabels(entries).mapValues { (_, label) -> label.fullLabel }

internal fun deviceWorkspaceTabLabels(entries: List<DeviceWorkspaceEntry>): Map<RegisteredDeviceId, DeviceWorkspaceTabLabel> =
    workspaceDeviceTabLabels(entries.map(DeviceWorkspaceEntry::toTab))

private fun DeviceWorkspaceEntry.toTab(): WorkspaceDeviceTab = WorkspaceDeviceTab(device.id, device.displayName, status)
