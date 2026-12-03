package com.devuloopers.knet.data.desktop.policy

import com.devuloopers.knet.application.contract.device.DevicePolicyLibrary
import com.devuloopers.knet.application.contract.networkconditions.*
import com.devuloopers.knet.application.contract.protectedtraffic.*
import com.devuloopers.knet.application.coordinator.breakpoint.BreakpointCoordinator
import com.devuloopers.knet.application.policy.WorkspacePolicyRepositories
import com.devuloopers.knet.domain.policy.*
import com.devuloopers.knet.domain.rules.repository.RulesRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/**
 * Lightweight immutable workspace adapters over one committed library. These are not separate engines.
 * Inactive presentation projections release replayed configuration; runtime consumes the library directly.
 */
class PolicyRepositoryViews(
    private val library: DevicePolicyLibrary,
    private val coordinator: BreakpointCoordinator,
    private val scope: CoroutineScope,
) : AutoCloseable {
    private val publisher = scope.launch {
        library.snapshot.collect { state ->
            coordinator.replaceWorkspaceRules(state.settings.keys.associateWith { workspace ->
                if (state.ready && state.settingsFor(workspace).interceptionEnabled)
                    state.breakpointRules(workspace).filter { it.enabled } else emptyList()
            })
        }
    }

    private val repositories = WorkspacePolicyRepositories(library)

    /** The returned adapter freezes the workspace in every mutation. */
    fun rules(workspace: PolicyWorkspace = PolicyWorkspace.Other): RulesRepository = repositories.rules(workspace)

    /** Profile definitions are shared; default selection and activation are scoped. */
    fun network(workspace: PolicyWorkspace = PolicyWorkspace.Other): NetworkConditionsRepository = repositories.network(workspace)

    /** Manual actions and default handling are scoped independently from definition visibility. */
    fun protection(workspace: PolicyWorkspace = PolicyWorkspace.Other): ProtectedTrafficRepository = repositories.protection(workspace)

    /** Stops the breakpoint publisher and leaves the product-owned scope intact. */
    override fun close() { publisher.cancel() }
}
