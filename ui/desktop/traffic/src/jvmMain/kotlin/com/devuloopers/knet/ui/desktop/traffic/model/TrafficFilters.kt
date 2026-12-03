package com.devuloopers.knet.ui.desktop.traffic.model

import com.devuloopers.knet.application.contract.traffic.TrafficRecordFilter
import com.devuloopers.knet.traffic.model.ExchangeTerminalOutcome
import com.devuloopers.knet.traffic.model.OpaqueSecurityProtocol
import com.devuloopers.knet.traffic.model.OpaqueTransportProtocol
import com.devuloopers.knet.traffic.model.http.ApplicationProtocol
import com.devuloopers.knet.traffic.model.http.HttpMethod
import com.devuloopers.knet.traffic.model.http.HttpScheme
import com.devuloopers.knet.traffic.model.http.HttpStatus
import com.devuloopers.knet.traffic.model.http.StandardApplicationProtocol
import com.devuloopers.knet.traffic.model.http.StandardHttpScheme

/** Semantic Traffic row filter spanning decrypted exchanges and payload-opaque flows. */
enum class TrafficTypeFilter(val label: String) {
    ALL("All traffic"),
    DECRYPTED("Decrypted"),
    TLS_TUNNEL("TLS tunnel"),
    OPAQUE_TCP("Opaque TCP"),
    UDP_QUIC("UDP / QUIC"),
    PROTECTED("Protected"),
    FAILED("Failed"),
    ;

    /** Returns whether [row] belongs to this semantic category. */
    fun matches(row: TrafficRowUiState): Boolean = when (this) {
        ALL -> true
        DECRYPTED -> row.rowKind == TrafficRowKind.HTTP_EXCHANGE
        TLS_TUNNEL -> row.opaqueSecurity == OpaqueSecurityProtocol.TLS
        OPAQUE_TCP -> row.opaqueTransport == OpaqueTransportProtocol.TCP &&
            row.opaqueSecurity == OpaqueSecurityProtocol.UNKNOWN
        UDP_QUIC -> row.opaqueTransport == OpaqueTransportProtocol.UDP ||
            row.opaqueSecurity == OpaqueSecurityProtocol.QUIC
        PROTECTED -> row.rowKind == TrafficRowKind.OPAQUE_FLOW &&
            (row.policyAction != null || row.policyRuleId != null)
        FAILED -> row.terminalOutcome is ExchangeTerminalOutcome.Failed
    }
}

/** Request-scheme filter kept separate from the negotiated HTTP version. */
enum class SchemeFilter(val label: String) {
    ALL("All"),
    HTTP("HTTP"),
    HTTPS("HTTPS"),
}

/** HTTP application-version filter matching either observed proxy connection leg. */
enum class HttpVersionFilter(val label: String) {
    ALL("Any version"),
    HTTP_1_0("HTTP/1.0"),
    HTTP_1_1("HTTP/1.1"),
    HTTP_2("HTTP/2"),
    HTTP_3("HTTP/3"),
}

/** HTTP method choices owned by the Traffic presentation. */
enum class MethodFilter(val label: String) {
    ALL("All"),
    GET("GET"),
    POST("POST"),
    PUT("PUT"),
    PATCH("PATCH"),
    DELETE("DELETE"),
    HEAD("HEAD"),
    OPTIONS("OPTIONS"),
}

/** HTTP response-status ranges owned by the Traffic presentation. */
enum class StatusFilter(val label: String, val range: IntRange? = null) {
    ALL("All"),
    STATUS_2XX("2xx", 200..299),
    STATUS_3XX("3xx", 300..399),
    STATUS_4XX("4xx", 400..499),
    STATUS_5XX("5xx", 500..599),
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
