package com.devuloopers.knet.application.contract.apistudio

import kotlinx.serialization.Serializable
import com.devuloopers.knet.domain.apistudio.naming.RequestNameOrigin
import com.devuloopers.knet.domain.collection.model.ApiCollection
import com.devuloopers.knet.domain.collection.model.CollectionFolder
import com.devuloopers.knet.domain.request.descriptor.RequestKindId
import com.devuloopers.knet.domain.network.model.NetworkRequestSpec
import com.devuloopers.knet.traffic.model.TrafficDirection
import com.devuloopers.knet.traffic.model.message.ProtocolMessageKind
import kotlinx.coroutines.flow.Flow

/** One bounded captured child message that may be recovered into a protocol-native authoring editor. */
public class CapturedApiStudioMessage(
    public val kind: ProtocolMessageKind,
    public val direction: TrafficDirection,
    payload: ByteArray,
) {
    private val content: ByteArray = payload.copyOf()

    init {
        require(content.size <= MAXIMUM_PAYLOAD_BYTES) { "Captured API Studio message is too large." }
    }

    public fun copyPayload(): ByteArray = content.copyOf()

    public companion object {
        public const val MAXIMUM_PAYLOAD_BYTES: Int = 1_048_576
    }
}

/** Protocol-aware captured request handed from Traffic to the matching API Studio editor. */
public data class CapturedApiStudioRequest(
    public val sourceExchangeId: String,
    public val kind: RequestKindId,
    public val spec: NetworkRequestSpec,
    public val messages: List<CapturedApiStudioMessage> = emptyList(),
) {
    init {
        require(sourceExchangeId.isNotBlank()) { "Captured API Studio source ID must not be blank." }
        require(messages.size <= MAXIMUM_MESSAGES) { "Captured API Studio message count is too large." }
    }

    public companion object {
        public const val MAXIMUM_MESSAGES: Int = 16
    }
}

/** Open identifier for one API Studio editor implementation, independent from semantic request kind. */
@JvmInline
@Serializable
public value class ApiStudioEditorId(public val value: String) {
    init {
        require(value.isNotBlank()) { "API Studio editor ID must not be blank." }
        require(value == value.trim().lowercase()) {
            "API Studio editor ID must be a normalized lowercase token."
        }
    }

    public companion object {
        public val HTTP: ApiStudioEditorId = ApiStudioEditorId("http")
        public val GRPC: ApiStudioEditorId = ApiStudioEditorId("grpc")
        public val WEBSOCKET: ApiStudioEditorId = ApiStudioEditorId("websocket")
        public val GRAPHQL_WEBSOCKET: ApiStudioEditorId = ApiStudioEditorId("graphql-websocket")
    }
}

/** Durable placement shared by HTTP-independent API Studio documents. */
@Serializable
public sealed interface ApiStudioDocumentLocation {
    @Serializable
    public data object Unsaved : ApiStudioDocumentLocation

    @Serializable
    public data class Collection(
        public val collectionId: String,
        public val folderId: String,
    ) : ApiStudioDocumentLocation {
        init {
            require(collectionId.isNotBlank()) { "Collection ID must not be blank." }
            require(folderId.isNotBlank()) { "Collection folder ID must not be blank." }
        }
    }
}

/**
 * Opaque, versioned editor document that may contain an incomplete authoring state.
 *
 * The API Studio shell owns identity, placement, and presentation metadata. The contributing editor exclusively
 * owns [payload] and converts it into a strict [ApiStudioProtocolDocument] only when execution is requested.
 */
public class ApiStudioWorkspaceDocument(
    public val id: String,
    public val editorId: ApiStudioEditorId,
    public val requestKind: RequestKindId,
    public val name: String,
    public val nameOrigin: RequestNameOrigin,
    public val badgeLabel: String,
    public val payloadVersion: Int,
    payload: ByteArray,
    public val location: ApiStudioDocumentLocation,
    /** Assigned by storage when the document enters its current list. */
    public val addedOrder: Long = 0L,
) {
    private val encodedPayload: ByteArray = payload.copyOf()

    init {
        require(id.isNotBlank()) { "API Studio document ID must not be blank." }
        require(name.isNotBlank()) { "API Studio document name must not be blank." }
        require(badgeLabel.isNotBlank()) { "API Studio document badge must not be blank." }
        require(payloadVersion > 0) { "API Studio document payload version must be positive." }
        require(encodedPayload.size <= MAXIMUM_PAYLOAD_BYTES) { "API Studio document payload is too large." }
    }

    public fun copyPayload(): ByteArray = encodedPayload.copyOf()

    public companion object {
        public const val MAXIMUM_PAYLOAD_BYTES: Int = 16 * 1_024 * 1_024
    }
}

/** Updated opaque content emitted by an editor without permission to change document placement. */
public class ApiStudioWorkspaceContent(
    public val editorId: ApiStudioEditorId,
    public val requestKind: RequestKindId,
    public val suggestedName: String,
    public val badgeLabel: String,
    public val payloadVersion: Int,
    payload: ByteArray,
) {
    private val encodedPayload: ByteArray = payload.copyOf()

    init {
        require(suggestedName.isNotBlank()) { "API Studio suggested name must not be blank." }
        require(badgeLabel.isNotBlank()) { "API Studio document badge must not be blank." }
        require(payloadVersion > 0) { "API Studio content payload version must be positive." }
        require(encodedPayload.size <= ApiStudioWorkspaceDocument.MAXIMUM_PAYLOAD_BYTES) {
            "API Studio document payload is too large."
        }
    }

    public fun copyPayload(): ByteArray = encodedPayload.copyOf()
}

/** Protocol-neutral persistence boundary used by the common API Studio sidebar and contributed editors. */
public interface ApiStudioWorkspaceDocumentStore {
    public fun observeDocuments(): Flow<List<ApiStudioWorkspaceDocument>>

    public suspend fun document(id: String): ApiStudioWorkspaceDocument?

    public suspend fun createDocument(document: ApiStudioWorkspaceDocument)

    public suspend fun updateContent(id: String, content: ApiStudioWorkspaceContent)

    public suspend fun deleteDocument(id: String)

    public suspend fun renameDocument(id: String, name: String)

    public suspend fun promoteToExistingCollection(
        id: String,
        name: String,
        nameOrigin: RequestNameOrigin,
        collectionId: String,
        folderId: String,
    )

    public suspend fun promoteToNewCollection(
        id: String,
        name: String,
        nameOrigin: RequestNameOrigin,
        collection: ApiCollection,
        folder: CollectionFolder,
    )
}

/** Imported protocol assets remain independent from workspace-document placement. */
public interface ApiStudioProtocolSchemaStore {
    public suspend fun saveSchema(source: ApiStudioProtocolSchemaSource)

    public suspend fun schema(kind: RequestKindId, sourceId: String): ApiStudioProtocolSchemaSource?
}
