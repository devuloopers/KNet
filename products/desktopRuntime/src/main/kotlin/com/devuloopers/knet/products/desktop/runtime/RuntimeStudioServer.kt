package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.contract.apistudio.ApiStudioWorkspaceContent
import com.devuloopers.knet.application.contract.apistudio.ApiStudioWorkspaceDocumentStore
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolExecutionCommand
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolExecutionEvent
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolExecutionSession
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolRoute
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioArchive
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioCapturedMessage
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioDocument
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioHttpEvent
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioProtocolDocument
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioProtocolEvent
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioResult
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeStudioSchema
import com.devuloopers.knet.application.contract.export.CaptureExportProgress
import com.devuloopers.knet.application.contract.export.CaptureExportRepository
import com.devuloopers.knet.application.contract.export.CaptureExportSource
import com.devuloopers.knet.application.contract.export.StudioExportSession
import com.devuloopers.knet.application.contract.networkconditions.NetworkConditionsRepository
import com.devuloopers.knet.application.contract.networkconditions.resolveApiStudioProxyPort
import com.devuloopers.knet.application.contract.traffic.CaptureSessionState
import com.devuloopers.knet.application.contract.traffic.TrafficQuery
import com.devuloopers.knet.application.contract.traffic.TrafficSource
import com.devuloopers.knet.application.usecase.apistudio.ApiStudioHttpExecutionEvent
import com.devuloopers.knet.application.usecase.apistudio.ExecuteApiStudioRequestUseCase
import com.devuloopers.knet.application.usecase.apistudio.CreateApiStudioProtocolDocumentUseCase
import com.devuloopers.knet.application.usecase.apistudio.ExecuteApiStudioProtocolDocumentUseCase
import com.devuloopers.knet.application.usecase.apistudio.ImportApiStudioProtocolSchemaUseCase
import com.devuloopers.knet.application.usecase.apistudio.ListApiStudioProtocolOperationsUseCase
import com.devuloopers.knet.application.usecase.apistudio.LoadApiStudioProtocolSchemaUseCase
import com.devuloopers.knet.application.usecase.apistudio.OpenApiStudioProtocolSessionUseCase
import com.devuloopers.knet.application.usecase.apistudio.ReflectApiStudioProtocolSchemaUseCase
import com.devuloopers.knet.application.usecase.apistudio.SaveApiStudioProtocolSchemaUseCase
import com.devuloopers.knet.application.usecase.breakpoint.DropMatchingBreakpointsUseCase
import com.devuloopers.knet.application.usecase.graphql.ImportGraphQLPersistedQueriesUseCase
import com.devuloopers.knet.application.usecase.graphql.ObserveGraphQLPersistedQueriesUseCase
import com.devuloopers.knet.application.usecase.proxy.ObserveProxyRuntimeStateUseCase
import com.devuloopers.knet.application.usecase.traffic.ObserveTrafficCaptureStateUseCase
import com.devuloopers.knet.application.usecase.traffic.PrepareStudioCopyUseCase
import com.devuloopers.knet.application.usecase.traffic.PrepareCapturedNetworkRequestUseCase
import com.devuloopers.knet.application.usecase.traffic.prepareApiStudioRequest
import com.devuloopers.knet.domain.clientNetwork.executor.HttpExecutionBytes
import com.devuloopers.knet.domain.collection.repository.CollectionsRepository
import com.devuloopers.knet.domain.settings.usecase.ObserveApplicationSettingsUseCase
import com.devuloopers.knet.domain.settings.usecase.UpdateApplicationSettingsUseCase
import com.devuloopers.knet.domain.workspace.usecase.GetWorkspaceLayoutUseCase
import com.devuloopers.knet.domain.workspace.usecase.UpdateWorkspaceLayoutUseCase
import com.devuloopers.knet.traffic.id.ExchangeId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import org.koin.core.Koin
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/** Serves API Studio from the same profile, stores and outbound engine as Desktop. */
internal class RuntimeStudioServer(private val koin: Koin, private val scope: CoroutineScope) {
    private val collections by lazy { koin.get<CollectionsRepository>() }
    private val documents by lazy { koin.get<ApiStudioWorkspaceDocumentStore>() }
    private val proxy by lazy { koin.get<ObserveProxyRuntimeStateUseCase>().execute() }
    private val capture by lazy { koin.get<ObserveTrafficCaptureStateUseCase>().execute() }
    private val conditions by lazy { koin.get<NetworkConditionsRepository>().configuration }
    private val httpExecutions = mutableMapOf<String, Execution<RuntimeStudioHttpEvent>>()
    private val protocolExecutions = mutableMapOf<String, Execution<RuntimeStudioProtocolEvent>>()
    private val archives = ConcurrentHashMap<String, StudioExportSession>()
    private val tasks = mutableMapOf<String, StudioTask>()
    private val exports by lazy { koin.get<CaptureExportRepository>() }

