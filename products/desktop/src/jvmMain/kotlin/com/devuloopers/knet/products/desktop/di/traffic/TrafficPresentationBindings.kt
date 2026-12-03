package com.devuloopers.knet.products.desktop.di.traffic

import com.devuloopers.knet.ui.desktop.traffic.viewmodel.TrafficViewModel
import com.devuloopers.knet.ui.desktop.traffic.viewmodel.TrafficProtectionViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** View models and host adapters used by the Desktop workspace. */
internal val trafficPresentationBindings: Module = module {
    viewModel { com.devuloopers.knet.ui.desktop.traffic.copy.TrafficDetailsCopyViewModel(get()) }
    single<com.devuloopers.knet.application.contract.importcapture.CaptureImportFilePicker> {
        com.devuloopers.knet.data.desktop.importcapture.DesktopCaptureImportFilePicker()
    }
    factory { com.devuloopers.knet.application.usecase.traffic.OpenCaptureImportUseCase(get(), get()) }
    viewModel { com.devuloopers.knet.ui.desktop.traffic.importcapture.CaptureImportDialogViewModel(get(), get(), get(), get(), get()) }
    viewModel { com.devuloopers.knet.ui.desktop.httppanel.copy.StudioDetailsCopyViewModel(get()) }
    single<com.devuloopers.knet.application.contract.export.CaptureExportFilePicker> { com.devuloopers.knet.ui.desktop.httppanel.export.DesktopCaptureExportFilePicker() }
    factory { com.devuloopers.knet.application.usecase.traffic.SaveCaptureExportUseCase(get(), get()) }
    viewModel { com.devuloopers.knet.ui.desktop.httppanel.export.CaptureExportViewModel(get(), get(), get()) }
    viewModel { TrafficProtectionViewModel(get(), get(), get()) }
    viewModel {
        TrafficViewModel(
            observeGraphQLPersistedQueriesUseCase = get(),
            observeLatestTrafficSessionUseCase = get(),
            queryTrafficPageUseCase = get(),
            resolveTrafficSourceUseCase = get(),
            initialSource = com.devuloopers.knet.application.contract.traffic.TrafficSource.Other,
            queryTrafficFacetsUseCase = get(),
            observeTrafficGenerationsUseCase = get(),
            observeProtocolMessageChangesUseCase = get(),
            queryProtocolMessagesUseCase = get(),
            loadProtocolMessageBodyUseCase = get(),
            clearTrafficHistoryUseCase = get(),
            startLoopbackProxyUseCase = get(),
            stopProxyRuntimeUseCase = get(),
            observeProxyRuntimeStateUseCase = get(),
            pauseTrafficCaptureUseCase = get(),
            resumeTrafficCaptureUseCase = get(),
            observeTrafficCaptureStateUseCase = get(),
            loadTrafficExchangeDetailsUseCase = get(),
            observeLocalIpUseCase = get(),
            observeApplicationSettingsUseCase = get(),
            prepareCapturedNetworkRequestUseCase = get(),
            observeInspectionAnnotationsUseCase = get(),
            describeRequestUseCase = get(),
            prepareBreakpointRuleDraftUseCase = get(),
            observeRulesUseCase = get(),
            observePendingBreakpointsUseCase = get(),
            observePendingProtocolMessageBreakpointsUseCase = get(),
            getWorkspaceLayoutUseCase = get(),
            updateWorkspaceLayoutUseCase = get(),
        )
    }
}
