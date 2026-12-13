package com.devuloopers.knet.data.desktop.capture

import com.devuloopers.knet.application.contract.traffic.BodyChunk
import com.devuloopers.knet.application.contract.traffic.BodyRange
import com.devuloopers.knet.application.contract.traffic.BodyStore
import com.devuloopers.knet.application.contract.traffic.TrafficArrivalCheckpoint
import com.devuloopers.knet.application.contract.traffic.TrafficArrivals
import com.devuloopers.knet.application.contract.traffic.TrafficReadPoint
import com.devuloopers.knet.application.contract.traffic.TrafficRecordId
import com.devuloopers.knet.application.contract.traffic.TrafficGeneration
import com.devuloopers.knet.application.contract.traffic.OpaqueTrafficPageItem
import com.devuloopers.knet.application.contract.traffic.TrafficFacetCounts
import com.devuloopers.knet.application.contract.traffic.TrafficFacetQuery
import com.devuloopers.knet.application.contract.traffic.TrafficFacetReader
import com.devuloopers.knet.application.contract.traffic.TrafficCaptureSequence
import com.devuloopers.knet.application.contract.traffic.TrafficHistorySequence
import com.devuloopers.knet.application.contract.traffic.TrafficPage
import com.devuloopers.knet.application.contract.traffic.TrafficPageCursor
import com.devuloopers.knet.application.contract.traffic.TrafficPageItem
import com.devuloopers.knet.application.contract.traffic.TrafficPageQuery
import com.devuloopers.knet.application.contract.traffic.TrafficQuery
import com.devuloopers.knet.application.contract.traffic.TrafficRecordFilter
import com.devuloopers.knet.application.contract.traffic.TrafficSource
import com.devuloopers.knet.application.contract.traffic.TrafficSortDirection
import com.devuloopers.knet.storage.capture.dao.CanonicalCaptureDao
import com.devuloopers.knet.storage.capture.entity.CanonicalExchangeEntity
import com.devuloopers.knet.storage.capture.entity.OpaqueFlowEntity
import com.devuloopers.knet.traffic.id.BodyId
import com.devuloopers.knet.traffic.id.CaptureSessionId
import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.traffic.id.OpaqueFlowId
import com.devuloopers.knet.traffic.model.OpaqueFlowSnapshot
import com.devuloopers.knet.traffic.model.HttpExchangeSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet

/**
 * Indexed canonical [TrafficQuery] over current exchange/body metadata.
 *
 * A null configured session permits a query across every retained capture session. This remains an
 * internal storage implementation detail; application callers express scope through [TrafficPageQuery].
 */
