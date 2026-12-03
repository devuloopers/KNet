package com.devuloopers.knet.application.contract.desktopruntime

import com.devuloopers.knet.application.contract.breakpoint.BreakpointDecision
import com.devuloopers.knet.application.contract.breakpoint.PendingBreakpoint
import com.devuloopers.knet.application.contract.breakpoint.PendingProtocolMessageBreakpoint
import com.devuloopers.knet.application.contract.breakpoint.ProtocolMessageBreakpointDecision
import com.devuloopers.knet.application.usecase.breakpoint.PrepareBreakpointRuleDraftResult
import com.devuloopers.knet.traffic.id.ExchangeId
import kotlinx.serialization.Serializable

/** Commands for pending exchanges and framed messages owned by the live proxy. */
@Serializable
public sealed interface RuntimeInterceptCommand {
    /** Refreshes ordering and membership, sending each immutable candidate only once. */
    @Serializable public data class Pending(public val knownExchanges: Set<String>, public val knownMessages: Set<String>) : RuntimeInterceptCommand
    /** Resolves one retained HTTP candidate. */
    @Serializable public data class Resolve(public val id: String, public val decision: BreakpointDecision) : RuntimeInterceptCommand
    /** Resolves a retained framed message. */
    @Serializable public data class ResolveMessage(public val id: String, public val decision: ProtocolMessageBreakpointDecision) : RuntimeInterceptCommand
    /** Drops pending HTTP exchanges for one logical request. */
    @Serializable public data class DropMatching(public val url: String, public val method: String) : RuntimeInterceptCommand
    /** Clears the pending HTTP queue. */
    @Serializable public data object Clear : RuntimeInterceptCommand
    /** Prepares a breakpoint editor from a retained or pending exchange. */
    @Serializable public data class PrepareRule(public val exchangeId: ExchangeId) : RuntimeInterceptCommand
}

/** Live intercept updates and decisions acknowledged by the runtime. */
@Serializable
public sealed interface RuntimeInterceptResult {
    /** Pending identities in display order and previously unseen candidates for those identities. */
    @Serializable public data class Pending(
        public val exchangeIds: List<String>,
        public val messageIds: List<String>,
        public val newExchanges: List<PendingBreakpoint>,
        public val newMessages: List<PendingProtocolMessageBreakpoint>,
        public val manifestRevision: Long,
    ) : RuntimeInterceptResult
    /** Whether the decision was applied before the candidate expired or disconnected. */
    @Serializable public data class Resolved(public val resolved: Boolean) : RuntimeInterceptResult
    /** Number of exchanges dropped. */
    @Serializable public data class Dropped(public val count: Int) : RuntimeInterceptResult
    /** Canonical draft including extension-specific values. */
    @Serializable public data class Draft(public val value: PrepareBreakpointRuleDraftResult) : RuntimeInterceptResult
}
