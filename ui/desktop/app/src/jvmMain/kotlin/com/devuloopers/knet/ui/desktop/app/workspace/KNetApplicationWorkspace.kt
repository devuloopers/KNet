package com.devuloopers.knet.ui.desktop.app.workspace

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationController
import com.devuloopers.knet.ui.desktop.app.dialog.KNetDialogHost
import com.devuloopers.knet.ui.desktop.app.host.KNetApplicationScaffold
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationRail
import com.devuloopers.knet.ui.desktop.app.notification.KNetNotificationHost
import com.devuloopers.knet.ui.desktop.app.overlay.KNetOverlayHost
import com.devuloopers.knet.ui.core.components.dialog.ConfirmDialog
import com.devuloopers.knet.ui.core.components.divider.HorizontalDivider
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.application.contract.device.DevicePresenceStatus
import com.devuloopers.knet.ui.desktop.app.navigation.DesktopDestination

/**
 * Host-provided update presentation for the workspace.
 *
 * @property showNotice Whether Settings navigation indicates a pending update.
 * @property openOnStartup Opens Settings → Updates once after an update relaunch.
 * @property settings Content for the Updates category, receiving the compact layout state.
 */
data class WorkspaceUpdates(
    val showNotice: Boolean,
    val openOnStartup: Boolean = false,
    val settings: @Composable (compact: Boolean) -> Unit,
)

/**
 * Shared application workspace. The caller supplies the theme and the product-scoped dependency container.
 *
 * @param navigationController Owns the active feature destination and its navigation state.
 * @param modifier Layout modifier.
 * @param onTitleBarInteractiveBoundsChanged Receives the device tabs' interactive bounds for native drag regions.
 * @param titleBarInsetStart Space reserved for host controls before the device tabs.
 * @param titleBarInsetEnd Space reserved for host controls after the device tabs.
 * @param titleBarWrapper Places the device tabs in the host-provided title bar.
 * @param updates Optional update notice and Settings content supplied by the host.
 */
