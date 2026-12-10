package com.devuloopers.knet.ui.desktop.connectivity.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devuloopers.knet.application.contract.proxy.ProxyStartResult
import com.devuloopers.knet.application.usecase.connectivity.CheckDeviceLanFirewallUseCase
import com.devuloopers.knet.application.usecase.connectivity.wifi.ObserveWifiSharingUseCase
import com.devuloopers.knet.application.usecase.pairing.CreatePairingOnboardingUseCase
import com.devuloopers.knet.application.usecase.pairing.ObservePairingOnboardingUseCase
import com.devuloopers.knet.application.usecase.pairing.PairingOnboardingAvailability
import com.devuloopers.knet.application.usecase.proxy.ObserveProxyRuntimeStateUseCase
import com.devuloopers.knet.application.usecase.proxy.StartLoopbackProxyUseCase
import com.devuloopers.knet.connectivity.model.WifiSharingState
import com.devuloopers.knet.domain.settings.usecase.ObserveApplicationSettingsUseCase
import com.devuloopers.knet.ui.desktop.connectivity.model.CompanionInvitationFailure
import com.devuloopers.knet.ui.desktop.connectivity.model.CompanionInvitationUiState
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceDrawer
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceIntent
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceOperation
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

/** UI-only state holder for the extensible desktop connectivity-method workspace. */
class ConnectDeviceViewModel(
    private val startLoopbackProxy: StartLoopbackProxyUseCase,
    observeProxyRuntimeState: ObserveProxyRuntimeStateUseCase,
    observeWifiSharing: ObserveWifiSharingUseCase,
    observeApplicationSettings: ObserveApplicationSettingsUseCase,
    private val createPairingOnboarding: CreatePairingOnboardingUseCase,
    private val observePairingOnboarding: ObservePairingOnboardingUseCase,
    private val checkDeviceLanFirewall: CheckDeviceLanFirewallUseCase,
    private val nowEpochMillis: () -> Long,
) : ViewModel() {
    private val operationMutex = Mutex()
    private var invitationJob: Job? = null
    private val proxyStates = observeProxyRuntimeState.execute()
    private val sharingStates = observeWifiSharing.execute()
    private val mutableUiState = MutableStateFlow(
        ConnectDeviceUiState(
            proxyState = proxyStates.value,
            sharingState = sharingStates.value,
        ),
    )
    val uiState: StateFlow<ConnectDeviceUiState> = mutableUiState.asStateFlow()

    init {
        proxyStates
            .onEach { proxyState -> mutableUiState.update { current -> current.copy(proxyState = proxyState) } }
            .launchIn(viewModelScope)
        sharingStates
            .onEach(::onSharingStateChanged)
            .launchIn(viewModelScope)
        observeApplicationSettings.execute()
            .map { settings -> settings.proxyPort.value }
            .distinctUntilChanged()
            .catch { emit(StartLoopbackProxyUseCase.DEFAULT_PORT) }
            .onEach { port ->
                val safePort = port.takeIf { it in 1..65_535 } ?: StartLoopbackProxyUseCase.DEFAULT_PORT
                mutableUiState.update { current -> current.copy(preferredProxyPort = safePort) }
            }
            .launchIn(viewModelScope)
    }

    /** Applies one user interaction without exposing application use cases to Compose. */
    fun processIntent(intent: ConnectDeviceIntent) {
        when (intent) {
            ConnectDeviceIntent.OpenWifiSetup -> openWifiSetup()
            ConnectDeviceIntent.OpenCompanionConnection -> openCompanionConnection()
            ConnectDeviceIntent.RefreshCompanionInvitation -> {
                val invitation = mutableUiState.value.companionInvitation
                if (invitation !is CompanionInvitationUiState.Replacing || invitation.failed) {
                    createCompanionInvitation((invitation as? CompanionInvitationUiState.Displayed)?.replacing())
                }
            }
            ConnectDeviceIntent.CloseDrawer -> closeDrawer()
            ConnectDeviceIntent.StartProxy -> runOperation(ConnectDeviceOperation.STARTING_PROXY, ::startProxy)
            ConnectDeviceIntent.InspectLanFirewall -> if (!mutableUiState.value.isBusy) {
                viewModelScope.launch { updateLanFirewall(repair = false) }
            }
            ConnectDeviceIntent.RepairLanFirewall -> runOperation(ConnectDeviceOperation.REPAIRING_LAN_ACCESS) {
                updateLanFirewall(repair = true)
            }
        }
    }

    private fun openWifiSetup() {
        clearCompanionInvitation()
        mutableUiState.update { current -> current.copy(activeDrawer = ConnectDeviceDrawer.WIFI_PROXY_SETUP, lanFirewall = null) }
    }

    private fun openCompanionConnection() {
        mutableUiState.update { current -> current.copy(activeDrawer = ConnectDeviceDrawer.COMPANION_CONNECTION, lanFirewall = null) }
        if (mutableUiState.value.activeSharing != null) createCompanionInvitation()
    }

    private fun closeDrawer() {
        clearCompanionInvitation()
        mutableUiState.update { current -> current.copy(activeDrawer = null, lanFirewall = null) }
    }

    private fun onSharingStateChanged(sharingState: WifiSharingState) {
        val previousSharing = mutableUiState.value.activeSharing
        val previousInvitation = mutableUiState.value.companionInvitation
        mutableUiState.update { current -> current.copy(sharingState = sharingState) }
        if (!mutableUiState.value.isCompanionDrawerVisible) return
        val active = sharingState as? WifiSharingState.Active
        if (active == null) {
            clearCompanionInvitation()
            return
        }
        if (previousSharing?.session?.networkVersion != active.session.networkVersion) {
            createCompanionInvitation()
            return
        }
        when (previousInvitation) {
            CompanionInvitationUiState.Idle -> createCompanionInvitation()
            is CompanionInvitationUiState.Displayed,
            CompanionInvitationUiState.Creating,
            CompanionInvitationUiState.Expired,
            is CompanionInvitationUiState.Failed
            -> Unit
        }
    }

    private fun createCompanionInvitation(replacement: CompanionInvitationUiState.Replacing? = null) {
        val sharing = mutableUiState.value.activeSharing
        if (sharing == null) {
            invitationJob?.cancel(cause = null)
            invitationJob = null
            mutableUiState.update {
                it.copy(
                    companionInvitation = CompanionInvitationUiState.Failed(
                        CompanionInvitationFailure.CONNECTIVITY_UNAVAILABLE,
                    ),
                )
            }
            return
        }
        val expectedNetworkVersion = sharing.session.networkVersion
        invitationJob?.cancel(cause = null)
        mutableUiState.update { current ->
            current.copy(companionInvitation = replacement ?: CompanionInvitationUiState.Creating)
        }
        invitationJob = viewModelScope.launch {
            try {
                val descriptor = createPairingOnboarding.execute()
                if (
                    !mutableUiState.value.isCompanionDrawerVisible ||
                    mutableUiState.value.activeSharing?.session?.networkVersion != expectedNetworkVersion
                ) {
                    return@launch
                }
                val countdown = flow {
                    while (true) {
                        emit(remainingSeconds(descriptor.expiresAtEpochMillis))
                        delay(COUNTDOWN_TICK_MILLIS)
                    }
                }
                // A single collector owns the displayed QR. Consumption and countdown cannot race to restore
                // Ready, and cancellation detaches the old identity before refresh/close/network replacement.
                combine(countdown, observePairingOnboarding.execute(descriptor.bootstrapId)) { remaining, availability ->
                    if (remaining <= 0L || availability == PairingOnboardingAvailability.UNAVAILABLE) {
                        CompanionInvitationUiState.Expired
                    } else {
                        CompanionInvitationUiState.Ready(
                            qrPayload = descriptor.qrPayload,
                            desktopDisplayName = descriptor.desktopDisplayName.value,
                            host = descriptor.controlEndpoint.host,
                            controlPort = descriptor.controlEndpoint.port,
                            expiresAtEpochMillis = descriptor.expiresAtEpochMillis,
                            remainingSeconds = remaining,
                            networkVersion = expectedNetworkVersion,
                        )
                    }
                }.onEach { invitation ->
                    mutableUiState.update { current ->
                        if (current.isCompanionDrawerVisible &&
                            current.activeSharing?.session?.networkVersion == expectedNetworkVersion) {
                            current.copy(companionInvitation = invitation)
                        } else current
                    }
                }.first { it == CompanionInvitationUiState.Expired }

            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                mutableUiState.update { current ->
                    current.copy(
                        companionInvitation = replacement?.copy(failed = true) ?: CompanionInvitationUiState.Failed(
                            CompanionInvitationFailure.CREATION_FAILED,
                        ),
                    )
                }
            }
        }
    }

    private fun clearCompanionInvitation() {
        invitationJob?.cancel(cause = null)
        invitationJob = null
        mutableUiState.update { current -> current.copy(companionInvitation = CompanionInvitationUiState.Idle) }
    }

    private fun remainingSeconds(expiresAtEpochMillis: Long): Long =
        ((expiresAtEpochMillis - nowEpochMillis() + 999L) / 1_000L).coerceAtLeast(0L)

    private fun runOperation(
        operation: ConnectDeviceOperation,
        action: suspend () -> Unit,
    ) {
        if (!operationMutex.tryLock()) return
        mutableUiState.update { it.copy(operation = operation, failureCode = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                showFailure("unexpected_connectivity_failure")
            } finally {
                mutableUiState.update { it.copy(operation = null) }
                operationMutex.unlock()
            }
        }
    }

    private suspend fun startProxy() {
        val before = mutableUiState.value
        when (val result = startLoopbackProxy.execute(before.preferredProxyPort)) {
            is ProxyStartResult.Running -> if (mutableUiState.value.activeDrawer == before.activeDrawer) {
                updateLanFirewall(repair = true)
            }
            is ProxyStartResult.Failed -> showFailure(result.code)
        }
    }

    private suspend fun updateLanFirewall(repair: Boolean) {
        val before = mutableUiState.value
        val drawer = before.activeDrawer ?: return
        val result = checkDeviceLanFirewall.execute(drawer.lanMethod, repair)
        mutableUiState.update { current ->
            if (current.activeDrawer == drawer && (repair || (!current.isBusy && current.activeSharing?.session == before.activeSharing?.session))) {
                current.copy(lanFirewall = result)
            } else current
        }
    }

    private fun showFailure(code: String) {
        mutableUiState.update { it.copy(failureCode = code) }
    }

    private companion object {
        const val COUNTDOWN_TICK_MILLIS: Long = 1_000L
    }
}