internal class CanonicalTrafficQueryAdapter(
    private val sessionId: CaptureSessionId?,
    private val dao: CanonicalCaptureDao,
    private val bodyStore: BodyStore,
    private val currentGeneration: () -> Long = { 0L },
) : TrafficQuery, TrafficFacetReader {
    private val observedGeneration = MutableStateFlow(0L)

    override val generations: Flow<TrafficGeneration> = sessionId?.let { configuredSessionId ->
        flow {
            combine(
                dao.observeExchangeChangeScalar(configuredSessionId.value),
                dao.observeOpaqueFlowChangeScalar(configuredSessionId.value),
            ) { exchangeScalar, opaqueScalar -> exchangeScalar + opaqueScalar }.collect {
                emit(TrafficGeneration(configuredSessionId, observedGeneration.updateAndGet { value -> value + 1L }))
            }
        }
    } ?: emptyFlow()

    override suspend fun query(query: TrafficPageQuery): TrafficPage = withContext(Dispatchers.IO) {
        if (sessionId != null && query.sessionId != null && query.sessionId != sessionId) {
            return@withContext TrafficPage(
                items = emptyList(),
                nextCursor = null,
                totalCount = 0L,
                generation = currentGenerationValue(),
            )
        }
        // Sample both tables together, then cap every count and page at that insertion boundary.
        // A deleted highest row must not make the caller's acknowledged identity move backwards.
        val sampled = dao.getTrafficArrivalCheckpoint()
        val checkpoint = TrafficArrivalCheckpoint(
            maxOf(sampled.exchanges, query.arrivalsAfter?.exchanges ?: 0, query.seenThrough?.observedAt?.exchanges ?: 0),
            maxOf(sampled.opaqueFlows, query.arrivalsAfter?.opaqueFlows ?: 0, query.seenThrough?.observedAt?.opaqueFlows ?: 0),
        )
        val window = query.windowThrough?.let { frozen ->
            TrafficArrivalCheckpoint(minOf(frozen.exchanges, checkpoint.exchanges), minOf(frozen.opaqueFlows, checkpoint.opaqueFlows))
        } ?: checkpoint
        val selectedSessionId = query.sessionId ?: sessionId
        val scope = query.cursorScope()
        val suppliedCursor = query.cursor?.let { CanonicalTrafficCursorCodec.decode(it, query.direction, scope) }
        val cursor = suppliedCursor ?: (query.newerThan ?: query.olderThan)?.let { point ->
            CanonicalPageKey(point.startedAtEpochMillis, point.recordId.storageKey(), 0, query.direction, scope)
        }
        val methods = query.methods.map { it.token }.ifEmpty { listOf(UNUSED_METHOD) }
        val statuses = query.statuses.map { it.code }.ifEmpty { listOf(UNUSED_STATUS) }
        val schemes = query.schemes.map { it.token }.ifEmpty { listOf(UNUSED_SCHEME) }
        val protocols = query.protocols.map { it.token }.ifEmpty { listOf(UNUSED_PROTOCOL) }
        val searchPattern = query.searchContains?.takeIf { it.isNotBlank() }?.let(::escapedContainsPattern)
        val filterMethods = if (query.methods.isEmpty()) 0 else 1
        val filterStatuses = if (query.statuses.isEmpty()) 0 else 1
        val filterSchemes = if (query.schemes.isEmpty()) 0 else 1
        val filterProtocols = if (query.protocols.isEmpty()) 0 else 1
        val includeHttpExchanges = query.recordFilter == TrafficRecordFilter.ALL ||
            query.recordFilter == TrafficRecordFilter.DECRYPTED ||
            query.recordFilter == TrafficRecordFilter.FAILED
        val includeOpaqueFlows = query.recordFilter != TrafficRecordFilter.DECRYPTED &&
            query.methods.isEmpty() && query.statuses.isEmpty() && query.protocols.isEmpty() &&
            (query.schemes.isEmpty() || query.schemes.any { it.token.equals("https", ignoreCase = true) })
        val opaqueRecordFilter = query.recordFilter.name
        suspend fun matchingCount(after: TrafficArrivalCheckpoint, applySeen: Boolean = false): Long {
            val seen = query.seenThrough.takeIf { applySeen }
            val httpCount = if (includeHttpExchanges) {
                dao.countExchangePageMatches(
                    sourceKind = query.source.storageKind(),
                    sourceDeviceId = (query.source as? TrafficSource.Device)?.id?.value,
                    throughSequence = checkpoint.exchanges,
                    afterSequence = after.exchanges,
                    seenAtSequence = seen?.observedAt?.exchanges,
                    seenAtTimestamp = seen?.position?.startedAtEpochMillis,
                    seenAtStableKey = seen?.position?.recordId?.storageKey(),
                    sessionId = selectedSessionId?.value,
                    searchPattern = searchPattern,
                    filterMethods = filterMethods,
                    methods = methods,
                    filterStatuses = filterStatuses,
                    statuses = statuses,
                    filterSchemes = filterSchemes,
                    schemes = schemes,
                    filterProtocols = filterProtocols,
                    protocols = protocols,
                    failedOnly = if (query.recordFilter == TrafficRecordFilter.FAILED) 1 else 0,
                )
            } else {
                0L
            }
            val opaqueCount = if (includeOpaqueFlows) {
                dao.countOpaqueFlowPageMatches(
                    selectedSessionId?.value,
                    searchPattern,
                    opaqueRecordFilter,
                    query.source.storageKind(),
                    (query.source as? TrafficSource.Device)?.id?.value,
                    throughSequence = checkpoint.opaqueFlows,
                    afterSequence = after.opaqueFlows,
                    seenAtSequence = seen?.observedAt?.opaqueFlows,
                    seenAtTimestamp = seen?.position?.startedAtEpochMillis,
                    seenAtStableKey = seen?.position?.recordId?.storageKey(),
                )
            } else {
                0L
            }
            return httpCount + opaqueCount
        }
        val totalCount = suppliedCursor?.totalCount ?: matchingCount(TrafficArrivalCheckpoint())
        val arrivalCount = query.arrivalsAfter?.takeUnless { it == checkpoint }?.let { matchingCount(it, applySeen = true) } ?: 0L
        suspend fun loadExchangeRows(direction: TrafficSortDirection, upper: TrafficArrivalCheckpoint, key: CanonicalPageKey?, limit: Int) = if (!includeHttpExchanges) emptyList() else when (direction) {
            TrafficSortDirection.NEWEST_FIRST -> dao.getNewestExchangeChronologicalPage(
                sourceKind = query.source.storageKind(),
                sourceDeviceId = (query.source as? TrafficSource.Device)?.id?.value,
                throughSequence = upper.exchanges,
                sessionId = selectedSessionId?.value,
                cursorStartedAt = key?.startedAtEpochMillis,
                cursorStableKey = key?.stableKey,
                searchPattern = searchPattern,
                filterMethods = filterMethods,
                methods = methods,
                filterStatuses = filterStatuses,
                statuses = statuses,
                filterSchemes = filterSchemes,
                schemes = schemes,
                filterProtocols = filterProtocols,
                protocols = protocols,
                failedOnly = if (query.recordFilter == TrafficRecordFilter.FAILED) 1 else 0,
                limit = limit,
            )
            TrafficSortDirection.OLDEST_FIRST -> dao.getOldestExchangeChronologicalPage(
                sourceKind = query.source.storageKind(),
                sourceDeviceId = (query.source as? TrafficSource.Device)?.id?.value,
                throughSequence = upper.exchanges,
                sessionId = selectedSessionId?.value,
                cursorStartedAt = key?.startedAtEpochMillis,
                cursorStableKey = key?.stableKey,
                searchPattern = searchPattern,
                filterMethods = filterMethods,
                methods = methods,
                filterStatuses = filterStatuses,
                statuses = statuses,
                filterSchemes = filterSchemes,
                schemes = schemes,
                filterProtocols = filterProtocols,
                protocols = protocols,
                failedOnly = if (query.recordFilter == TrafficRecordFilter.FAILED) 1 else 0,
                limit = limit,
            )
        }
        suspend fun loadOpaqueRows(direction: TrafficSortDirection, upper: TrafficArrivalCheckpoint, key: CanonicalPageKey?, limit: Int) = if (includeOpaqueFlows) {
            when (direction) {
                TrafficSortDirection.NEWEST_FIRST -> dao.getNewestOpaqueFlowChronologicalPage(
                sourceKind = query.source.storageKind(),
                sourceDeviceId = (query.source as? TrafficSource.Device)?.id?.value,
                    throughSequence = upper.opaqueFlows,
                    sessionId = selectedSessionId?.value,
                    cursorStartedAt = key?.startedAtEpochMillis,
                    cursorStableKey = key?.stableKey,
                    searchPattern = searchPattern,
                    recordFilter = opaqueRecordFilter,
                    limit = limit,
                )
                TrafficSortDirection.OLDEST_FIRST -> dao.getOldestOpaqueFlowChronologicalPage(
                sourceKind = query.source.storageKind(),
                sourceDeviceId = (query.source as? TrafficSource.Device)?.id?.value,
                    throughSequence = upper.opaqueFlows,
                    sessionId = selectedSessionId?.value,
                    cursorStartedAt = key?.startedAtEpochMillis,
                    cursorStableKey = key?.stableKey,
                    searchPattern = searchPattern,
                    recordFilter = opaqueRecordFilter,
                    limit = limit,
                )
            }
        } else {
            emptyList()
        }
        val exchangeRows = loadExchangeRows(query.direction, window, cursor, query.limit + 1)
        val opaqueRows = loadOpaqueRows(query.direction, window, cursor, query.limit + 1)
        val comparator = compareBy<CanonicalMergedTrafficRow>(
            CanonicalMergedTrafficRow::startedAtEpochMillis,
            CanonicalMergedTrafficRow::stableKey,
        ).let { base ->
            if (query.direction == TrafficSortDirection.NEWEST_FIRST) base.reversed() else base
        }
        val mergedRows = (
            exchangeRows.map(CanonicalMergedTrafficRow::Exchange) +
                opaqueRows.map(CanonicalMergedTrafficRow::Opaque)
            ).sortedWith(comparator)
        val selectedRows = mergedRows.take(query.limit)
        val latest = if (query.direction == TrafficSortDirection.NEWEST_FIRST && cursor == null && window == checkpoint) {
            mergedRows.firstOrNull()
        } else {
            (loadExchangeRows(TrafficSortDirection.NEWEST_FIRST, checkpoint, null, 1).map(CanonicalMergedTrafficRow::Exchange) +
                loadOpaqueRows(TrafficSortDirection.NEWEST_FIRST, checkpoint, null, 1).map(CanonicalMergedTrafficRow::Opaque))
                .maxWithOrNull(compareBy(CanonicalMergedTrafficRow::startedAtEpochMillis, CanonicalMergedTrafficRow::stableKey))
        }
        val historySequences = selectedRows
            .map(CanonicalMergedTrafficRow::stableKey)
            .takeIf { stableKeys -> stableKeys.isNotEmpty() }
            ?.let { stableKeys -> dao.getTrafficHistorySequences(stableKeys, query.source.storageKind(), (query.source as? TrafficSource.Device)?.id?.value) }
            ?.associate { row -> row.stableKey to row.historySequence }
            .orEmpty()
        val pageExchanges = selectedRows.mapNotNull { row ->
            (row as? CanonicalMergedTrafficRow.Exchange)?.entity
        }
        val pageOpaqueFlows = selectedRows.mapNotNull { row ->
            (row as? CanonicalMergedTrafficRow.Opaque)?.entity
        }
        val bodies = loadBodies(pageExchanges)
        val hasMore = mergedRows.size > query.limit
        TrafficPage(
            items = pageExchanges.map { entity ->
                TrafficPageItem(
                    captureSequence = TrafficCaptureSequence(entity.captureSequence),
                    historySequence = TrafficHistorySequence(
                        checkNotNull(historySequences["http:${entity.id}"]) {
                            "Missing merged Traffic history sequence for HTTP exchange ${entity.id}."
                        },
                    ),
                    exchange = CanonicalCaptureEntityMapper.snapshot(entity, bodies),
                )
            },
            opaqueItems = pageOpaqueFlows.map { flow ->
                OpaqueTrafficPageItem(
                    captureSequence = TrafficCaptureSequence(flow.captureSequence),
                    historySequence = TrafficHistorySequence(
                        checkNotNull(historySequences["opaque:${flow.id}"]) {
                            "Missing merged Traffic history sequence for opaque flow ${flow.id}."
                        },
                    ),
                    flow = CanonicalCaptureEntityMapper.opaqueFlowSnapshot(flow),
                )
            },
            nextCursor = selectedRows.lastOrNull()?.takeIf { hasMore }?.let { row ->
                CanonicalTrafficCursorCodec.encode(
                    CanonicalPageKey(
                        startedAtEpochMillis = row.startedAtEpochMillis,
                        stableKey = row.stableKey,
                        totalCount = totalCount,
                        direction = query.direction,
                        scope = scope,
                    ),
                )
            },
            totalCount = totalCount,
            generation = currentGenerationValue(),
            arrivals = TrafficArrivals(checkpoint, arrivalCount),
            latest = latest?.readPoint(),
        )
    }

    override suspend fun getExchange(exchangeId: ExchangeId): HttpExchangeSnapshot? = withContext(Dispatchers.IO) {
        val entity = dao.getExchange(exchangeId.value) ?: return@withContext null
        CanonicalCaptureEntityMapper.snapshot(entity, loadBodies(listOf(entity)))
    }

    override suspend fun getOpaqueFlow(flowId: OpaqueFlowId): OpaqueFlowSnapshot? = withContext(Dispatchers.IO) {
        dao.getOpaqueFlow(flowId.value)?.let(CanonicalCaptureEntityMapper::opaqueFlowSnapshot)
    }

    override suspend fun queryFacets(query: TrafficFacetQuery): TrafficFacetCounts = withContext(Dispatchers.IO) {
        if (sessionId != null && query.sessionId != null && query.sessionId != sessionId) {
            return@withContext TrafficFacetCounts()
        }
        val selectedSessionId = (query.sessionId ?: sessionId)?.value
        val sourceKind = query.source.storageKind()
        val sourceDeviceId = (query.source as? TrafficSource.Device)?.id?.value
        val searchPattern = query.searchContains?.takeIf(String::isNotBlank)?.let(::escapedContainsPattern)
        val methods = query.methods.map { method -> method.token }.ifEmpty { listOf(UNUSED_METHOD) }
        val statuses = query.statuses.map { status -> status.code }.ifEmpty { listOf(UNUSED_STATUS) }
        val protocols = query.protocols.map { protocol -> protocol.token }.ifEmpty { listOf(UNUSED_PROTOCOL) }
        val row = dao.getTrafficFacetCounts(
            sourceKind = sourceKind,
            sourceDeviceId = sourceDeviceId,
            sessionId = selectedSessionId,
            searchPattern = searchPattern,
            filterMethods = if (query.methods.isEmpty()) 0 else 1,
            methods = methods,
            filterStatuses = if (query.statuses.isEmpty()) 0 else 1,
            statuses = statuses,
            filterProtocols = if (query.protocols.isEmpty()) 0 else 1,
            protocols = protocols,
        )
        val includeOpaqueFlows = query.methods.isEmpty() && query.statuses.isEmpty() && query.protocols.isEmpty()
        val opaqueCount = if (includeOpaqueFlows) {
            dao.countOpaqueFlowPageMatches(
                sessionId = selectedSessionId,
                searchPattern = searchPattern,
                recordFilter = TrafficRecordFilter.ALL.name,
                sourceKind = sourceKind,
                sourceDeviceId = sourceDeviceId,
            )
        } else {
            0L
        }
        val totalCount = row.totalCount + opaqueCount
        val filtersApplied = searchPattern != null || !includeOpaqueFlows
        TrafficFacetCounts(
            totalCount = totalCount,
            httpCount = row.httpCount,
            httpsCount = row.httpsCount + opaqueCount,
            hasSourceTraffic = totalCount > 0 || (filtersApplied &&
                dao.hasTrafficInScope(selectedSessionId, sourceKind, sourceDeviceId)),
        )
    }

    override suspend fun readBody(bodyId: BodyId, range: BodyRange): BodyChunk = bodyStore.readBody(bodyId, range)

    /** Loads all request/response body metadata for a bounded exchange page in one query. */
    private suspend fun loadBodies(entities: List<CanonicalExchangeEntity>) = entities
        .flatMap { entity -> listOfNotNull(entity.requestBodyId, entity.responseBodyId) }
        .distinct()
        .takeIf { it.isNotEmpty() }
        ?.let { bodyIds -> dao.getBodies(bodyIds).associateBy { body -> body.id } }
        ?: emptyMap()

    private fun currentGenerationValue(): Long = maxOf(observedGeneration.value, currentGeneration())

    /** Escapes SQL LIKE metacharacters before adding a contains pattern. */
    private fun escapedContainsPattern(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return "%$escaped%"
    }

    private companion object {
        private const val UNUSED_METHOD = "__KNET_NO_METHOD__"
        private const val UNUSED_STATUS = -1
        private const val UNUSED_SCHEME = "__KNET_NO_SCHEME__"
        private const val UNUSED_PROTOCOL = "__KNET_NO_PROTOCOL__"
    }
}

