package com.devuloopers.knet.products.desktop.di.protectedtraffic

import com.devuloopers.knet.ui.desktop.protectedtraffic.viewmodel.ProtectedTrafficViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** View models and host adapters used by the Desktop workspace. */
internal val protectedTrafficPresentationBindings: Module = module {
    viewModel {
        ProtectedTrafficViewModel(observeConfiguration = get(), setDefaultAction = get(), upsertRule = get(),
            deleteRule = get())
    }
}
