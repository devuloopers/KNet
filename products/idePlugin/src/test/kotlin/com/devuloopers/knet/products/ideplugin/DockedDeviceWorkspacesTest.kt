package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.desktopruntime.RuntimeCaptureAction
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeCaptureState
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeDevice
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeState
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeTrafficSource
import com.devuloopers.knet.application.contract.device.DevicePresenceStatus
import com.devuloopers.knet.application.contract.traffic.TrafficSource
import com.devuloopers.knet.identity.RegisteredDeviceId
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DockedDeviceWorkspacesTest {
    @Test
    fun `confirming an offline or reconnected device chooses the appropriate runtime action`() {
        val device = RuntimeDevice("device-1", "Long device label for the close confirmation", DevicePresenceStatus.OFFLINE)
        val id = RegisteredDeviceId(device.id)
        val source = RuntimeTrafficSource(device.id)
        val connected = device.copy(status = DevicePresenceStatus.CONNECTED)
        for (reconnects in listOf(false, true)) {
            val workspaces = DockedDeviceWorkspaces()
            workspaces.updateRoster(listOf(device), workspaces.revision)
            workspaces.select(TrafficSource.Device(id))
            workspaces.requestClose(id)
            val finalRoster = if (reconnects) listOf(connected) else emptyList()
            if (reconnects) workspaces.updateRoster(finalRoster, workspaces.revision)
            assertEquals(reconnects, workspaces.confirmation?.reconnected)

            val expected = if (reconnects) RuntimeRequest.Capture(source, RuntimeCaptureAction.CLEAR)
                else RuntimeRequest.CloseDevice(device.id)
            var cleared: RuntimeTrafficSource? = null
            var completion: Result<Unit>? = null
            suspend {
                workspaces.confirmClose(
                    runtime = KNetRuntimeClient { command ->
                        assertEquals<RuntimeRequest>(expected, command)
                        RuntimeReply.State(RuntimeState(RuntimeCaptureState.STOPPED, devices = finalRoster))
                    },
                    onTrafficCleared = { cleared = it },
                )
            }.startCoroutine(Continuation(EmptyCoroutineContext) { completion = it })
            assertNotNull(completion).getOrThrow()
            assertEquals(source, cleared)
            assertEquals(if (reconnects) source else RuntimeTrafficSource(), workspaces.source)
            assertNull(workspaces.confirmation)
        }
    }
}
