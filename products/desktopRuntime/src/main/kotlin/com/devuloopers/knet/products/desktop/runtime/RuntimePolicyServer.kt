package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.contract.desktopruntime.RuntimePolicyCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimePolicyResult
import com.devuloopers.knet.application.contract.device.DevicePolicyException
import com.devuloopers.knet.application.contract.device.DevicePolicyLibrary
import com.devuloopers.knet.application.contract.networkconditions.NetworkConditionRuntimeTelemetry
import com.devuloopers.knet.application.contract.protectedtraffic.AutomaticTlsFallback
import com.devuloopers.knet.application.usecase.networkconditions.PrepareNetworkConditionRuleUseCase
import com.devuloopers.knet.application.usecase.protectedtraffic.ObserveProtectedTrafficFlowHandlingUseCase
import com.devuloopers.knet.application.usecase.protectedtraffic.ResetProtectedTrafficFlowActionUseCase
import com.devuloopers.knet.application.usecase.protectedtraffic.SetProtectedTrafficFlowActionUseCase
import com.devuloopers.knet.domain.policy.PolicyRuleKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import org.koin.core.Koin

/** Runs policy library commands in the same process that enforces the selected workspace rules. */
internal class RuntimePolicyServer(private val koin: Koin, private val scope: CoroutineScope) {
    private val library: DevicePolicyLibrary get() = koin.get()
    private val fallback: AutomaticTlsFallback get() = koin.get()
    private val telemetry by lazy {
        koin.get<NetworkConditionRuntimeTelemetry>().also { source ->
            // Keep the existing runtime sample clock active while polling reads its latest scoped frames.
            scope.launch { source.snapshot.collect {} }
        }
    }

    /** Executes exact workspace and revision targets and returns typed conflicts to the IDE. */
    suspend fun execute(command: RuntimePolicyCommand): RuntimePolicyResult = try {
        when (command) {
            is RuntimePolicyCommand.Snapshot -> {
                val value = library.snapshot.value
                if (value.ready && value.revision == command.revision) RuntimePolicyResult.Unchanged
                else RuntimePolicyResult.Snapshot(value)
            }
            is RuntimePolicyCommand.WriteSettings -> {
                library.updateSettings(command.workspace) { current ->
                    if (current == command.expected) command.updated else current
                }
                val current = library.snapshot.value.settingsFor(command.workspace)
                if (current == command.updated && (current.protectedAction != command.expected.protectedAction ||
                        current.automaticTlsFallback != command.expected.automaticTlsFallback)) {
                    fallback.clearWorkspace(command.workspace)
                }
                RuntimePolicyResult.Settings(current)
            }
            is RuntimePolicyCommand.SaveBreakpoint -> with(command.context) {
                RuntimePolicyResult.Saved(library.saveBreakpoint(workspace, command.rule, availability,
                    expectedRevision, command.replaceEquivalent, activateAfterSave, expectedUsage))
            }
            is RuntimePolicyCommand.SaveCondition -> with(command.context) {
                RuntimePolicyResult.Saved(library.saveCondition(workspace, command.rule, availability,
                    expectedRevision, command.replaceEquivalent, activateAfterSave, expectedUsage))
            }
            is RuntimePolicyCommand.SaveProtection -> with(command.context) {
                val result = library.saveProtection(workspace, command.rule, availability,
                    expectedRevision, command.replaceEquivalent, activateAfterSave, expectedUsage)
                fallback.forgetWorkspace(workspace, command.rule)
                RuntimePolicyResult.Saved(result)
            }
            is RuntimePolicyCommand.Activate -> {
                library.activate(command.workspace, command.kind, command.id, command.enabled, command.replaceEquivalent)
                if (command.kind == PolicyRuleKind.PROTECTED_TRAFFIC) {
                    library.snapshot.value.protection(command.workspace).rules.firstOrNull { it.id.value == command.id }
                        ?.let { fallback.forgetWorkspace(command.workspace, it) }
                }
                RuntimePolicyResult.Accepted
            }
            is RuntimePolicyCommand.Delete -> with(command.context) {
                library.delete(workspace, command.kind, command.id, checkNotNull(expectedRevision),
                    command.acknowledgeSharedUsage, expectedUsage)
                if (command.kind == PolicyRuleKind.PROTECTED_TRAFFIC) fallback.clearWorkspace(workspace)
                RuntimePolicyResult.Accepted
            }
            is RuntimePolicyCommand.SaveProfile -> {
                library.saveProfile(command.profile)
                RuntimePolicyResult.Accepted
            }
            is RuntimePolicyCommand.DeleteProfile -> RuntimePolicyResult.ProfileDeleted(library.deleteProfile(command.id))
            RuntimePolicyCommand.NetworkTelemetry -> RuntimePolicyResult.Telemetry(telemetry.snapshot.value)
            is RuntimePolicyCommand.WorkspaceNetworkTelemetry ->
                RuntimePolicyResult.Telemetry(telemetry.observeWorkspace(command.workspace).first())
            is RuntimePolicyCommand.PrepareCondition -> RuntimePolicyResult.PreparedCondition(
                koin.get<PrepareNetworkConditionRuleUseCase>().execute(command.exchangeId),
            )
            is RuntimePolicyCommand.ProtectDestination -> RuntimePolicyResult.FlowUpdated(
                koin.get<SetProtectedTrafficFlowActionUseCase>().execute(command.record.toRecordId(), command.action),
            )
            is RuntimePolicyCommand.FlowHandling -> RuntimePolicyResult.FlowHandling(
                koin.get<ObserveProtectedTrafficFlowHandlingUseCase>().invoke(command.flowId).first(),
            )
            is RuntimePolicyCommand.SetFlowHandling -> RuntimePolicyResult.FlowUpdated(
                koin.get<SetProtectedTrafficFlowActionUseCase>().execute(command.flowId, command.action, command.scope),
            )
            is RuntimePolicyCommand.ResetFlowHandling -> RuntimePolicyResult.FlowUpdated(
                koin.get<ResetProtectedTrafficFlowActionUseCase>().execute(command.flowId),
            )
            is RuntimePolicyCommand.Forget -> {
                library.forget(command.workspace)
                RuntimePolicyResult.Accepted
            }
        }
    } catch (failure: DevicePolicyException) {
        RuntimePolicyResult.Rejected(failure.reason)
    }
}
