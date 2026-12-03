package com.devuloopers.knet.ui.desktop.traffic.model

import com.devuloopers.knet.application.contract.breakpoint.PendingBreakpoint
import com.devuloopers.knet.application.contract.breakpoint.PendingProtocolMessageBreakpoint
import com.devuloopers.knet.domain.request.descriptor.RequestDescriptor
import com.devuloopers.knet.domain.request.descriptor.RequestKindId
import com.devuloopers.knet.domain.rules.model.BreakpointPhase
import com.devuloopers.knet.traffic.model.ExchangeState
import com.devuloopers.knet.traffic.model.ExchangeTerminalOutcome
import com.devuloopers.knet.traffic.model.ExchangeTimings
import com.devuloopers.knet.traffic.model.HttpExchangeSnapshot
import com.devuloopers.knet.traffic.model.TrafficOrigin
import com.devuloopers.knet.traffic.model.TrafficTerminationReason
import com.devuloopers.knet.traffic.model.OpaqueFlowSnapshot
import com.devuloopers.knet.traffic.model.OpaqueSecurityProtocol
import com.devuloopers.knet.traffic.model.OpaqueTransportProtocol
import com.devuloopers.knet.traffic.model.OpaqueFlowPolicyAction
import com.devuloopers.knet.traffic.model.AppliedNetworkCondition
import com.devuloopers.knet.traffic.model.body.MessageBodyRef
import com.devuloopers.knet.traffic.model.http.RequestTarget
import com.devuloopers.knet.traffic.model.http.ApplicationProtocol
import com.devuloopers.knet.traffic.model.http.HttpScheme
import com.devuloopers.knet.traffic.model.http.StandardHttpScheme
import com.devuloopers.knet.ui.core.foundation.time.KNetDateTime
import kotlin.math.roundToLong

/** Strongly typed breakpoint presentation attached separately from canonical HTTP values. */
sealed interface TrafficInterceptionUiState {
    /** The exchange has no breakpoint presentation marker. */
    data object None : TrafficInterceptionUiState

    /** The exchange is actively suspended and awaiting a user decision. */
    data class Paused(
        val pendingId: String,
        val ruleId: String,
        val phase: BreakpointPhase,
    ) : TrafficInterceptionUiState

    /** The exchange matched at least one breakpoint earlier in this process session. */
    data class Matched(
        val ruleIds: Set<String>,
        val phases: Set<BreakpointPhase>,
    ) : TrafficInterceptionUiState {
        init {
            require(ruleIds.isNotEmpty()) { "A matched interception requires at least one rule ID." }
            require(phases.isNotEmpty()) { "A matched interception requires at least one phase." }
        }
    }
}

/** Traffic row semantic kind used to keep HTTP-only actions away from opaque transport flows. */
enum class TrafficRowKind {
    /** Decrypted or cleartext canonical HTTP exchange. */
    HTTP_EXCHANGE,

    /** Payload-opaque TCP, TLS, UDP, or QUIC transport flow. */
    OPAQUE_FLOW,
}

/**
 * Bounded row metadata owned by the desktop Traffic presentation.
 *
 * Payload bytes and storage paths are intentionally absent. Selection loads canonical details
 * through the application layer under a separate preview budget.
 *
 * @property sequenceNumber One-based ordinal within the currently retained traffic history. Zero
 * is reserved for a provisional breakpoint row that has not reached canonical storage yet.
 * @property method Actual HTTP transport method retained for filters and request behavior.
 * @property displayMethod Protocol-aware method identity rendered in the table, such as `POST` or `GQL`.
 * @property requestKind Semantic request kind used for stable presentation styling.
 * @property rowKind Whether the row represents HTTP semantics or a payload-opaque flow.
 * @property sourceApplicationId Verified source application identity for an opaque flow.
 * @property policyRuleId Stable policy evidence for an opaque flow.
 * @property opaqueSecurity Proven opaque-flow security classification.
 * @property opaqueTransport Transport of an opaque flow.
 * @property offeredApplicationProtocols Bounded ClientHello ALPN tokens for an opaque TLS flow.
 * @property offeredTlsVersions Bounded ClientHello TLS-version tokens for an opaque TLS flow.
 * @property appliedNetworkCondition Network-condition profile/rule evidence selected for this row.
 */
