package com.devuloopers.knet.products.ideplugin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.devuloopers.knet.application.contract.apistudio.ApiStudioWorkspaceDocumentStore
import com.devuloopers.knet.application.contract.apistudio.CapturedApiStudioRequest
import com.devuloopers.knet.application.contract.apistudio.HttpResponseStreamInterpreterRegistry
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioResult
import com.devuloopers.knet.application.usecase.apistudio.*
import com.devuloopers.knet.application.usecase.breakpoint.DropMatchingBreakpointsUseCase
import com.devuloopers.knet.application.usecase.graphql.GraphQLManifestImport
import com.devuloopers.knet.application.usecase.graphql.ObserveGraphQLPersistedQueriesUseCase
import com.devuloopers.knet.application.usecase.proxy.ObserveProxyRuntimeStateUseCase
import com.devuloopers.knet.application.usecase.traffic.ObserveTrafficCaptureStateUseCase
import com.devuloopers.knet.application.usecase.traffic.PrepareCaptureExportUseCase
import com.devuloopers.knet.application.usecase.traffic.PrepareStudioCopyUseCase
import com.devuloopers.knet.application.usecase.traffic.ReleaseCaptureExportUseCase
import com.devuloopers.knet.application.usecase.traffic.SaveCaptureExportUseCase
import com.devuloopers.knet.domain.apistudio.usecase.ImportRequestToStudioUseCase
import com.devuloopers.knet.domain.collection.usecase.*
import com.devuloopers.knet.domain.payload.PayloadStrategyRegistry
import com.devuloopers.knet.domain.request.descriptor.HttpRequestDescriptorStrategy
import com.devuloopers.knet.domain.request.descriptor.RequestKindId
import com.devuloopers.knet.domain.request.usecase.DescribeRequestUseCase
import com.devuloopers.knet.domain.settings.usecase.ObserveApplicationSettingsUseCase
import com.devuloopers.knet.domain.settings.usecase.UpdateApplicationSettingsUseCase
import com.devuloopers.knet.domain.workspace.usecase.GetWorkspaceLayoutUseCase
import com.devuloopers.knet.domain.workspace.usecase.UpdateWorkspaceLayoutUseCase
import com.devuloopers.knet.engine.formatter.descriptor.GraphQlRequestDescriptorStrategy
import com.devuloopers.knet.engine.sse.integration.apistudio.SseHttpResponseStreamInterpreter
import com.devuloopers.knet.ui.desktop.apistudio.protocol.ApiStudioWorkspaceContribution
import com.devuloopers.knet.ui.desktop.apistudio.view.ApiStudioScreen
import com.devuloopers.knet.ui.desktop.apistudio.viewmodel.ApiStudioViewModel
import com.devuloopers.knet.ui.desktop.apistudio.viewmodel.CollectionsViewModel
import com.devuloopers.knet.products.desktoppresentation.apiStudioPresentationBindings
import com.devuloopers.knet.ui.desktop.httppanel.jwt.JwtInspectionHost
import com.devuloopers.knet.ui.desktop.httppanel.copy.StudioDetailsCopyViewModel
import com.devuloopers.knet.ui.desktop.httppanel.export.CaptureExportViewModel
import com.devuloopers.knet.ui.desktop.httppanel.export.DesktopCaptureExportFilePicker
import com.devuloopers.knet.ui.desktop.httppanel.mapper.GraphQlPayloadMapper
import com.devuloopers.knet.ui.desktop.httppanel.usecase.SyncBodyStateUseCase
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/** Hosts the shared API Studio screen and contribution list for this IDE workspace. */
@Composable
internal fun DockedApiStudioWorkspace(
    runtime: KNetRuntimeClient,
    active: Boolean,
    capturedImport: CapturedApiStudioRequest?,
    onCapturedImportConsumed: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val client = remember(runtime) { StudioRuntimeClient(runtime, scope) }
    val application = remember(client) {
        koinApplication { modules(apiStudioPresentationBindings, studioRuntimeBindings(client)) }
    }
    val owner = remember(application) {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(application) {
        onDispose {
            owner.viewModelStore.clear()
            application.close()
        }
    }
    LaunchedEffect(client, active) {
        if (active) {
            while (isActive) {
                client.refresh()
                delay(750)
            }
        }
    }
    val contributions = remember(application) { application.koin.getAll<ApiStudioWorkspaceContribution>() }
    KoinIsolatedContext(application) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            JwtInspectionHost(Modifier.fillMaxSize()) {
                val viewModel = koinViewModel<ApiStudioViewModel>()
                val restoring = viewModel.uiState.collectAsState().value.isRestoring
                val isNativeImport = capturedImport?.kind in setOf(RequestKindId.WEBSOCKET, RequestKindId.GRAPHQL_WEBSOCKET)
                LaunchedEffect(capturedImport, restoring) {
                    if (capturedImport != null && !isNativeImport && !restoring) {
                        viewModel.importRequestSpec(capturedImport.spec)
                        onCapturedImportConsumed()
                    }
                }
                ApiStudioScreen(
                    viewModel = viewModel,
                    collectionsViewModel = koinViewModel<CollectionsViewModel>(),
                    protocolContributions = contributions,
                    capturedImport = capturedImport?.takeIf { isNativeImport },
                    onCapturedImportConsumed = onCapturedImportConsumed,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private fun studioRuntimeBindings(client: StudioRuntimeClient) = module {
    single { client.http }
    single { client.documentCreation }
    single { client.protocolExecution }
    single { client.protocolSession }
    single { client.schemaImport }
    single { client.reflection }
    single { client.operations }
    single<ApiStudioWorkspaceDocumentStore> { client.documents }
    single<GraphQLManifestImport> {
        GraphQLManifestImport { url, path ->
            val result = client.request<RuntimeStudioResult.Manifest>(RuntimeStudioCommand.ImportManifest(url, path)).value
            client.refresh()
            result
        }
    }
    factory { ObserveGraphQLPersistedQueriesUseCase(client.manifestRevision) }
    factory { ObserveProxyRuntimeStateUseCase(client.proxy) }
    factory { ObserveTrafficCaptureStateUseCase(client.capture) }
    factory { ObserveApplicationSettingsUseCase(client.applicationSettings) }
    factory { UpdateApplicationSettingsUseCase(client.applicationSettings) }
    factory { GetWorkspaceLayoutUseCase(client.workspaceLayout) }
    factory { UpdateWorkspaceLayoutUseCase(client.workspaceLayout) }
    factory { DropMatchingBreakpointsUseCase { url, method ->
        client.request<RuntimeStudioResult.Dropped>(RuntimeStudioCommand.DropBreakpoints(url, method)).count
    } }

    factory { ObserveCollectionsUseCase(client.collections) }
    factory { ObserveUnsavedRequestsUseCase(client.collections) }
    factory { SaveUnsavedRequestUseCase(client.collections) }
    factory { DeleteUnsavedRequestUseCase(client.collections) }
    factory { DeleteSavedSessionUseCase(client.collections) }
    factory { CreateCollectionUseCase(client.collections) }
    factory { DeleteCollectionUseCase(client.collections) }
    factory { RenameCollectionUseCase(client.collections) }
    factory { SaveRequestToCollectionUseCase(client.collections) }
    factory { UpdateRequestInCollectionUseCase(client.collections) }
    factory { GetSavedRequestUseCase(client.collections) }

    factory { ObserveApiStudioWorkspaceDocumentsUseCase(get()) }
    factory { GetApiStudioWorkspaceDocumentUseCase(get()) }
    factory { CreateApiStudioWorkspaceDocumentUseCase(get()) }
    factory { UpdateApiStudioWorkspaceContentUseCase(get()) }
    factory { DeleteApiStudioWorkspaceDocumentUseCase(get()) }
    factory { RenameApiStudioWorkspaceDocumentUseCase(get()) }
    factory { PromoteApiStudioWorkspaceDocumentUseCase(get()) }
    factory { SaveApiStudioProtocolSchemaUseCase(client.schemas) }
    factory { LoadApiStudioProtocolSchemaUseCase(client.schemas) }

    factory { ImportRequestToStudioUseCase() }
    factory { DescribeRequestUseCase(listOf(GraphQlRequestDescriptorStrategy(), HttpRequestDescriptorStrategy())) }
    factory { SyncBodyStateUseCase(PayloadStrategyRegistry(listOf(GraphQlPayloadMapper()))) }
    single { HttpResponseStreamInterpreterRegistry(listOf(SseHttpResponseStreamInterpreter())) }
    factory {
        PrepareStudioCopyUseCase { id, preset ->
            client.request<RuntimeStudioResult.Text>(RuntimeStudioCommand.Copy(id, preset)).value
        }
    }
    viewModel { StudioDetailsCopyViewModel(get()) }
    viewModel {
        CaptureExportViewModel(
            PrepareCaptureExportUseCase(client.exports),
            SaveCaptureExportUseCase(client.exports, DesktopCaptureExportFilePicker()),
            ReleaseCaptureExportUseCase(client.exports),
        )
    }
}
