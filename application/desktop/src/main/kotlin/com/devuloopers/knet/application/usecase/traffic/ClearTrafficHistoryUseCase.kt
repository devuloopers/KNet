package com.devuloopers.knet.application.usecase.traffic

import com.devuloopers.knet.application.contract.traffic.CaptureClearPreparation
import com.devuloopers.knet.application.contract.traffic.CaptureSessionControl
import com.devuloopers.knet.application.contract.traffic.TrafficMaintenance
import com.devuloopers.knet.application.contract.traffic.TrafficSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Receives completion of a successful history clear so a host can schedule follow-up maintenance. */
public fun interface TrafficHistoryClearedListener {
    /** Schedules maintenance without delaying the clear or accessing the cleared history. */
    public fun onTrafficHistoryCleared()
}

/**
 * Clears stored traffic without stopping the proxy or closing connected client transports.
 *
 * Capture rotation completes first. If deletion later fails, the previous terminal session remains
 * retryable and the replacement session continues capturing without a dual-writer interval.
 *
 * @param captureSessionControl Rotates capture ownership before history is deleted.
 * @param trafficMaintenance Removes terminal records for the requested source.
 * @param historyClearedListener Optional host notification after the delete completes successfully.
 */
public class ClearTrafficHistoryUseCase(
    private val captureSessionControl: CaptureSessionControl,
    private val trafficMaintenance: TrafficMaintenance,
    private val historyClearedListener: TrafficHistoryClearedListener? = null,
) {
    private val operationMutex = Mutex()

    /**
     * Rotates capture ownership when necessary and then clears only terminal traffic storage.
     *
     * @return Capture preparation performed before deletion.
     */
    public suspend fun execute(source: TrafficSource = TrafficSource.All): CaptureClearPreparation = operationMutex.withLock {
        val preparation = if (source == TrafficSource.All) captureSessionControl.rotateForTrafficClear()
            else captureSessionControl.rotateForSourceTrafficClear()
        trafficMaintenance.clearSourceTraffic(source)
        historyClearedListener?.onTrafficHistoryCleared()
        preparation
    }
}
