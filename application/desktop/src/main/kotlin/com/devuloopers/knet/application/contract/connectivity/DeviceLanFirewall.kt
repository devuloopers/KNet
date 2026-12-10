package com.devuloopers.knet.application.contract.connectivity

import kotlinx.serialization.Serializable

/** Identifies the LAN listeners needed by the selected device connection method. */
@Serializable
public enum class DeviceLanMethod { WIFI_PROXY, COMPANION }

/** Result of checking Windows policy for one active LAN connection method. */
@Serializable
public enum class DeviceLanFirewallOutcome {
    NOT_APPLICABLE, PENDING, ALLOWED, NEEDS_RULE, REPAIRING, CANCELLED, POLICY_RESTRICTED, UNKNOWN,
}

/** Details an administrator needs for a Private-network, local-subnet TCP rule. */
@Serializable
public data class DeviceLanFirewallRule(
    public val executable: String,
    public val ports: List<Int>,
)

/** Reports a local policy check. Reachability is verified separately by the connecting device. */
@Serializable
public data class DeviceLanFirewallStatus(
    public val outcome: DeviceLanFirewallOutcome,
    public val rule: DeviceLanFirewallRule? = null,
)

/** The exact address and ports published by the live listeners in this process. */
public data class DeviceLanFirewallTarget(public val address: String, public val ports: List<Int>) {
    init { require(ports.isNotEmpty() && ports.all { it in 1..65_535 }) }
}

/** Platform gate for read-only inspection and an explicitly requested administrator repair. */
public interface DeviceLanFirewall {
    /** Whether this platform provides a LAN firewall check. */
    public val supported: Boolean

    /** Reads effective policy for [target], returning an inconclusive result on unsupported filters or query failure. */
    public suspend fun inspect(target: DeviceLanFirewallTarget): DeviceLanFirewallStatus

    /** Asks Windows to repair the rule for [target] and rechecks effective policy. */
    public suspend fun requestRepair(target: DeviceLanFirewallTarget): DeviceLanFirewallStatus
}
