package com.devuloopers.knet.ui.desktop.httppanel.export

import com.devuloopers.knet.application.contract.export.CaptureExportFilePicker
import com.devuloopers.knet.application.contract.export.CaptureExportFormat
import kotlinx.coroutines.suspendCancellableCoroutine
import java.awt.*
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Native save dialog on the AWT event thread; overwrite decisions remain with the platform. */
class DesktopCaptureExportFilePicker : CaptureExportFilePicker {
    override suspend fun choose(format: CaptureExportFormat): String? = suspendCancellableCoroutine { continuation ->
        EventQueue.invokeLater {
            if (!continuation.isActive) return@invokeLater
            val picker = when (val window = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow) {
                is Dialog -> FileDialog(window, "Export traffic", FileDialog.SAVE)
                is Frame -> FileDialog(window, "Export traffic", FileDialog.SAVE)
                else -> FileDialog(null as Frame?, "Export traffic", FileDialog.SAVE)
            }
            continuation.invokeOnCancellation { EventQueue.invokeLater { picker.dispose() } }
            try {
                picker.file = "KNet-capture.${format.extension}"
                while (continuation.isActive) {
                    picker.isVisible = true
                    val selected = picker.file?.let { File(picker.directory.orEmpty(), it).absoluteFile }
                    val destination = selected?.let { captureExportDestination(it, format) }
                    if (destination != null && destination.requiresAnotherSave) {
                        picker.directory = destination.file.parent
                        picker.file = destination.file.name
                    } else {
                        if (continuation.isActive) continuation.resume(destination?.file?.path)
                        break
                    }
                }
            } catch (failure: Exception) { if (continuation.isActive) continuation.resumeWithException(failure) }
            finally { picker.dispose() }
        }
    }
}

internal data class CaptureExportDestination(val file: File, val requiresAnotherSave: Boolean)

/** Resolve the final target and defer to the native overwrite prompt if that target changed. */
internal fun captureExportDestination(selected: File, format: CaptureExportFormat): CaptureExportDestination {
    val suffix = ".${format.extension}"
    if (selected.name.endsWith(suffix, ignoreCase = true)) return CaptureExportDestination(selected, false)
    require(CaptureExportFormat.entries.none { selected.name.endsWith(".${it.extension}", ignoreCase = true) }) {
        "Choose a ${suffix} filename for this export format."
    }
    val target = selected.resolveSibling(selected.name + suffix)
    return CaptureExportDestination(target, target.exists())
}
