package com.devuloopers.knet.ui.desktop.breakpointmanager.model

import com.devuloopers.knet.application.contract.breakpoint.PendingBreakpoint
import com.devuloopers.knet.application.contract.breakpoint.PendingProtocolMessageBreakpoint
import com.devuloopers.knet.application.contract.breakpoint.BreakpointProtocolDefinition
import com.devuloopers.knet.application.contract.breakpoint.ProtocolCriteriaValue
import com.devuloopers.knet.domain.policy.*
import com.devuloopers.knet.domain.rules.model.BreakpointRule
import com.devuloopers.knet.domain.rules.model.BreakpointPortCriteria
import com.devuloopers.knet.domain.request.descriptor.RequestDescriptor

/**
 * Presentation UI State for Breakpoint Manager Screen and Live Intercept Drawer.
 *
 * @param isGlobalInterceptionEnabled Master switch toggling global proxy interception.
 * @param searchQuery Active search query filter for rules.
 * @param rules Full list of configured breakpoint rules.
 * @param isAddEditDrawerVisible True if the Add/Edit rule side drawer is open.
 * @param editingRule Non-null if editing an existing rule; null if creating a new rule.
 * @param protocolDefinitions Installed protocol rule schemas supplied by application composition.
 * @param editingProtocolValues Decoded values for the rule currently being edited.
 * @param activeEvents List of all in-flight suspended HTTP connection events.
 * @param activeEvent The currently selected or top in-flight suspended HTTP connection event.
 * @param resolvedPayloads Zero-or-one entry containing the active transaction's prepared payload.
 *   Preparation runs off-thread after queue publication, so the drawer never waits for decoding and
 *   never calls formatters during Compose rendering.
 * @param requestDescriptors Bounded protocol-aware presentation descriptors keyed by pending event ID.
 * @param activeMessageEvents Complete framed-message breakpoint queue.
 * @param activeMessageEvent Currently selected framed-message breakpoint.
 */
data class BreakpointManagerState(
    val workspace: PolicyWorkspace = PolicyWorkspace.Other,
    val workspaceName: String = "Other traffic",
    val workspaceNames: Map<PolicyWorkspace, String> = emptyMap(),
    val pendingDeletion: PolicyDeletionRequest? = null,
    /** Brief confirmation issued only from a committed exact-match replacement. */
    val replacementNotice: com.devuloopers.knet.ui.core.components.policy.RuleReplacementNoticeState? = null,
    val isSaving: Boolean = false,
    val definitions: List<PolicyDefinition<BreakpointRule>> = emptyList(),
    val editingContext: RuleEditContext = RuleEditContext(),
    val editingWorkspaceName: String = "Other traffic",
    val editingUsageNames: List<String> = emptyList(),
    val pendingByWorkspace: Map<PolicyWorkspace, Int> = emptyMap(),
    val errorMessage: String? = null,
    val isGlobalInterceptionEnabled: Boolean = false,
    val searchQuery: String = "",
    val rules: List<BreakpointRule> = emptyList(),
    val isAddEditDrawerVisible: Boolean = false,
    val editingRule: BreakpointRule? = null,
    val protocolDefinitions: List<BreakpointProtocolDefinition> = emptyList(),
    val editingProtocolValues: List<ProtocolCriteriaValue> = emptyList(),
    val activeEvents: List<PendingBreakpoint> = emptyList(),
    val activeEvent: PendingBreakpoint? = null,
    val resolvedPayloads: Map<String, ResolvedInterceptPayload> = emptyMap(),
    val requestDescriptors: Map<String, RequestDescriptor> = emptyMap(),
    val activeMessageEvents: List<PendingProtocolMessageBreakpoint> = emptyList(),
    val activeMessageEvent: PendingProtocolMessageBreakpoint? = null,
    /** Whether the interception setting for [workspace] has been read. */
    val isInterceptionStateLoaded: Boolean = false,
) {
    /**
     * Filtered list of rules matching the active search query.
     */
    val filteredRules: List<BreakpointRule>
        get() {
            if (searchQuery.isBlank()) return rules
            val query = searchQuery.trim().lowercase()
            return rules.filter { rule ->
                rule.urlPattern.lowercase().contains(query) ||
                        rule.portCriteria.searchLabel().contains(query) ||
                        (rule.method?.token?.lowercase()?.contains(query) ?: "all".contains(query))
            }
        }
}

private fun BreakpointPortCriteria.searchLabel(): String = when (this) {
    BreakpointPortCriteria.Any -> "any"
    is BreakpointPortCriteria.Exact -> value.toString()
}