    suspend fun execute(command: RuntimeStudioCommand): RuntimeStudioResult = when (command) {
        RuntimeStudioCommand.Snapshot -> RuntimeStudioResult.Snapshot(
            collections.observeCollections().first(),
            collections.observeUnsavedRequests().first(),
            documents.observeDocuments().first().map(RuntimeStudioDocument::from),
            koin.get<ObserveApplicationSettingsUseCase>().execute().first(),
            koin.get<GetWorkspaceLayoutUseCase>().execute().first(),
            proxy.value,
            capture.value is CaptureSessionState.Capturing,
            conditions.value.enabled,
            koin.get<ObserveGraphQLPersistedQueriesUseCase>().execute().value,
        )
        is RuntimeStudioCommand.ImportTraffic -> importTraffic(command)
        is RuntimeStudioCommand.ReadRequest -> RuntimeStudioResult.Request(collections.getRequestById(command.id))
        is RuntimeStudioCommand.ReadCollection -> RuntimeStudioResult.Collection(collections.getCollectionById(command.id))
        is RuntimeStudioCommand.SaveCollection -> accepted { collections.saveCollection(command.value) }
        is RuntimeStudioCommand.DeleteCollection -> accepted { collections.deleteCollection(command.id) }
        is RuntimeStudioCommand.SaveFolder -> accepted { collections.saveFolder(command.collectionId, command.folder) }
        is RuntimeStudioCommand.DeleteFolder -> accepted { collections.deleteFolder(command.id) }
        is RuntimeStudioCommand.SaveRequest -> accepted {
            collections.saveRequest(command.collectionId, command.folderId, command.value)
        }
        is RuntimeStudioCommand.DeleteRequest -> accepted {
            if (command.unsaved) collections.deleteUnsavedRequest(command.id) else collections.deleteRequest(command.id)
        }
        is RuntimeStudioCommand.SaveUnsaved -> accepted { collections.saveUnsavedRequest(command.value) }
        is RuntimeStudioCommand.PromoteToNew -> accepted {
            collections.saveUnsavedToNewCollectionTx(command.collection, command.folder, command.value, command.draft)
        }
        is RuntimeStudioCommand.PromoteToExisting -> accepted {
            collections.saveUnsavedToExistingCollectionTx(command.collectionId, command.folderId, command.value, command.draft)
        }
        is RuntimeStudioCommand.SetLayout -> accepted {
            koin.get<UpdateWorkspaceLayoutUseCase>().execute { prior ->
                prior.copy(
                    activeRequestSubTab = command.requestTab ?: prior.activeRequestSubTab,
                    activeScriptPhase = command.scriptPhase ?: prior.activeScriptPhase,
                    activeResponseSubTab = command.responseTab ?: prior.activeResponseSubTab,
                    activeSessionId = command.session ?: prior.activeSessionId,
                )
            }
        }
        is RuntimeStudioCommand.SetScriptLanguage -> accepted {
            koin.get<UpdateApplicationSettingsUseCase>().execute { it.copy(defaultScriptLanguage = command.language) }
        }
        is RuntimeStudioCommand.ImportManifest -> RuntimeStudioResult.Manifest(
            koin.get<ImportGraphQLPersistedQueriesUseCase>().execute(command.url, command.path),
        )
        is RuntimeStudioCommand.DropBreakpoints -> RuntimeStudioResult.Dropped(
            koin.get<DropMatchingBreakpointsUseCase>().execute(command.url, command.method),
        )
        is RuntimeStudioCommand.ReadDocument -> RuntimeStudioResult.Document(
            documents.document(command.id)?.let(RuntimeStudioDocument::from),
        )
        is RuntimeStudioCommand.CreateDocument -> accepted { documents.createDocument(command.document.toDocument()) }
        is RuntimeStudioCommand.UpdateDocument -> accepted {
            documents.updateContent(command.id, ApiStudioWorkspaceContent(
                command.editor, command.kind, command.name, command.badge, command.version, command.payload.copyBytes(),
            ))
        }
        is RuntimeStudioCommand.DeleteDocument -> accepted { documents.deleteDocument(command.id) }
        is RuntimeStudioCommand.RenameDocument -> accepted { documents.renameDocument(command.id, command.name) }
        is RuntimeStudioCommand.PromoteDocument -> accepted {
            documents.promoteToExistingCollection(command.id, command.name, command.origin, command.collectionId, command.folderId)
        }
        is RuntimeStudioCommand.PromoteDocumentToNew -> accepted {
            documents.promoteToNewCollection(command.id, command.name, command.origin, command.collection, command.folder)
        }
        is RuntimeStudioCommand.StartHttp -> accepted { startHttp(command) }
        is RuntimeStudioCommand.NextHttp -> nextHttp(command.executionId)
        is RuntimeStudioCommand.CancelHttp -> accepted { httpExecutions.remove(command.executionId)?.job?.cancel() }
        is RuntimeStudioCommand.ImportSchema -> koin.get<ImportApiStudioProtocolSchemaUseCase>()
            .execute(command.kind, command.id, command.bytes.copyBytes()).reply { RuntimeStudioResult.SchemaImport(it) }
        is RuntimeStudioCommand.ListOperations -> RuntimeStudioResult.Operations(
            koin.get<ListApiStudioProtocolOperationsUseCase>().execute(command.kind),
        )
        is RuntimeStudioCommand.PrepareProtocol -> koin.get<CreateApiStudioProtocolDocumentUseCase>()
            .execute(command.kind, command.draft).reply {
                RuntimeStudioResult.ProtocolDocument(RuntimeStudioProtocolDocument.from(it))
            }
        is RuntimeStudioCommand.SaveSchema -> accepted {
            koin.get<SaveApiStudioProtocolSchemaUseCase>().execute(command.source.toSource())
        }
        is RuntimeStudioCommand.LoadSchema -> RuntimeStudioResult.Schema(
            koin.get<LoadApiStudioProtocolSchemaUseCase>().execute(command.kind, command.id)?.let(RuntimeStudioSchema::from),
        )
        is RuntimeStudioCommand.Reflect -> beginTask(command.id) {
            koin.get<ReflectApiStudioProtocolSchemaUseCase>()
                .execute(command.kind, command.target.copy(route = protocolRoute())).reply {
                RuntimeStudioResult.Reflect(RuntimeStudioSchema.from(it.source), it.summary)
            }
        }
        is RuntimeStudioCommand.StartProtocol -> startProtocol(command)
        is RuntimeStudioCommand.NextProtocol -> {
            val archive = protocolExecutions[command.executionId]?.archive
            next(protocolExecutions, command.executionId) { event, finished ->
                RuntimeStudioResult.Protocol(event, finished, archive?.get()?.wireArchive())
            }
        }
        is RuntimeStudioCommand.SendProtocol -> session(command.executionId).send(command.message)
            .reply { RuntimeStudioResult.Accepted }
        is RuntimeStudioCommand.HalfCloseProtocol -> session(command.executionId).halfClose()
            .reply { RuntimeStudioResult.Accepted }
        is RuntimeStudioCommand.CancelProtocol -> accepted {
            protocolExecutions.remove(command.executionId)?.let {
                it.session?.cancel()
                it.job.cancel()
            }
        }
        is RuntimeStudioCommand.NextTask -> pollTask(command.id)
        is RuntimeStudioCommand.CancelTask -> accepted {
            tasks.remove(command.id)?.let { task ->
                task.job.cancelAndJoin()
                if (task.result.isCompleted && !task.result.isCancelled) {
                    (task.result.await() as? RuntimeStudioResult.Export)?.let { exports.release(it.prepared) }
                }
            }
        }
        is RuntimeStudioCommand.PrepareExport -> RuntimeStudioResult.Export(exports.prepare(CaptureExportSource.Studio(command.id)))
        is RuntimeStudioCommand.PrepareTrafficExport -> beginTask(command.id) {
            RuntimeStudioResult.Export(exports.prepare(command.source))
        }
        is RuntimeStudioCommand.WriteExport -> beginTask(command.id) { progress ->
            exports.write(command.prepared, command.options, command.destination) { progress.value = it }
            RuntimeStudioResult.Accepted
        }
        is RuntimeStudioCommand.ReleaseExport -> accepted { exports.release(command.prepared) }
        is RuntimeStudioCommand.ReleaseArchive -> accepted { archives.remove(command.id)?.release() }
        is RuntimeStudioCommand.Copy -> RuntimeStudioResult.Text(
            koin.get<PrepareStudioCopyUseCase>().execute(command.id, command.preset),
        )
    }

