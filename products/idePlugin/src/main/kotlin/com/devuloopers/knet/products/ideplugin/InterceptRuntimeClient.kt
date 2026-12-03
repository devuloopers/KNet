package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.breakpoint.BreakpointDecision
import com.devuloopers.knet.application.contract.breakpoint.BreakpointInteraction
import com.devuloopers.knet.application.contract.breakpoint.PendingBreakpoint
import com.devuloopers.knet.application.contract.breakpoint.PendingProtocolMessageBreakpoint
import com.devuloopers.knet.application.contract.breakpoint.ProtocolMessageBreakpointControl
import com.devuloopers.knet.application.contract.breakpoint.ProtocolMessageBreakpointDecision
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeInterceptCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeInterceptResult
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.traffic.id.ExchangeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Keeps shared interception view models synchronized with the process-owned pause queue. */
internal class InterceptRuntimeClient(private val runtime: KNetRuntimeClient) : BreakpointInteraction, ProtocolMessageBreakpointControl {
    private val exchanges = MutableStateFlow(emptyList<PendingBreakpoint>())
    private val messages = MutableStateFlow(emptyList<PendingProtocolMessageBreakpoint>())
    private val manifest = MutableStateFlow(0L)
    private val refreshLock = Mutex()
    override val pendingBreakpoints = exchanges.asStateFlow()
    override val pendingProtocolMessages = messages.asStateFlow()

    /** Revision from the same persisted-query catalog the runtime uses to suggest rules. */
    val manifestRevision = manifest.asStateFlow()

    /** Refreshes existing identities and loads only the newly paused payloads. */
    suspend fun refresh() = refreshLock.withLock {
        val knownExchanges = exchanges.value.associateBy { it.id }
        val knownMessages = messages.value.associateBy { it.id }
        val reply = call(RuntimeInterceptCommand.Pending(knownExchanges.keys, knownMessages.keys))
        if (reply is RuntimeInterceptResult.Pending) {
            val nextExchanges = knownExchanges + reply.newExchanges.associateBy { it.id }
            val nextMessages = knownMessages + reply.newMessages.associateBy { it.id }
            exchanges.value = reply.exchangeIds.mapNotNull(nextExchanges::get)
            messages.value = reply.messageIds.mapNotNull(nextMessages::get)
            manifest.value = reply.manifestRevision
        }
    }

    /** Returns a prepared rule and arguments from the owning runtime. */
    suspend fun prepareRule(exchangeId: ExchangeId) = call(RuntimeInterceptCommand.PrepareRule(exchangeId))
        .let { it as? RuntimeInterceptResult.Draft }?.value

    override suspend fun resolve(pendingId: String, decision: BreakpointDecision): Boolean =
        (call(RuntimeInterceptCommand.Resolve(pendingId, decision)) as? RuntimeInterceptResult.Resolved)
            ?.resolved?.also { refresh() } ?: false

    override suspend fun resolveProtocolMessage(pendingId: String, decision: ProtocolMessageBreakpointDecision): Boolean =
        (call(RuntimeInterceptCommand.ResolveMessage(pendingId, decision)) as? RuntimeInterceptResult.Resolved)
            ?.resolved?.also { refresh() } ?: false

    override suspend fun dropMatching(url: String, method: String): Int =
        (call(RuntimeInterceptCommand.DropMatching(url, method)) as? RuntimeInterceptResult.Dropped)?.count?.also { refresh() } ?: 0

    override suspend fun clear(): Int =
        (call(RuntimeInterceptCommand.Clear) as? RuntimeInterceptResult.Dropped)?.count?.also { refresh() } ?: 0

    private suspend fun call(command: RuntimeInterceptCommand): RuntimeInterceptResult? =
        (runtime.request(RuntimeRequest.Intercept(command)) as? RuntimeReply.Intercept)?.value
}
