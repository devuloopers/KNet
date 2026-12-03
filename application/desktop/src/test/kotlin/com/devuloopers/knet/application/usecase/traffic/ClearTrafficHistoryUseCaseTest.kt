package com.devuloopers.knet.application.usecase.traffic

import com.devuloopers.knet.application.contract.traffic.CaptureClearPreparation
import com.devuloopers.knet.application.contract.traffic.CaptureSessionControl
import com.devuloopers.knet.application.contract.traffic.CapturePauseResult
import com.devuloopers.knet.application.contract.traffic.CaptureResumeResult
import com.devuloopers.knet.application.contract.traffic.CaptureSessionState
import com.devuloopers.knet.application.contract.traffic.TrafficMaintenance
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.yield
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Tests ordering at the cross-capability traffic-clear boundary. */
class ClearTrafficHistoryUseCaseTest {
    /** Verifies capture rotates before deletion and the host is notified only on success. */
    @Test
    fun `clear rotates capture before deleting traffic`() = runTest {
        val operations = mutableListOf<String>()
        var storageAvailable = true
        val useCase = ClearTrafficHistoryUseCase(
            captureSessionControl = object : CaptureSessionControl {
                override val captureState: StateFlow<CaptureSessionState> =
                    MutableStateFlow(CaptureSessionState.Inactive)

                override suspend fun pause(): CapturePauseResult = CapturePauseResult.PROXY_INACTIVE

                override suspend fun resume(): CaptureResumeResult = CaptureResumeResult.ProxyInactive

                override suspend fun rotateForTrafficClear(): CaptureClearPreparation {
                    operations += "rotate"
                    return CaptureClearPreparation.CANONICAL_SESSION_ROTATED
                }
            },
            trafficMaintenance = object : TrafficMaintenance {
                override suspend fun clearTerminalTraffic() {
                    operations += "clear"
                    check(storageAvailable)
                }
            },
            historyClearedListener = { operations += "notify" },
        )

        val result = useCase.execute()

        assertEquals(CaptureClearPreparation.CANONICAL_SESSION_ROTATED, result)
        assertEquals(listOf("rotate", "clear", "notify"), operations)

        operations.clear()
        storageAvailable = false
        assertFailsWith<IllegalStateException> { useCase.execute() }
        assertEquals(listOf("rotate", "clear"), operations)
    }

    /** Verifies repeated UI/startup requests cannot overlap rotation and deletion. */
    @Test
    fun `concurrent clear requests are serialized as complete operations`() = runTest {
        var activeOperations = 0
        var maximumActiveOperations = 0
        val useCase = ClearTrafficHistoryUseCase(
            captureSessionControl = object : CaptureSessionControl {
                override val captureState: StateFlow<CaptureSessionState> =
                    MutableStateFlow(CaptureSessionState.Inactive)

                override suspend fun pause(): CapturePauseResult = CapturePauseResult.PROXY_INACTIVE

                override suspend fun resume(): CaptureResumeResult = CaptureResumeResult.ProxyInactive

                override suspend fun rotateForTrafficClear(): CaptureClearPreparation {
                    activeOperations += 1
                    maximumActiveOperations = maxOf(maximumActiveOperations, activeOperations)
                    yield()
                    return CaptureClearPreparation.CANONICAL_SESSION_INACTIVE
                }
            },
            trafficMaintenance = object : TrafficMaintenance {
                override suspend fun clearTerminalTraffic() {
                    yield()
                    activeOperations -= 1
                }
            },
        )

        listOf(async { useCase.execute() }, async { useCase.execute() }).awaitAll()

        assertEquals(1, maximumActiveOperations)
        assertEquals(0, activeOperations)
    }
}
