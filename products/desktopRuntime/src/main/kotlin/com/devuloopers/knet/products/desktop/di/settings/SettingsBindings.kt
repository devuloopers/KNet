package com.devuloopers.knet.products.desktop.di.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.devuloopers.knet.data.desktop.settings.DataStoreApplicationSettingsRepository
import com.devuloopers.knet.domain.settings.repository.ApplicationSettingsRepository
import com.devuloopers.knet.domain.settings.usecase.ObserveApplicationSettingsUseCase
import com.devuloopers.knet.domain.settings.usecase.UpdateApplicationSettingsUseCase
import com.devuloopers.knet.products.desktop.config.DesktopConfiguration
import com.devuloopers.knet.products.desktop.runtime.ApplicationSettingsRuntimeSynchronizer
import org.koin.core.module.Module
import org.koin.dsl.module

/** Application settings persistence and runtime synchronization. */
internal val settingsBindings: Module = module {
    single<ApplicationSettingsRepository> {
        DataStoreApplicationSettingsRepository(get<DataStore<Preferences>>(), get<DesktopConfiguration>().defaultProxyPort)
    }
    factory { ObserveApplicationSettingsUseCase(get()) }
    factory { UpdateApplicationSettingsUseCase(get()) }
    single { ApplicationSettingsRuntimeSynchronizer(get(), get(), get()) }
}
