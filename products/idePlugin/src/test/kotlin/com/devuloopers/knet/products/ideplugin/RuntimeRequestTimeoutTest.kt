package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.desktopruntime.RuntimeCaptureAction
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeTrafficSource
import kotlin.test.Test
import kotlin.test.assertEquals

/** Verifies that both routes to bulk history removal have time to commit their transactions. */
class RuntimeRequestTimeoutTest {
    @Test
    fun `bulk clear and device close use the maintenance deadline`() {
        val source = RuntimeTrafficSource("test-device")
        val clear = runtimeRequestTimeoutSeconds(RuntimeRequest.Capture(source, RuntimeCaptureAction.CLEAR))
        assertEquals(300L, clear)
        assertEquals(clear, runtimeRequestTimeoutSeconds(RuntimeRequest.CloseDevice("test-device")))
    }

    @Test
    fun `interactive operations keep the short deadline`() {
        val source = RuntimeTrafficSource()
        val status = runtimeRequestTimeoutSeconds(RuntimeRequest.Status(source))
        assertEquals(20L, status)
        assertEquals(status, runtimeRequestTimeoutSeconds(RuntimeRequest.Capture(source, RuntimeCaptureAction.START)))
        assertEquals(status, runtimeRequestTimeoutSeconds(RuntimeRequest.Capture(source, RuntimeCaptureAction.PAUSE)))
    }
}
