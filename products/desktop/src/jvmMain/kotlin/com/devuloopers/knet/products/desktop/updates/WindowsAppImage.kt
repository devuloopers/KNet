package com.devuloopers.knet.products.desktop.updates

import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.util.zip.ZipFile
import kotlin.io.path.readLines

/** Installs a verified app image in a version directory without touching the running app. */
internal class WindowsAppImage(
    private val root: Path,
    private val profileSchema: Int? = System.getProperty("knet.windows.updateProfileSchema")?.toIntOrNull(),
) {
    private val versions = root.resolve("versions")

    /** Returns the launcher only after the version has been published and validated. */
    fun launcher(version: DesktopVersion): Path? {
        val directory = versions.resolve(version.label)
        val launcher = directory.resolve("KNet.exe")
        return launcher.takeIf { version.isWindowsPackageVersion() && valid(directory, version) }
    }

    /**
     * Verifies a private archive copy, extracts into a fresh directory, and publishes it by rename.
     * The caller provides the release verification policy and receives measured extraction progress.
     */
    suspend fun stage(
        version: DesktopVersion,
        verifyCopy: suspend (Path) -> Unit,
        progress: (Float) -> Unit,
    ) {
        require(version.isWindowsPackageVersion() && profileSchema != null)
        Files.createDirectories(versions)
        FileChannel.open(versions.resolve(".write.lock"), CREATE, WRITE).use { channel ->
            val lock = channel.tryLock() ?: throw IOException("Another KNet update is being staged.")
            lock.use {
                if (launcher(version) != null) return
                val scratch = Files.createTempDirectory(versions, ".install-")
                try {
                    val archive = scratch.resolve("release.zip")
                    verifyCopy(archive)
                    val image = Files.createDirectory(scratch.resolve("image"))
                    extract(archive, image, progress)
                    if (!valid(image, version)) throw IOException("The archive does not contain the expected KNet app image.")
                    Files.move(image, versions.resolve(version.label), ATOMIC_MOVE)
                } finally {
                    Files.walk(scratch).use { paths ->
                        paths.sorted(Comparator.reverseOrder()).forEach { runCatching { Files.deleteIfExists(it) } }
                    }
                }
            }
        }
    }

    private fun valid(directory: Path, version: DesktopVersion): Boolean = runCatching {
        val config = directory.resolve("app/KNet.cfg")
        Files.isRegularFile(directory.resolve("KNet.exe")) &&
            Files.isRegularFile(directory.resolve("runtime/bin/java.dll")) &&
            Files.isRegularFile(config) && Files.size(config) < 1_048_576 &&
            config.readLines().let { options ->
                profileSchema != null &&
                    "java-options=-Djpackage.app-version=${version.label}" in options &&
                    "java-options=-Dknet.windows.updateProfileSchema=$profileSchema" in options
            }
    }.getOrDefault(false)

    private fun extract(archive: Path, image: Path, progress: (Float) -> Unit) {
        ZipFile(archive.toFile()).use { zip ->
            val entries = zip.entries().asSequence().take(20_001).toList()
            if (entries.size > 20_000 || entries.any { it.size !in 0..maxImageBytes }) {
                throw IOException("Invalid app image archive layout.")
            }
            val total = entries.sumOf { it.size }
            if (total !in 1..maxImageBytes) throw IOException("Invalid app image archive size.")
            var written = 0L
            var lastPercent = -1
            val buffer = ByteArray(128 * 1024)
            for (entry in entries) {
                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                if (entry.name == "KNet/" && entry.isDirectory) continue
                val child = entry.name.removePrefix("KNet/").removeSuffix("/")
                if (!entry.name.startsWith("KNet/") || child.split('/').any { !validPart(it) }) {
                    throw IOException("The app image contains an unsafe path.")
                }
                val target = image.resolve(child)
                if (entry.isDirectory) Files.createDirectories(target)
                else {
                    Files.createDirectories(target.parent)
                    Files.newOutputStream(target, CREATE_NEW, WRITE).use { output ->
                        zip.getInputStream(entry).use { input ->
                            var entryBytes = 0L
                            while (true) {
                                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                                val count = input.read(buffer)
                                if (count < 0) break
                                entryBytes += count
                                if (entryBytes > entry.size) throw IOException("The app image exceeds its declared size.")
                                output.write(buffer, 0, count)
                                written += count
                                val percent = (written * 100 / total).toInt()
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    progress(percent / 100f)
                                }
                            }
                            if (entryBytes != entry.size) throw IOException("An app image file is truncated.")
                        }
                    }
                }
            }
        }
    }

    private fun validPart(part: String): Boolean = part.isNotEmpty() &&
        !part.endsWith('.') && !part.endsWith(' ') &&
        part.none { it < ' ' || it in "\\:*?\"<>|" } &&
        !reservedWindowsName.matches(part.substringBefore('.'))

    private companion object {
        const val maxImageBytes = 2L * 1024 * 1024 * 1024
        val reservedWindowsName = Regex("CON|PRN|AUX|NUL|COM[0-9¹²³]|LPT[0-9¹²³]", RegexOption.IGNORE_CASE)
    }
}

/** Only numeric release versions can identify protected Windows installation directories. */
internal fun DesktopVersion.isWindowsPackageVersion(): Boolean = stable && label.all { it in '0'..'9' || it == '.' }
