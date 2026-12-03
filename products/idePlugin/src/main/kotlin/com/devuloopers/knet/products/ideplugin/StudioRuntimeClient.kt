package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.apistudio.ApiStudioWorkspaceContent
import com.devuloopers.knet.application.contract.apistudio.ApiStudioWorkspaceDocument
import com.devuloopers.knet.application.contract.apistudio.ApiStudioWorkspaceDocumentStore
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolExecutionCommand
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolExecutionEvent
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolExecutionSession
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolMessage
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolOutboundMessage
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolReflectionResult
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolSchemaSource
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolSchemaStore
import com.devuloopers.knet.application.contract.desktopruntime.*
import com.devuloopers.knet.application.contract.export.CaptureExportOptions
import com.devuloopers.knet.application.contract.export.CaptureExportProgress
import com.devuloopers.knet.application.contract.export.CaptureExportRepository
import com.devuloopers.knet.application.contract.export.CaptureExportSource
import com.devuloopers.knet.application.contract.export.PreparedCaptureExport
import com.devuloopers.knet.application.contract.export.StudioExportSession
import com.devuloopers.knet.application.contract.proxy.ProxyRuntimeState
import com.devuloopers.knet.application.contract.traffic.CaptureSessionState
import com.devuloopers.knet.application.contract.traffic.WorkspaceCaptureSnapshot
import com.devuloopers.knet.application.usecase.apistudio.ApiStudioExecutionResult
import com.devuloopers.knet.application.usecase.apistudio.ApiStudioHttpExecution
import com.devuloopers.knet.application.usecase.apistudio.ApiStudioHttpExecutionEvent
import com.devuloopers.knet.application.usecase.apistudio.StudioDocumentCreation
import com.devuloopers.knet.application.usecase.apistudio.StudioDocumentExecution
import com.devuloopers.knet.application.usecase.apistudio.StudioOperationList
import com.devuloopers.knet.application.usecase.apistudio.StudioSchemaImport
import com.devuloopers.knet.application.usecase.apistudio.StudioSchemaReflection
import com.devuloopers.knet.application.usecase.apistudio.StudioSessionOpen
import com.devuloopers.knet.domain.apistudio.naming.RequestNameOrigin
import com.devuloopers.knet.domain.clientNetwork.executor.HttpExecutionBodyChunk
import com.devuloopers.knet.domain.clientNetwork.executor.HttpExecutionBytes
import com.devuloopers.knet.domain.clientNetwork.executor.HttpExecutionResponseHead
import com.devuloopers.knet.domain.clientNetwork.model.ExecutionResult
import com.devuloopers.knet.domain.collection.model.ApiCollection
import com.devuloopers.knet.domain.collection.model.CollectionFolder
import com.devuloopers.knet.domain.collection.model.SavedApiRequest
import com.devuloopers.knet.domain.collection.repository.CollectionsRepository
import com.devuloopers.knet.domain.request.descriptor.RequestKindId
import com.devuloopers.knet.domain.settings.model.ApplicationSettings
import com.devuloopers.knet.domain.settings.repository.ApplicationSettingsRepository
import com.devuloopers.knet.domain.workspace.model.WorkspaceLayoutSettings
import com.devuloopers.knet.domain.workspace.repository.WidgetPreferencesRepository
import com.devuloopers.knet.traffic.id.CaptureSessionId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.uuid.Uuid

/** Keeps IDE presentation state synchronized with the out-of-process Studio profile. */
internal class StudioRuntimeClient(private val runtime: KNetRuntimeClient, private val scope: CoroutineScope) {
    private val snapshotLock = Mutex()
    private val snapshot = MutableStateFlow<RuntimeStudioResult.Snapshot?>(null)
    val proxy = MutableStateFlow<ProxyRuntimeState>(ProxyRuntimeState.Stopped)
    val capture = MutableStateFlow(WorkspaceCaptureSnapshot())
    val manifestRevision = MutableStateFlow(0L)