/** Cursor payload retained only inside the canonical data adapter. */
private data class CanonicalPageKey(
    val startedAtEpochMillis: Long,
    val stableKey: String,
    val totalCount: Long,
    val direction: TrafficSortDirection,
    val scope: String,
)

/** One type-safe row participating in a shared chronological HTTP/opaque merge. */
private sealed interface CanonicalMergedTrafficRow {
    val startedAtEpochMillis: Long
    val stableKey: String

    data class Exchange(val entity: CanonicalExchangeEntity) : CanonicalMergedTrafficRow {
        override val startedAtEpochMillis: Long = entity.startedAtEpochMillis
        override val stableKey: String = "http:${entity.id}"
    }

    data class Opaque(val entity: OpaqueFlowEntity) : CanonicalMergedTrafficRow {
        override val startedAtEpochMillis: Long = entity.startedAtEpochMillis
        override val stableKey: String = "opaque:${entity.id}"
    }
}

/** Versioned opaque cursor codec for canonical keyset pages. */
private object CanonicalTrafficCursorCodec {
    private val base64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

    /** Encodes a page key without leaking its fields through the application API. */
    fun encode(key: CanonicalPageKey): TrafficPageCursor {
        val payload = "$CURSOR_VERSION|${key.direction.name}|${key.startedAtEpochMillis}|" +
            "${key.stableKey}|${key.totalCount}|${key.scope}"
        return TrafficPageCursor(
            base64.encode(payload.encodeToByteArray())
        )
    }