    private fun startHttp(command: RuntimeStudioCommand.StartHttp) {
        check(command.executionId !in httpExecutions && httpExecutions.size < 16)
        val port = resolveApiStudioProxyPort(capture.value, conditions.value, proxy.value)
        val events = Channel<RuntimeStudioHttpEvent>(8)
        val job = scope.launch {
            try {
                koin.get<ExecuteApiStudioRequestUseCase>().executeStreaming(command.request, port).collect { event ->
                    events.send(when (event) {
                        is ApiStudioHttpExecutionEvent.ResponseHead -> RuntimeStudioHttpEvent.Head(
                            event.value, event.exportSession?.wireArchive(),
                        )
                        is ApiStudioHttpExecutionEvent.BodyChunk -> RuntimeStudioHttpEvent.Chunk(HttpExecutionBytes(event.value.copyBytes()))
                        is ApiStudioHttpExecutionEvent.Completed -> RuntimeStudioHttpEvent.Complete(
                            event.value.result, event.value.formattedBody, event.value.mimeType,
                            event.value.testResults, event.value.consoleLogs, event.value.exportSession?.wireArchive(),
                        )
                    })
                }
                events.close()
            } catch (cancelled: CancellationException) {
                events.cancel()
                throw cancelled
            } catch (_: Exception) {
                events.close(IllegalStateException("API Studio execution could not be completed."))
            }
        }
        httpExecutions[command.executionId] = Execution(job, events)
    }

