package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.desktopruntime.RuntimeImportCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeImportResult
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.application.contract.importcapture.CaptureImportProgress
import com.devuloopers.knet.application.contract.importcapture.CaptureImportRepository
import com.devuloopers.knet.application.contract.importcapture.ImportedBody
import com.devuloopers.knet.application.contract.importcapture.ImportedBodyPreview
import com.devuloopers.knet.application.contract.importcapture.ImportedCapture
import com.devuloopers.knet.application.contract.importcapture.ImportedRecord
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Keeps the file parser and its private spool in the child runtime. */
internal class ImportRuntimeClient(private val runtime: KNetRuntimeClient) : CaptureImportRepository {
    @OptIn(ExperimentalUuidApi::class)
    override suspend fun open(path: String, progress: (CaptureImportProgress) -> Unit): ImportedCapture {
        val id = Uuid.random().toString()
        var claimed = false
        try {
            check(call(RuntimeImportCommand.Open(id, path)) == RuntimeImportResult.Accepted)
            while (true) {
                when (val result = call(RuntimeImportCommand.Poll(id))) {
                    is RuntimeImportResult.Pending -> result.progress?.let(progress)
                    is RuntimeImportResult.Opened -> {
                        claimed = true
                        return result.capture
                    }
                    else -> error("KNet could not validate the capture.")
                }
                delay(150)
            }
        } finally {
            if (!claimed) withContext(NonCancellable) {
                runtime.request(RuntimeRequest.Import(RuntimeImportCommand.Cancel(id)))
            }
        }
    }

    override suspend fun page(id: String, offset: Long, limit: Int): List<ImportedRecord> =
        (call(RuntimeImportCommand.Page(id, offset, limit)) as RuntimeImportResult.Rows).rows

    override suspend fun record(id: String, index: Long): ImportedRecord =
        (call(RuntimeImportCommand.Record(id, index)) as RuntimeImportResult.Record).record

    override suspend fun body(id: String, body: ImportedBody, limit: Int): ImportedBodyPreview =
        (call(RuntimeImportCommand.Body(id, body, limit)) as RuntimeImportResult.Body).preview

    override suspend fun close(id: String) {
        call(RuntimeImportCommand.Close(id))
    }

    private suspend fun call(command: RuntimeImportCommand): RuntimeImportResult {
        val value = (runtime.request(RuntimeRequest.Import(command)) as? RuntimeReply.Import)?.value
            ?: error("The KNet runtime could not read this capture.")
        if (value is RuntimeImportResult.Failed) throw IllegalArgumentException(value.reason)
        return value
    }
}
