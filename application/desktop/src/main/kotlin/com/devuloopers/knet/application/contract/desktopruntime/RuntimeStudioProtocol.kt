package com.devuloopers.knet.application.contract.desktopruntime

import com.devuloopers.knet.application.contract.apistudio.*
import com.devuloopers.knet.application.contract.export.CaptureExportOptions
import com.devuloopers.knet.application.contract.export.CaptureExportProgress
import com.devuloopers.knet.application.contract.export.CaptureExportSource
import com.devuloopers.knet.application.contract.export.PreparedCaptureExport
import com.devuloopers.knet.application.contract.traffic.TrafficCopyPreset
import com.devuloopers.knet.application.contract.graphql.GraphQLManifestImportResult
import com.devuloopers.knet.application.contract.proxy.ProxyRuntimeState
import com.devuloopers.knet.domain.apistudio.naming.RequestNameOrigin
import com.devuloopers.knet.domain.clientNetwork.executor.HttpExecutionBytes
import com.devuloopers.knet.domain.clientNetwork.executor.HttpExecutionResponseHead
import com.devuloopers.knet.domain.clientNetwork.model.ExecutionResult
import com.devuloopers.knet.domain.clientNetwork.model.MimeType
import com.devuloopers.knet.domain.collection.model.ApiCollection
import com.devuloopers.knet.domain.collection.model.CollectionFolder
import com.devuloopers.knet.domain.collection.model.SavedApiRequest
import com.devuloopers.knet.domain.network.model.NetworkRequestSpec
import com.devuloopers.knet.domain.request.descriptor.RequestKindId
import com.devuloopers.knet.domain.settings.model.ApplicationSettings
import com.devuloopers.knet.domain.workspace.model.WorkspaceLayoutSettings
import com.devuloopers.knet.scripting.model.ScriptAssertion
import com.devuloopers.knet.scripting.model.ScriptLanguage
import com.devuloopers.knet.traffic.model.TrafficDirection
import com.devuloopers.knet.traffic.model.message.ProtocolMessageKind
import kotlinx.serialization.Serializable

/** Private process operations used by the shared API Studio presentation. */
@Serializable
public sealed interface RuntimeStudioCommand {
    /** Reads saved and unsaved Studio entries, settings and proxy routing state. */
    @Serializable public data object Snapshot : RuntimeStudioCommand
    /** Prepares the captured request from its original Traffic workspace. */
    @Serializable public data class ImportTraffic(val source: RuntimeTrafficSource, val id: String) : RuntimeStudioCommand

    /** Reads one authored HTTP document by identity. */
    @Serializable public data class ReadRequest(val id: String) : RuntimeStudioCommand
    /** Reads the collection and folder identities used by save and rename. */
    @Serializable public data class ReadCollection(val id: String) : RuntimeStudioCommand
    /** Writes a collection without modifying unrelated folders. */
    @Serializable public data class SaveCollection(val value: ApiCollection) : RuntimeStudioCommand
    /** Removes the selected collection and its documents. */
    @Serializable public data class DeleteCollection(val id: String) : RuntimeStudioCommand
    /** Updates one folder in its owning collection. */
    @Serializable public data class SaveFolder(val collectionId: String, val folder: CollectionFolder) : RuntimeStudioCommand
    /** Deletes one folder and its saved requests. */
    @Serializable public data class DeleteFolder(val id: String) : RuntimeStudioCommand
    /** Writes an HTTP request in its existing destination. */
    @Serializable public data class SaveRequest(val collectionId: String, val folderId: String, val value: SavedApiRequest) : RuntimeStudioCommand
    /** Deletes a saved or unsaved HTTP document. */
    @Serializable public data class DeleteRequest(val id: String, val unsaved: Boolean) : RuntimeStudioCommand
    /** Persists an HTTP draft before promotion to a collection. */
    @Serializable public data class SaveUnsaved(val value: SavedApiRequest) : RuntimeStudioCommand
    /** Promotes a draft to a new collection in one transaction. */
    @Serializable public data class PromoteToNew(
        val collection: ApiCollection, val folder: CollectionFolder, val value: SavedApiRequest, val draft: String,
    ) : RuntimeStudioCommand
    /** Promotes a draft to an existing collection in one transaction. */
    @Serializable public data class PromoteToExisting(
        val collectionId: String, val folderId: String, val value: SavedApiRequest, val draft: String,
    ) : RuntimeStudioCommand

