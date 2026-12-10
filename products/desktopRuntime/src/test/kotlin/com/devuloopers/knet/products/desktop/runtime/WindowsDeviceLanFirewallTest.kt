package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallOutcome
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallTarget
import com.devuloopers.knet.products.desktop.connectivity.WindowsDeviceLanFirewall
import kotlinx.coroutines.test.runTest
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/** Verifies the privilege boundary and the scope of the Windows rule operation. */
class WindowsDeviceLanFirewallTest {
    private val target = DeviceLanFirewallTarget("192.0.2.10", listOf(8281, 8282, 8283))
    private val executable = "C:\\IDE's runtime\\bin\\java.exe"

    @Test
    fun `inspection never requests elevation and preserves policy outcomes`() = runTest {
        val outputs = listOf("ALLOWED", "NEEDS_RULE", "POLICY_RESTRICTED", null).iterator()
        val firewall = WindowsDeviceLanFirewall(supported = true, executable = executable) { script, _ ->
            assertFalse(script.contains("'runas'"))
            assertFalse(script.contains(executable))
            outputs.next()
        }
        for (outcome in listOf(DeviceLanFirewallOutcome.ALLOWED, DeviceLanFirewallOutcome.NEEDS_RULE,
            DeviceLanFirewallOutcome.POLICY_RESTRICTED, DeviceLanFirewallOutcome.UNKNOWN)) {
            val status = firewall.inspect(target)
            assertEquals(outcome, status.outcome)
            assertEquals(target.ports, status.rule?.ports)
        }
    }

    @Test
    fun `approved repair validates live owner and rechecks effective policy`() = runTest {
        val scripts = mutableListOf<String>()
        val firewall = WindowsDeviceLanFirewall(supported = true, executable = executable) { script, _ ->
            scripts += script
            if (scripts.size == 1) "APPLIED" else "ALLOWED"
        }

        assertEquals(DeviceLanFirewallOutcome.ALLOWED, firewall.requestRepair(target).outcome)
        assertEquals(2, scripts.size)
        val elevation = scripts.first()
        assertContains(elevation, "\$startInfo.Verb = 'runas'")
        val payload = assertNotNull(Regex("-EncodedCommand ([A-Za-z0-9+/=]+)'").find(elevation)).groupValues[1]
        val elevatedScript = String(Base64.decode(payload), Charsets.UTF_16LE)
        assertContains(elevatedScript, "Get-NetTCPConnection -OwningProcess")
        assertContains(elevatedScript, "Profile = 'Private'")
        assertContains(elevatedScript, "RemoteAddress = 'LocalSubnet'")
        assertContains(elevatedScript, "Protocol = 'TCP'")
        assertContains(elevatedScript, "\$ports = @(8281, 8282, 8283)")
        assertFalse(scripts.last().contains("'runas'"))
    }
}
