package com.devuloopers.knet.application.contract.desktopruntime

import com.devuloopers.knet.application.contract.importcapture.CaptureImportProgress
import com.devuloopers.knet.application.contract.importcapture.ImportedBody
import com.devuloopers.knet.application.contract.importcapture.ImportedBodyPreview
import com.devuloopers.knet.application.contract.importcapture.ImportedCapture
import com.devuloopers.knet.application.contract.importcapture.ImportedRecord
import kotlinx.serialization.Serializable

/** Local-file validation and bounded historical inspection; no command writes to live capture. */
@Serializable
public sealed interface RuntimeImportCommand {
    /** Starts a cancellable validation task for a user-selected local file. */
    @Serializable public data class Open(public val taskId: String, public val path: String) : RuntimeImportCommand
    /** Reads validation progress or claims the resulting file-local capture. */
    @Serializable public data class Poll(public val taskId: String) : RuntimeImportCommand
    /** Cancels the parser and retires an unclaimed capture. */
    @Serializable public data class Cancel(public val taskId: String) : RuntimeImportCommand
    /** Reads one page of body-free rows. */
    @Serializable public data class Page(public val captureId: String, public val offset: Long, public val limit: Int) : RuntimeImportCommand
    /** Reads bounded metadata for one chosen record. */
    @Serializable public data class Record(public val captureId: String, public val index: Long) : RuntimeImportCommand
    /** Reads a bounded prefix of an imported body. */
    @Serializable public data class Body(public val captureId: String, public val body: ImportedBody, public val limit: Int) : RuntimeImportCommand
    /** Releases this chooser's private spool. */
    @Serializable public data class Close(public val captureId: String) : RuntimeImportCommand
}

/** File-local progress and inspection results. */
@Serializable
public sealed interface RuntimeImportResult {
    /** A task or cleanup was accepted. */
    @Serializable public data object Accepted : RuntimeImportResult
    /** Progress for a running parser. */
    @Serializable public data class Pending(public val progress: CaptureImportProgress?) : RuntimeImportResult
    /** Fully validated private capture. */
    @Serializable public data class Opened(public val capture: ImportedCapture) : RuntimeImportResult
    /** One bounded page. */
    @Serializable public data class Rows(public val rows: List<ImportedRecord>) : RuntimeImportResult
    /** Selected record metadata. */
    @Serializable public data class Record(public val record: ImportedRecord) : RuntimeImportResult
    /** Bounded preview of one payload. */
    @Serializable public data class Body(public val preview: ImportedBodyPreview) : RuntimeImportResult
    /** A sanitized, retryable file validation failure. */
    @Serializable public data class Failed(public val reason: String) : RuntimeImportResult
}