    suspend fun refresh(): Unit = snapshotLock.withLock {
        val reply = runtime.request(RuntimeRequest.Studio(RuntimeStudioCommand.Snapshot)) as? RuntimeReply.Studio ?: return@withLock
        val value = reply.value as? RuntimeStudioResult.Snapshot ?: return@withLock
        snapshot.value = value
        proxy.value = value.proxy
        capture.value = WorkspaceCaptureSnapshot(
            sessionState = if (value.captureActive) CaptureSessionState.Capturing(CaptureSessionId("studio-runtime"))
                else CaptureSessionState.Inactive,
        )
        manifestRevision.value = value.manifestRevision
    }

    suspend inline fun <reified Result : RuntimeStudioResult> request(command: RuntimeStudioCommand): Result {
        val reply = runtime.request(RuntimeRequest.Studio(command))
        val value = (reply as? RuntimeReply.Studio)?.value
        return value as? Result ?: error(
            (value as? RuntimeStudioResult.Failed)?.message ?: "The KNet runtime could not complete the API Studio operation.",
        )
    }

    private suspend fun save(command: RuntimeStudioCommand) {
        request<RuntimeStudioResult.Accepted>(command)
        refresh()
    }

    private fun <Value> observe(get: (RuntimeStudioResult.Snapshot) -> Value) =
        snapshot.filterNotNull().map(get).distinctUntilChanged()

    val collections: CollectionsRepository = object : CollectionsRepository {
        override fun observeCollections() = observe { it.collections }
        override fun observeUnsavedRequests() = observe { it.drafts }

        override suspend fun getCollectionById(id: String): ApiCollection? =
            request<RuntimeStudioResult.Collection>(RuntimeStudioCommand.ReadCollection(id)).value

        override suspend fun getRequestById(id: String): SavedApiRequest? =
            request<RuntimeStudioResult.Request>(RuntimeStudioCommand.ReadRequest(id)).value

        override suspend fun saveCollection(collection: ApiCollection) = save(RuntimeStudioCommand.SaveCollection(collection))
        override suspend fun deleteCollection(collectionId: String) = save(RuntimeStudioCommand.DeleteCollection(collectionId))

        override suspend fun saveFolder(collectionId: String, folder: CollectionFolder) =
            save(RuntimeStudioCommand.SaveFolder(collectionId, folder))

        override suspend fun deleteFolder(folderId: String) = save(RuntimeStudioCommand.DeleteFolder(folderId))

        override suspend fun saveRequest(collectionId: String, folderId: String, request: SavedApiRequest) =
            save(RuntimeStudioCommand.SaveRequest(collectionId, folderId, request))

        override suspend fun deleteRequest(requestId: String) = save(RuntimeStudioCommand.DeleteRequest(requestId, unsaved = false))
        override suspend fun saveUnsavedRequest(request: SavedApiRequest) = save(RuntimeStudioCommand.SaveUnsaved(request))

        override suspend fun deleteUnsavedRequest(requestId: String) =
            save(RuntimeStudioCommand.DeleteRequest(requestId, unsaved = true))

        override suspend fun saveUnsavedToNewCollectionTx(
            collection: ApiCollection, folder: CollectionFolder, request: SavedApiRequest, unsavedRequestIdToDelete: String,
        ) = save(RuntimeStudioCommand.PromoteToNew(collection, folder, request, unsavedRequestIdToDelete))

        override suspend fun saveUnsavedToExistingCollectionTx(
            collectionId: String, folderId: String, request: SavedApiRequest, unsavedRequestIdToDelete: String,
        ) = save(RuntimeStudioCommand.PromoteToExisting(collectionId, folderId, request, unsavedRequestIdToDelete))
    }