data class TrafficRowUiState(
    val sequenceNumber: Long,
    val transactionId: String,
    val method: String,
    val displayMethod: String = method,
    val requestKind: RequestKindId = RequestKindId.HTTP,
    val rowKind: TrafficRowKind = TrafficRowKind.HTTP_EXCHANGE,
    val sourceApplicationId: String? = null,
    val policyRuleId: String? = null,
    val policyAction: OpaqueFlowPolicyAction? = null,
    val policyGroupId: String? = null,
    /** Retained protected-policy provenance and safe TLS failure reason. */
    val protectionOrigin: com.devuloopers.knet.traffic.model.ProtectionDecisionOrigin? = null,
    /** Diagnostic evidence captured at admission. */
    val inspectionFailureReason: com.devuloopers.knet.traffic.model.InspectionFailureReason? = null,
    /** Proven security classification; no decrypted payload is inferred for opaque records. */
    val opaqueSecurity: OpaqueSecurityProtocol? = null,
    val opaqueTransport: OpaqueTransportProtocol? = null,
    val offeredApplicationProtocols: List<String> = emptyList(),
    val offeredTlsVersions: List<String> = emptyList(),
    val appliedNetworkCondition: AppliedNetworkCondition? = null,
    val scheme: HttpScheme,
    val host: String,
    val path: String,
    val status: Int,
    val statusText: String,
    val protocol: ApplicationProtocol,
    val clientProtocol: ApplicationProtocol = protocol,
    val upstreamProtocol: ApplicationProtocol? = null,
    val connectionId: String? = null,
    val streamId: Long? = null,
    val origin: TrafficOrigin = TrafficOrigin.ProxyClient,
    val timestamp: Long,
    val formattedTimestamp: String,
    val formattedTime: String,
    val transferredBytes: Long,
    val responseBytes: Long,
    val formattedSize: String,
    val dateGroup: String,
    val contentType: String?,
    val timings: ExchangeTimings,
    val terminalOutcome: ExchangeTerminalOutcome? = null,
    /** First observed close evidence; absent in historical/unobserved flows. */
    val closure: com.devuloopers.knet.traffic.model.OpaqueFlowClosure? = null,
    val interception: TrafficInterceptionUiState = TrafficInterceptionUiState.None,
    /** Canonical insertion identity/order; absent for provisional breakpoint rows. */
    val readPoint: com.devuloopers.knet.application.contract.traffic.TrafficReadPoint? = null,
    /** Bounded canonical opaque metadata for immediate policy presentation; contains no payload bytes. */
    val capturedOpaqueFlow: OpaqueFlowSnapshot? = null,
) {
    val fullUrl: String
        get() = when {
            path.startsWith("http://") || path.startsWith("https://") -> path
            host.isBlank() -> path
            else -> "${scheme.token}://$host$path"
        }

    /** Returns a copy decorated by the unified semantic request descriptor. */
    fun withDescriptor(descriptor: RequestDescriptor): TrafficRowUiState = copy(
        displayMethod = descriptor.badgeLabel,
        requestKind = descriptor.kind,
    )
}

