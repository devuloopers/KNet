package com.devuloopers.knet.ui.desktop.connectivity.model

import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallStatus
import com.devuloopers.knet.application.contract.connectivity.DeviceLanMethod
import com.devuloopers.knet.application.contract.proxy.ProxyRuntimeState
import com.devuloopers.knet.connectivity.model.ProxyEndpointScope
import com.devuloopers.knet.connectivity.model.WifiSharingState

/** Connectivity operation whose progress is visible in the Wi-Fi setup presentation. */
enum class ConnectDeviceOperation {
    STARTING_PROXY,
    REPAIRING_LAN_ACCESS,
}

/** Drawer currently presented by the extensible Connect Device workspace. */
enum class ConnectDeviceDrawer(val lanMethod: DeviceLanMethod) {
    WIFI_PROXY_SETUP(DeviceLanMethod.WIFI_PROXY),
    COMPANION_CONNECTION(DeviceLanMethod.COMPANION),
}

/** Presentation-safe reason an invitation could not be created. */
enum class CompanionInvitationFailure {
    CONNECTIVITY_UNAVAILABLE,
    CREATION_FAILED,
}

/** Ephemeral desktop presentation state for one secret-bearing companion invitation. */
sealed interface CompanionInvitationUiState {
    /** No invitation exists in memory. */
    data object Idle : CompanionInvitationUiState

    /** A fresh one-time invitation is being created. */
    data object Creating : CompanionInvitationUiState

    /** Connection details shown continuously while the drawer displays or replaces a QR. */
    sealed interface Displayed : CompanionInvitationUiState {
        /** Display name used to recognize the desktop in Companion. */
        val desktopDisplayName: String

        /** Host address of the desktop's Companion control endpoint. */
        val host: String

        /** Port of the desktop's Companion control endpoint. */
        val controlPort: Int

        /** Last displayed countdown value in seconds. */
        val remainingSeconds: Long

        /** Keeps display details for a refresh and drops the previous QR payload immediately. */
        fun replacing(): Replacing = Replacing(desktopDisplayName, host, controlPort, remainingSeconds)
    }

    /** The existing drawer content with a pending or failed replacement in the QR slot. */
    data class Replacing(
        override val desktopDisplayName: String,
        override val host: String,
        override val controlPort: Int,
        override val remainingSeconds: Long,
        /** Whether replacement failed and the refresh action can be retried. */
        val failed: Boolean = false,
    ) : Displayed

    /**
     * One active invitation. [qrPayload] contains a short-lived secret and must never be persisted or logged.
     */
    data class Ready(
        val qrPayload: String,
        override val desktopDisplayName: String,
        override val host: String,
        override val controlPort: Int,
        val expiresAtEpochMillis: Long,
        override val remainingSeconds: Long,
        val networkVersion: Long,
    ) : Displayed {
        override fun toString(): String = "Ready(expiresAtEpochMillis=$expiresAtEpochMillis, remainingSeconds=$remainingSeconds)"

        init {
            require(qrPayload.isNotBlank())
            require(desktopDisplayName.isNotBlank())
            require(host.isNotBlank())
            require(controlPort in 1..65_535)
            require(expiresAtEpochMillis > 0L)
            require(remainingSeconds >= 0L)
            require(networkVersion >= 0L)
        }
    }

    /** The invitation secret has been removed from presentation memory after expiry. */
    data object Expired : CompanionInvitationUiState

    /** Invitation generation failed without exposing exception or secret details. */
    data class Failed(val reason: CompanionInvitationFailure) : CompanionInvitationUiState
}

/** Presentation state for the desktop connectivity-method workspace. */
data class ConnectDeviceUiState(
    val proxyState: ProxyRuntimeState = ProxyRuntimeState.Stopped,
    val sharingState: WifiSharingState = WifiSharingState.Disabled(emptyList()),
    val preferredProxyPort: Int = 8_080,
    val activeDrawer: ConnectDeviceDrawer? = null,
    val companionInvitation: CompanionInvitationUiState = CompanionInvitationUiState.Idle,
    val operation: ConnectDeviceOperation? = null,
    val failureCode: String? = null,
    /** An out-of-process host can verify the authenticated listeners separately from Wi-Fi. */
    val companionListenersReady: Boolean? = null,
    /** Most recent Windows policy check for the open drawer. */
    val lanFirewall: DeviceLanFirewallStatus? = null,
) {
    val activeSharing: WifiSharingState.Active?
        get() = sharingState as? WifiSharingState.Active

    val loopbackProxyPort: Int?
        get() = (proxyState as? ProxyRuntimeState.Running)
            ?.handle
            ?.endpoints
            ?.endpoints
            ?.firstOrNull { it.scope == ProxyEndpointScope.LOOPBACK }
            ?.port

    val isProxyRunning: Boolean
        get() = loopbackProxyPort != null

    /** Whether the active setup network and its Companion listeners can issue a QR invitation. */
    val isCompanionReady: Boolean
        get() = activeSharing != null && companionListenersReady != false

    val isBusy: Boolean
        get() = operation != null

    val isWifiSetupDrawerVisible: Boolean
        get() = activeDrawer == ConnectDeviceDrawer.WIFI_PROXY_SETUP

    val isCompanionDrawerVisible: Boolean
        get() = activeDrawer == ConnectDeviceDrawer.COMPANION_CONNECTION
}

/** User interactions supported by the desktop connectivity-method workspace. */
sealed interface ConnectDeviceIntent {
    data object OpenWifiSetup : ConnectDeviceIntent
    data object OpenCompanionConnection : ConnectDeviceIntent
    data object RefreshCompanionInvitation : ConnectDeviceIntent
    data object CloseDrawer : ConnectDeviceIntent
    data object StartProxy : ConnectDeviceIntent
    /** Refreshes the firewall diagnosis without requesting administrator access. */
    data object InspectLanFirewall : ConnectDeviceIntent
    /** Explicitly requests a repair if current policy confirms that the rule is missing. */
    data object RepairLanFirewall : ConnectDeviceIntent
}