    /** Decodes and validates a cursor against the requested direction. */
    fun decode(cursor: TrafficPageCursor, direction: TrafficSortDirection, scope: String): CanonicalPageKey {
        val payload = runCatching {
            base64.decode(cursor.value).decodeToString()
        }.getOrElse { throw IllegalArgumentException("Invalid canonical traffic cursor.") }
        val components = payload.split('|', limit = 6)
        require(components.size == 6 && components[0] == CURSOR_VERSION) {
            "Unsupported canonical traffic cursor."
        }
        val encodedDirection = runCatching { TrafficSortDirection.valueOf(components[1]) }
            .getOrElse { throw IllegalArgumentException("Invalid canonical traffic cursor direction.") }
        require(encodedDirection == direction) { "Traffic cursor direction does not match the query." }
        val startedAtEpochMillis = components[2].toLongOrNull()
            ?: throw IllegalArgumentException("Invalid canonical traffic cursor timestamp.")
        require(startedAtEpochMillis >= 0L) { "Canonical traffic cursor timestamp must not be negative." }
        val stableKey = components[3]
        require(stableKey.startsWith("http:") || stableKey.startsWith("opaque:")) {
            "Canonical traffic cursor stable key is invalid."
        }
        val totalCount = components[4].toLongOrNull()
            ?: throw IllegalArgumentException("Invalid canonical traffic cursor total count.")
        require(totalCount >= 0L) { "Canonical traffic cursor total count must not be negative." }
        require(components[5] == scope) { "Traffic cursor source or filters do not match the query." }
        return CanonicalPageKey(startedAtEpochMillis, stableKey, totalCount, encodedDirection, scope)
    }

