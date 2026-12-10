package com.devuloopers.knet.application.usecase.connectivity

import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewall
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallOutcome
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallStatus
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallTarget
import com.devuloopers.knet.application.contract.connectivity.DeviceLanMethod
import com.devuloopers.knet.application.contract.connectivity.wifi.WifiSharing
import com.devuloopers.knet.connectivity.model.WifiSharingState
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URI

/**
 * Checks the firewall for the endpoints actually bound by device setup.
 *
 * @param sharing Publishes the LAN address, direct proxy and selected setup portal.
 * @param firewall Platform adapter that inspects policy and owns the elevation request.
 * @param companionPorts Returns the bound authenticated proxy and control ports, or null while either is unavailable.
 */
public class CheckDeviceLanFirewallUseCase(
    private val sharing: WifiSharing,
    private val firewall: DeviceLanFirewall,
    private val companionPorts: () -> List<Int>?,
) {
    private val mutex = Mutex()

    /** Checks [method]. Only an explicit [repair] request with a confirmed rule gap may ask for elevation. */
    public suspend fun execute(method: DeviceLanMethod, repair: Boolean = false): DeviceLanFirewallStatus {
        if (!firewall.supported) return DeviceLanFirewallStatus(DeviceLanFirewallOutcome.NOT_APPLICABLE)
        val active = sharing.state.value as? WifiSharingState.Active
            ?: (if (repair) withTimeoutOrNull(5_000L) { sharing.state.filterIsInstance<WifiSharingState.Active>().first() } else null)
            ?: return DeviceLanFirewallStatus(DeviceLanFirewallOutcome.PENDING)
        val session = active.session
        val ports = when (method) {
            DeviceLanMethod.WIFI_PROXY -> listOf(session.proxyEndpoint.port)
            DeviceLanMethod.COMPANION -> companionPorts() ?: return DeviceLanFirewallStatus(DeviceLanFirewallOutcome.PENDING)
        }
        val setupPort = URI(session.setupUrl).port.takeIf { it in 1..65_535 }
            ?: return DeviceLanFirewallStatus(DeviceLanFirewallOutcome.PENDING)
        val target = DeviceLanFirewallTarget(session.networkAddress.address, (ports + setupPort).distinct().sorted())
        if (!repair) return firewall.inspect(target)
        return mutex.withLock {
            val status = firewall.inspect(target)
            if ((sharing.state.value as? WifiSharingState.Active)?.session != session) {
                DeviceLanFirewallStatus(DeviceLanFirewallOutcome.PENDING)
            } else if (status.outcome == DeviceLanFirewallOutcome.NEEDS_RULE) {
                val result = firewall.requestRepair(target)
                if ((sharing.state.value as? WifiSharingState.Active)?.session == session) result
                else DeviceLanFirewallStatus(DeviceLanFirewallOutcome.PENDING)
            } else status
        }
    }
}
