package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.contract.desktopruntime.*
import com.devuloopers.knet.application.usecase.traffic.TrafficBodyPreview
import com.devuloopers.knet.traffic.model.HttpExchangeSnapshot
import com.devuloopers.knet.traffic.model.OpaqueFlowSnapshot
import com.devuloopers.knet.traffic.model.body.MessageBodyRef
import com.devuloopers.knet.traffic.model.http.HeaderField
import com.devuloopers.knet.traffic.model.http.RequestTarget

/** Projects canonical metadata for IPC, sending full headers only for the selected detail. */
internal fun HttpExchangeSnapshot.toRuntimeRecord(sequence: Long, detail: Boolean): RuntimeTrafficRecord.Http =
    RuntimeTrafficRecord.Http(
        key = RuntimeTrafficKey(id.value), sequence = sequence, startedAt = startedAtEpochMillis,
        method = request.head.method.token,
        target = when (val target = request.head.target) {
            is RequestTarget.Absolute -> RuntimeRequestTarget.Absolute(
                target.scheme.token, target.authority.host, target.authority.port, target.pathAndQuery,
            )
            is RequestTarget.Origin -> RuntimeRequestTarget.Origin(target.pathAndQuery)
            is RequestTarget.AuthorityForm -> RuntimeRequestTarget.AuthorityForm(target.authority.host, target.authority.port)
            is RequestTarget.Custom -> RuntimeRequestTarget.Custom(target.value)
            RequestTarget.Asterisk -> RuntimeRequestTarget.Asterisk
        },
        request = request.head.headers.toMessageHead(request.head.protocol.token, request.body, request.trailers, detail),
        response = response?.let { it.head.headers.toMessageHead(it.head.protocol.token, it.body, it.trailers, detail) },
        responseStatus = response?.head?.status?.code, responseReason = response?.head?.reasonPhrase,
        connectionId = connectionId?.value, streamId = streamId?.value, origin = origin.token,
        state = state, reasonCode = terminalOutcome?.reason?.code?.value,
        timings = with(timings) { RuntimeTimings(dnsMillis, connectMillis, tlsMillis, firstByteMillis, downloadMillis, totalMillis, connectionReused) },
    )

private fun List<HeaderField>.toMessageHead(
    protocol: String,
    body: MessageBodyRef,
    trailers: List<HeaderField>,
    detail: Boolean,
): RuntimeMessageHead = RuntimeMessageHead(
    protocol = protocol,
    headers = (if (detail) this else filter { it.name.value.equals("Host", true) || it.name.value.equals("Content-Type", true) })
        .map { RuntimeHeader(it.name.value, it.value) },
    body = when (body) {
        MessageBodyRef.Empty -> null
        is MessageBodyRef.Available -> RuntimeBodyRef(body.body.id.value, body.body.observedBytes, body.body.storedBytes)
        is MessageBodyRef.Unavailable -> RuntimeBodyRef(null)
    },
    trailers = if (detail) trailers.map { RuntimeHeader(it.name.value, it.value) } else emptyList(),
)

/** Projects a retained opaque flow without exposing body content. */
internal fun OpaqueFlowSnapshot.toRuntimeRecord(sequence: Long): RuntimeTrafficRecord.Opaque =
    RuntimeTrafficRecord.Opaque(
        key = RuntimeTrafficKey(id.value, opaque = true), sequence = sequence, startedAt = startedAtEpochMillis,
        connectionId = connectionId.value, host = destination.host, port = destination.port, serverName = serverName,
        transport = transport, security = security, sourceApplicationId = sourceApplicationId,
        ruleId = policyRuleId, action = policyAction, groupId = policyGroupId, protectionOrigin = protectionOrigin,
        inspectionFailure = inspectionFailureReason, completedAt = completedAtEpochMillis, uploaded = uploadedBytes,
        downloaded = downloadedBytes, state = state, reasonCode = terminalOutcome?.reason?.code?.value,
        offeredProtocols = offeredApplicationProtocols, offeredVersions = offeredTlsVersions,
    )

/** Preserves the body read limit and the runtime's indication that more bytes remain. */
internal fun TrafficBodyPreview?.toRuntimePreview(): RuntimeBodyPreview? =
    (this as? TrafficBodyPreview.Available)?.let { RuntimeBodyPreview(it.chunk.copyBytes(), !it.chunk.endOfBody) }