    private const val CURSOR_VERSION = "c4"
}

/** Storage tokens stay inside the data adapter; application callers use the closed source hierarchy. */
internal fun TrafficSource.storageKind(): String = when (this) {
    TrafficSource.All -> "ALL"
    TrafficSource.Other -> "OTHER"
    is TrafficSource.Device -> "DEVICE"
}

/** Prevents reusing a count-bearing keyset cursor with another device, session or set of filters. */
private fun TrafficPageQuery.cursorScope(): String {
    val fields = listOf(source.preferenceKey, sessionId?.value.orEmpty(), searchContains.orEmpty(),
        methods.map { method -> method.token }.sorted().joinToString(","),
        statuses.map { status -> status.code }.sorted().joinToString(","),
        schemes.map { scheme -> scheme.token }.sorted().joinToString(","),
        protocols.map { protocol -> protocol.token }.sorted().joinToString(","), recordFilter.name)
    val framed = fields.joinToString("") { value -> "${value.length}:$value" }
    return Base64.UrlSafe.encode(java.security.MessageDigest.getInstance("SHA-256").digest(framed.encodeToByteArray()))
}

/** Namespaces retain the exact tie-break order used by the merged canonical SQL queries. */
private fun TrafficRecordId.storageKey(): String = when (this) {
    is TrafficRecordId.Exchange -> "http:${id.value}"
    is TrafficRecordId.Opaque -> "opaque:${id.value}"
}

/** Carries only bounded, body-free positioning metadata into the application contract. */
private fun CanonicalMergedTrafficRow.readPoint(): TrafficReadPoint = when (this) {
    is CanonicalMergedTrafficRow.Exchange -> TrafficReadPoint(TrafficRecordId.Exchange(ExchangeId(entity.id)),
        startedAtEpochMillis, TrafficCaptureSequence(entity.captureSequence))
    is CanonicalMergedTrafficRow.Opaque -> TrafficReadPoint(TrafficRecordId.Opaque(OpaqueFlowId(entity.id)),
        startedAtEpochMillis, TrafficCaptureSequence(entity.captureSequence))
}