/** Maps a canonical payload-opaque flow into a body-free Traffic row. */
fun OpaqueFlowSnapshot.toTrafficRowUiState(sequenceNumber: Long): TrafficRowUiState {
    val durationMillis = completedAtEpochMillis?.minus(startedAtEpochMillis)
    val displayProtocol = when (security) {
        OpaqueSecurityProtocol.TLS -> "TLS tunnel"
        OpaqueSecurityProtocol.QUIC -> "QUIC"
        OpaqueSecurityProtocol.UNKNOWN -> transport.name
    }
    val schemeToken = when (security) {
        OpaqueSecurityProtocol.TLS,
        OpaqueSecurityProtocol.QUIC,
        -> "https"
        OpaqueSecurityProtocol.UNKNOWN -> transport.name.lowercase()
    }
    return TrafficRowUiState(
        sequenceNumber = sequenceNumber,
        transactionId = id.value,
        method = displayProtocol,
        displayMethod = displayProtocol,
        rowKind = TrafficRowKind.OPAQUE_FLOW,
        capturedOpaqueFlow = this,
        scheme = HttpScheme.fromToken(schemeToken),
        host = buildString {
            append(serverName ?: destination.host)
            destination.port?.let { append(':').append(it) }
        },
        path = "Encrypted payload unavailable",
        status = 0,
        statusText = when (terminalOutcome) {
            null -> "Active"
            ExchangeTerminalOutcome.Completed -> "Closed"
            else -> terminalOutcome.toTrafficStatusLabel()
        },
        protocol = ApplicationProtocol.fromToken(displayProtocol),
        clientProtocol = ApplicationProtocol.fromToken(displayProtocol),
        connectionId = connectionId.value,
        timestamp = startedAtEpochMillis,
        formattedTimestamp = KNetDateTime.time(startedAtEpochMillis, includeMilliseconds = true),
        formattedTime = durationMillis?.let { "$it ms" } ?: "-",
        transferredBytes = uploadedBytes + downloadedBytes,
        responseBytes = downloadedBytes,
        formattedSize = formatBytes(uploadedBytes + downloadedBytes),
        dateGroup = KNetDateTime.dateKey(startedAtEpochMillis),
        contentType = null,
        timings = ExchangeTimings(totalMillis = durationMillis),
        terminalOutcome = terminalOutcome,
        sourceApplicationId = sourceApplicationId,
        policyRuleId = policyRuleId,
        policyAction = policyAction,
        policyGroupId = policyGroupId,
        protectionOrigin = protectionOrigin,
        inspectionFailureReason = inspectionFailureReason,
        closure = closure,
        opaqueSecurity = security,
        opaqueTransport = transport,
        offeredApplicationProtocols = offeredApplicationProtocols,
        offeredTlsVersions = offeredTlsVersions,
        appliedNetworkCondition = appliedNetworkCondition,
    )
}

/** Visible status shared by the table and opaque inspector; HTTP request and transport lifetimes stay distinct. */
internal val TrafficRowUiState.displayStatusLabel: String
    get() = when {
        rowKind == TrafficRowKind.OPAQUE_FLOW -> statusText
        status > 0 -> status.toString()
        terminalOutcome != null -> statusText
        formattedTime != "-" -> statusText.ifBlank { "ERR" }
        else -> "In Progress"
    }

/** Capture ended while the source could continue sending and receiving traffic. */
internal val ExchangeTerminalOutcome?.isCapturePaused: Boolean
    get() = this is ExchangeTerminalOutcome.Cancelled && reason == TrafficTerminationReason.Lifecycle.CAPTURE_PAUSED

/** Builds an immediate body-free Traffic projection for a suspended canonical exchange. */
fun PendingBreakpoint.toTrafficRowUiState(
    descriptor: RequestDescriptor? = null,
): TrafficRowUiState {
    val exchange = toTrafficExchangeSnapshot()
    val row = exchange.toTrafficRowUiState().copy(
        status = 0,
        statusText = "In Progress",
        formattedTime = "-",
        interception = TrafficInterceptionUiState.Paused(
            pendingId = id,
            ruleId = ruleId,
            phase = candidate.phase,
        ),
    )
    return descriptor?.let(row::withDescriptor) ?: row
}

/** Builds the canonical metadata available while a breakpoint is still suspended. */
internal fun PendingBreakpoint.toTrafficExchangeSnapshot(): HttpExchangeSnapshot =
    HttpExchangeSnapshot(
        id = candidate.exchangeId,
        request = candidate.request,
        response = candidate.response,
        origin = candidate.origin,
        state = when (candidate.phase) {
            BreakpointPhase.REQUEST -> ExchangeState.REQUEST_COMPLETE
            BreakpointPhase.RESPONSE -> ExchangeState.RESPONSE_COMPLETE
            BreakpointPhase.BOTH -> error("A pending breakpoint cannot use the BOTH phase.")
        },
        startedAtEpochMillis = candidate.startedAtEpochMillis,
    )

/** Builds the canonical parent metadata available while one framed message is suspended. */
internal fun PendingProtocolMessageBreakpoint.toTrafficExchangeSnapshot(): HttpExchangeSnapshot =
    HttpExchangeSnapshot(
        id = candidate.exchangeId,
        request = candidate.request,
        origin = TrafficOrigin.ProxyClient,
        state = ExchangeState.REQUEST_COMPLETE,
        startedAtEpochMillis = candidate.startedAtEpochMillis,
    )

