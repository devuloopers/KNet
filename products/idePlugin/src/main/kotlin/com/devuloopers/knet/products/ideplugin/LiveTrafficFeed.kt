package com.devuloopers.knet.products.ideplugin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.devuloopers.knet.application.contract.desktopruntime.*
import com.devuloopers.knet.application.contract.traffic.TrafficReadPoint
import com.devuloopers.knet.domain.workspace.model.TrafficAutoScrollMode
import com.devuloopers.knet.domain.workspace.model.TrafficAutoScrollSettings
import com.devuloopers.knet.ui.desktop.traffic.model.TrafficReadingState
import com.devuloopers.knet.ui.desktop.traffic.model.TrafficRowSelection
import com.devuloopers.knet.ui.desktop.traffic.model.TrafficTabFilters
import com.devuloopers.knet.application.contract.traffic.TrafficFilterCriteria
import com.devuloopers.knet.ui.desktop.traffic.model.TrafficViewport
import com.devuloopers.knet.ui.desktop.traffic.model.TrafficVisibleRows
import com.devuloopers.knet.ui.desktop.traffic.model.nextSeenCheckpoint

/** Tool-window state for one source; all mutations run on the composition dispatcher. */
internal class LiveTrafficFeed(val source: RuntimeTrafficSource, private val runtime: KNetRuntimeClient) {
    var status by mutableStateOf<RuntimeState?>(null)
        private set
    var records by mutableStateOf<List<RuntimeTrafficRecord>>(emptyList())
        private set
    var count by mutableStateOf(0L)
        private set
    var facets by mutableStateOf(RuntimeTrafficFacets())
        private set
    var focus by mutableStateOf<RuntimeTrafficKey?>(null)
    var selection by mutableStateOf(TrafficRowSelection())
    var mutating by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
    var tabFilters by mutableStateOf(TrafficTabFilters())
        private set

    var reading by mutableStateOf(TrafficReadingState())
        private set
    var viewport = TrafficViewport()
    var canLoadMore by mutableStateOf(false)
        private set
    var canLoadNewer by mutableStateOf(false)
        private set
    private var positions = emptyMap<RuntimeTrafficKey, TrafficReadPoint>()
    private var scrollSettings by mutableStateOf(TrafficAutoScrollSettings())
    private var loading = false
    private var filters = RuntimeTrafficFilters()
    private var revision = 0L

    val followsLive: Boolean get() = when (scrollSettings.mode) {
        TrafficAutoScrollMode.SMART -> reading.atTop && !canLoadNewer
        TrafficAutoScrollMode.MANUAL -> scrollSettings.manualEnabled
    }

    fun updateScrollPreferences(settings: TrafficAutoScrollSettings) {
        val previouslyFollowed = followsLive
        scrollSettings = settings
        if (followsLive && !previouslyFollowed) jumpToLatest()
        if (!followsLive && reading.windowThrough == null) reading = reading.copy(windowThrough = reading.observed)
    }

    fun userScrolled(viewport: TrafficViewport) {
        val atTop = viewport.row == 0 && viewport.offset == 0 && !canLoadNewer
        if (atTop == reading.atTop) return
        val previouslyFollowed = followsLive
        reading = reading.copy(atTop = atTop)
        if (!followsLive) reading = reading.copy(windowThrough = reading.windowThrough ?: reading.observed)
        if (followsLive && !previouslyFollowed) jumpToLatest()
    }

    fun viewed(visible: TrafficVisibleRows) {
        if (followsLive) return
        val byId = positions.values.associateBy { RuntimeTrafficKey.from(it.recordId).value }
        val updated = reading.nextSeenCheckpoint(visible.transactionIds.mapNotNull(byId::get)) ?: return
        reading = reading.copy(seenThrough = updated)
    }

    fun jumpToLatest() {
        revision++
        canLoadNewer = false
        reading = reading.copy(
            atTop = true,
            acknowledged = reading.observed,
            windowThrough = null,
            seenThrough = null,
            newCount = 0,
        )
        replaceOnRefresh = true
    }

    private var replaceOnRefresh = false

    /** Replaces the six working criteria as one change for this feed's source. */
    fun replaceTabFilters(filters: TrafficTabFilters) {
        tabFilters = filters
    }

    /** Updates one toolbar field while preserving the other fields owned by this source. */
    fun editTabFilters(transform: (TrafficFilterCriteria) -> TrafficFilterCriteria) {
        tabFilters = tabFilters.copy(criteria = transform(tabFilters.criteria))
    }

    suspend fun applyFilters(next: RuntimeTrafficFilters) {
        if (filters == next) return
        filters = next
        revision++
        resetHistory()
        refresh()
    }

    suspend fun refresh(loadHistory: Boolean = true) = refresh(loadHistory, duringMutation = false)

    private suspend fun refresh(loadHistory: Boolean, duringMutation: Boolean) {
        if (mutating && !duringMutation) return
        val started = revision
        val stateReply = runtime.request(RuntimeRequest.Status(source))
        if (started != revision || (mutating && !duringMutation)) return
        if (stateReply !is RuntimeReply.State) {
            status = null
            error = "KNet runtime unavailable. Reconnecting…"
            return
        }
        if (status == null) error = null
        status = stateReply.value
        if (!loadHistory) return
        val result = runtime.request(pageRequest())
        if (started == revision && (!mutating || duringMutation) && !loading && result is RuntimeReply.Traffic) {
            mergeLatest(result)
        }
    }

