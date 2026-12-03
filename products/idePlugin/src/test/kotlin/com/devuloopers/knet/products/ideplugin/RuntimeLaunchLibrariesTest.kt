package com.devuloopers.knet.products.ideplugin

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Verifies the installable plugin files and the child JVM's launch copy have separate lifetimes. */
class RuntimeLaunchLibrariesTest {
    @Test
    fun `launch copies the packaged jars and preserves them when the plugin directory is replaced`() {
        val root = Files.createTempDirectory("knet-launch-test-")
        try {
            val packaged = Files.createDirectory(root.resolve("packaged"))
            val runtime = byteArrayOf(5, 2, 1)
            val dependency = byteArrayOf(6, 4, 3)
            Files.write(packaged.resolve("desktopRuntime.jar"), runtime)
            Files.write(packaged.resolve("dependency.jar"), dependency)
            Files.writeString(packaged.resolve("README"), "Fixture metadata")

            val launch = prepareRuntimeLibraries(packaged, root)
            assertNotEquals(packaged, launch)
            Files.move(packaged, root.resolve("replaced"))

            assertContentEquals(runtime, Files.readAllBytes(launch.resolve("desktopRuntime.jar")))
            assertContentEquals(dependency, Files.readAllBytes(launch.resolve("dependency.jar")))
            assertTrue(Files.notExists(launch.resolve("README")))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `incomplete or invalid classpaths leave no launch copy behind`() {
        val root = Files.createTempDirectory("knet-launch-test-")
        try {
            val packaged = Files.createDirectory(root.resolve("packaged"))
            Files.write(packaged.resolve("dependency.jar"), byteArrayOf(1))
            assertFailsWith<IllegalStateException> { prepareRuntimeLibraries(packaged, root) }
            Files.createDirectory(packaged.resolve("desktopRuntime.jar"))
            assertFailsWith<IllegalStateException> { prepareRuntimeLibraries(packaged, root) }
            Files.list(root).use { entries -> assertTrue(entries.allMatch { it == packaged }) }
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
