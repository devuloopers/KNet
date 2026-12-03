package com.devuloopers.knet.data.desktop.inspection

import com.devuloopers.knet.application.coordinator.inspection.SemanticInspectionScheduler
import com.devuloopers.knet.application.contract.traffic.TrafficSessionCatalog
import com.devuloopers.knet.core.logger.KNetLogger
import com.devuloopers.knet.storage.database.KNetDatabase
import com.devuloopers.knet.traffic.id.CaptureSessionId
import com.devuloopers.knet.traffic.id.ExchangeId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * Desktop lifecycle owner that batches capture invalidations and inspects changed exchanges.
 * It runs outside the proxy event loops and discards its inspection state when the session changes.
 *
 * @param sessionCatalog Identifies the visible capture session.
 * @param database Provides indexed candidate reads and committed exchange invalidations.
 * @param scheduler Loads and inspects exchange details under the application read budget.
 * @param nowMillis Supplies timestamps for completed inspection annotations.
 */
class DesktopSemanticInspectionRuntime(
    sessionCatalog: TrafficSessionCatalog,
    private val database: KNetDatabase,
    private val scheduler: SemanticInspectionScheduler,
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dao = database.canonicalCaptureDao()

    init {
        scope.launch {
            sessionCatalog.latestSessionId
                .distinctUntilChanged()
                .collectLatest { sessionId ->
                    if (sessionId == null) return@collectLatest
                    val inspectedStates = mutableMapOf<String, String>()
                    database.invalidationTracker.createFlow("traffic_exchanges")
                        .conflate()
                        .collect {
                            // Let closely spaced head/body/terminal commits settle into a single scan.
                            delay(INSPECTION_BATCH_DELAY_MILLIS)
                            inspectRecent(sessionId, inspectedStates)
                        }
                }
        }
    }

    private suspend fun inspectRecent(sessionId: CaptureSessionId, inspectedStates: MutableMap<String, String>) {
        try {
            val candidates = dao.getRecentInspectionCandidates(sessionId.value, MAX_RECENT_EXCHANGES)
            inspectedStates.keys.retainAll(candidates.mapTo(HashSet(candidates.size)) { it.id })
            val pending = candidates.asSequence()
                .filter { inspectedStates[it.id] != it.state }
                .chunked(MAX_SCHEDULED_INSPECTIONS)
            for (batch in pending) {
                coroutineScope {
                    batch.map { candidate ->
                        async { scheduler.inspect(sessionId, ExchangeId(candidate.id), nowMillis()) }
                    }.awaitAll()
                }
                batch.forEach { inspectedStates[it.id] = it.state }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            KNetLogger.warn("SemanticInspectionRuntime") {
                "Semantic inspection cycle failed safely: ${failure::class.simpleName}"
            }
        }
    }

    /** Cancels observation and outstanding inspections before the runtime releases storage. */
    override fun close() = scope.cancel()

    private companion object {
        private const val INSPECTION_BATCH_DELAY_MILLIS = 100L
        private const val MAX_RECENT_EXCHANGES = 1_000
        private const val MAX_SCHEDULED_INSPECTIONS = 4
    }
}