/** Builds an immediate body-free parent row for a suspended framed protocol message. */
fun PendingProtocolMessageBreakpoint.toTrafficRowUiState(
    descriptor: RequestDescriptor? = null,
): TrafficRowUiState = toTrafficExchangeSnapshot()
    .toTrafficRowUiState()
    .copy(
        status = 0,
        statusText = "In Progress",
        formattedTime = "-",
        interception = TrafficInterceptionUiState.Paused(
            pendingId = id,
            ruleId = ruleId,
            phase = candidate.phase,
        ),
    )
    .let { row -> descriptor?.let(row::withDescriptor) ?: row }

/** Maps one canonical exchange metadata snapshot into a body-free Traffic row. */
fun HttpExchangeSnapshot.toTrafficRowUiState(sequenceNumber: Long = 0L): TrafficRowUiState {
    val targetParts = request.head.target.toDisplayTarget(request.head.headers.firstValue("Host"))
    val requestBytes = request.body.observedBytes()
    val responseBytes = response?.body?.observedBytes() ?: 0L
    val transferredBytes = requestBytes + responseBytes
    val totalMillis = timings.totalMillis
    val responseHead = response?.head
    return TrafficRowUiState(
        sequenceNumber = sequenceNumber,
        transactionId = id.value,
        method = request.head.method.token,
        scheme = targetParts.scheme,
        host = targetParts.host,
        path = targetParts.path,
        status = responseHead?.status?.code ?: 0,
        statusText = responseHead?.reasonPhrase?.takeIf { it.isNotBlank() }
            ?: responseHead?.status?.code?.defaultReason()
            ?: terminalOutcome.toTrafficStatusLabel(),
        protocol = responseHead?.protocol ?: request.head.protocol,
        clientProtocol = request.head.protocol,
        upstreamProtocol = responseHead?.protocol,
        connectionId = connectionId?.value,
        streamId = streamId?.value,
        origin = origin,
        timestamp = startedAtEpochMillis,
        formattedTimestamp = KNetDateTime.time(startedAtEpochMillis, includeMilliseconds = true),
        formattedTime = totalMillis?.let { "$it ms" } ?: "-",
        transferredBytes = transferredBytes,
        responseBytes = responseBytes,
        formattedSize = formatBytes(transferredBytes),
        dateGroup = KNetDateTime.dateKey(startedAtEpochMillis),
        contentType = responseHead?.headers?.firstValue("Content-Type")
            ?: request.head.headers.firstValue("Content-Type"),
        timings = timings,
        terminalOutcome = terminalOutcome,
        appliedNetworkCondition = appliedNetworkCondition,
    )
}

/** Stable short label for a terminal outcome; new reasons extend here without changing table code. */
internal fun ExchangeTerminalOutcome?.toTrafficStatusLabel(): String = when (this) {
    ExchangeTerminalOutcome.Completed -> "Completed"
    is ExchangeTerminalOutcome.Dropped -> "Dropped"
    is ExchangeTerminalOutcome.Cancelled -> when (reason) {
        TrafficTerminationReason.Lifecycle.PROXY_STOPPED -> "Proxy Stopped"
        TrafficTerminationReason.Lifecycle.CAPTURE_TARGET_ROTATED -> "Capture Cleared"
        TrafficTerminationReason.Lifecycle.CAPTURE_PAUSED -> "Capture Paused"
        else -> "Cancelled"
    }
    is ExchangeTerminalOutcome.Failed -> when (reason) {
        TrafficTerminationReason.Lifecycle.PROCESS_INTERRUPTED -> "Interrupted"
        TrafficTerminationReason.Lifecycle.PROXY_ENGINE_FAILED -> "Proxy Failed"
        TrafficTerminationReason.Transport.READ_TIMED_OUT,
        TrafficTerminationReason.Transport.WRITE_TIMED_OUT,
        -> "Timed Out"
        TrafficTerminationReason.Transport.DOWNSTREAM_TLS_HANDSHAKE_FAILED -> "TLS Rejected"
        else -> "Failed"
    }
    null -> "Pending"
}

private data class DisplayTarget(val scheme: HttpScheme, val host: String, val path: String)

