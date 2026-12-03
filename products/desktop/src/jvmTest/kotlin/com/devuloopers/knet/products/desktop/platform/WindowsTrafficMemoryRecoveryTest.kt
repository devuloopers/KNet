package com.devuloopers.knet.products.desktop.platform

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** Qualifies memory-maintenance scheduling without calling the platform allocator from unit tests. */
@OptIn(ExperimentalCoroutinesApi::class)
class WindowsTrafficMemoryRecoveryTest {
    /** Multiple clears share one operation after the last clear has settled. */
    @Test
    fun `coalesces rapid clears before asking Windows to reclaim memory`() = runTest {
        var invocations = 0
        val recovery = WindowsTrafficMemoryRecovery(StandardTestDispatcher(testScheduler)) { invocations++ }
        try {
            recovery.onTrafficHistoryCleared()
            advanceTimeBy(6.seconds)
            recovery.onTrafficHistoryCleared()
            advanceTimeBy(9.seconds)
            assertEquals(0, invocations)
            advanceTimeBy(1.seconds)
            runCurrent()
            assertEquals(1, invocations)
        } finally {
            recovery.close()
        }
    }

    /** Shutdown cancels pending maintenance and safely discards further notifications. */
    @Test
    fun `closing cancels scheduled heap maintenance`() = runTest {
        var invocations = 0
        val recovery = WindowsTrafficMemoryRecovery(StandardTestDispatcher(testScheduler)) { invocations++ }
        recovery.onTrafficHistoryCleared()
        runCurrent()
        recovery.close()
        recovery.onTrafficHistoryCleared()
        advanceTimeBy(10.seconds)
        runCurrent()
        assertEquals(0, invocations)
    }
}
