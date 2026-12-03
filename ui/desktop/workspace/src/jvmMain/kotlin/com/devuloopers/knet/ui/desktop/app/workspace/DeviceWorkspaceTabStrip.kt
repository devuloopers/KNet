package com.devuloopers.knet.ui.desktop.app.workspace

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.devuloopers.knet.application.contract.device.DevicePresenceStatus
import com.devuloopers.knet.application.contract.traffic.TrafficSource
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import com.devuloopers.knet.identity.RegisteredDeviceId
import com.devuloopers.knet.ui.core.components.tabs.KNetWorkspaceTabs
import com.devuloopers.knet.ui.core.components.tabs.WorkspaceTabCloseState
import com.devuloopers.knet.ui.core.components.tabs.WorkspaceTabItem
import com.devuloopers.knet.ui.core.components.tabs.WorkspaceTabStatus

/** A workspace identity and its connection state, independent of traffic rows. */
data class WorkspaceDeviceTab(
    /** Stable registration identity used for selection and Close. */
    val id: RegisteredDeviceId,
    /** Retained model or user-assigned device name. */
    val displayName: String,
    /** Latest verified status from the device roster. */
    val status: DevicePresenceStatus,
)

/** Display-only device name and its shortest distinct identity suffix. */
data class DeviceWorkspaceTabLabel(
    /** Device name without its legacy generated suffix. */
    val name: String,
    /** Case-preserving registration suffix used to distinguish similarly named tabs. */
    val identitySuffix: String,
) {
    /** Complete accessible, hover, and confirmation label. */
    val fullLabel: String get() = "$name · $identitySuffix"
}

/**
 * Draws the shared top bar, with Other traffic and one independently closable tab per device.
 * @param showBottomDivider Whether the tab strip draws its own separator.
 */
@Composable
fun DeviceWorkspaceTabStrip(
    devices: List<WorkspaceDeviceTab>,
    source: TrafficSource,
    onSelect: (TrafficSource) -> Unit,
    modifier: Modifier = Modifier,
    pendingCounts: Map<PolicyWorkspace, Int> = emptyMap(),
    onInteractiveBoundsChanged: (List<Rect>) -> Unit = {},
    onClose: (RegisteredDeviceId) -> Unit = {},
    closeInProgress: Boolean = false,
    showBottomDivider: Boolean = true,
) {
    val labels = workspaceDeviceTabLabels(devices)
    val other = TrafficSource.Other.preferenceKey
    val tabs = listOf(WorkspaceTabItem(other, "Other traffic" + pendingLabel(pendingCounts[PolicyWorkspace.Other]))) +
        devices.map { entry ->
            val label = labels.getValue(entry.id)
            WorkspaceTabItem(
                id = TrafficSource.Device(entry.id).preferenceKey,
                label = label.name + pendingLabel(pendingCounts[PolicyWorkspace.Device(entry.id)]),
                status = when (entry.status) {
                    DevicePresenceStatus.CONNECTED -> WorkspaceTabStatus.CONNECTED
                    DevicePresenceStatus.RECONNECTING -> WorkspaceTabStatus.RECONNECTING
                    DevicePresenceStatus.OFFLINE -> WorkspaceTabStatus.OFFLINE
                },
                close = WorkspaceTabCloseState(
                    enabled = entry.status == DevicePresenceStatus.OFFLINE && !closeInProgress,
                    description = when {
                        entry.status != DevicePresenceStatus.OFFLINE -> "Connected devices remain visible. Use Clear to remove traffic."
                        closeInProgress -> "Traffic is being cleared."
                        else -> "Clear traffic and close ${label.fullLabel}"
                    },
                ),
                secondaryLabel = label.identitySuffix,
            )
        }
    KNetWorkspaceTabs(
        items = tabs,
        selectedId = source.preferenceKey,
        onSelect = { onSelect(TrafficSource.fromPreference(it)) },
        modifier = modifier,
        onInteractiveBoundsChanged = onInteractiveBoundsChanged,
        onClose = { (TrafficSource.fromPreference(it) as? TrafficSource.Device)?.let { device -> onClose(device.id) } },
        showBottomDivider = showBottomDivider,
    )
}

/** Computes stable, collision-safe labels from the full roster without changing registration names. */
fun workspaceDeviceTabLabels(devices: List<WorkspaceDeviceTab>): Map<RegisteredDeviceId, DeviceWorkspaceTabLabel> {
    val ids = devices.map { it.id }
    return devices.associate { entry ->
        val identity = entry.id
        var length = minOf(6, identity.value.length)
        while (length < identity.value.length &&
            ids.any { other -> other != identity && other.value.takeLast(length) == identity.value.takeLast(length) }
        ) {
            length++
        }
        // Remove only the suffix that older Companion versions generated from this exact identity.
        val companionSuffix = identity.value.filter(Char::isLetterOrDigit).takeLast(4).uppercase().ifBlank { "KNET" }
        val name = entry.displayName.removeSuffix(" · $companionSuffix")
            .takeIf(String::isNotBlank) ?: entry.displayName
        identity to DeviceWorkspaceTabLabel(name, identity.value.takeLast(length))
    }
}

private fun pendingLabel(count: Int?): String = count?.takeIf { it > 0 }?.let { " · $it paused" }.orEmpty()