    val documents: ApiStudioWorkspaceDocumentStore = object : ApiStudioWorkspaceDocumentStore {
        override fun observeDocuments() = observe { it.documents }.map { it.map(RuntimeStudioDocument::toDocument) }

        override suspend fun document(id: String): ApiStudioWorkspaceDocument? =
            request<RuntimeStudioResult.Document>(RuntimeStudioCommand.ReadDocument(id)).value?.toDocument()

        override suspend fun createDocument(document: ApiStudioWorkspaceDocument) =
            save(RuntimeStudioCommand.CreateDocument(RuntimeStudioDocument.from(document)))

        override suspend fun updateContent(id: String, content: ApiStudioWorkspaceContent) {
            save(RuntimeStudioCommand.UpdateDocument(
                id, content.editorId, content.requestKind, content.suggestedName, content.badgeLabel,
                content.payloadVersion, HttpExecutionBytes(content.copyPayload()),
            ))
        }

        override suspend fun deleteDocument(id: String) = save(RuntimeStudioCommand.DeleteDocument(id))
        override suspend fun renameDocument(id: String, name: String) = save(RuntimeStudioCommand.RenameDocument(id, name))

        override suspend fun promoteToExistingCollection(
            id: String, name: String, nameOrigin: RequestNameOrigin, collectionId: String, folderId: String,
        ) = save(RuntimeStudioCommand.PromoteDocument(id, name, nameOrigin, collectionId, folderId))

        override suspend fun promoteToNewCollection(
            id: String, name: String, nameOrigin: RequestNameOrigin, collection: ApiCollection, folder: CollectionFolder,
        ) = save(RuntimeStudioCommand.PromoteDocumentToNew(id, name, nameOrigin, collection, folder))
    }

    val applicationSettings: ApplicationSettingsRepository = object : ApplicationSettingsRepository {
        override val settings = observe { it.settings }

        override suspend fun update(transform: (ApplicationSettings) -> ApplicationSettings) {
            val current = settings.first()
            val next = transform(current)
            if (next.defaultScriptLanguage != current.defaultScriptLanguage) {
                save(RuntimeStudioCommand.SetScriptLanguage(next.defaultScriptLanguage))
            }
        }
    }

    val workspaceLayout: WidgetPreferencesRepository = object : WidgetPreferencesRepository {
        override val settingsFlow = observe { it.layout }

        override suspend fun updateSettings(transform: (WorkspaceLayoutSettings) -> WorkspaceLayoutSettings) {
            val prior = settingsFlow.first()
            val next = transform(prior)
            if (prior == next) return
            save(RuntimeStudioCommand.SetLayout(
                next.activeRequestSubTab.takeIf { it != prior.activeRequestSubTab },
                next.activeScriptPhase.takeIf { it != prior.activeScriptPhase },
                next.activeResponseSubTab.takeIf { it != prior.activeResponseSubTab },
                next.activeSessionId.takeIf { it != prior.activeSessionId },
            ))
        }
    }

    val http: ApiStudioHttpExecution = ApiStudioHttpExecution { document, _ ->
        flow {
            val id = Uuid.random().toString()
            val archive = ArchiveReference()
            var finished = false
            try {
                request<RuntimeStudioResult.Accepted>(RuntimeStudioCommand.StartHttp(id, document))
                while (!finished) {
                    val batch = request<RuntimeStudioResult.Http>(RuntimeStudioCommand.NextHttp(id))
                    when (val event = batch.event) {
                        is RuntimeStudioHttpEvent.Head -> emit(ApiStudioHttpExecutionEvent.ResponseHead(
                            event.value, archive.update(event.archive),
                        ))
                        is RuntimeStudioHttpEvent.Chunk -> emit(ApiStudioHttpExecutionEvent.BodyChunk(HttpExecutionBodyChunk(event.value.copyBytes())))
                        is RuntimeStudioHttpEvent.Complete -> emit(ApiStudioHttpExecutionEvent.Completed(
                            ApiStudioExecutionResult(
                                event.result, event.formattedBody, event.mimeType, event.assertions, event.console,
                                archive.update(event.archive),
                            ),
                        ))
                        null -> if (!batch.finished) delay(20)
                    }
                    finished = batch.finished
                }
            } finally {
                if (!finished) withContext(NonCancellable) {
                    runCatching { request<RuntimeStudioResult.Accepted>(RuntimeStudioCommand.CancelHttp(id)) }
                }
            }
        }
    }

