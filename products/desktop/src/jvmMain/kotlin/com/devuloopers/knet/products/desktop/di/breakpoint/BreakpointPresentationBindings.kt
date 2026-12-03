package com.devuloopers.knet.products.desktop.di.breakpoint

import com.devuloopers.knet.ui.desktop.breakpointmanager.viewmodel.BreakpointManagerViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlinx.coroutines.Dispatchers

/** View models and host adapters used by the Desktop workspace. */
internal val breakpointPresentationBindings: Module = module {
    viewModel {
        BreakpointManagerViewModel(
            observeGraphQLPersistedQueriesUseCase = get(),
            getRulesUseCase = get(),
            observeGlobalInterceptionUseCase = get(),
            observePendingBreakpointsUseCase = get(),
            observePendingProtocolMessageBreakpointsUseCase = get(),
            saveRuleUseCase = get(),
            toggleRuleUseCase = get(),
            deleteRuleUseCase = get(),
            toggleGlobalInterceptionUseCase = get(),
            resolveBreakpointUseCase = get(),
            clearPendingBreakpointsUseCase = get(),
            resolveProtocolMessageBreakpointUseCase = get(),
            breakpointProtocolRuleUseCase = get(),
            describeRequestUseCase = get(),
            ioDispatcher = Dispatchers.Default,
        )
    }
}
