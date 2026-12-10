package com.devuloopers.knet.products.desktop.di.connectivity

import com.devuloopers.knet.ui.desktop.connectivity.viewmodel.ConnectDeviceViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlin.time.Clock

/** View models and host adapters used by the Desktop workspace. */
internal val connectivityPresentationBindings: Module = module {
    viewModel {
        ConnectDeviceViewModel(
            startLoopbackProxy = get(),
            observeProxyRuntimeState = get(),
            observeWifiSharing = get(),
            observeApplicationSettings = get(),
            createPairingOnboarding = get(),
            observePairingOnboarding = get(),
            checkDeviceLanFirewall = get(),
            nowEpochMillis = { Clock.System.now().toEpochMilliseconds() },
        )
    }
}
