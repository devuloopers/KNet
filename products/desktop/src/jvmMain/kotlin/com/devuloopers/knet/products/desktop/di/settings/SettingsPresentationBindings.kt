package com.devuloopers.knet.products.desktop.di.settings

import com.devuloopers.knet.application.contract.certificate.CertificateManagement
import com.devuloopers.knet.products.desktop.platform.DesktopSettingsPlatformActions
import com.devuloopers.knet.ui.desktop.settings.platform.SettingsPlatformActions
import com.devuloopers.knet.ui.desktop.settings.viewmodel.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** View models and host adapters used by the Desktop workspace. */
internal val settingsPresentationBindings: Module = module {
    single<SettingsPlatformActions> { DesktopSettingsPlatformActions(get()) }
    viewModel {
        SettingsViewModel(
            observeApplicationSettings = get(),
            updateApplicationSettings = get(),
            certificateManager = get<CertificateManagement>(),
            platformActions = get(),
            ioDispatcher = Dispatchers.IO,
        )
    }
}
