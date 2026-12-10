package com.devuloopers.knet.application.contract.desktopruntime

import com.devuloopers.knet.application.contract.device.DevicePolicyFailure
import com.devuloopers.knet.application.contract.device.DevicePolicyLibrarySnapshot
import com.devuloopers.knet.application.contract.device.DevicePolicySettings
import com.devuloopers.knet.application.contract.networkconditions.NetworkConditionRuntimeSnapshot
import com.devuloopers.knet.application.usecase.networkconditions.PrepareNetworkConditionRuleResult
import com.devuloopers.knet.application.usecase.protectedtraffic.ProtectedTrafficFlowHandling
import com.devuloopers.knet.application.usecase.protectedtraffic.ProtectedTrafficQuickRuleScope
import com.devuloopers.knet.application.usecase.protectedtraffic.SetProtectedTrafficFlowActionResult
import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.traffic.id.OpaqueFlowId
import com.devuloopers.knet.domain.networkconditions.NetworkConditionProfile
import com.devuloopers.knet.domain.networkconditions.NetworkConditionProfileId
import com.devuloopers.knet.domain.networkconditions.NetworkConditionRule
import com.devuloopers.knet.domain.policy.PolicyRuleKind
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import com.devuloopers.knet.domain.policy.RuleEditContext
import com.devuloopers.knet.domain.policy.RuleSaveResult
import com.devuloopers.knet.domain.protectedtraffic.ProtectedTrafficRule
import com.devuloopers.knet.domain.protectedtraffic.ProtectedTrafficAction
import com.devuloopers.knet.domain.rules.model.BreakpointRule
import kotlinx.serialization.Serializable

/** Commands for the process-owned policy library, independent of the currently selected IDE tab. */
@Serializable
public sealed interface RuntimePolicyCommand {
    /** Reads committed definitions and activations only when the consumer's revision is stale. */
    @Serializable public data class Snapshot(public val revision: Long? = null) : RuntimePolicyCommand

    /** Compares and commits one workspace's execution settings atomically. */
    @Serializable public data class WriteSettings(
        public val workspace: PolicyWorkspace,
        public val expected: DevicePolicySettings,
        public val updated: DevicePolicySettings,
    ) : RuntimePolicyCommand

    /** Saves a breakpoint with the captured target and optimistic revision. */
    @Serializable public data class SaveBreakpoint(
        public val rule: BreakpointRule,
        public val context: RuleEditContext,
        public val replaceEquivalent: Boolean,
    ) : RuntimePolicyCommand

    /** Saves a simulator rule with the captured target and optimistic revision. */
    @Serializable public data class SaveCondition(
        public val rule: NetworkConditionRule,
        public val context: RuleEditContext,
        public val replaceEquivalent: Boolean,
    ) : RuntimePolicyCommand

    /** Saves a Protected Traffic rule with the captured target and optimistic revision. */
    @Serializable public data class SaveProtection(
        public val rule: ProtectedTrafficRule,
        public val context: RuleEditContext,
        public val replaceEquivalent: Boolean,
    ) : RuntimePolicyCommand

    /** Activates one definition for one execution workspace. */
    @Serializable public data class Activate(
        public val workspace: PolicyWorkspace,
        public val kind: PolicyRuleKind,
        public val id: String,
        public val enabled: Boolean,
        public val replaceEquivalent: Boolean,
    ) : RuntimePolicyCommand

    /** Deletes the acknowledged definition revision after verifying shared usage. */
    @Serializable public data class Delete(
        public val context: RuleEditContext,
        public val kind: PolicyRuleKind,
        public val id: String,
        public val acknowledgeSharedUsage: Boolean,
    ) : RuntimePolicyCommand

    /** Adds or edits a reusable network profile. */
    @Serializable public data class SaveProfile(public val profile: NetworkConditionProfile) : RuntimePolicyCommand

    /** Removes an unreferenced network profile. */
    @Serializable public data class DeleteProfile(public val id: NetworkConditionProfileId) : RuntimePolicyCommand

    /** Reads cumulative Network Conditions counters for the overview. */
    @Serializable public data object NetworkTelemetry : RuntimePolicyCommand

    /** Reads cumulative Network Conditions counters for the selected workspace. */
    @Serializable public data class WorkspaceNetworkTelemetry(public val workspace: PolicyWorkspace) : RuntimePolicyCommand

    /** Prepares a rule from the selected canonical capture record. */
    @Serializable public data class PrepareCondition(public val exchangeId: ExchangeId) : RuntimePolicyCommand

    /** Pins future handling using one authoritative Traffic destination. */
    @Serializable public data class ProtectDestination(public val record: RuntimeTrafficKey, public val action: ProtectedTrafficAction) : RuntimePolicyCommand

    /** Reads authoritative future handling for one retained opaque flow. */
    @Serializable public data class FlowHandling(public val flowId: OpaqueFlowId) : RuntimePolicyCommand

    /** Saves future handling using the captured destination or verified source application. */
    @Serializable public data class SetFlowHandling(
        public val flowId: OpaqueFlowId,
        public val action: ProtectedTrafficAction,
        public val scope: ProtectedTrafficQuickRuleScope,
    ) : RuntimePolicyCommand

    /** Restores the inherited handling of future connections to this destination. */
    @Serializable public data class ResetFlowHandling(public val flowId: OpaqueFlowId) : RuntimePolicyCommand

    /** Permanently forgets a device's saved registration and workspace policy. */
    @Serializable public data class Forget(public val workspace: PolicyWorkspace) : RuntimePolicyCommand
}

/** Acknowledgements and consistent snapshots from the runtime's shared policy library. */
@Serializable
public sealed interface RuntimePolicyResult {
    /** Committed library state. */
    @Serializable public data class Snapshot(public val value: DevicePolicyLibrarySnapshot) : RuntimePolicyResult
    /** The supplied ready revision already matches. */
    @Serializable public data object Unchanged : RuntimePolicyResult
    /** Latest committed execution settings, including a competing write. */
    @Serializable public data class Settings(public val value: DevicePolicySettings) : RuntimePolicyResult
    /** Completed rule save with any device-local replacement identities. */
    @Serializable public data class Saved(public val result: RuleSaveResult) : RuntimePolicyResult
    /** Whether an unreferenced profile was removed. */
    @Serializable public data class ProfileDeleted(public val deleted: Boolean) : RuntimePolicyResult
    /** Cumulative simulator counters. */
    @Serializable public data class Telemetry(public val value: NetworkConditionRuntimeSnapshot) : RuntimePolicyResult
    /** Quick-add draft prepared by the runtime's normal Desktop use case. */
    @Serializable public data class PreparedCondition(public val value: PrepareNetworkConditionRuleResult) : RuntimePolicyResult
    /** The retained flow's current handling, if still available. */
    @Serializable public data class FlowHandling(public val value: ProtectedTrafficFlowHandling?) : RuntimePolicyResult
    /** Outcome of a quick rule mutation. */
    @Serializable public data class FlowUpdated(public val value: SetProtectedTrafficFlowActionResult) : RuntimePolicyResult
    /** A successful mutation without a returned body. */
    @Serializable public data object Accepted : RuntimePolicyResult
    /** Expected, safe policy rejection. */
    @Serializable public data class Rejected(public val failure: DevicePolicyFailure) : RuntimePolicyResult
}
