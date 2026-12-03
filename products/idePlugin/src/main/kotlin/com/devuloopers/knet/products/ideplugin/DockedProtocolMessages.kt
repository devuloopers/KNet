package com.devuloopers.knet.products.ideplugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStreamCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStreamResult
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeTrafficSource
import com.devuloopers.knet.application.contract.traffic.ProtocolMessagePageQuery
import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.traffic.id.ProtocolMessageId
import com.devuloopers.knet.traffic.model.message.ProtocolMessageSnapshot
import com.devuloopers.knet.ui.desktop.traffic.model.ProtocolMessagesUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Feeds the shared inspector with live, paged metadata and a lazily fetched selected body. */
@Composable
internal fun DockedProtocolMessages(
    runtime: KNetRuntimeClient,
    source: RuntimeTrafficSource,
    exchange: ExchangeId?,
    active: Boolean,
    content: @Composable (ProtocolMessagesUiState, (ProtocolMessageId) -> Unit, () -> Unit) -> Unit,
) {
    var state by remember(source, exchange) {
        mutableStateOf(ProtocolMessagesUiState(exchangeId = exchange?.value.orEmpty(), isLoading = exchange != null))
    }
    var requestedPages by remember(source, exchange) { mutableStateOf(1) }
    suspend fun request(command: RuntimeStreamCommand): RuntimeStreamResult? =
        (runtime.request(RuntimeRequest.Stream(source, command)) as? RuntimeReply.Stream)?.value

    LaunchedEffect(runtime, source, exchange, active, requestedPages) {
        if (exchange == null || !active) return@LaunchedEffect
        var revision: Long? = null
        while (isActive) {
            val current = (request(RuntimeStreamCommand.Revision(exchange)) as? RuntimeStreamResult.Revision)?.value
            if (current == null || current != revision) {
                var query = ProtocolMessagePageQuery(exchange)
                val nextItems = mutableListOf<ProtocolMessageSnapshot>()
                var total = 0L
                var pageReceived = false
                for (index in 0 until requestedPages) {
                    val page = (request(RuntimeStreamCommand.Page(query)) as? RuntimeStreamResult.Page)?.value
                        ?: break
                    pageReceived = true
                    nextItems.addAll(page.items)
                    total = page.totalCount
                    query = query.copy(cursor = page.nextCursor)
                    if (page.nextCursor == null) break
                }
                if (pageReceived) {
                    state = state.copy(items = nextItems, totalCount = total, nextCursor = query.cursor, isLoading = false)
                    revision = current
                } else {
                    state = state.copy(isLoading = false)
                }
            }
            delay(750)
        }
    }
    val selected = state.selectedMessage
    LaunchedEffect(runtime, source, exchange, selected, active) {
        if (exchange == null || selected == null || !active) return@LaunchedEffect
        state = state.copy(isBodyLoading = true)
        val reply = request(RuntimeStreamCommand.Body(exchange, selected.id)) as? RuntimeStreamResult.Body
        if (state.selectedMessageId == selected.id) state = state.copy(
            selectedBodyBytes = reply?.preview?.bytes,
            selectedBodyPresentation = reply?.presentation,
            selectedBodyUnavailable = reply == null,
            selectedBodyTruncated = reply?.preview?.truncated == true,
            isBodyLoading = false,
        )
    }
    content(
        state,
        { id ->
            if (state.selectedMessageId != id) state = state.copy(
                selectedMessageId = id,
                selectedBodyBytes = null,
                selectedBodyPresentation = null,
                selectedBodyUnavailable = false,
                selectedBodyTruncated = false,
                isBodyLoading = true,
            )
        },
        {
            if (!state.isLoading && state.nextCursor != null) {
                state = state.copy(isLoading = true)
                requestedPages++
            }
        },
    )
}
