package com.devuloopers.knet.products.desktop.platform

import com.devuloopers.knet.application.usecase.traffic.TrafficHistoryClearedListener
import com.devuloopers.knet.core.logger.KNetLogger
import com.devuloopers.knet.products.desktop.lifecycle.ShutdownAware
import com.sun.jna.Memory
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** Schedules Win32 heap maintenance after cleared history and its UI updates have settled. */
internal class WindowsTrafficMemoryRecovery(
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val optimizeHeap: () -> Unit = ::returnUnusedNativeHeapMemory,
) : TrafficHistoryClearedListener, ShutdownAware {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val cleared = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            cleared.receiveAsFlow().collectLatest {
                delay(10.seconds)
                optimizeHeap()
            }
        }
    }

    override fun onTrafficHistoryCleared() {
        cleared.trySend(Unit)
    }

    override fun close() {
        cleared.close()
        scope.cancel()
    }
}

/** Asks the process allocator to return unused native heap pages. */
private fun returnUnusedNativeHeapMemory() {
    try {
        val setHeapInformation = NativeLibrary.getInstance("kernel32").getFunction("HeapSetInformation")
        // HEAP_OPTIMIZE_RESOURCES_INFORMATION stores the version and flags as DWORDs.
        Memory(8).use { options ->
            options.setInt(0, 1)
            options.setInt(4, 0)
            val optimized = setHeapInformation.invokeInt(arrayOf(Pointer.NULL, HEAP_OPTIMIZE_RESOURCES, options, options.size()))
            if (optimized == 0) {
                KNetLogger.debug("TrafficMemory") { "Windows declined native heap maintenance." }
            }
        }
    } catch (failure: LinkageError) {
        KNetLogger.debug("TrafficMemory") { "Windows heap maintenance is unavailable: ${failure::class.simpleName}." }
    }
}

private const val HEAP_OPTIMIZE_RESOURCES = 3
