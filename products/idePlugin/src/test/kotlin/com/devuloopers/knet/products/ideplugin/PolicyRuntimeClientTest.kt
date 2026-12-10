package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.desktopruntime.RuntimePolicyCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimePolicyResult
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.application.contract.networkconditions.NetworkConditionRuntimeSnapshot
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import com.devuloopers.knet.identity.RegisteredDeviceId
import com.devuloopers.knet.ui.desktop.networkconditions.model.NetworkThroughputSampler
import kotlinx.coroutines.flow.first
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PolicyRuntimeClientTest {
    @Test
    fun `the graph reads rates for the selected device without borrowing a different workspace's sample`() {
        var completion: Result<Unit>? = null
        suspend { verifyScopedSamples() }.startCoroutine(Continuation(EmptyCoroutineContext) { completion = it })
        assertNotNull(completion).getOrThrow()
    }

    private suspend fun verifyScopedSamples() {
        val phone = PolicyWorkspace.Device(RegisteredDeviceId("phone"))
        val tablet = PolicyWorkspace.Device(RegisteredDeviceId("tablet"))
        val requested = mutableListOf<PolicyWorkspace>()
        val samples = mapOf<PolicyWorkspace, ArrayDeque<NetworkConditionRuntimeSnapshot>>(
            phone to ArrayDeque(listOf(
                NetworkConditionRuntimeSnapshot(sampledAtNanos = 1_000_000_000L),
                NetworkConditionRuntimeSnapshot(sampledAtNanos = 2_000_000_000L, downloadedBytes = 12_500, uploadedBytes = 2_500),
            )),
            tablet to ArrayDeque(listOf(
                NetworkConditionRuntimeSnapshot(sampledAtNanos = 3_000_000_000L, downloadedBytes = 700),
            )),
        )
        val client = PolicyRuntimeClient(KNetRuntimeClient { request ->
            when (val command = (request as RuntimeRequest.Policy).command) {
                is RuntimePolicyCommand.Snapshot -> RuntimeReply.Policy(RuntimePolicyResult.Unchanged)
                is RuntimePolicyCommand.WorkspaceNetworkTelemetry -> {
                    requested += command.workspace
                    RuntimeReply.Policy(RuntimePolicyResult.Telemetry(samples.getValue(command.workspace).removeFirst()))
                }
                else -> error("Unexpected policy command: $command")
            }
        })
        val phoneSamples = client.telemetry.observeWorkspace(phone)
        val tabletSamples = client.telemetry.observeWorkspace(tablet)
        assertEquals(0L, phoneSamples.first().sampledAtNanos)
        client.refresh()
        assertTrue(requested.isEmpty())
        val sampler = NetworkThroughputSampler()
        client.refresh(phone)
        assertNull(sampler.accept(phoneSamples.first()))
        client.refresh(phone)
        val history = assertNotNull(sampler.accept(phoneSamples.first()))
        assertTrue(history.currentSampleIsValid)
        assertEquals(100_000L, history.currentDownloadBitsPerSecond)
        assertEquals(20_000L, history.currentUploadBitsPerSecond)
        assertEquals(0L, tabletSamples.first().sampledAtNanos)
        assertEquals(0L, client.telemetry.snapshot.value.sampledAtNanos)

        client.refresh(tablet)
        assertEquals(700L, tabletSamples.first().downloadedBytes)
        assertEquals(0L, phoneSamples.first().sampledAtNanos)
        assertEquals(listOf<PolicyWorkspace>(phone, phone, tablet), requested)
    }
}
