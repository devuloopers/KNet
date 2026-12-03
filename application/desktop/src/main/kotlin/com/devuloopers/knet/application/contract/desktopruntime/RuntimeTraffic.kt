package com.devuloopers.knet.application.contract.desktopruntime

import com.devuloopers.knet.application.contract.traffic.TrafficRecordId
import com.devuloopers.knet.traffic.id.BodyId
import com.devuloopers.knet.traffic.id.ConnectionId
import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.traffic.id.OpaqueFlowId
import com.devuloopers.knet.traffic.id.StreamId
import com.devuloopers.knet.traffic.model.*
import com.devuloopers.knet.traffic.model.body.BodyCaptureOutcome
import com.devuloopers.knet.traffic.model.body.BodyRef
import com.devuloopers.knet.traffic.model.body.BodySkipReason
import com.devuloopers.knet.traffic.model.body.MessageBodyRef
import com.devuloopers.knet.traffic.model.http.*
import kotlinx.serialization.Serializable

/** Stable row identity that keeps HTTP and opaque records in distinct namespaces. */
@Serializable
public data class RuntimeTrafficKey(public val value: String, public val opaque: Boolean = false) {
    /** Restores the canonical typed identity used by queries and clipboard operations. */
    public fun toRecordId(): TrafficRecordId =
        if (opaque) TrafficRecordId.Opaque(OpaqueFlowId(value)) else TrafficRecordId.Exchange(ExchangeId(value))

    public companion object {
        /** Projects an exact canonical selection identity onto the local protocol. */
        public fun from(record: TrafficRecordId): RuntimeTrafficKey = when (record) {
            is TrafficRecordId.Exchange -> RuntimeTrafficKey(record.id.value)
            is TrafficRecordId.Opaque -> RuntimeTrafficKey(record.id.value, opaque = true)
        }
    }
}

/** One bounded body range. An absent preview does not imply an empty body. */
@Serializable
public class RuntimeBodyPreview(public val bytes: ByteArray, public val truncated: Boolean) {
    override fun toString(): String = "BodyPreview(size=${bytes.size}, truncated=$truncated)"
}

/** Immutable traffic projections sent to the IDE. Complete body content stays in the runtime. */
@Serializable
public sealed interface RuntimeTrafficRecord {
    /** Exact exchange or opaque-flow identity. */
    public val key: RuntimeTrafficKey
    /** Retained ordinal from canonical storage. */
    public val sequence: Long
    /** Capture timestamp in Unix milliseconds. */
    public val startedAt: Long

    /** HTTP headers, lifecycle, and body references needed by the shared inspector. */
    @Serializable
    public data class Http(
        override val key: RuntimeTrafficKey,
        override val sequence: Long,
        override val startedAt: Long,
        public val method: String,
        public val target: RuntimeRequestTarget,
        public val request: RuntimeMessageHead,
        public val response: RuntimeMessageHead?,
        public val responseStatus: Int?,
        public val responseReason: String?,
        public val connectionId: String?,
        public val streamId: Long?,
        public val origin: String,
        public val state: ExchangeState,
        public val reasonCode: String?,
        public val timings: RuntimeTimings,
    ) : RuntimeTrafficRecord {
        /** Restores the snapshot accepted by the Desktop row and inspector. */
        public fun toSnapshot(): HttpExchangeSnapshot = HttpExchangeSnapshot(
            id = ExchangeId(key.value),
            connectionId = connectionId?.let(::ConnectionId),
            streamId = streamId?.let(::StreamId),
            request = HttpRequestSnapshot(
                head = RequestHead(
                    HttpMethod.fromToken(method), target.toTarget(), ApplicationProtocol.fromToken(request.protocol),
                    request.headers.map(RuntimeHeader::toHeader),
                ),
                body = request.body?.toBody() ?: MessageBodyRef.Empty,
                trailers = request.trailers.map(RuntimeHeader::toHeader),
            ),
            response = response?.let { head ->
                HttpResponseSnapshot(
                    ResponseHead(
                        ApplicationProtocol.fromToken(head.protocol), HttpStatus(requireNotNull(responseStatus)),
                        responseReason, head.headers.map(RuntimeHeader::toHeader),
                    ),
                    head.body?.toBody() ?: MessageBodyRef.Empty,
                    head.trailers.map(RuntimeHeader::toHeader),
                )
            },
            origin = TrafficOrigin.fromToken(origin),
            state = state,
            terminalOutcome = ExchangeTerminalOutcome.fromPersisted(state, reasonCode),
            timings = timings.toTimings(),
            startedAtEpochMillis = startedAt,
        )
    }

