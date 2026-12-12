package com.devuloopers.knet.products.desktoppresentation

import com.devuloopers.knet.ui.desktop.apistudio.usecase.AutoSaveApiSessionUseCase
import com.devuloopers.knet.ui.desktop.apistudio.viewmodel.ApiStudioViewModel
import com.devuloopers.knet.ui.desktop.apistudio.viewmodel.CollectionsViewModel
import com.devuloopers.knet.ui.desktop.apistudio.protocol.ApiStudioWorkspaceContribution
import com.devuloopers.knet.ui.desktop.apistudio.grpc.GrpcApiStudioWorkspaceContribution
import com.devuloopers.knet.ui.desktop.apistudio.grpc.viewmodel.GrpcStudioViewModel
import com.devuloopers.knet.ui.desktop.apistudio.grpc.persistence.GrpcWorkspaceDraftCodec
import com.devuloopers.knet.ui.desktop.apistudio.graphqlwebsocket.GraphQLWebSocketApiStudioWorkspaceContribution
import com.devuloopers.knet.ui.desktop.apistudio.graphqlwebsocket.persistence.GraphQLWebSocketWorkspaceDraftCodec
import com.devuloopers.knet.ui.desktop.apistudio.graphqlwebsocket.viewmodel.GraphQLWebSocketStudioViewModel
import com.devuloopers.knet.ui.desktop.apistudio.websocket.WebSocketApiStudioWorkspaceContribution
import com.devuloopers.knet.ui.desktop.apistudio.websocket.persistence.WebSocketWorkspaceDraftCodec
import com.devuloopers.knet.ui.desktop.apistudio.websocket.viewmodel.WebSocketStudioViewModel
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.dsl.bind

/** Binds shared Studio editors and their view models to the application's host-specific services. */
val apiStudioPresentationBindings: Module = module {
    single { GrpcWorkspaceDraftCodec() }
    single { GrpcApiStudioWorkspaceContribution(get()) } bind ApiStudioWorkspaceContribution::class
    single { WebSocketWorkspaceDraftCodec() }
    single { WebSocketApiStudioWorkspaceContribution(get()) } bind ApiStudioWorkspaceContribution::class
    single { GraphQLWebSocketWorkspaceDraftCodec() }
    single { GraphQLWebSocketApiStudioWorkspaceContribution(get()) } bind ApiStudioWorkspaceContribution::class
    factory { AutoSaveApiSessionUseCase(get(), get()) }
    viewModel {
        GrpcStudioViewModel(
            importSchema = get(),
            listOperations = get(),
            createDocument = get(),
            executeDocument = get(),
            getWorkspaceDocument = get(),
            createWorkspaceDocument = get(),
            updateWorkspaceContent = get(),
            saveSchema = get(),
            loadSchema = get(),
            reflectSchema = get(),
            openSession = get(),
            observeProxyRuntimeState = get(),
            observeTrafficCaptureState = get(),
            draftCodec = get(),
            ioDispatcher = Dispatchers.IO,
            networkConditionsRepository = getOrNull(),
        )
    }
    viewModel {
        WebSocketStudioViewModel(
            getWorkspaceDocument = get(),
            createWorkspaceDocument = get(),
            updateWorkspaceContent = get(),
            createProtocolDocument = get(),
            openSession = get(),
            observeProxyRuntimeState = get(),
            observeTrafficCaptureState = get(),
            draftCodec = get(),
            ioDispatcher = Dispatchers.IO,
            networkConditionsRepository = getOrNull(),
        )
    }
    viewModel {
        GraphQLWebSocketStudioViewModel(
            getWorkspaceDocument = get(),
            createWorkspaceDocument = get(),
            updateWorkspaceContent = get(),
            createProtocolDocument = get(),
            openSession = get(),
            observeProxyRuntimeState = get(),
            observeTrafficCaptureState = get(),
            draftCodec = get(),
            ioDispatcher = Dispatchers.IO,
            networkConditionsRepository = getOrNull(),
        )
    }
    viewModel {
        ApiStudioViewModel(
            importGraphQLPersistedQueriesUseCase = get(),
            observeGraphQLPersistedQueriesUseCase = get(),
            executeApiStudioRequestUseCase = get(),
            observeProxyRuntimeStateUseCase = get(),
            observeTrafficCaptureStateUseCase = get(),
            getWorkspaceLayoutUseCase = get(),
            updateWorkspaceLayoutUseCase = get(),
            observeApplicationSettingsUseCase = get(),
            updateApplicationSettingsUseCase = get(),
            importRequestToStudioUseCase = get(),
            describeRequestUseCase = get(),
            dropMatchingBreakpointsUseCase = get(),
            syncBodyStateUseCase = get(),
            autoSaveApiSessionUseCase = get(),
            getSavedRequestUseCase = get(),
            saveRequestToCollectionUseCase = get(),
            ioDispatcher = Dispatchers.IO,
            responseStreamInterpreters = get(),
            networkConditionsRepository = getOrNull(),
        )
    }
    viewModel {
        CollectionsViewModel(
            observeCollectionsUseCase = get(),
            observeUnsavedRequestsUseCase = get(),
            observeWorkspaceDocumentsUseCase = get(),
            describeRequestUseCase = get(),
            deleteUnsavedRequestUseCase = get(),
            createCollectionUseCase = get(),
            deleteCollectionUseCase = get(),
            renameCollectionUseCase = get(),
            updateRequestInCollectionUseCase = get(),
            deleteSavedSessionUseCase = get(),
            createWorkspaceDocumentUseCase = get(),
            deleteWorkspaceDocumentUseCase = get(),
            renameWorkspaceDocumentUseCase = get(),
            promoteWorkspaceDocumentUseCase = get(),
            ioDispatcher = Dispatchers.IO,
        )
    }
}