private fun RequestTarget.toDisplayTarget(hostHeader: String?): DisplayTarget = when (this) {
    is RequestTarget.Absolute -> DisplayTarget(scheme, authority.displayHost(), pathAndQuery)
    is RequestTarget.Origin -> DisplayTarget(
        scheme = HttpScheme.fromToken(
            if (hostHeader?.substringAfterLast(':', "") == "443") "https" else "http",
        ),
        host = hostHeader.orEmpty(),
        path = pathAndQuery,
    )
    is RequestTarget.AuthorityForm -> DisplayTarget(HttpScheme.fromToken("https"), authority.displayHost(), "/")
    RequestTarget.Asterisk -> DisplayTarget(HttpScheme.fromToken("http"), hostHeader.orEmpty(), "*")
    is RequestTarget.Custom -> parseCustomTarget(value, hostHeader)
}

private fun parseCustomTarget(value: String, hostHeader: String?): DisplayTarget {
    val schemeDelimiter = value.indexOf("://")
    if (schemeDelimiter <= 0) {
        return DisplayTarget(HttpScheme.fromToken("http"), hostHeader.orEmpty(), value)
    }
    val scheme = value.substring(0, schemeDelimiter)
    val authorityStart = schemeDelimiter + 3
    val pathStart = value.indexOf('/', authorityStart).let { if (it < 0) value.length else it }
    return DisplayTarget(
        scheme = HttpScheme.fromToken(scheme),
        host = value.substring(authorityStart, pathStart),
        path = value.substring(pathStart).ifBlank { "/" },
    )
}

private fun com.devuloopers.knet.traffic.model.http.Authority.displayHost(): String {
    val formattedHost = if (host.contains(':')) "[$host]" else host
    return port?.let { value -> "$formattedHost:$value" } ?: formattedHost
}

/**
 * Returns the compact authority label used by the Traffic table's Host column.
 *
 * Protocol-default ports are redundant in the table and are omitted. Non-default ports and the
 * complete canonical authority remain available everywhere else.
 */
internal fun String.toTrafficHostLabel(scheme: HttpScheme): String {
    val defaultPort = when (scheme) {
        is HttpScheme.Standard -> when (scheme.value) {
            StandardHttpScheme.HTTP -> 80
            StandardHttpScheme.HTTPS -> 443
        }
        is HttpScheme.Custom -> return this
    }
    val portSuffix = ":$defaultPort"
    return when {
        startsWith('[') && endsWith("]$portSuffix") -> removeSuffix(portSuffix)
        count { character -> character == ':' } == 1 && endsWith(portSuffix) -> removeSuffix(portSuffix)
        else -> this
    }
}

private fun List<com.devuloopers.knet.traffic.model.http.HeaderField>.firstValue(name: String): String? =
    firstOrNull { it.name.value.equals(name, ignoreCase = true) }?.value

private fun MessageBodyRef.observedBytes(): Long = when (this) {
    MessageBodyRef.Empty -> 0L
    is MessageBodyRef.Available -> body.observedBytes
    is MessageBodyRef.Unavailable -> 0L
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "${formatDecimal(bytes / (1024.0 * 1024.0))} MB"
    bytes >= 1024L -> "${formatDecimal(bytes / 1024.0)} KB"
    else -> "$bytes B"
}

private fun formatDecimal(value: Double): String {
    val hundredths = (value * 100.0).roundToLong()
    val whole = hundredths / 100L
    val fraction = hundredths % 100L
    return when {
        fraction == 0L -> whole.toString()
        fraction % 10L == 0L -> "$whole.${fraction / 10L}"
        else -> "$whole.${fraction.toString().padStart(2, '0')}"
    }
}

private fun Int.defaultReason(): String = when (this) {
    100 -> "Continue"
    101 -> "Switching Protocols"
    200 -> "OK"
    201 -> "Created"
    202 -> "Accepted"
    204 -> "No Content"
    301 -> "Moved Permanently"
    302 -> "Found"
    304 -> "Not Modified"
    400 -> "Bad Request"
    401 -> "Unauthorized"
    403 -> "Forbidden"
    404 -> "Not Found"
    408 -> "Request Timeout"
    429 -> "Too Many Requests"
    500 -> "Internal Server Error"
    502 -> "Bad Gateway"
    503 -> "Service Unavailable"
    504 -> "Gateway Timeout"
    else -> "HTTP $this"
}