    /** Changes only the Studio layout preferences the IDE edited. */
    @Serializable public data class SetLayout(
        val requestTab: String?, val scriptPhase: String?, val responseTab: String?, val session: String?,
    ) : RuntimeStudioCommand
    /** Commits the default script language for Studio drafts. */
    @Serializable public data class SetScriptLanguage(val language: ScriptLanguage) : RuntimeStudioCommand
    /** Imports a manifest explicitly selected in the Studio. */
    @Serializable public data class ImportManifest(val url: String, val path: String) : RuntimeStudioCommand
    /** Lets the existing runtime resolve a breakpoint left by a cancelled execution. */
    @Serializable public data class DropBreakpoints(val url: String, val method: String) : RuntimeStudioCommand

    /** Loads a contributed editor's opaque draft. */
    @Serializable public data class ReadDocument(val id: String) : RuntimeStudioCommand
    /** Creates a contributed editor's draft. */
    @Serializable public data class CreateDocument(val document: RuntimeStudioDocument) : RuntimeStudioCommand
    /** Updates draft content without modifying its saved placement. */
    @Serializable public data class UpdateDocument(
        val id: String, val editor: ApiStudioEditorId, val kind: RequestKindId, val name: String,
        val badge: String, val version: Int, val payload: HttpExecutionBytes,
    ) : RuntimeStudioCommand
    /** Deletes a contributed draft or saved document. */
    @Serializable public data class DeleteDocument(val id: String) : RuntimeStudioCommand
    /** Renames a contributed document. */
    @Serializable public data class RenameDocument(val id: String, val name: String) : RuntimeStudioCommand
    /** Moves a contributed draft into an existing collection atomically. */
    @Serializable public data class PromoteDocument(
        val id: String, val name: String, val origin: RequestNameOrigin, val collectionId: String, val folderId: String,
    ) : RuntimeStudioCommand
    /** Creates a collection and moves the contributed draft in one transaction. */
    @Serializable public data class PromoteDocumentToNew(
        val id: String, val name: String, val origin: RequestNameOrigin, val collection: ApiCollection, val folder: CollectionFolder,
    ) : RuntimeStudioCommand

    /** Starts a structured request in the child and returns immediately. */
    @Serializable public data class StartHttp(val executionId: String, val request: SavedApiRequest) : RuntimeStudioCommand
    /** Reads the next queued HTTP event without blocking Traffic commands. */
    @Serializable public data class NextHttp(val executionId: String) : RuntimeStudioCommand
    /** Releases an execution and cancels its transport if it is still running. */
    @Serializable public data class CancelHttp(val executionId: String) : RuntimeStudioCommand

