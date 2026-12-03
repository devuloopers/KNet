package com.devuloopers.knet.application.usecase.apistudio

import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolAuthoringRegistry
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolDocument
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolDraft
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolOperation
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolSchemaImport
import com.devuloopers.knet.domain.request.descriptor.RequestKindId

/** Imports schema bytes through the active Studio runtime. */
public fun interface StudioSchemaImport {
    /** Validates and registers an explicitly selected schema. */
    public suspend fun importSchema(kind: RequestKindId, sourceId: String, bytes: ByteArray): Result<ApiStudioProtocolSchemaImport>
}

/** Reads known operations from the active Studio runtime. */
public fun interface StudioOperationList {
    /** Provides the authoring operations available for [kind]. */
    public suspend fun operations(kind: RequestKindId): List<ApiStudioProtocolOperation>
}

/** Validates a draft and creates its opaque execution document. */
public fun interface StudioDocumentCreation {
    /** Encodes the canonical authored draft with its registered protocol adapter. */
    public suspend fun create(kind: RequestKindId, draft: ApiStudioProtocolDraft): Result<ApiStudioProtocolDocument>
}

public class ImportApiStudioProtocolSchemaUseCase(
    private val registry: ApiStudioProtocolAuthoringRegistry,
) : StudioSchemaImport {
    override suspend fun importSchema(kind: RequestKindId, sourceId: String, bytes: ByteArray): Result<ApiStudioProtocolSchemaImport> =
        execute(kind, sourceId, bytes)

    public fun execute(
        kind: RequestKindId,
        sourceId: String,
        bytes: ByteArray,
    ): Result<ApiStudioProtocolSchemaImport> = registry.importSchema(kind, sourceId, bytes)
}

public class ListApiStudioProtocolOperationsUseCase(
    private val registry: ApiStudioProtocolAuthoringRegistry,
) : StudioOperationList {
    override suspend fun operations(kind: RequestKindId): List<ApiStudioProtocolOperation> = execute(kind)

    public fun execute(kind: RequestKindId): List<ApiStudioProtocolOperation> = registry.operations(kind)
}

public class CreateApiStudioProtocolDocumentUseCase(
    private val registry: ApiStudioProtocolAuthoringRegistry,
) : StudioDocumentCreation {
    override suspend fun create(kind: RequestKindId, draft: ApiStudioProtocolDraft): Result<ApiStudioProtocolDocument> =
        execute(kind, draft)

    public fun execute(
        kind: RequestKindId,
        draft: ApiStudioProtocolDraft,
    ): Result<ApiStudioProtocolDocument> = registry.createDocument(kind, draft)
}

public class ReadApiStudioProtocolDocumentUseCase(
    private val registry: ApiStudioProtocolAuthoringRegistry,
) {
    public fun execute(document: ApiStudioProtocolDocument): Result<ApiStudioProtocolDraft> =
        registry.readDocument(document)
}
