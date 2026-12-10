package com.devuloopers.knet.ui.desktop.connectivity.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallOutcome
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.foundation.clipboard.setPlainText
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceIntent
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceOperation
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceUiState
import kotlinx.coroutines.launch

/** Shows actionable Windows LAN policy results in either device setup drawer. */
@Composable
internal fun DeviceLanFirewallPanel(state: ConnectDeviceUiState, onIntent: (ConnectDeviceIntent) -> Unit) {
    val status = state.lanFirewall ?: return
    val message = when (status.outcome) {
        DeviceLanFirewallOutcome.NEEDS_RULE -> "Windows Firewall needs a rule for this KNet connection."
        DeviceLanFirewallOutcome.CANCELLED -> "Administrator approval was cancelled. The local proxy is still available."
        DeviceLanFirewallOutcome.POLICY_RESTRICTED -> "The network profile or firewall policy requires administrator configuration."
        DeviceLanFirewallOutcome.UNKNOWN -> "KNet could not verify the Windows Firewall rule. Check the setup address from your phone."
        else -> return
    }
    val canRepair = status.outcome in setOf(DeviceLanFirewallOutcome.NEEDS_RULE, DeviceLanFirewallOutcome.CANCELLED)
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val spacing = KNetTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        CompanionMessagePanel(message, error = false)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            val intent = if (canRepair) ConnectDeviceIntent.RepairLanFirewall else ConnectDeviceIntent.InspectLanFirewall
            KNetButton(
                onClick = { onIntent(intent) },
                variant = ButtonVariant.Secondary,
                loading = state.operation == ConnectDeviceOperation.REPAIRING_LAN_ACCESS,
                enabled = !state.isBusy,
            ) {
                Text(if (canRepair) "Allow LAN access" else "Check again", maxLines = 1, softWrap = false)
            }
            status.rule?.let { rule ->
                KNetButton(
                    onClick = {
                        scope.launch {
                            clipboard.setPlainText(buildString {
                                appendLine("KNet device LAN access on Windows")
                                appendLine("Executable: ${rule.executable}")
                                appendLine("Inbound TCP ports: ${rule.ports.joinToString(", ")}")
                                appendLine("Scope: Private network, LocalSubnet")
                                state.activeSharing?.session?.setupUrl?.let { appendLine("Setup address: $it") }
                            })
                        }
                    },
                    variant = ButtonVariant.Secondary,
                ) { Text("Copy details for IT", maxLines = 1, softWrap = false) }
            }
        }
    }
}