    /** Validates descriptor bytes in the protocol owner. */
    @Serializable public data class ImportSchema(val kind: RequestKindId, val id: String, val bytes: HttpExecutionBytes) : RuntimeStudioCommand
    /** Reads registered operations from the protocol owner. */
    @Serializable public data class ListOperations(val kind: RequestKindId) : RuntimeStudioCommand
    /** Encodes a validated authored draft for execution. */
    @Serializable public data class PrepareProtocol(val kind: RequestKindId, val draft: ApiStudioProtocolDraft) : RuntimeStudioCommand
    /** Permanently saves an imported descriptor set. */
    @Serializable public data class SaveSchema(val source: RuntimeStudioSchema) : RuntimeStudioCommand
    /** Restores a previously imported descriptor set. */
    @Serializable public data class LoadSchema(val kind: RequestKindId, val id: String) : RuntimeStudioCommand
    /** Requests reflection for the selected endpoint. */
    @Serializable public data class Reflect(
        val id: String, val kind: RequestKindId, val target: ApiStudioProtocolReflectionTarget,
    ) : RuntimeStudioCommand
    /** Starts a unary, server-streaming or interactive native execution. */
    @Serializable public data class StartProtocol(
        val executionId: String, val document: RuntimeStudioProtocolDocument, val interactive: Boolean,
    ) : RuntimeStudioCommand
    /** Retrieves the next ordered event for native execution. */
    @Serializable public data class NextProtocol(val executionId: String) : RuntimeStudioCommand
    /** Sends a message on the established interactive session. */
    @Serializable public data class SendProtocol(val executionId: String, val message: ApiStudioProtocolOutboundMessage) : RuntimeStudioCommand
    /** Closes the outbound side of an interactive session. */
    @Serializable public data class HalfCloseProtocol(val executionId: String) : RuntimeStudioCommand
    /** Closes an ongoing execution. */
    @Serializable public data class CancelProtocol(val executionId: String) : RuntimeStudioCommand
    /** Retrieves progress or the terminal outcome of a reflection or file write. */
    @Serializable public data class NextTask(val id: String) : RuntimeStudioCommand
    /** Stops a pending reflection or file write. */
    @Serializable public data class CancelTask(val id: String) : RuntimeStudioCommand
    /** Prepares immutable evidence for the selected Studio execution. */
    @Serializable public data class PrepareExport(val id: String) : RuntimeStudioCommand
    /** Spools an exact Traffic selection or query as a cancellable task. */
    @Serializable public data class PrepareTrafficExport(val id: String, val source: CaptureExportSource) : RuntimeStudioCommand
    /** Writes a prepared export to a destination chosen by the IDE user. */
    @Serializable public data class WriteExport(
        val id: String, val prepared: PreparedCaptureExport, val options: CaptureExportOptions, val destination: String,
    ) : RuntimeStudioCommand
    /** Discards a prepared snapshot. */
    @Serializable public data class ReleaseExport(val prepared: PreparedCaptureExport) : RuntimeStudioCommand
    /** Retires evidence retained for a closed Studio result. */
    @Serializable public data class ReleaseArchive(val id: String) : RuntimeStudioCommand
    /** Prepares a copy preset from one immutable execution. */
    @Serializable public data class Copy(val id: String, val preset: TrafficCopyPreset) : RuntimeStudioCommand
}

/** Response categories for Studio commands. */
@Serializable
public sealed interface RuntimeStudioResult {
    /** A mutation finished successfully. */
    @Serializable public data object Accepted : RuntimeStudioResult
    /** Canonical request and original complete messages prepared for a contributed editor. */
    @Serializable public data class Captured(
        val id: String, val kind: RequestKindId, val spec: NetworkRequestSpec, val messages: List<RuntimeStudioCapturedMessage>,
    ) : RuntimeStudioResult {
        /** Restores the standalone editor's usual capture import. */
        public fun toRequest(): CapturedApiStudioRequest = CapturedApiStudioRequest(
            id, kind, spec, messages.map { CapturedApiStudioMessage(ProtocolMessageKind(it.kind), it.direction, it.payload.copyBytes()) },
        )
    }

