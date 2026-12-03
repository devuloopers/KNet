package com.devuloopers.knet.application.usecase.traffic

import com.devuloopers.knet.application.contract.apistudio.CapturedApiStudioMessage
import com.devuloopers.knet.application.contract.apistudio.CapturedApiStudioRequest
import com.devuloopers.knet.application.contract.traffic.ProtocolMessagePageQuery
import com.devuloopers.knet.domain.request.descriptor.RequestDescriptorBody
import com.devuloopers.knet.domain.request.descriptor.RequestDescriptorInput
import com.devuloopers.knet.domain.request.descriptor.RequestKindId
import com.devuloopers.knet.domain.request.usecase.DescribeRequestUseCase
import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.traffic.model.http.HeaderField
import com.devuloopers.knet.traffic.model.http.HeaderName
import kotlinx.coroutines.CancellationException

/** Prepares the canonical replay draft and recoverable authored messages without silently truncating payloads. */
public suspend fun PrepareCapturedNetworkRequestUseCase.prepareApiStudioRequest(
    id: ExchangeId,
    describe: DescribeRequestUseCase,
    messages: QueryProtocolMessagesUseCase,
    bodies: LoadProtocolMessageBodyUseCase,
): CapturedApiStudioRequest? {
    val spec = (execute(id) as? PrepareCapturedNetworkRequestResult.Found)?.spec ?: return null
    val bytes = spec.bodyPayload.encodeToByteArray()
    val limit = RequestDescriptorBody.MAXIMUM_BYTES
    val descriptor = describe.execute(RequestDescriptorInput(
        transportMethod = spec.method,
        absoluteUrl = spec.url,
        headers = spec.headers.mapNotNull { (name, value) ->
            name.trim().takeIf(String::isNotEmpty)?.let { HeaderField(HeaderName(it), value) }
        },
        body = bytes.takeIf(ByteArray::isNotEmpty)?.let {
            RequestDescriptorBody(it.copyOf(minOf(it.size, limit)))
        },
        bodyComplete = bytes.size <= limit,
    ))
    val captured = if (descriptor.kind == RequestKindId.WEBSOCKET || descriptor.kind == RequestKindId.GRAPHQL_WEBSOCKET) {
        val page = readIfAvailable {
            messages.execute(ProtocolMessagePageQuery(exchangeId = id, limit = CapturedApiStudioRequest.MAXIMUM_MESSAGES))
        }
        page?.items.orEmpty().mapNotNull { message ->
            val body = readIfAvailable { bodies.execute(message) } as? LoadProtocolMessageBodyResult.Available
            body?.takeUnless { it.truncated }?.let {
                CapturedApiStudioMessage(message.kind, message.direction, it.bytes)
            }
        }
    } else emptyList()
    return CapturedApiStudioRequest(id.value, descriptor.kind, spec, captured)
}

private inline fun <Value> readIfAvailable(read: () -> Value): Value? = try {
    read()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}
