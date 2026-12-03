package com.devuloopers.knet.products.ideplugin

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeCaptureAction
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeDevice
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeTrafficSource
import com.devuloopers.knet.application.contract.device.DevicePresenceStatus
import com.devuloopers.knet.application.contract.traffic.TrafficSource
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import com.devuloopers.knet.identity.RegisteredDeviceId
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.components.dialog.KNetDialog
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.app.workspace.DeviceWorkspaceTabStrip
import com.devuloopers.knet.ui.desktop.app.workspace.WorkspaceDeviceTab
import com.devuloopers.knet.ui.desktop.app.workspace.workspaceDeviceTabLabels
import kotlinx.coroutines.launch

/** Shares selection, roster, and close confirmation between the IDE header and workspace body. */
internal class DockedDeviceWorkspaces {
    var source by mutableStateOf(RuntimeTrafficSource())
        private set
    var tabs by mutableStateOf<List<WorkspaceDeviceTab>>(emptyList())
        private set
    var confirmation by mutableStateOf<DeviceCloseConfirmation?>(null)
        private set
    var closing by mutableStateOf(false)
        private set
    var closeFailed by mutableStateOf(false)
        private set
    var revision = 0
        private set

    fun select(selected: TrafficSource) {
        val id = (selected as? TrafficSource.Device)?.id
        if (id == null || tabs.any { it.id == id }) source = RuntimeTrafficSource(id?.value)
    }

    fun updateRoster(devices: List<RuntimeDevice>, requestRevision: Int) {
        if (!closing && requestRevision == revision) applyRoster(devices)
    }

    private fun applyRoster(devices: List<RuntimeDevice>) {
        tabs = devices.map { WorkspaceDeviceTab(RegisteredDeviceId(it.id), it.displayName, it.status) }
        if (source.deviceId != null && devices.none { it.id == source.deviceId }) source = RuntimeTrafficSource()
        confirmation?.let { target ->
            if (devices.any { it.id == target.id.value && it.status != DevicePresenceStatus.OFFLINE }) {
                confirmation = target.copy(reconnected = true)
            }
        }
    }

    fun requestClose(id: RegisteredDeviceId) {
        if (closing || confirmation != null) return
        val tab = tabs.firstOrNull { it.id == id && it.status == DevicePresenceStatus.OFFLINE } ?: return
        confirmation = DeviceCloseConfirmation(tab.id, workspaceDeviceTabLabels(tabs).getValue(tab.id).fullLabel)
    }

    fun dismissConfirmation() { confirmation = null }

    fun dismissError() { closeFailed = false }

    suspend fun confirmClose(runtime: KNetRuntimeClient, onTrafficCleared: (RuntimeTrafficSource) -> Unit) {
        val target = confirmation ?: return
        confirmation = null
        closing = true
        revision++
        val selected = RuntimeTrafficSource(target.id.value)
        val request = if (target.reconnected) RuntimeRequest.Capture(selected, RuntimeCaptureAction.CLEAR)
            else RuntimeRequest.CloseDevice(target.id.value)
        try {
            val reply = runtime.request(request)
            if (reply is RuntimeReply.State) {
                onTrafficCleared(selected)
                applyRoster(reply.value.devices)
            } else closeFailed = true
        } finally {
            closing = false
            revision++
        }
    }
}

/** Keeps the confirmed device identity stable through navigation and reconnection. */
internal data class DeviceCloseConfirmation(val id: RegisteredDeviceId, val label: String, val reconnected: Boolean = false)

@Composable
internal fun DockedDeviceWorkspaceTabs(
    workspaces: DockedDeviceWorkspaces,
    modifier: Modifier = Modifier,
    pendingCounts: Map<PolicyWorkspace, Int> = emptyMap(),
) {
    DeviceWorkspaceTabStrip(
        devices = workspaces.tabs,
        source = workspaces.source.toSource(),
        onSelect = workspaces::select,
        modifier = modifier,
        onClose = workspaces::requestClose,
        closeInProgress = workspaces.closing,
        pendingCounts = pendingCounts,
        showBottomDivider = false,
    )
}

@Composable
internal fun DockedDeviceCloseDialog(
    workspaces: DockedDeviceWorkspaces,
    runtime: KNetRuntimeClient,
    onTrafficCleared: (RuntimeTrafficSource) -> Unit,
) {
    val scope = rememberCoroutineScope()
    workspaces.confirmation?.let { target ->
        KNetDialog(
            onDismissRequest = workspaces::dismissConfirmation,
            title = if (target.reconnected) "Clear this device’s traffic?" else "Clear traffic and close this tab?",
        ) {
            Text(
                "Remove the saved traffic for ${target.label}. Its pairing will remain saved.",
                color = KNetTheme.colors.textPrimary,
                modifier = Modifier.padding(bottom = KNetTheme.spacing.md),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(KNetTheme.spacing.sm)) {
                KNetButton(onClick = workspaces::dismissConfirmation, variant = ButtonVariant.Secondary) { Text("Cancel") }
                KNetButton(
                    onClick = { scope.launch { workspaces.confirmClose(runtime, onTrafficCleared) } },
                    variant = ButtonVariant.Danger,
                ) { Text(if (target.reconnected) "Clear traffic" else "Clear and close") }
            }
        }
    }
    if (workspaces.closeFailed) {
        KNetDialog(onDismissRequest = workspaces::dismissError, title = "Could not close workspace") {
            Text("KNet could not clear and close this device workspace. Try again.")
        }
    }
}