    val schemas: ApiStudioProtocolSchemaStore = object : ApiStudioProtocolSchemaStore {
        override suspend fun saveSchema(source: ApiStudioProtocolSchemaSource) {
            request<RuntimeStudioResult.Accepted>(RuntimeStudioCommand.SaveSchema(RuntimeStudioSchema.from(source)))
        }

        override suspend fun schema(kind: RequestKindId, sourceId: String): ApiStudioProtocolSchemaSource? =
            request<RuntimeStudioResult.Schema>(RuntimeStudioCommand.LoadSchema(kind, sourceId)).value?.toSource()
    }

    val schemaImport = StudioSchemaImport { kind, sourceId, bytes ->
        operation {
            request<RuntimeStudioResult.SchemaImport>(RuntimeStudioCommand.ImportSchema(kind, sourceId, HttpExecutionBytes(bytes))).value
        }
    }
    val operations = StudioOperationList { kind ->
        request<RuntimeStudioResult.Operations>(RuntimeStudioCommand.ListOperations(kind)).value
    }
    val documentCreation = StudioDocumentCreation { kind, draft ->
        operation {
            request<RuntimeStudioResult.ProtocolDocument>(RuntimeStudioCommand.PrepareProtocol(kind, draft)).value.toDocument()
        }
    }
    val reflection = StudioSchemaReflection { kind, target ->
        operation {
            val reply = task<RuntimeStudioResult.Reflect> { id -> RuntimeStudioCommand.Reflect(id, kind, target) }
            ApiStudioProtocolReflectionResult(reply.schema.toSource(), reply.summary)
        }
    }

    val protocolExecution = StudioDocumentExecution { command ->
        flow {
            val id = Uuid.random().toString()
            try {
                startProtocol(id, command, interactive = false)
                collectProtocol(id, ArchiveReference())
            } finally {
                cancelProtocol(id)
            }
        }
    }

    val protocolSession = StudioSessionOpen { command ->
        operation {
            val id = Uuid.random().toString()
            val opened = try {
                startProtocol(id, command, interactive = true)
            } catch (failure: Exception) {
                cancelProtocol(id)
                throw failure
            }
            val archive = ArchiveReference()
            object : ApiStudioProtocolExecutionSession {
                override val exportSession = archive.update(opened.archive)
                override val events = flow {
                    try { collectProtocol(id, archive) } finally { cancelProtocol(id) }
                }

                override suspend fun send(message: ApiStudioProtocolOutboundMessage): kotlin.Result<Unit> =
                    operation { request<RuntimeStudioResult.Accepted>(RuntimeStudioCommand.SendProtocol(id, message)); Unit }

                override suspend fun halfClose(): kotlin.Result<Unit> =
                    operation { request<RuntimeStudioResult.Accepted>(RuntimeStudioCommand.HalfCloseProtocol(id)); Unit }

                override fun cancel() { scope.launch { cancelProtocol(id) } }
            }
        }
    }

    private suspend fun startProtocol(
        id: String, command: ApiStudioProtocolExecutionCommand, interactive: Boolean,
    ): RuntimeStudioResult.ProtocolOpened =
        request<RuntimeStudioResult.ProtocolOpened>(RuntimeStudioCommand.StartProtocol(
            id, RuntimeStudioProtocolDocument.from(command.document), interactive,
        ))

    private suspend fun cancelProtocol(id: String) = withContext(NonCancellable) {
        runCatching { request<RuntimeStudioResult.Accepted>(RuntimeStudioCommand.CancelProtocol(id)) }
    }

    private suspend fun FlowCollector<ApiStudioProtocolExecutionEvent>.collectProtocol(id: String, archive: ArchiveReference) {
        while (true) {
            val reply = request<RuntimeStudioResult.Protocol>(RuntimeStudioCommand.NextProtocol(id))
            val session = archive.update(reply.archive)
            val event = when (val wire = reply.event) {
                is RuntimeStudioProtocolEvent.Started -> ApiStudioProtocolExecutionEvent.Started(
                    wire.summary, wire.protocol, wire.received, wire.headers, session,
                )
                is RuntimeStudioProtocolEvent.Message -> ApiStudioProtocolExecutionEvent.Message(
                    ApiStudioProtocolMessage(wire.sequence, wire.direction, wire.contentType, wire.text, wire.bytes.copyBytes()),
                )
                is RuntimeStudioProtocolEvent.Complete -> ApiStudioProtocolExecutionEvent.Completed(
                    wire.status, wire.message, wire.protocol, wire.trailers,
                )
                is RuntimeStudioProtocolEvent.Failed -> ApiStudioProtocolExecutionEvent.Failed(
                    wire.code, wire.message, wire.retryable, wire.protocol, wire.received, wire.status, wire.headers, wire.trailers,
                )
                null -> null
            }
            if (event != null) emit(event)
            if (reply.finished) break
            if (event == null) delay(20)
        }
    }