    /** Drops the visible and paged history after a successful workspace-level clear. */
    fun historyCleared() {
        revision++
        resetHistory()
    }

    suspend fun loadMore() {
        if (!canLoadMore || loading || mutating) return
        loadAdjacent(newer = false)
    }

    suspend fun loadNewer() {
        if (!canLoadNewer || followsLive || loading || mutating) return
        loadAdjacent(newer = true)
    }

    private suspend fun loadAdjacent(newer: Boolean) {
        val edge = (if (newer) records.firstOrNull() else records.lastOrNull()) ?: return
        val anchor = positions[edge.key] ?: return
        loading = true
        val started = revision
        try {
            val result = runtime.request(pageRequest(anchor.takeUnless { newer }, anchor.takeIf { newer }))
            if (started == revision && result is RuntimeReply.Traffic) {
                val combined = (result.rows + records).distinctBy { it.key }
                val allPositions = positions + result.positionIndex()
                val ordered = combined.sortedByDescending { allPositions[it.key] }
                val evicted = combined.size > MAX_LOADED_ROWS
                setWindow(if (newer) ordered.take(MAX_LOADED_ROWS) else ordered.takeLast(MAX_LOADED_ROWS), allPositions)
                if (newer) {
                    canLoadNewer = result.nextCursor != null
                    canLoadMore = canLoadMore || evicted
                } else {
                    canLoadMore = result.nextCursor != null
                    canLoadNewer = canLoadNewer || evicted
                }
            }
        } finally {
            loading = false
        }
    }

    /** Applies the capture action and reports whether the Desktop runtime accepted it. */
    suspend fun capture(action: RuntimeCaptureAction): Boolean {
        if (mutating) return false
        mutating = true
        revision++
        error = null
        return try {
            val succeeded = when (val result = runtime.request(RuntimeRequest.Capture(source, action))) {
                is RuntimeReply.State -> {
                    status = result.value
                    if (action == RuntimeCaptureAction.CLEAR) resetHistory()
                    true
                }
                is RuntimeReply.Error -> {
                    error = when (action) {
                        RuntimeCaptureAction.START -> "KNet could not start capture."
                        RuntimeCaptureAction.PAUSE -> "KNet could not pause capture."
                        RuntimeCaptureAction.CLEAR -> "KNet could not clear this traffic."
                    }
                    false
                }
                else -> {
                    error = "KNet received an unexpected capture reply."
                    false
                }
            }
            refresh(loadHistory = true, duringMutation = true)
            succeeded
        } finally {
            mutating = false
        }
    }

    private fun resetHistory() {
        records = emptyList()
        positions = emptyMap()
        count = 0
        facets = RuntimeTrafficFacets()
        canLoadMore = false
        canLoadNewer = false
        replaceOnRefresh = false
        focus = null
        selection = TrafficRowSelection()
        reading = TrafficReadingState(jumpRevision = reading.jumpRevision + 1)
        viewport = TrafficViewport()
    }

    private fun mergeLatest(result: RuntimeReply.Traffic) {
        val oldWindow = records
        val nextPositions = result.positionIndex()
        val arrivals = result.arrivals
        if (arrivals != null) {
            val acknowledge = followsLive || reading.acknowledged == null || replaceOnRefresh
            reading = reading.copy(
                observed = arrivals.checkpoint,
                acknowledged = if (acknowledge) arrivals.checkpoint else reading.acknowledged,
                newCount = if (acknowledge) 0 else arrivals.count,
                latest = result.latest,
                windowThrough = if (followsLive) null else reading.windowThrough ?: arrivals.checkpoint,
            )
        }
        if (canLoadNewer && !replaceOnRefresh) {
            val refreshed = result.rows.associateBy { it.key }
            setWindow(oldWindow.map { refreshed[it.key] ?: it }, positions + nextPositions)
        } else {
            val overlaps = result.rows.any { it.key in positions }
            val previous = if (replaceOnRefresh || !overlaps || result.nextCursor == null || result.count < count)
                emptyList() else oldWindow
            val ordered = (result.rows + previous).distinctBy { it.key }
            setWindow(ordered.take(MAX_LOADED_ROWS), positions + nextPositions)
            canLoadMore = result.nextCursor != null && result.count > records.size
        }
        if (replaceOnRefresh) reading = reading.copy(jumpRevision = reading.jumpRevision + 1)
        replaceOnRefresh = false
        count = result.count
        result.facets?.let { facets = it }
    }

    private fun pageRequest(older: TrafficReadPoint? = null, newer: TrafficReadPoint? = null) = RuntimeRequest.Page(
        source = source,
        filters = filters,
        window = RuntimeTrafficWindow(older, newer, reading.acknowledged,
            reading.windowThrough.takeUnless { followsLive || replaceOnRefresh }, reading.seenThrough),
    )

    private fun RuntimeReply.Traffic.positionIndex() = positions.associateBy { RuntimeTrafficKey.from(it.recordId) }

    private fun setWindow(next: List<RuntimeTrafficRecord>, allPositions: Map<RuntimeTrafficKey, TrafficReadPoint>) {
        records = next
        positions = records.mapNotNull { row -> allPositions[row.key]?.let { row.key to it } }.toMap()
        if (records.none { it.key == focus }) focus = records.firstOrNull()?.key
        selection = selection.initialize(focus?.toRecordId())
    }

    private companion object {
        const val MAX_LOADED_ROWS = 600
    }
}
