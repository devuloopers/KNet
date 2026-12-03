package com.devuloopers.knet.products.desktop.di.networkconditions

import com.devuloopers.knet.application.usecase.networkconditions.PrepareNetworkConditionRuleUseCase
import com.devuloopers.knet.ui.desktop.networkconditions.viewmodel.NetworkConditionsViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** View models and host adapters used by the Desktop workspace. */
internal val networkConditionsPresentationBindings: Module = module {
    viewModel {
        NetworkConditionsViewModel(
            repository = get(),
            runtimeTelemetry = get(),
            prepareRule = get<PrepareNetworkConditionRuleUseCase>(),
            protocolRules = get(),
        )
    }
}