    /** Snapshot of Studio state owned by the runtime profile. */
    @Serializable public data class Snapshot(
        val collections: List<ApiCollection>,
        val drafts: List<SavedApiRequest>,
        val documents: List<RuntimeStudioDocument>,
        val settings: ApplicationSettings,
        val layout: WorkspaceLayoutSettings,
        val proxy: ProxyRuntimeState,
        val captureActive: Boolean,
        val networkConditionsEnabled: Boolean,
        val manifestRevision: Long,
    ) : RuntimeStudioResult
    /** One saved or unsaved document, or null if it was deleted. */
    @Serializable public data class Request(val value: SavedApiRequest?) : RuntimeStudioResult
    /** The collection in which a save is being prepared. */
    @Serializable public data class Collection(val value: ApiCollection?) : RuntimeStudioResult
    /** One contributed editor draft or saved request. */
    @Serializable public data class Document(val value: RuntimeStudioDocument?) : RuntimeStudioResult
    /** Import outcome from the shared persisted GraphQL registry. */
    @Serializable public data class Manifest(val value: GraphQLManifestImportResult) : RuntimeStudioResult
    /** Number of matching pending breakpoints released by the runtime. */
    @Serializable public data class Dropped(val count: Int) : RuntimeStudioResult
    /** Next ordered event, or an empty poll while execution is still producing events. */
    @Serializable public data class Http(val event: RuntimeStudioHttpEvent?, val finished: Boolean) : RuntimeStudioResult
    /** Returns validation or transport diagnostics to the requesting editor only. */
    @Serializable public data class Failed(val message: String) : RuntimeStudioResult
    /** Known operations for a registered protocol. */
    @Serializable public data class Operations(val value: List<ApiStudioProtocolOperation>) : RuntimeStudioResult
    /** Opaque, validated protocol execution document. */
    @Serializable public data class ProtocolDocument(val value: RuntimeStudioProtocolDocument) : RuntimeStudioResult
    /** Persisted descriptor set or null if absent. */
    @Serializable public data class Schema(val value: RuntimeStudioSchema?) : RuntimeStudioResult
    /** Summary of verified operations imported from a selected schema. */
    @Serializable public data class SchemaImport(val value: ApiStudioProtocolSchemaImport) : RuntimeStudioResult
    /** Reflected schema and operations summary. */
    @Serializable public data class Reflect(val schema: RuntimeStudioSchema, val summary: ApiStudioProtocolSchemaImport) : RuntimeStudioResult
    /** One native event or an empty poll while the execution is running. */
    @Serializable public data class Protocol(
        val event: RuntimeStudioProtocolEvent?, val finished: Boolean, val archive: RuntimeStudioArchive? = null,
    ) : RuntimeStudioResult
    /** Metadata for an interactive stream opened in the runtime. */
    @Serializable public data class ProtocolOpened(val archive: RuntimeStudioArchive?) : RuntimeStudioResult
    /** Latest progress or terminal outcome for one asynchronous task. */
    @Serializable public data class Task(val result: RuntimeStudioResult?, val progress: CaptureExportProgress?) : RuntimeStudioResult
    /** Frozen archive spool ready for format selection. */
    @Serializable public data class Export(val prepared: PreparedCaptureExport) : RuntimeStudioResult
    /** Text returned for an execution copy preset. */
    @Serializable public data class Text(val value: String) : RuntimeStudioResult {
        override fun toString(): String = "Text(length=${value.length})"
    }
}

/** Presentation-safe view of an execution's read-only export and copy handle. */
@Serializable
public data class RuntimeStudioArchive(
    val id: String, val kind: RequestKindId, val eligible: Boolean, val responseReceived: Boolean,
)

/** Complete captured protocol message with an owned payload. */
@Serializable
public data class RuntimeStudioCapturedMessage(val kind: String, val direction: TrafficDirection, val payload: HttpExecutionBytes)

/** Typed descriptor bytes retained by a native protocol plugin. */
@Serializable
public data class RuntimeStudioSchema(val kind: RequestKindId, val id: String, val bytes: HttpExecutionBytes) {
    /** Reconstructs the validated schema source. */
    public fun toSource(): ApiStudioProtocolSchemaSource = ApiStudioProtocolSchemaSource(kind, id, bytes.copyBytes())

    public companion object {
        /** Copies a complete source for transmission. */
        public fun from(source: ApiStudioProtocolSchemaSource): RuntimeStudioSchema =
            RuntimeStudioSchema(source.kind, source.sourceId, HttpExecutionBytes(source.copyPayload()))
    }
}