@Composable
fun KNetApplicationWorkspace(
    navigationController: NavigationController,
    modifier: Modifier = Modifier,
    onTitleBarInteractiveBoundsChanged: (List<androidx.compose.ui.geometry.Rect>) -> Unit = {},
    titleBarInsetStart: Dp = 0.dp,
    titleBarInsetEnd: Dp = 0.dp,
    titleBarWrapper: @Composable (@Composable () -> Unit) -> Unit = { content -> content() },
    updates: WorkspaceUpdates? = null,
) {
    val destination by navigationController.currentDestination.collectAsState()
    var openInitialUpdateTab by remember { mutableStateOf(updates?.openOnStartup == true) }
    LaunchedEffect(Unit) {
        if (openInitialUpdateTab) navigationController.navigate(DesktopDestination.Settings)
    }
    val updateIndicatorDescription = "Update available".takeIf { updates?.showNotice == true }
    val deviceWorkspaces: DeviceWorkspaceViewModel = koinViewModel()
    val devices by deviceWorkspaces.navigationState.collectAsState()
    val traffic: com.devuloopers.knet.ui.desktop.traffic.viewmodel.TrafficViewModel = koinViewModel()
    val trafficClearing by remember(traffic) { com.devuloopers.knet.application.contract.device.ProjectedStateFlow(traffic.uiState) { it.isClearingHistory } }.collectAsState()
    val breakpointManager: com.devuloopers.knet.ui.desktop.breakpointmanager.viewmodel.BreakpointManagerViewModel = koinViewModel()
    val pendingCounts by remember(breakpointManager) { com.devuloopers.knet.application.contract.device.ProjectedStateFlow(breakpointManager.uiState) { it.pendingByWorkspace } }.collectAsState()
    val captureImport: com.devuloopers.knet.ui.desktop.traffic.importcapture.CaptureImportDialogViewModel = koinViewModel(key = "capture-import-dialog")
    val importWorkspace = when (val source = devices.source) {
        is com.devuloopers.knet.application.contract.traffic.TrafficSource.Device -> com.devuloopers.knet.domain.policy.PolicyWorkspace.Device(source.id)
        else -> com.devuloopers.knet.domain.policy.PolicyWorkspace.Other
    }
    val importWorkspaceName = (devices.source as? com.devuloopers.knet.application.contract.traffic.TrafficSource.Device)?.let { source ->
        devices.devices.firstOrNull { it.device.id == source.id }?.device?.displayName
    } ?: "Other traffic"
    CaptureImportHost(captureImport, importWorkspace, importWorkspaceName,
        { navigationController.navigate(it) }, modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            titleBarWrapper {
                DeviceWorkspaceTabs(
                    state = devices.copy(pendingCounts = pendingCounts),
                    onSelect = { source ->
                        traffic.selectSource(source)
                        deviceWorkspaces.select(source)
                    },
                    modifier = Modifier.fillMaxWidth().padding(start = titleBarInsetStart, end = titleBarInsetEnd),
                    onInteractiveBoundsChanged = onTitleBarInteractiveBoundsChanged,
                    onClose = { id -> if (!trafficClearing) deviceWorkspaces.requestClose(id) },
                    closeInProgress = trafficClearing,
                    showBottomDivider = false,
                )
            }
            // The native wrapper measures only the caption. The separator spans its full width below it.
            HorizontalDivider(thickness = KNetTheme.dimensions.dividerThickness)
            KNetApplicationScaffold(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                navigationRail = {
                    NavigationRail(
                        currentDestination = destination,
                        onDestinationSelected = { navigationController.navigate(it) },
                        updateIndicatorDescription = updateIndicatorDescription,
                    )
                },
                dialogHost = {
                    KNetDialogHost()
                },
                overlayHost = {
                    KNetOverlayHost()
                },
                notificationHost = {
                    KNetNotificationHost()
                }
            ) {
                KNetWorkspaceHost(
                    importDialogViewModel = captureImport,
                    destination = destination,
                    onNavigateToDestination = { navigationController.navigate(it) },
                    updatesContent = updates?.settings,
                    updatesIndicatorDescription = updateIndicatorDescription,
                    openInitialUpdateTab = openInitialUpdateTab,
                    onInitialUpdateTabOpened = { openInitialUpdateTab = false },
                    onClearTraffic = { clickedSource ->
                        val source = deviceWorkspaces.requestClear(clickedSource)
                        source?.let {
                            traffic.clearSource(it, beforeClear = { deviceWorkspaces.retainForClear(it) })?.await()
                        } == true
                    },
                )
            }
        }
        devices.clearConfirmation?.let { pending ->
            val connected = devices.devices.any { entry ->
                entry.device.id == pending.source.id && entry.status != DevicePresenceStatus.OFFLINE
            }
            val keepOpen = connected || pending.hasReconnected
            ConfirmDialog(
                title = if (keepOpen) "Clear this device's traffic?" else "Clear traffic and close this tab?",
                message = "Remove all locally saved traffic for ${pending.deviceLabel}, including traffic hidden by filters. " +
                    "Its pairing will remain saved." +
                    if (connected) " The device is connected, so its tab will remain visible."
                    else if (pending.hasReconnected) " The device reconnected, so its tab will remain visible." else "",
                confirmText = if (keepOpen) "Clear traffic" else "Clear and close",
                onConfirm = { deviceWorkspaces.confirmClear()?.let { source ->
                    traffic.clearSource(source, beforeClear = { deviceWorkspaces.retainForClear(source) },
                        afterClear = { deviceWorkspaces.finishClose(source) }, onFailure = deviceWorkspaces::closeFailed)
                } },
                onDismissRequest = deviceWorkspaces::dismissClear,
            )
        }
        devices.closeError?.let { message ->
            ConfirmDialog(title = "Could not close workspace", message = message,
                confirmText = "OK", onConfirm = deviceWorkspaces::dismissCloseError,
                onDismissRequest = deviceWorkspaces::dismissCloseError)
        }
    }
}