    private suspend fun importTraffic(command: RuntimeStudioCommand.ImportTraffic): RuntimeStudioResult {
        val id = ExchangeId(command.id)
        val traffic = koin.get<TrafficQuery>()
        val exchange = traffic.getExchange(id) ?: return missingTraffic()
        val ingress = exchange.connectionId?.let { traffic.getConnectionIngress(it)?.ingress }
        if (TrafficSource.fromIngress(ingress) != command.source.toSource()) return missingTraffic()
        val captured = koin.get<PrepareCapturedNetworkRequestUseCase>()
            .prepareApiStudioRequest(id, koin.get(), koin.get(), koin.get()) ?: return missingTraffic()
        return RuntimeStudioResult.Captured(
            captured.sourceExchangeId, captured.kind, captured.spec,
            captured.messages.map {
                RuntimeStudioCapturedMessage(it.kind.value, it.direction, HttpExecutionBytes(it.copyPayload()))
            },
        )
    }

    private fun missingTraffic() = RuntimeStudioResult.Failed("KNet could not load the complete captured request.")

    private fun nextHttp(id: String): RuntimeStudioResult =
        next(httpExecutions, id, RuntimeStudioResult::Http)

    private fun <Event> next(
        executions: MutableMap<String, Execution<Event>>,
        id: String,
        reply: (Event?, Boolean) -> RuntimeStudioResult,
    ): RuntimeStudioResult {
        val execution = executions[id] ?: error("Unknown API Studio execution.")
        val next = execution.events.tryReceive()
        if (next.isClosed) executions.remove(id)
        next.exceptionOrNull()?.let { throw it }
        return reply(next.getOrNull(), next.isClosed)
    }

    private fun startProtocol(command: RuntimeStudioCommand.StartProtocol): RuntimeStudioResult {
        check(command.executionId !in protocolExecutions && protocolExecutions.size < 16)
        val authored = ApiStudioProtocolExecutionCommand(command.document.toDocument(), protocolRoute())
        val session = if (command.interactive) {
            koin.get<OpenApiStudioProtocolSessionUseCase>().execute(authored).getOrElse { return failure(it) }
        } else null
        val source: Flow<ApiStudioProtocolExecutionEvent> =
            session?.events ?: koin.get<ExecuteApiStudioProtocolDocumentUseCase>().execute(authored)
        val events = Channel<RuntimeStudioProtocolEvent>(8)
        val archive = AtomicReference(session?.exportSession)
        val job = scope.launch {
            try {
                source.collect { event ->
                    if (event is ApiStudioProtocolExecutionEvent.Started && event.exportSession != null) {
                        archive.set(event.exportSession)
                    }
                    events.send(event.toWireEvent())
                }
                events.close()
            } catch (cancelled: CancellationException) {
                events.cancel()
                throw cancelled
            } catch (_: Exception) {
                events.close(IllegalStateException("The protocol execution could not be completed."))
            }
        }
        protocolExecutions[command.executionId] = Execution(job, events, session, archive)
        return RuntimeStudioResult.ProtocolOpened(archive.get()?.wireArchive())
    }