/** Opaque canonical execution document resolved by the native runtime. */
@Serializable
public data class RuntimeStudioProtocolDocument(
    val id: String, val name: String, val kind: RequestKindId, val version: Int, val bytes: HttpExecutionBytes,
) {
    /** Restores the document without exposing the underlying byte array. */
    public fun toDocument(): ApiStudioProtocolDocument = ApiStudioProtocolDocument(id, name, kind, version, bytes.copyBytes())

    public companion object {
        /** Copies a prepared document for the private pipe. */
        public fun from(document: ApiStudioProtocolDocument): RuntimeStudioProtocolDocument = with(document) {
            RuntimeStudioProtocolDocument(id, name, kind, schemaVersion, HttpExecutionBytes(copyPayload()))
        }
    }
}

/** Ordered events from one native protocol execution. */
@Serializable
public sealed interface RuntimeStudioProtocolEvent {
    /** Session handshake and negotiated protocol metadata. */
    @Serializable public data class Started(
        val summary: String, val protocol: String?, val received: Boolean, val headers: List<Pair<String, String>>,
    ) : RuntimeStudioProtocolEvent
    /** One captured message in transport order with its original bytes. */
    @Serializable public data class Message(
        val sequence: Long, val direction: ApiStudioProtocolMessageDirection,
        val contentType: String, val text: String, val bytes: HttpExecutionBytes,
    ) : RuntimeStudioProtocolEvent
    /** Terminal status from the server. */
    @Serializable public data class Complete(
        val status: String, val message: String?, val protocol: String, val trailers: List<Pair<String, String>>,
    ) : RuntimeStudioProtocolEvent
    /** Terminal transport failure or rejected handshake. */
    @Serializable public data class Failed(
        val code: String, val message: String, val retryable: Boolean, val protocol: String?,
        val received: Boolean, val status: Int?, val headers: List<Pair<String, String>>, val trailers: List<Pair<String, String>>,
    ) : RuntimeStudioProtocolEvent
}

/** Wire representation of a contributed editor document with an independently owned payload. */
@Serializable
public data class RuntimeStudioDocument(
    val id: String, val editor: ApiStudioEditorId, val kind: RequestKindId, val name: String,
    val origin: RequestNameOrigin, val badge: String, val version: Int,
    val payload: HttpExecutionBytes, val location: ApiStudioDocumentLocation,
    val addedOrder: Long = 0L,
) {
    /** Reconstructs the validated application document in the receiving process. */
    public fun toDocument(): ApiStudioWorkspaceDocument = ApiStudioWorkspaceDocument(
        id, editor, kind, name, origin, badge, version, payload.copyBytes(), location, addedOrder,
    )

    public companion object {
        /** Copies an existing document without exposing its mutable byte array. */
        public fun from(document: ApiStudioWorkspaceDocument): RuntimeStudioDocument = with(document) {
            RuntimeStudioDocument(
                id, editorId, requestKind, name, nameOrigin, badgeLabel, payloadVersion, HttpExecutionBytes(copyPayload()), location, addedOrder,
            )
        }
    }
}

/** Presentation-facing HTTP events, with bytes preserved and export ownership kept in the child. */
@Serializable
public sealed interface RuntimeStudioHttpEvent {
    /** Response metadata published before the first byte segment. */
    @Serializable public data class Head(val value: HttpExecutionResponseHead, val archive: RuntimeStudioArchive?) : RuntimeStudioHttpEvent
    /** One byte segment in transport order. */
    @Serializable public data class Chunk(val value: HttpExecutionBytes) : RuntimeStudioHttpEvent
    /** Final response, including scripts and measured network timings. */
    @Serializable public data class Complete(
        val result: ExecutionResult,
        val formattedBody: String,
        val mimeType: MimeType,
        val assertions: List<ScriptAssertion>,
        val console: List<String>,
        val archive: RuntimeStudioArchive?,
    ) : RuntimeStudioHttpEvent
}
