package com.devuloopers.knet.products.desktop.di.apistudio

import com.devuloopers.knet.application.usecase.graphql.ImportGraphQLPersistedQueriesUseCase
import com.devuloopers.knet.application.contract.graphql.GraphQLManifestReader
import com.devuloopers.knet.products.desktop.graphql.DesktopGraphQLManifestReader
import com.devuloopers.knet.application.contract.script.ScriptExecutor
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolAuthoring
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolAuthoringRegistry
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolExecutor
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolExecutorRegistry
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolSchemaStore
import com.devuloopers.knet.application.contract.apistudio.ApiStudioWorkspaceDocumentStore
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolReflection
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolReflectionRegistry
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolSessionExecutor
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolSessionExecutorRegistry
import com.devuloopers.knet.application.contract.apistudio.HttpResponseStreamInterpreter
import com.devuloopers.knet.application.contract.apistudio.HttpResponseStreamInterpreterRegistry
import com.devuloopers.knet.application.usecase.apistudio.ExecuteApiStudioRequestUseCase
import com.devuloopers.knet.application.usecase.apistudio.ApiStudioHttpExecution
import com.devuloopers.knet.application.usecase.apistudio.StudioDocumentCreation
import com.devuloopers.knet.application.usecase.apistudio.StudioDocumentExecution
import com.devuloopers.knet.application.usecase.apistudio.StudioOperationList
import com.devuloopers.knet.application.usecase.apistudio.StudioSchemaImport
import com.devuloopers.knet.application.usecase.apistudio.StudioSchemaReflection
import com.devuloopers.knet.application.usecase.apistudio.StudioSessionOpen
import com.devuloopers.knet.application.usecase.graphql.GraphQLManifestImport
import com.devuloopers.knet.application.usecase.apistudio.CreateApiStudioProtocolDocumentUseCase
import com.devuloopers.knet.application.usecase.apistudio.CreateApiStudioWorkspaceDocumentUseCase
import com.devuloopers.knet.application.usecase.apistudio.DeleteApiStudioWorkspaceDocumentUseCase
import com.devuloopers.knet.application.usecase.apistudio.ExecuteApiStudioProtocolDocumentUseCase
import com.devuloopers.knet.application.usecase.apistudio.ImportApiStudioProtocolSchemaUseCase
import com.devuloopers.knet.application.usecase.apistudio.ListApiStudioProtocolOperationsUseCase
import com.devuloopers.knet.application.usecase.apistudio.LoadApiStudioProtocolSchemaUseCase
import com.devuloopers.knet.application.usecase.apistudio.GetApiStudioWorkspaceDocumentUseCase
import com.devuloopers.knet.application.usecase.apistudio.ObserveApiStudioWorkspaceDocumentsUseCase
import com.devuloopers.knet.application.usecase.apistudio.PromoteApiStudioWorkspaceDocumentUseCase
import com.devuloopers.knet.application.usecase.apistudio.ReadApiStudioProtocolDocumentUseCase
import com.devuloopers.knet.application.usecase.apistudio.RenameApiStudioWorkspaceDocumentUseCase
import com.devuloopers.knet.application.usecase.apistudio.SaveApiStudioProtocolSchemaUseCase
import com.devuloopers.knet.application.usecase.apistudio.UpdateApiStudioWorkspaceContentUseCase
import com.devuloopers.knet.application.usecase.apistudio.ReflectApiStudioProtocolSchemaUseCase
import com.devuloopers.knet.application.usecase.apistudio.OpenApiStudioProtocolSessionUseCase
import com.devuloopers.knet.core.http.client.KNetApiClient
import com.devuloopers.knet.core.http.client.LocalProxyTlsTrust
import com.devuloopers.knet.data.desktop.apistudio.repository.CollectionsRepositoryImpl
import com.devuloopers.knet.data.desktop.apistudio.RoomApiStudioProtocolSchemaStore
import com.devuloopers.knet.data.desktop.apistudio.RoomApiStudioWorkspaceDocumentStore
import com.devuloopers.knet.data.desktop.runtime.CertificateRuntimeRepository
import com.devuloopers.knet.data.desktop.script.DesktopScriptExecutionAdapter
import com.devuloopers.knet.engine.grpc.GrpcApiStudioAuthoringAdapter
import com.devuloopers.knet.engine.grpc.GrpcApiStudioExecutor
import com.devuloopers.knet.engine.grpc.GrpcApiStudioReflectionAdapter
import com.devuloopers.knet.engine.grpc.GrpcClientChannelFactory
import com.devuloopers.knet.engine.grpc.GrpcRequestDraftCodec
import com.devuloopers.knet.engine.graphqlwebsocket.apistudio.GraphQLWebSocketApiStudioAuthoringAdapter
import com.devuloopers.knet.engine.graphqlwebsocket.apistudio.GraphQLWebSocketApiStudioExecutor
import com.devuloopers.knet.engine.graphqlwebsocket.apistudio.GraphQLWebSocketRequestDraftCodec
import com.devuloopers.knet.engine.websocket.WebSocketApiStudioAuthoringAdapter
import com.devuloopers.knet.engine.websocket.WebSocketApiStudioClientFactory
import com.devuloopers.knet.engine.websocket.WebSocketApiStudioExecutor
import com.devuloopers.knet.engine.websocket.WebSocketRequestDraftCodec
import com.devuloopers.knet.engine.sse.integration.apistudio.SseHttpResponseStreamInterpreter
import com.devuloopers.knet.domain.apistudio.usecase.ImportRequestToStudioUseCase
import com.devuloopers.knet.domain.clientNetwork.executor.HttpExecutor
import com.devuloopers.knet.domain.clientNetwork.usecase.ExecuteClientApiRequestUseCase
import com.devuloopers.knet.domain.clientNetwork.usecase.FormatResponseBodyUseCase
import com.devuloopers.knet.domain.collection.repository.CollectionsRepository
import com.devuloopers.knet.domain.collection.usecase.CreateCollectionUseCase
import com.devuloopers.knet.domain.collection.usecase.DeleteCollectionUseCase
import com.devuloopers.knet.domain.collection.usecase.DeleteSavedSessionUseCase
import com.devuloopers.knet.domain.collection.usecase.DeleteUnsavedRequestUseCase
import com.devuloopers.knet.domain.collection.usecase.GetSavedRequestUseCase
import com.devuloopers.knet.domain.collection.usecase.ObserveCollectionsUseCase
import com.devuloopers.knet.domain.collection.usecase.ObserveUnsavedRequestsUseCase
import com.devuloopers.knet.domain.collection.usecase.RenameCollectionUseCase
import com.devuloopers.knet.domain.collection.usecase.SaveRequestToCollectionUseCase
import com.devuloopers.knet.domain.collection.usecase.SaveUnsavedRequestUseCase
import com.devuloopers.knet.domain.collection.usecase.UpdateRequestInCollectionUseCase
import com.devuloopers.knet.storage.database.KNetDatabase
import com.devuloopers.knet.traffic.model.TrafficOrigin
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.bind
import org.koin.dsl.binds

