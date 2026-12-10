package com.devuloopers.knet.products.ideplugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallOutcome
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallStatus
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeDeviceFirewallAction
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.application.contract.proxy.ProxyRuntimeState
import com.devuloopers.knet.connectivity.model.WifiSharingState
import com.devuloopers.knet.ui.desktop.connectivity.model.CompanionInvitationFailure
import com.devuloopers.knet.ui.desktop.connectivity.model.CompanionInvitationUiState
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceDrawer
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceIntent
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceOperation
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceUiState
import com.devuloopers.knet.ui.desktop.connectivity.view.ConnectDeviceScreenContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** Runs the Desktop setup presentation against the IDE's private runtime connection. */
@Composable
internal fun DockedConnectDeviceWorkspace(
    request: suspend (RuntimeRequest) -> RuntimeReply,
    initialDrawer: ConnectDeviceDrawer? = null,
) {
    val setup = remember { DockedDeviceSetup(request, initialDrawer) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(setup) {
        while (isActive) {
            setup.refresh()
            delay(750)
        }
    }
    val networkVersion = setup.invitationNetwork
    LaunchedEffect(setup, networkVersion, setup.invitationRevision) {
        if (networkVersion != null) setup.showInvitation(networkVersion)
        else setup.clearInvitation()
    }
    ConnectDeviceScreenContent(state = setup.state, onIntent = { setup.applyIntent(it, scope) })
}

/** Owns drawer and invitation state on the IDE composition dispatcher. */
private class DockedDeviceSetup(
    private val request: suspend (RuntimeRequest) -> RuntimeReply,
    initialDrawer: ConnectDeviceDrawer?,
) {
    var state by mutableStateOf(ConnectDeviceUiState(activeDrawer = initialDrawer, companionListenersReady = false))
        private set
    var invitationRevision by mutableIntStateOf(0)
        private set
    private var proxyRevision = 0

    val invitationNetwork: Long?
        get() = state.activeSharing?.session?.networkVersion?.takeIf {
            state.isCompanionDrawerVisible && state.isCompanionReady
        }

    fun applyIntent(intent: ConnectDeviceIntent, scope: CoroutineScope) {
        when (intent) {
            ConnectDeviceIntent.OpenWifiSetup -> open(ConnectDeviceDrawer.WIFI_PROXY_SETUP)
            ConnectDeviceIntent.OpenCompanionConnection -> open(ConnectDeviceDrawer.COMPANION_CONNECTION)
            ConnectDeviceIntent.CloseDrawer -> open(null)
            ConnectDeviceIntent.RefreshCompanionInvitation -> {
                val invitation = state.companionInvitation
                if (invitation !is CompanionInvitationUiState.Replacing || invitation.failed) {
                    state = state.copy(
                        companionInvitation = (invitation as? CompanionInvitationUiState.Displayed)?.replacing()
                            ?: CompanionInvitationUiState.Creating,
                    )
                    invitationRevision++
                }
            }
            ConnectDeviceIntent.StartProxy -> scope.launch { startProxy() }
            ConnectDeviceIntent.InspectLanFirewall -> scope.launch {
                if (!state.isBusy) updateLanFirewall(repair = false)
            }
            ConnectDeviceIntent.RepairLanFirewall -> scope.launch {
                if (state.isBusy) return@launch
                state = state.copy(operation = ConnectDeviceOperation.REPAIRING_LAN_ACCESS)
                try {
                    updateLanFirewall(repair = true)
                } finally {
                    state = state.copy(operation = null)
                }
            }
        }
    }

    private fun open(drawer: ConnectDeviceDrawer?) {
        if (state.activeDrawer == drawer) return
        state = state.copy(activeDrawer = drawer, companionInvitation = CompanionInvitationUiState.Idle, lanFirewall = null)
        invitationRevision++
    }

    fun clearInvitation() {
        state = state.copy(companionInvitation = CompanionInvitationUiState.Idle)
    }

    suspend fun refresh() {
        if (state.isBusy) return
        val revision = proxyRevision
        val reply = request(RuntimeRequest.DeviceSetup)
        if (revision == proxyRevision) applySetup(reply)
    }

    private suspend fun startProxy() {
        if (state.isBusy || state.isProxyRunning) return
        val drawer = state.activeDrawer
        proxyRevision++
        state = state.copy(operation = ConnectDeviceOperation.STARTING_PROXY, failureCode = null)
        try {
            applySetup(request(RuntimeRequest.StartDeviceProxy))
            if (state.isProxyRunning && state.activeDrawer == drawer) updateLanFirewall(repair = true)
        } finally {
            state = state.copy(operation = null)
        }
    }

    private suspend fun updateLanFirewall(repair: Boolean) {
        val before = state
        val drawer = before.activeDrawer ?: return
        suspend fun firewall(action: RuntimeDeviceFirewallAction): DeviceLanFirewallStatus =
            (request(RuntimeRequest.DeviceFirewall(drawer.lanMethod, action)) as? RuntimeReply.DeviceFirewall)?.value
                ?: DeviceLanFirewallStatus(DeviceLanFirewallOutcome.UNKNOWN)

        var result = firewall(if (repair) RuntimeDeviceFirewallAction.REPAIR else RuntimeDeviceFirewallAction.INSPECT)
        while (result.outcome == DeviceLanFirewallOutcome.REPAIRING && state.activeDrawer == drawer) {
            delay(500)
            result = firewall(RuntimeDeviceFirewallAction.REPAIR_STATUS)
        }
        if (state.activeDrawer == drawer && (repair || (!state.isBusy && before.activeSharing?.session == state.activeSharing?.session))) {
            state = state.copy(lanFirewall = result)
        }
    }

    private fun applySetup(reply: RuntimeReply) {
        if (reply is RuntimeReply.DeviceSetup) {
            val previousNetwork = invitationNetwork
            state = state.copy(
                proxyState = reply.proxy,
                sharingState = reply.wifi,
                preferredProxyPort = reply.preferredPort,
                companionListenersReady = reply.companionReady,
                failureCode = (reply.proxy as? ProxyRuntimeState.Failed)?.code,
            )
            if (invitationNetwork != previousNetwork) clearInvitation()
        } else {
            state = state.copy(
                proxyState = ProxyRuntimeState.Stopped,
                sharingState = WifiSharingState.Disabled(emptyList()),
                companionListenersReady = false,
                companionInvitation = CompanionInvitationUiState.Idle,
                failureCode = (reply as? RuntimeReply.Error)?.code ?: "runtime-unavailable",
            )
        }
    }

    /** Clears an invitation immediately when it is redeemed, expires, or belongs to an old network. */
    suspend fun showInvitation(networkVersion: Long) {
        val revision = invitationRevision
        fun isCurrent() = invitationNetwork == networkVersion && invitationRevision == revision
        val replacement = state.companionInvitation as? CompanionInvitationUiState.Replacing
        val failure = replacement?.copy(failed = true)
            ?: CompanionInvitationUiState.Failed(CompanionInvitationFailure.CREATION_FAILED)
        state = state.copy(companionInvitation = replacement ?: CompanionInvitationUiState.Creating)
        val invitation = request(RuntimeRequest.PairCompanion) as? RuntimeReply.Invitation
        if (!isCurrent()) return
        if (invitation == null) {
            state = state.copy(companionInvitation = failure)
            return
        }
        while (isCurrent()) {
            val remaining = ((invitation.expiresAt - Clock.System.now().toEpochMilliseconds() + 999L) / 1_000L)
                .coerceAtLeast(0L)
            val availability = if (remaining == 0L) null
                else request(RuntimeRequest.InvitationStatus(invitation.bootstrapId)) as? RuntimeReply.InvitationStatus
            if (!isCurrent()) return
            if (remaining == 0L || availability?.available == false) {
                state = state.copy(companionInvitation = CompanionInvitationUiState.Expired)
                return
            }
            if (availability == null) {
                state = state.copy(companionInvitation = failure)
                return
            }
            state = state.copy(companionInvitation = CompanionInvitationUiState.Ready(
                invitation.qrPayload, invitation.desktopDisplayName, invitation.host, invitation.controlPort,
                invitation.expiresAt, remaining, networkVersion,
            ))
            delay(1_000)
        }
    }
}
