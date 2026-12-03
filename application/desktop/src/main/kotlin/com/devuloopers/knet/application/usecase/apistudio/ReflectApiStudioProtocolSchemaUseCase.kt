package com.devuloopers.knet.application.usecase.apistudio

import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolReflectionRegistry
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolReflectionResult
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolReflectionTarget
import com.devuloopers.knet.domain.request.descriptor.RequestKindId

public fun interface StudioSchemaReflection {
    /** Resolves the target's schema using the registered reflection adapter. */
    public suspend fun execute(kind: RequestKindId, target: ApiStudioProtocolReflectionTarget): Result<ApiStudioProtocolReflectionResult>
}

/** Discovers a contributed protocol's schema within the active Studio runtime. */
public class ReflectApiStudioProtocolSchemaUseCase(
    private val registry: ApiStudioProtocolReflectionRegistry,
) : StudioSchemaReflection {
    override suspend fun execute(
        kind: RequestKindId,
        target: ApiStudioProtocolReflectionTarget,
    ): Result<ApiStudioProtocolReflectionResult> = registry.reflect(kind, target)
}
