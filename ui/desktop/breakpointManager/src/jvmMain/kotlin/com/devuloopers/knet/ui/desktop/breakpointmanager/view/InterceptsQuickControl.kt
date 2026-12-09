package com.devuloopers.knet.ui.desktop.breakpointmanager.view

import androidx.compose.runtime.Composable
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import com.devuloopers.knet.ui.core.components.dialog.AlertDialog
import com.devuloopers.knet.ui.core.components.switch.KNetToolbarSwitch
import com.devuloopers.knet.ui.core.foundation.icons.KNetIcons
import com.devuloopers.knet.ui.desktop.breakpointmanager.model.BreakpointManagerState

/**
 * Shows the current workspace's interception switch in the Traffic toolbar.
 *
 * @param state Observed interception settings and errors.
 * @param workspace Workspace selected in Traffic.
 * @param onEnabledChange Sets the existing interception policy for the workspace shown by the switch.
 * @param onDismissError Clears a failed policy update message.
 */
@Composable
fun InterceptsQuickControl(
    state: BreakpointManagerState,
    workspace: PolicyWorkspace,
    onEnabledChange: (Boolean, PolicyWorkspace) -> Unit,
    onDismissError: () -> Unit,
) {
    val workspaceState = state.takeIf { it.workspace == workspace }
    val setting = workspaceState?.takeIf { it.isInterceptionStateLoaded }?.isGlobalInterceptionEnabled
    KNetToolbarSwitch(
        checked = setting == true,
        onCheckedChange = { onEnabledChange(it, workspace) },
        icon = KNetIcons.PauseCircle,
        label = "Intercepts",
        enabled = setting != null,
    )
    workspaceState?.errorMessage?.let { AlertDialog("Intercepts", it, onDismissError) }
}
