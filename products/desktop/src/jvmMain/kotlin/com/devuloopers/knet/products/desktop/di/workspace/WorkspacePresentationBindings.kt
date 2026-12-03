package com.devuloopers.knet.products.desktop.di.workspace

import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.core.module.dsl.viewModel

/** View models and host adapters used by the Desktop workspace. */
internal val workspacePresentationBindings: Module = module {
    viewModel { com.devuloopers.knet.ui.desktop.app.workspace.DeviceWorkspaceViewModel(get(), get(), get(), get(), get()) }
}