    private fun session(id: String): ApiStudioProtocolExecutionSession =
        checkNotNull(protocolExecutions[id]?.session) { "That Studio session is closed." }

    private fun protocolRoute(): ApiStudioProtocolRoute =
        resolveApiStudioProxyPort(capture.value, conditions.value, proxy.value)?.let { ApiStudioProtocolRoute.LocalProxy(port = it) }
            ?: ApiStudioProtocolRoute.Direct

    private fun ApiStudioProtocolExecutionEvent.toWireEvent(): RuntimeStudioProtocolEvent = when (this) {
        is ApiStudioProtocolExecutionEvent.Started -> RuntimeStudioProtocolEvent.Started(
            summary, negotiatedApplicationProtocol, serverResponseReceived, responseHeaders,
        )
        is ApiStudioProtocolExecutionEvent.Message -> with(message) {
            RuntimeStudioProtocolEvent.Message(sequence, direction, contentType, displayText, HttpExecutionBytes(copyPayload()))
        }
        is ApiStudioProtocolExecutionEvent.Completed -> RuntimeStudioProtocolEvent.Complete(statusCode, statusMessage, actualProtocol, trailers)
        is ApiStudioProtocolExecutionEvent.Failed -> RuntimeStudioProtocolEvent.Failed(
            code, message, retryable, actualProtocol, serverResponseReceived, responseStatus, responseHeaders, trailers,
        )
    }

    private inline fun <Value> Result<Value>.reply(success: (Value) -> RuntimeStudioResult): RuntimeStudioResult =
        fold(success, ::failure)

    private fun failure(error: Throwable): RuntimeStudioResult.Failed {
        if (error is CancellationException) throw error
        return RuntimeStudioResult.Failed(error.message?.take(1024) ?: "The Studio operation failed.")
    }

    private fun StudioExportSession.wireArchive(): RuntimeStudioArchive {
        if (eligible.value || responseReceived.value) archives.putIfAbsent(id, this)
        return RuntimeStudioArchive(id, copyKind, eligible.value, responseReceived.value)
    }

    private fun beginTask(id: String, action: suspend (MutableStateFlow<CaptureExportProgress?>) -> RuntimeStudioResult): RuntimeStudioResult {
        check(id !in tasks && tasks.size < 16)
        val result = CompletableDeferred<RuntimeStudioResult>()
        val progress = MutableStateFlow<CaptureExportProgress?>(null)
        val job = scope.launch {
            try {
                result.complete(action(progress))
            } catch (cancelled: CancellationException) {
                result.cancel(cancelled)
                throw cancelled
            } catch (failure: Exception) {
                result.complete(failure(failure))
            }
        }
        tasks[id] = StudioTask(job, result, progress)
        return RuntimeStudioResult.Accepted
    }

    private suspend fun pollTask(id: String): RuntimeStudioResult.Task {
        val task = tasks[id] ?: error("Unknown API Studio task.")
        if (!task.result.isCompleted) return RuntimeStudioResult.Task(null, task.progress.value)
        tasks.remove(id)
        return RuntimeStudioResult.Task(task.result.await(), task.progress.value)
    }

    private inline fun accepted(action: () -> Unit): RuntimeStudioResult {
        action()
        return RuntimeStudioResult.Accepted
    }

    private data class Execution<Event>(
        val job: Job,
        val events: Channel<Event>,
        val session: ApiStudioProtocolExecutionSession? = null,
        val archive: AtomicReference<StudioExportSession?> = AtomicReference(null),
    )

    private data class StudioTask(
        val job: Job, val result: CompletableDeferred<RuntimeStudioResult>, val progress: MutableStateFlow<CaptureExportProgress?>,
    )
}