/** API Studio transport, scripting adapter, collections persistence, and promotion workflow. */
internal val apiStudioBindings: Module = module {
    single<GraphQLManifestReader> { DesktopGraphQLManifestReader() }
    factory { ImportGraphQLPersistedQueriesUseCase(get(), get()) } bind GraphQLManifestImport::class
    single {
        val certificates: CertificateRuntimeRepository = get()
        KNetApiClient(
            localProxyTlsTrust = LocalProxyTlsTrust(certificates.rootCertificateDer()),
            captureOrigin = TrafficOrigin.ApiStudio,
        )
    }
    single<HttpExecutor> { get<KNetApiClient>() }
    single<ScriptExecutor> { DesktopScriptExecutionAdapter() }
    single<CollectionsRepository> {
        CollectionsRepositoryImpl(get<KNetDatabase>().collectionDao())
    }
    single<ApiStudioWorkspaceDocumentStore> {
        RoomApiStudioWorkspaceDocumentStore(get<KNetDatabase>().protocolDocumentDao())
    }
    single<ApiStudioProtocolSchemaStore> {
        RoomApiStudioProtocolSchemaStore(get<KNetDatabase>().protocolDocumentDao())
    }
    single { GrpcRequestDraftCodec() }
    single { GrpcApiStudioAuthoringAdapter(get(), get()) } bind ApiStudioProtocolAuthoring::class
    single {
        val certificates: CertificateRuntimeRepository = get()
        GrpcClientChannelFactory(certificates.rootCertificateDer())
    }
    single { GrpcApiStudioExecutor(get(), get(), get()) } binds
        arrayOf(ApiStudioProtocolExecutor::class, ApiStudioProtocolSessionExecutor::class)
    single { GrpcApiStudioReflectionAdapter(get(), get()) } bind ApiStudioProtocolReflection::class
    single { WebSocketRequestDraftCodec() }
    single { WebSocketApiStudioAuthoringAdapter(get()) } bind ApiStudioProtocolAuthoring::class
    single {
        val certificates: CertificateRuntimeRepository = get()
        WebSocketApiStudioClientFactory(certificates.rootCertificateDer())
    }
    single { WebSocketApiStudioExecutor(get(), get()) } binds
        arrayOf(ApiStudioProtocolExecutor::class, ApiStudioProtocolSessionExecutor::class)
    single { GraphQLWebSocketRequestDraftCodec(envelopeParser = get()) }
    single { GraphQLWebSocketApiStudioAuthoringAdapter(get()) } bind ApiStudioProtocolAuthoring::class
    single { GraphQLWebSocketApiStudioExecutor(get(), get(), get(), get(), get()) } binds
        arrayOf(ApiStudioProtocolExecutor::class, ApiStudioProtocolSessionExecutor::class)
    single { ApiStudioProtocolAuthoringRegistry(getAll<ApiStudioProtocolAuthoring>()) }
    single { ApiStudioProtocolExecutorRegistry(getAll<ApiStudioProtocolExecutor>()) }
    single { ApiStudioProtocolSessionExecutorRegistry(getAll<ApiStudioProtocolSessionExecutor>()) }
    single { ApiStudioProtocolReflectionRegistry(getAll<ApiStudioProtocolReflection>()) }
    single<HttpResponseStreamInterpreter> { SseHttpResponseStreamInterpreter(get()) }
    single { HttpResponseStreamInterpreterRegistry(getAll<HttpResponseStreamInterpreter>()) }

    factory { ExecuteClientApiRequestUseCase(get()) }
    factory { FormatResponseBodyUseCase() }
    factory { ExecuteApiStudioRequestUseCase(get(), get(), get(), Dispatchers.IO, get()) } bind ApiStudioHttpExecution::class
    factory { ImportApiStudioProtocolSchemaUseCase(get()) } bind StudioSchemaImport::class
    factory { ListApiStudioProtocolOperationsUseCase(get()) } bind StudioOperationList::class
    factory { CreateApiStudioProtocolDocumentUseCase(get()) } bind StudioDocumentCreation::class
    factory { ReadApiStudioProtocolDocumentUseCase(get()) }
    factory { ExecuteApiStudioProtocolDocumentUseCase(get(), get(), get()) } bind StudioDocumentExecution::class
    factory { SaveApiStudioProtocolSchemaUseCase(get()) }
    factory { LoadApiStudioProtocolSchemaUseCase(get()) }
    factory { ObserveApiStudioWorkspaceDocumentsUseCase(get()) }
    factory { GetApiStudioWorkspaceDocumentUseCase(get()) }
    factory { CreateApiStudioWorkspaceDocumentUseCase(get()) }
    factory { UpdateApiStudioWorkspaceContentUseCase(get()) }
    factory { DeleteApiStudioWorkspaceDocumentUseCase(get()) }
    factory { RenameApiStudioWorkspaceDocumentUseCase(get()) }
    factory { PromoteApiStudioWorkspaceDocumentUseCase(get()) }
    factory { ReflectApiStudioProtocolSchemaUseCase(get()) } bind StudioSchemaReflection::class
    factory { OpenApiStudioProtocolSessionUseCase(get(), get(), get()) } bind StudioSessionOpen::class
    factory { ImportRequestToStudioUseCase() }
    factory { ObserveCollectionsUseCase(get()) }
    factory { ObserveUnsavedRequestsUseCase(get()) }
    factory { SaveUnsavedRequestUseCase(get()) }
    factory { DeleteUnsavedRequestUseCase(get()) }
    factory { DeleteSavedSessionUseCase(get()) }
    factory { CreateCollectionUseCase(get()) }
    factory { DeleteCollectionUseCase(get()) }
    factory { RenameCollectionUseCase(get()) }
    factory { SaveRequestToCollectionUseCase(get()) }
    factory { UpdateRequestInCollectionUseCase(get()) }
    factory { GetSavedRequestUseCase(get()) }
}
