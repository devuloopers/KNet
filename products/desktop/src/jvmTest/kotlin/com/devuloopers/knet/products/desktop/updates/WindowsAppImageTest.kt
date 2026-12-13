package com.devuloopers.knet.products.desktop.updates

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** Qualifies the file publication boundary for Windows app-image updates. */
class WindowsAppImageTest {
    private val version = assertNotNull(DesktopVersion.parse("0.2.8"))

    @Test
    fun `a complete image publishes once and reports progress without replacing the baseline`() = runTest {
        val installation = Files.createTempDirectory("knet-image-test-")
        try {
            val baseline = installation.resolve("KNet.exe")
            Files.writeString(baseline, "baseline")
            val images = WindowsAppImage(installation, profileSchema = 40)
            val progress = mutableListOf<Float>()
            images.stage(version, { archive(it) }, progress::add)
            assertTrue(Files.isRegularFile(assertNotNull(images.launcher(version))))
            assertEquals("baseline", Files.readString(baseline))
            assertEquals(1f, progress.last())
            images.stage(version, { error("The completed version should be reused.") }) {}
        } finally {
            installation.toFile().deleteRecursively()
        }
    }

    @Test
    fun `an unsafe archive or incompatible profile schema cannot publish a version`() = runTest {
        val installation = Files.createTempDirectory("knet-image-test-")
        try {
            val images = WindowsAppImage(installation, profileSchema = 40)
            assertFailsWith<IOException> {
                images.stage(version, { archive(it, extra = "KNet/../escape.exe") }) {}
            }
            assertFailsWith<IOException> {
                images.stage(version, { archive(it, schema = 41) }) {}
            }
            assertNull(images.launcher(version))
            assertTrue(Files.notExists(installation.resolve("versions/escape.exe")))
        } finally {
            installation.toFile().deleteRecursively()
        }
    }

    private fun archive(path: Path, schema: Int = 40, extra: String? = null) {
        val entries = mapOf(
            "KNet/KNet.exe" to "launcher",
            "KNet/runtime/bin/java.dll" to "runtime",
            "KNet/app/KNet.cfg" to
                "java-options=-Djpackage.app-version=${version.label}\njava-options=-Dknet.windows.updateProfileSchema=$schema",
        )
        ZipOutputStream(Files.newOutputStream(path)).use { output ->
            for ((name, contents) in entries + listOfNotNull(extra?.let { it to "invalid" })) {
                output.putNextEntry(ZipEntry(name))
                output.write(contents.encodeToByteArray())
                output.closeEntry()
            }
        }
    }
}
