package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.importcapture.CaptureImportFilePicker
import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.project.Project
import kotlinx.coroutines.suspendCancellableCoroutine
import java.awt.EventQueue
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Opens Android Studio's themed local file chooser within the owning project. */
internal class IdeCaptureImportFilePicker(private val project: Project) : CaptureImportFilePicker {
    override suspend fun choose(): String? = suspendCancellableCoroutine { result ->
        EventQueue.invokeLater {
            if (!result.isActive) return@invokeLater
            if (project.isDisposed) {
                result.resume(null)
                return@invokeLater
            }
            try {
                val descriptor = FileChooserDescriptorFactory
                    .singleFile().withTitle("Import Capture").withDescription("Choose a local capture file.")
                descriptor.isForcedToUseIdeaFileChooser = true
                val path = FileChooser.chooseFile(descriptor, project, null)?.takeIf { it.isInLocalFileSystem }?.path
                if (result.isActive) result.resume(path)
            } catch (failure: Exception) {
                if (result.isActive) result.resumeWithException(failure)
            }
        }
    }
}
