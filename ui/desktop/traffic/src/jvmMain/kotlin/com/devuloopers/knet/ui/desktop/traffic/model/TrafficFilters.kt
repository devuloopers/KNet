package com.devuloopers.knet.ui.desktop.traffic.model

import com.devuloopers.knet.application.contract.traffic.HttpVersionFilter
import com.devuloopers.knet.application.contract.traffic.MethodFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterId
import com.devuloopers.knet.application.contract.traffic.SchemeFilter
import com.devuloopers.knet.application.contract.traffic.StatusFilter
import com.devuloopers.knet.application.contract.traffic.TrafficFilterCriteria
import com.devuloopers.knet.application.contract.traffic.TrafficRecordFilter
import com.devuloopers.knet.application.contract.traffic.TrafficTypeFilter
import com.devuloopers.knet.traffic.model.ExchangeTerminalOutcome
import com.devuloopers.knet.traffic.model.OpaqueSecurityProtocol
import com.devuloopers.knet.traffic.model.OpaqueTransportProtocol
import com.devuloopers.knet.traffic.model.http.ApplicationProtocol
import com.devuloopers.knet.traffic.model.http.HttpMethod
import com.devuloopers.knet.traffic.model.http.HttpScheme
import com.devuloopers.knet.traffic.model.http.HttpStatus
import com.devuloopers.knet.traffic.model.http.StandardApplicationProtocol
import com.devuloopers.knet.traffic.model.http.StandardHttpScheme

/** The active filter snapshot and its optional preset identity for one open Traffic tab. */
data class TrafficTabFilters(
    /** All values shown on the filter bar. */ val criteria: TrafficFilterCriteria = TrafficFilterCriteria(),
    /** The last explicitly applied preset, if the criteria came from one. */ val presetId: SavedTrafficFilterId? = null,
)

/** The user-facing label for the typed semantic category. */
val TrafficTypeFilter.label: String
    get() = when (this) {
        TrafficTypeFilter.ALL -> "All traffic"
        TrafficTypeFilter.DECRYPTED -> "Decrypted"
        TrafficTypeFilter.TLS_TUNNEL -> "TLS tunnel"
        TrafficTypeFilter.OPAQUE_TCP -> "Opaque TCP"
        TrafficTypeFilter.UDP_QUIC -> "UDP / QUIC"
        TrafficTypeFilter.PROTECTED -> "Protected"
        TrafficTypeFilter.FAILED -> "Failed"
    }

/** Returns whether [row] belongs to this semantic category. */
fun TrafficTypeFilter.matches(row: TrafficRowUiState): Boolean = when (this) {
    TrafficTypeFilter.ALL -> true
    TrafficTypeFilter.DECRYPTED -> row.rowKind == TrafficRowKind.HTTP_EXCHANGE
    TrafficTypeFilter.TLS_TUNNEL -> row.opaqueSecurity == OpaqueSecurityProtocol.TLS
    TrafficTypeFilter.OPAQUE_TCP -> row.opaqueTransport == OpaqueTransportProtocol.TCP &&
        row.opaqueSecurity == OpaqueSecurityProtocol.UNKNOWN
    TrafficTypeFilter.UDP_QUIC -> row.opaqueTransport == OpaqueTransportProtocol.UDP ||
        row.opaqueSecurity == OpaqueSecurityProtocol.QUIC
    TrafficTypeFilter.PROTECTED -> row.rowKind == TrafficRowKind.OPAQUE_FLOW &&
        (row.policyAction != null || row.policyRuleId != null)
    TrafficTypeFilter.FAILED -> row.terminalOutcome is ExchangeTerminalOutcome.Failed
}

/** The user-facing label for the selected HTTP version. */
val HttpVersionFilter.label: String
    get() = toCanonicalProtocols().singleOrNull()?.token ?: "Any version"

/** The user-facing label for the selected HTTP method. */
val MethodFilter.label: String get() = if (this == MethodFilter.ALL) "All" else name

/** The user-facing label for a response status family. */
val StatusFilter.label: String
    get() = when (this) {
        StatusFilter.ALL -> "All"
        StatusFilter.STATUS_2XX -> "2xx"
        StatusFilter.STATUS_3XX -> "3xx"
        StatusFilter.STATUS_4XX -> "4xx"
        StatusFilter.STATUS_5XX -> "5xx"
    }

internal val StatusFilter.range: IntRange?
    get() = when (this) {
        StatusFilter.ALL -> null
        StatusFilter.STATUS_2XX -> 200..299
        StatusFilter.STATUS_3XX -> 300..399
        StatusFilter.STATUS_4XX -> 400..499
        StatusFilter.STATUS_5XX -> 500..599
    }

/** Converts the selected method to the canonical index filter. */
fun MethodFilter.toCanonicalMethods(): Set<HttpMethod> = when (this) {
    MethodFilter.ALL -> emptySet()
    else -> setOf(HttpMethod.fromToken(name))
}

/** Converts the selected status family to the canonical index filter. */
fun StatusFilter.toCanonicalStatuses(): Set<HttpStatus> =
    range?.map(::HttpStatus)?.toSet().orEmpty()

/** Converts the presentation category to the canonical index filter. */
fun TrafficTypeFilter.toCanonicalRecordFilter(): TrafficRecordFilter = when (this) {
    TrafficTypeFilter.ALL -> TrafficRecordFilter.ALL
    TrafficTypeFilter.DECRYPTED -> TrafficRecordFilter.DECRYPTED
    TrafficTypeFilter.TLS_TUNNEL -> TrafficRecordFilter.TLS_TUNNEL
    TrafficTypeFilter.OPAQUE_TCP -> TrafficRecordFilter.OPAQUE_TCP
    TrafficTypeFilter.UDP_QUIC -> TrafficRecordFilter.UDP_OR_QUIC
    TrafficTypeFilter.PROTECTED -> TrafficRecordFilter.PROTECTED
    TrafficTypeFilter.FAILED -> TrafficRecordFilter.FAILED
}

/** Converts the selected request scheme to the canonical index filter. */
fun SchemeFilter.toCanonicalSchemes(): Set<HttpScheme> = when (this) {
    SchemeFilter.HTTP -> setOf(HttpScheme.Standard(StandardHttpScheme.HTTP))
    SchemeFilter.HTTPS -> setOf(HttpScheme.Standard(StandardHttpScheme.HTTPS))
    SchemeFilter.ALL -> emptySet()
}

/** Converts the selected negotiated version to the canonical index filter. */
fun HttpVersionFilter.toCanonicalProtocols(): Set<ApplicationProtocol> = when (this) {
    HttpVersionFilter.HTTP_1_0 -> setOf(ApplicationProtocol.Standard(StandardApplicationProtocol.HTTP_1_0))
    HttpVersionFilter.HTTP_1_1 -> setOf(ApplicationProtocol.Standard(StandardApplicationProtocol.HTTP_1_1))
    HttpVersionFilter.HTTP_2 -> setOf(ApplicationProtocol.Standard(StandardApplicationProtocol.HTTP_2))
    HttpVersionFilter.HTTP_3 -> setOf(ApplicationProtocol.Standard(StandardApplicationProtocol.HTTP_3))
    HttpVersionFilter.ALL -> emptySet()
}
