package com.devuloopers.knet.products.desktop.di.workspace

import com.devuloopers.knet.application.contract.tools.ToolsWorkspaceStore
import com.devuloopers.knet.application.usecase.tools.LoadToolsWorkspaceUseCase
import com.devuloopers.knet.application.usecase.tools.SaveToolsWorkspaceUseCase
import com.devuloopers.knet.application.usecase.tools.ToolsWorkspaceSession
import com.devuloopers.knet.data.tools.FileToolsWorkspaceStore
import com.devuloopers.knet.products.desktop.config.DesktopConfiguration
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.core.module.dsl.viewModel

/** View models and host adapters used by the Desktop workspace. */
internal val workspacePresentationBindings: Module = module {
    single<ToolsWorkspaceStore> { FileToolsWorkspaceStore(get<DesktopConfiguration>().appDirectory.resolve("tools")) }
    factory { LoadToolsWorkspaceUseCase(get()) }
    factory { SaveToolsWorkspaceUseCase(get()) }
    single { ToolsWorkspaceSession(get(), get(), Dispatchers.IO) }
    viewModel { com.devuloopers.knet.ui.desktop.app.workspace.DeviceWorkspaceViewModel(get(), get(), get(), get(), get()) }
}
