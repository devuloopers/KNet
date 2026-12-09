package com.devuloopers.knet.ui.desktop.httppanel.export

import com.devuloopers.knet.application.contract.export.CaptureExportFormat
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopCaptureExportFilePickerTest {
    @Test
    fun `custom name receives the selected format extension`() {
        val directory = Files.createTempDirectory("knet-export-name-").toFile()
        try {
            for (format in CaptureExportFormat.entries) {
                val destination = captureExportDestination(directory.resolve("login.flow"), format)
                assertEquals(directory.resolve("login.flow.${format.extension}"), destination.file)
                assertFalse(destination.requiresAnotherSave)

                val explicitName = directory.resolve("login-flow.${format.extension.uppercase()}")
                assertEquals(explicitName, captureExportDestination(explicitName, format).file)
            }
            assertFailsWith<IllegalArgumentException> {
                captureExportDestination(directory.resolve("login-flow.har"), CaptureExportFormat.KNET)
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `existing final target requires native confirmation for the normalized name`() {
        val directory = Files.createTempDirectory("knet-export-overwrite-").toFile()
        try {
            for (format in CaptureExportFormat.entries) {
                val selected = directory.resolve("login-flow")
                val existing = directory.resolve("login-flow.${format.extension}").apply { writeText("existing") }
                val normalized = captureExportDestination(selected, format)
                assertEquals(existing, normalized.file)
                assertTrue(normalized.requiresAnotherSave)
                assertFalse(captureExportDestination(existing, format).requiresAnotherSave)
                assertEquals("existing", existing.readText())
            }
        } finally {
            directory.deleteRecursively()
        }
    }
}