    val exports: CaptureExportRepository = object : CaptureExportRepository {
        override suspend fun prepare(source: CaptureExportSource): PreparedCaptureExport {
            return if (source is CaptureExportSource.Studio) {
                request<RuntimeStudioResult.Export>(RuntimeStudioCommand.PrepareExport(source.id)).prepared
            } else {
                task<RuntimeStudioResult.Export> { id -> RuntimeStudioCommand.PrepareTrafficExport(id, source) }.prepared
            }
        }

        override suspend fun write(
            prepared: PreparedCaptureExport, options: CaptureExportOptions, destination: String,
            progress: (CaptureExportProgress) -> Unit,
        ) {
            task<RuntimeStudioResult.Accepted>(progress) { id ->
                RuntimeStudioCommand.WriteExport(id, prepared, options, destination)
            }
        }

        override suspend fun release(prepared: PreparedCaptureExport) {
            request<RuntimeStudioResult.Accepted>(RuntimeStudioCommand.ReleaseExport(prepared))
        }
    }

    private suspend inline fun <reified Value : RuntimeStudioResult> task(
        crossinline progress: (CaptureExportProgress) -> Unit = {},
        start: (String) -> RuntimeStudioCommand,
    ): Value {
        val id = Uuid.random().toString()
        var finished = false
        try {
            request<RuntimeStudioResult.Accepted>(start(id))
            while (true) {
                val next = request<RuntimeStudioResult.Task>(RuntimeStudioCommand.NextTask(id))
                next.progress?.let { progress(it) }
                val result = next.result
                if (result != null) {
                    finished = true
                    return result as? Value ?: error(
                        (result as? RuntimeStudioResult.Failed)?.message ?: "The Studio task failed.",
                    )
                }
                delay(75)
            }
        } finally {
            if (!finished) withContext(NonCancellable) {
                runCatching { request<RuntimeStudioResult.Accepted>(RuntimeStudioCommand.CancelTask(id)) }
            }
        }
    }

    private inner class ArchiveReference {
        private var current: RemoteStudioArchive? = null

        fun update(archive: RuntimeStudioArchive?): StudioExportSession? {
            if (archive == null) return current
            val handle = current ?: RemoteStudioArchive(archive).also { current = it }
            handle.eligible.value = archive.eligible
            handle.responseReceived.value = archive.responseReceived
            return handle
        }
    }

    /** The child records original evidence. The host observes and releases the resulting handle. */
    private inner class RemoteStudioArchive(archive: RuntimeStudioArchive) : StudioExportSession {
        override val id = archive.id
        override val copyKind = archive.kind
        override val eligible = MutableStateFlow(archive.eligible)
        override val responseReceived = MutableStateFlow(archive.responseReceived)
        override suspend fun response(head: HttpExecutionResponseHead) = readOnly()
        override suspend fun append(bytes: ByteArray) = readOnly()
        override suspend fun complete(result: ExecutionResult) = readOnly()
        override suspend fun event(event: ApiStudioProtocolExecutionEvent) = readOnly()
        override fun interrupted() = Unit

        override fun release() {
            scope.launch {
                runCatching { request<RuntimeStudioResult.Accepted>(RuntimeStudioCommand.ReleaseArchive(id)) }
            }
        }

        private fun readOnly(): Nothing = error("Studio evidence is owned by the runtime process.")
    }

    private inline fun <Value> operation(action: () -> Value): Result<Value> = try {
        Result.success(action())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        Result.failure(failure)
    }
}
