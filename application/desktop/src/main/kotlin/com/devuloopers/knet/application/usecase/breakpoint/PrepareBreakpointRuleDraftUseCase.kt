package com.devuloopers.knet.application.usecase.breakpoint

import kotlinx.serialization.Serializable
import com.devuloopers.knet.application.contract.breakpoint.BreakpointBody
import com.devuloopers.knet.application.contract.breakpoint.BreakpointCandidate
import com.devuloopers.knet.application.contract.breakpoint.BreakpointProtocolRegistry
import com.devuloopers.knet.application.contract.breakpoint.BreakpointRuleSuggestionInput
import com.devuloopers.knet.application.contract.breakpoint.ProtocolCriteriaValue
import com.devuloopers.knet.application.usecase.traffic.LoadTrafficExchangeDetailsResult
import com.devuloopers.knet.application.usecase.traffic.LoadTrafficExchangeDetailsUseCase
import com.devuloopers.knet.application.usecase.traffic.TrafficBodyPreview
import com.devuloopers.knet.domain.rules.model.BreakpointPhase
import com.devuloopers.knet.domain.rules.model.BreakpointPortCriteria
import com.devuloopers.knet.domain.rules.model.BreakpointRule
import com.devuloopers.knet.domain.rules.model.ProtocolMatchCriteria
import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.traffic.model.HttpRequestSnapshot
import com.devuloopers.knet.traffic.model.HttpResponseSnapshot
import com.devuloopers.knet.traffic.model.absoluteUrlWithoutPort
import com.devuloopers.knet.traffic.model.destinationPort
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Protocol-neutral editor draft produced from one captured request.
 *
 * @property rule Canonical unsaved rule containing transport and suggested semantic criteria.
 * @property protocolValues Extension-owned values used to initialize the generic rule editor.
 */
@Serializable
public data class BreakpointRuleDraft(
    public val rule: BreakpointRule,
    public val protocolValues: List<ProtocolCriteriaValue>,
    /** Original authenticated workspace; never inferred from the destination. */
    public val workspace: com.devuloopers.knet.domain.policy.PolicyWorkspace = com.devuloopers.knet.domain.policy.PolicyWorkspace.Other,
)

/** Result of preparing a breakpoint rule draft from a captured exchange. */
@Serializable
public sealed interface PrepareBreakpointRuleDraftResult {
    /**
     * A complete editor draft was prepared.
     *
     * @property draft Protocol-neutral rule editor state.
     */
    @Serializable public data class Found(public val draft: BreakpointRuleDraft) : PrepareBreakpointRuleDraftResult

    /** The exchange disappeared and no matching pending candidate was supplied. */
    @Serializable public data object Missing : PrepareBreakpointRuleDraftResult
}

/**
 * Builds a smart breakpoint-rule draft from canonical captured traffic.
 *
 * The use case loads at most the standard traffic preview budget, asks registered semantic protocol
 * extensions for a validated suggestion, and falls back to transport-only HTTP matching. Presentation
 * therefore does not know about GraphQL or any future protocol-specific criteria.
 *
 * @property loadTrafficExchangeDetailsUseCase Bounded canonical exchange loader.
 * @property protocolRegistry Registry of installed breakpoint protocol extensions.
 */
public class PrepareBreakpointRuleDraftUseCase(
    private val loadTrafficExchangeDetailsUseCase: LoadTrafficExchangeDetailsUseCase,
    private val protocolRegistry: BreakpointProtocolRegistry,
) {
    /**
     * Prepares an editor draft for [exchangeId].
     *
     * [pendingCandidate] supports an exchange that is currently paused before durable capture has
     * completed. It is accepted only when its exchange identity matches [exchangeId].
     *
     * @param exchangeId Stable captured exchange identity.
     * @param pendingCandidate Optional in-flight source for a not-yet-durable exchange.
     * @return A prepared draft or [PrepareBreakpointRuleDraftResult.Missing].
     */
    public suspend fun execute(
        exchangeId: ExchangeId,
        pendingCandidate: BreakpointCandidate? = null,
    ): PrepareBreakpointRuleDraftResult {
        val source = when (val loaded = loadTrafficExchangeDetailsUseCase.execute(exchangeId)) {
            is LoadTrafficExchangeDetailsResult.Found -> loaded.details.requestBody.toSource(
                request = loaded.details.exchange.request,
                response = loaded.details.exchange.response,
            ).copy(workspace = loaded.details.workspace)

            LoadTrafficExchangeDetailsResult.Missing -> pendingCandidate
                ?.takeIf { it.exchangeId == exchangeId }
                ?.toSource()
        } ?: return PrepareBreakpointRuleDraftResult.Missing

        val suggestedCriteria = protocolRegistry.suggestCriteria(
            BreakpointRuleSuggestionInput(
                request = source.request,
                requestBody = source.body,
                requestBodyComplete = source.bodyComplete,
                response = source.response,
            ),
        ) ?: ProtocolMatchCriteria.HttpDefault
        val endpointPattern = source.request.absoluteUrlWithoutPort()
            .substringBefore('#')
            .substringBefore('?')
            .ifBlank { "*" }
        val rule = BreakpointRule(
            id = newRuleId(),
            name = endpointPattern,
            urlPattern = endpointPattern,
            portCriteria = source.request.destinationPort()
                ?.let(BreakpointPortCriteria::Exact)
                ?: BreakpointPortCriteria.Any,
            method = source.request.head.method,
            phase = BreakpointPhase.BOTH,
            enabled = true,
            protocolCriteria = suggestedCriteria,
        )
        return PrepareBreakpointRuleDraftResult.Found(
            BreakpointRuleDraft(
                rule = rule,
                protocolValues = protocolRegistry.editorValues(suggestedCriteria),
                workspace = source.workspace,
            ),
        )
    }

    private fun TrafficBodyPreview.toSource(
        request: HttpRequestSnapshot,
        response: HttpResponseSnapshot?,
    ): DraftSource = when (this) {
        TrafficBodyPreview.Empty -> DraftSource(request, response, body = null, bodyComplete = true)
        is TrafficBodyPreview.Available -> DraftSource(
            request = request,
            response = response,
            body = BreakpointBody(chunk.copyBytes()),
            bodyComplete = chunk.endOfBody,
        )

        is TrafficBodyPreview.Unavailable,
        TrafficBodyPreview.ReadFailed -> DraftSource(request, response, body = null, bodyComplete = false)
    }

    private fun BreakpointCandidate.toSource(): DraftSource {
        val sourceBody = requestBody
        val retainedBody = sourceBody?.let {
            BreakpointBody(it.copyBytes(MAXIMUM_SUGGESTION_BODY_BYTES))
        }
        val bodyComplete = when {
            sourceBody == null -> requestObservedBodyBytes == 0L
            sourceBody.size > MAXIMUM_SUGGESTION_BODY_BYTES -> false
            else -> requestObservedBodyBytes == sourceBody.size.toLong()
        }
        return DraftSource(
            request = request,
            response = response,
            body = retainedBody,
            bodyComplete = bodyComplete,
            workspace = workspace,
        )
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun newRuleId(): String = Uuid.random().toString()

    private data class DraftSource(
        val request: HttpRequestSnapshot,
        val response: HttpResponseSnapshot? = null,
        val body: BreakpointBody?,
        val bodyComplete: Boolean,
        val workspace: com.devuloopers.knet.domain.policy.PolicyWorkspace = com.devuloopers.knet.domain.policy.PolicyWorkspace.Other,
    )

    private companion object {
        const val MAXIMUM_SUGGESTION_BODY_BYTES: Int = 1_048_576
    }
}