    /** Payload-opaque TCP, TLS, QUIC, or UDP metadata needed by the Desktop inspector. */
    @Serializable
    public data class Opaque(
        override val key: RuntimeTrafficKey,
        override val sequence: Long,
        override val startedAt: Long,
        public val connectionId: String,
        public val host: String,
        public val port: Int?,
        public val serverName: String?,
        public val transport: OpaqueTransportProtocol,
        public val security: OpaqueSecurityProtocol,
        public val sourceApplicationId: String?,
        public val ruleId: String?,
        public val action: OpaqueFlowPolicyAction?,
        public val groupId: String?,
        public val protectionOrigin: ProtectionDecisionOrigin?,
        public val inspectionFailure: InspectionFailureReason?,
        public val completedAt: Long?,
        public val uploaded: Long,
        public val downloaded: Long,
        public val state: OpaqueFlowState,
        public val reasonCode: String?,
        public val offeredProtocols: List<String>,
        public val offeredVersions: List<String>,
    ) : RuntimeTrafficRecord {
        /** Restores a flow without exposing payload bytes or body access. */
        public fun toSnapshot(): OpaqueFlowSnapshot = OpaqueFlowSnapshot(
            id = OpaqueFlowId(key.value), connectionId = ConnectionId(connectionId),
            destination = TrafficEndpoint(host, port), serverName = serverName, transport = transport, security = security,
            sourceApplicationId = sourceApplicationId, policyRuleId = ruleId, policyAction = action, policyGroupId = groupId,
            protectionOrigin = protectionOrigin, inspectionFailureReason = inspectionFailure, startedAtEpochMillis = startedAt,
            completedAtEpochMillis = completedAt, uploadedBytes = uploaded, downloadedBytes = downloaded, state = state,
            terminalOutcome = state.toOutcome(reasonCode), offeredApplicationProtocols = offeredProtocols, offeredTlsVersions = offeredVersions,
        )
    }
}

/** Request target forms are kept separate so an IPv6 authority or CONNECT target is never reparsed as a URL. */
@Serializable
public sealed interface RuntimeRequestTarget {
    /** Restores the original HTTP request-target form. */
    public fun toTarget(): RequestTarget

    @Serializable public data class Absolute(public val scheme: String, public val host: String, public val port: Int?, public val path: String) : RuntimeRequestTarget {
        override fun toTarget(): RequestTarget = RequestTarget.Absolute(HttpScheme.fromToken(scheme), Authority(host, port), path)
    }
    @Serializable public data class Origin(public val path: String) : RuntimeRequestTarget {
        override fun toTarget(): RequestTarget = RequestTarget.Origin(path)
    }
    @Serializable public data class AuthorityForm(public val host: String, public val port: Int?) : RuntimeRequestTarget {
        override fun toTarget(): RequestTarget = RequestTarget.AuthorityForm(Authority(host, port))
    }
    @Serializable public data class Custom(public val value: String) : RuntimeRequestTarget {
        override fun toTarget(): RequestTarget = RequestTarget.Custom(value)
    }
    @Serializable public data object Asterisk : RuntimeRequestTarget {
        override fun toTarget(): RequestTarget = RequestTarget.Asterisk
    }
}

/** Message metadata, preserving header ordering and duplicate names. */
@Serializable
public data class RuntimeMessageHead(
    public val protocol: String,
    public val headers: List<RuntimeHeader>,
    public val body: RuntimeBodyRef?,
    public val trailers: List<RuntimeHeader> = emptyList(),
)

/** One captured header field. */
@Serializable
public data class RuntimeHeader(public val name: String, public val value: String) {
    internal fun toHeader(): HeaderField = HeaderField(HeaderName(name), value)
}

/** Observed and stored body sizes plus the opaque identity when bytes are retained. */
@Serializable
public data class RuntimeBodyRef(public val id: String?, public val observed: Long = 0, public val stored: Long = 0) {
    internal fun toBody(): MessageBodyRef = if (id != null) MessageBodyRef.Available(
        BodyRef(BodyId(id), observed, stored, outcome = if (stored == observed) BodyCaptureOutcome.Complete else BodyCaptureOutcome.Truncated(stored)),
    ) else MessageBodyRef.Unavailable(BodyCaptureOutcome.Skipped(BodySkipReason.METADATA_ONLY_POLICY))
}

/** Observed HTTP timing phases, with absent measurements kept absent. */
@Serializable
public data class RuntimeTimings(
    public val dns: Long?, public val connect: Long?, public val tls: Long?, public val firstByte: Long?,
    public val download: Long?, public val total: Long?, public val reused: Boolean,
) {
    internal fun toTimings(): ExchangeTimings = ExchangeTimings(dns, connect, tls, firstByte, download, total, reused)
}

private fun OpaqueFlowState.toOutcome(reason: String?): ExchangeTerminalOutcome? =
    ExchangeTerminalOutcome.fromPersisted(
        when (this) {
            OpaqueFlowState.ACTIVE -> ExchangeState.REQUEST_STREAMING
            OpaqueFlowState.COMPLETED -> ExchangeState.COMPLETED
            OpaqueFlowState.FAILED -> ExchangeState.FAILED
            OpaqueFlowState.DROPPED -> ExchangeState.DROPPED
            OpaqueFlowState.CANCELLED -> ExchangeState.CANCELLED
        },
        reason,
    )
