package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.desktopruntime.RuntimePolicyCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimePolicyResult
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeTrafficKey
import com.devuloopers.knet.application.contract.device.DevicePolicyException
import com.devuloopers.knet.application.contract.device.DevicePolicyLibrary
import com.devuloopers.knet.application.contract.device.DevicePolicyLibrarySnapshot
import com.devuloopers.knet.application.contract.device.DevicePolicySettings
import com.devuloopers.knet.application.contract.device.ProjectedStateFlow
import com.devuloopers.knet.application.contract.networkconditions.NetworkConditionRuntimeSnapshot
import com.devuloopers.knet.application.contract.networkconditions.NetworkConditionRuntimeTelemetry
import com.devuloopers.knet.application.contract.traffic.TrafficRecordId
import com.devuloopers.knet.application.usecase.networkconditions.PrepareNetworkConditionRule
import com.devuloopers.knet.application.usecase.protectedtraffic.ProtectedTrafficQuickRuleScope
import com.devuloopers.knet.domain.networkconditions.NetworkConditionProfile
import com.devuloopers.knet.domain.networkconditions.NetworkConditionProfileId
import com.devuloopers.knet.domain.networkconditions.NetworkConditionRule
import com.devuloopers.knet.domain.policy.PolicyRuleKind
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import com.devuloopers.knet.domain.policy.RuleAvailability
import com.devuloopers.knet.domain.policy.RuleEditContext
import com.devuloopers.knet.domain.protectedtraffic.ProtectedTrafficRule
import com.devuloopers.knet.domain.protectedtraffic.ProtectedTrafficAction
import com.devuloopers.knet.domain.rules.model.BreakpointRule
import com.devuloopers.knet.traffic.id.OpaqueFlowId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

/** Replicates committed policy state and forwards all mutations to the applying runtime. */
internal class PolicyRuntimeClient(private val runtime: KNetRuntimeClient) : DevicePolicyLibrary {
    private val library = MutableStateFlow(DevicePolicyLibrarySnapshot())
    override val snapshot = library.asStateFlow()
    private val samples = MutableStateFlow<WorkspaceSample?>(null)

    /** Simulator counters for the selected workspace. A delayed reply cannot populate another device's graph. */
    val telemetry: NetworkConditionRuntimeTelemetry = object : NetworkConditionRuntimeTelemetry {
        override val snapshot = observeWorkspace(PolicyWorkspace.Other)

        override fun observeWorkspace(workspace: PolicyWorkspace): StateFlow<NetworkConditionRuntimeSnapshot> =
            ProjectedStateFlow(samples) { sample -> sample?.takeIf { it.workspace == workspace }?.value ?: emptySample }
    }

    /** Uses authoritative request metadata to build a Network Conditions quick-add draft. */
    val prepareCondition = PrepareNetworkConditionRule { exchangeId ->
        request<RuntimePolicyResult.PreparedCondition>(RuntimePolicyCommand.PrepareCondition(exchangeId)).value
    }

    /** Applies a future-handling choice for the selected canonical record. */
    suspend fun protectDestination(record: TrafficRecordId, action: ProtectedTrafficAction) =
        updateHandling(RuntimePolicyCommand.ProtectDestination(RuntimeTrafficKey.from(record), action))

    fun observeFlowHandling(id: OpaqueFlowId) = flow {
        while (true) {
            emit(request<RuntimePolicyResult.FlowHandling>(RuntimePolicyCommand.FlowHandling(id)).value)
            delay(750)
        }
    }.distinctUntilChanged()

    suspend fun protectFlow(id: OpaqueFlowId, action: ProtectedTrafficAction, scope: ProtectedTrafficQuickRuleScope) =
        updateHandling(RuntimePolicyCommand.SetFlowHandling(id, action, scope))

    suspend fun resetFlow(id: OpaqueFlowId) = updateHandling(RuntimePolicyCommand.ResetFlowHandling(id))

    private suspend fun updateHandling(command: RuntimePolicyCommand) =
        request<RuntimePolicyResult.FlowUpdated>(command).value.also { refresh() }

    /** Refreshes committed definitions and optionally the active simulator overview. */
    suspend fun refresh(networkWorkspace: PolicyWorkspace? = null) {
        val known = library.value.takeIf { it.ready }?.revision
        val reply = runtime.request(RuntimeRequest.Policy(RuntimePolicyCommand.Snapshot(known))) as? RuntimeReply.Policy
        val updated = (reply?.value as? RuntimePolicyResult.Snapshot)?.value
        if (updated != null) library.update { current ->
            if (!current.ready || (updated.ready && updated.revision >= current.revision)) updated else current
        }
        if (networkWorkspace != null) {
            val command = RuntimePolicyCommand.WorkspaceNetworkTelemetry(networkWorkspace)
            val telemetryReply = runtime.request(RuntimeRequest.Policy(command)) as? RuntimeReply.Policy
            (telemetryReply?.value as? RuntimePolicyResult.Telemetry)?.value?.let { samples.value = WorkspaceSample(networkWorkspace, it) }
        }
    }

    override suspend fun updateSettings(workspace: PolicyWorkspace, transform: (DevicePolicySettings) -> DevicePolicySettings) {
        refresh()
        var current = snapshot.value.settingsFor(workspace)
        repeat(5) {
            val next = transform(current)
            if (next == current) return
            current = request<RuntimePolicyResult.Settings>(RuntimePolicyCommand.WriteSettings(workspace, current, next)).value
            if (current == next) {
                refresh()
                return
            }
        }
        error("The workspace changed repeatedly. Try saving again.")
    }

    override suspend fun saveBreakpoint(workspace: PolicyWorkspace, rule: BreakpointRule, availability: RuleAvailability,
        expectedRevision: Long?, replaceEquivalent: Boolean, activateAfterSave: Boolean, expectedUsage: Set<PolicyWorkspace>?) =
        save(RuntimePolicyCommand.SaveBreakpoint(rule,
            editContext(workspace, availability, expectedRevision, activateAfterSave, expectedUsage), replaceEquivalent))

    override suspend fun saveCondition(workspace: PolicyWorkspace, rule: NetworkConditionRule, availability: RuleAvailability,
        expectedRevision: Long?, replaceEquivalent: Boolean, activateAfterSave: Boolean, expectedUsage: Set<PolicyWorkspace>?) =
        save(RuntimePolicyCommand.SaveCondition(rule,
            editContext(workspace, availability, expectedRevision, activateAfterSave, expectedUsage), replaceEquivalent))

    override suspend fun saveProtection(workspace: PolicyWorkspace, rule: ProtectedTrafficRule, availability: RuleAvailability,
        expectedRevision: Long?, replaceEquivalent: Boolean, activateAfterSave: Boolean, expectedUsage: Set<PolicyWorkspace>?) =
        save(RuntimePolicyCommand.SaveProtection(rule,
            editContext(workspace, availability, expectedRevision, activateAfterSave, expectedUsage), replaceEquivalent))

    override suspend fun activate(workspace: PolicyWorkspace, kind: PolicyRuleKind, id: String, enabled: Boolean,
        replaceEquivalent: Boolean) = mutate(RuntimePolicyCommand.Activate(workspace, kind, id, enabled, replaceEquivalent))

    override suspend fun delete(workspace: PolicyWorkspace, kind: PolicyRuleKind, id: String, expectedRevision: Long,
        acknowledgeSharedUsage: Boolean, expectedUsage: Set<PolicyWorkspace>?) = mutate(RuntimePolicyCommand.Delete(
        RuleEditContext(workspace, expectedRevision = expectedRevision, expectedUsage = expectedUsage), kind, id, acknowledgeSharedUsage))

    override suspend fun saveProfile(profile: NetworkConditionProfile) = mutate(RuntimePolicyCommand.SaveProfile(profile))

    override suspend fun deleteProfile(id: NetworkConditionProfileId): Boolean {
        val result = request<RuntimePolicyResult.ProfileDeleted>(RuntimePolicyCommand.DeleteProfile(id))
        refresh()
        return result.deleted
    }

    override suspend fun forget(workspace: PolicyWorkspace) = mutate(RuntimePolicyCommand.Forget(workspace))

    private fun editContext(workspace: PolicyWorkspace, availability: RuleAvailability, revision: Long?, activate: Boolean,
        expectedUsage: Set<PolicyWorkspace>?) = RuleEditContext(workspace, availability, revision, activate, expectedUsage = expectedUsage)

    private suspend fun save(command: RuntimePolicyCommand) = request<RuntimePolicyResult.Saved>(command).result.also { refresh() }

    private suspend fun mutate(command: RuntimePolicyCommand) {
        request<RuntimePolicyResult.Accepted>(command)
        refresh()
    }

    private suspend inline fun <reified Result : RuntimePolicyResult> request(command: RuntimePolicyCommand): Result {
        val reply = runtime.request(RuntimeRequest.Policy(command))
        val value = (reply as? RuntimeReply.Policy)?.value
        if (value is RuntimePolicyResult.Rejected) throw DevicePolicyException(value.failure)
        return value as? Result ?: error("The KNet runtime could not complete the policy operation.")
    }

    private data class WorkspaceSample(val workspace: PolicyWorkspace, val value: NetworkConditionRuntimeSnapshot)

    private companion object {
        val emptySample = NetworkConditionRuntimeSnapshot()
    }
}
