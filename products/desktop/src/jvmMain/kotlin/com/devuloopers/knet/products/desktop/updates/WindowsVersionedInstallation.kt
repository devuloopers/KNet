package com.devuloopers.knet.products.desktop.updates

import com.sun.jna.Native
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.devuloopers.knet.domain.config.AppMetadata
import java.io.IOException
import java.net.http.HttpClient
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.util.concurrent.TimeUnit
import kotlin.io.encoding.Base64
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

/** Windows host adapter for a registered Desktop installation and its versioned app images. */
internal class WindowsVersionedInstallation private constructor(
    private val root: Path,
    private val runningLauncher: Path,
    private val profile: Path,
) {
    private val stableLauncher = root.resolve("KNet.exe")
    private val images = WindowsAppImage(root)
    private val journal = profile.resolve("updates/versioned")
    private val baseline get() = runningLauncher == stableLauncher

    /** Stages the next version while the running launcher and workspace remain available. */
    suspend fun stage(archive: DownloadedDesktopPackage, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val version = archive.asset.version
        require(archive.asset.kind == WindowsUpdatePackage.APP_IMAGE && version.isWindowsPackageVersion())
        if (images.launcher(version) != null) return@withContext
        if (Files.isWritable(root)) {
            images.stage(version, { destination ->
                runInterruptible {
                    Files.newInputStream(archive.path).use {
                        copyVerifiedDesktopPackage(it, DownloadedDesktopPackage(archive.asset, destination)) {}
                    }
                }
            }, progress)
        } else {
            stageWithElevation(archive.path, version, progress)
        }
    }

    /** Records the prepared image so the same profile can resume after closing KNet. */
    fun rememberStaged(version: DesktopVersion) = writeRecord(journal.resolve("staged"), version.label)

    /** Returns a complete pending image newer than this process. */
    fun pendingVersion(): DesktopVersion? {
        val installed = DesktopVersion.parse(AppMetadata.APP_VERSION) ?: return null
        return readVersion(journal.resolve("staged"))?.takeIf { it > installed && images.launcher(it) != null }
    }

    /** Starts the stable launcher in the current user session, waiting for this process to exit. */
    fun startActivation(version: DesktopVersion) {
        if (images.launcher(version) == null) throw IOException("The staged KNet version is unavailable.")
        start(stableLauncher, listOf(activateCommand, version.label, ProcessHandle.current().pid().toString()))
    }

    /** Handles bootstrap, staging and activation before opening any Desktop profile or UI. */
    suspend fun handleCommand(arguments: List<String>): Boolean {
        if (!baseline) return false
        return when (arguments.firstOrNull()) {
            stageCommand -> {
                require(arguments.size == 4)
                val version = parsePackageVersion(arguments[1])
                val source = Path.of(arguments[2]).toAbsolutePath().normalize()
                require(source.fileName.toString() == "KNet-${version.label}-windows-x64.zip")
                val ticket = Uuid.parse(arguments[3])
                val progressFile = progressFile(ticket)
                val http = HttpClient.newBuilder().connectTimeout(5.seconds.toJavaDuration()).build()
                val downloader = GitHubDesktopDownloader(GitHubDesktopReleases(http), root, WindowsUpdatePackage.APP_IMAGE)
                try {
                    images.stage(version, { destination -> downloader.verifyCopy(version, source, destination) }) {
                        writeRecord(progressFile, it.toString())
                    }
                } finally {
                    Files.deleteIfExists(progressFile)
                    http.close()
                }
                true
            }
            activateCommand -> {
                require(arguments.size == 3)
                activate(parsePackageVersion(arguments[1]), arguments[2].toLong())
                true
            }
            bypassDispatch -> false
            else -> readVersion(journal.resolve("active"))?.let(images::launcher)?.let {
                start(it)
                true
            } ?: false
        }
    }

    /** A startup result is carried by the launcher only for its candidate or recovery process. */
    fun startupResult(): DesktopUpdateBoot? =
        System.getenv(bootVariable)?.let { value ->
            runCatching {
                val ticket = Uuid.parse(value)
                DesktopUpdateBoot(journal.resolve("boot-$ticket"), AppMetadata.APP_VERSION, false)
            }.getOrNull()
        } ?: System.getenv(recoveryVariable)?.let { version ->
            DesktopUpdateBoot(null, version, true)
        }

    private suspend fun stageWithElevation(source: Path, version: DesktopVersion, progress: (Float) -> Unit) {
        val ticket = Uuid.random()
        val file = progressFile(ticket)
        val system = System.getenv("SystemRoot")?.let { Path.of(it, "System32") }
            ?: throw IOException("The Windows system directory is unavailable.")
        val powershell = system.resolve("WindowsPowerShell/v1.0/powershell.exe")
        // The elevated host starts the protected launcher with a fresh machine environment.
        val quotedArguments = listOf(stageCommand, version.label, source.toString(), ticket.toString())
            .joinToString(" ") { "\"$it\"" }
        val script = """
            ${'$'}ErrorActionPreference = 'Stop'
            ${'$'}launcher = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('${encode(stableLauncher.toString())}'))
            ${'$'}arguments = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('${encode(quotedArguments)}'))
            ${'$'}worker = Start-Process -FilePath ${'$'}launcher -ArgumentList ${'$'}arguments -WorkingDirectory ([IO.Path]::GetDirectoryName(${'$'}launcher)) -UseNewEnvironment -PassThru -Wait
            exit ${'$'}worker.ExitCode
        """.trimIndent()
        val elevated = Base64.encode(script.toByteArray(Charsets.UTF_16LE))
        val broker = """
            ${'$'}ErrorActionPreference = 'Stop'
            try {
                ${'$'}worker = Start-Process -FilePath '${powershell.toString().replace("'", "''")}' -Verb RunAs -WindowStyle Hidden -PassThru -Wait -ArgumentList '-NoProfile -NonInteractive -EncodedCommand $elevated'
                exit ${'$'}worker.ExitCode
            } catch {
                if (${'$'}_.Exception.NativeErrorCode -eq 1223) { exit 1223 }
                exit 1
            }
        """.trimIndent()
        val process = ProcessBuilder(
            powershell.toString(), "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
            "-EncodedCommand", Base64.encode(broker.toByteArray(Charsets.UTF_16LE)),
        ).directory(system.toFile()).discardOutput().start()
        while (process.isAlive) {
            runCatching { Files.readString(file).trim().toFloatOrNull() }.getOrNull()?.let(progress)
            delay(200)
        }
        val result = process.exitValue()
        if (result == 1223) throw IOException("Windows administrator approval was cancelled.")
        if (result != 0 || images.launcher(version) == null) throw IOException("Windows could not stage the KNet update.")
    }

    private fun activate(version: DesktopVersion, previousPid: Long) {
        val installed = readVersion(journal.resolve("active")) ?: DesktopVersion.parse(AppMetadata.APP_VERSION)
        if (installed == null || version <= installed) return
        val next = images.launcher(version) ?: return
        val previous = ProcessHandle.of(previousPid).orElse(null)
        if (previous != null && previous.isAlive) {
            runCatching { previous.onExit().get(90, TimeUnit.SECONDS) }.getOrElse { return }
        }
        Files.createDirectories(journal)
        FileChannel.open(journal.resolve("activate.lock"), CREATE, WRITE).use { channel ->
            val lock = channel.tryLock() ?: return
            lock.use {
                val active = readVersion(journal.resolve("active"))
                if (active != null && active >= version) return
                val ticket = Uuid.random()
                val acknowledgement = journal.resolve("boot-$ticket")
                val candidate = runCatching { start(next, environment = mapOf(bootVariable to ticket.toString())) }.getOrNull()
                val ready = candidate != null && waitForAcknowledgement(candidate, acknowledgement, version)
                Files.deleteIfExists(acknowledgement)
                if (ready) {
                    writeRecord(journal.resolve("active"), version.label)
                    Files.deleteIfExists(journal.resolve("staged"))
                } else {
                    candidate?.descendants()?.use { children -> children.forEach { it.destroyForcibly() } }
                    candidate?.destroyForcibly()
                    candidate?.waitFor(10, TimeUnit.SECONDS)
                    Files.deleteIfExists(journal.resolve("staged"))
                    val fallback = active?.let(images::launcher) ?: stableLauncher
                    start(fallback, listOf(bypassDispatch), mapOf(recoveryVariable to version.label))
                }
            }
        }
    }

    private fun waitForAcknowledgement(process: Process, record: Path, version: DesktopVersion): Boolean {
        repeat(300) {
            if (runCatching { Files.readString(record).trim() == version.label }.getOrDefault(false)) return true
            if (process.waitFor(250, TimeUnit.MILLISECONDS)) return false
        }
        return false
    }

    private fun progressFile(ticket: Uuid) = root.resolve("versions/.progress-$ticket")

    private fun start(path: Path, arguments: List<String> = emptyList(), environment: Map<String, String> = emptyMap()): Process =
        ProcessBuilder(listOf(path.toString()) + arguments).directory(path.parent.toFile()).discardOutput().apply {
            environment().remove(bootVariable)
            environment().remove(recoveryVariable)
            environment().putAll(environment)
        }.start()

    companion object {
        private const val upgradeCode = "{6B9CA9A8-D3D6-4B4A-9BE5-1D1C3B4E9F20}"
        private const val stageCommand = "--knet-stage-update"
        private const val activateCommand = "--knet-activate-update"
        private const val bypassDispatch = "--knet-start-baseline"
        private const val bootVariable = "KNET_WINDOWS_UPDATE_BOOT"
        private const val recoveryVariable = "KNET_WINDOWS_UPDATE_RECOVERY"

        /** Resolves only executable paths belonging to the registered KNet MSI layout. */
        fun detect(profile: Path): WindowsVersionedInstallation? {
            if (!System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)) return null
            if (System.getProperty("os.arch").orEmpty().lowercase() !in setOf("amd64", "x86_64")) return null
            val configured = System.getProperty("jpackage.app-path") ?: return null
            return runCatching {
                val launcher = Path.of(configured).toRealPath()
                val registry = Native.load("msi", Installer::class.java)
                val product = CharArray(39)
                val identity = System.getProperty("knet.windows.upgradeCode", upgradeCode)
                for (index in 0 until 100) {
                    if (registry.MsiEnumRelatedProductsW(WString(identity), 0, index, product) != 0) break
                    val directory = CharArray(32768)
                    val size = IntByReference(directory.size)
                    if (registry.MsiGetProductInfoW(WString(Native.toString(product)), WString("InstallLocation"), directory, size) != 0) continue
                    val location = Native.toString(directory).takeIf(String::isNotBlank) ?: continue
                    val root = runCatching { Path.of(location).toRealPath() }.getOrNull() ?: continue
                    val image = DesktopVersion.parse(AppMetadata.APP_VERSION)?.let { WindowsAppImage(root).launcher(it) }
                    if (launcher == root.resolve("KNet.exe") || launcher == image) {
                        return@runCatching WindowsVersionedInstallation(root, launcher, profile)
                    }
                }
                null
            }.getOrNull()
        }

        private fun parsePackageVersion(value: String) = requireNotNull(DesktopVersion.parse(value)?.takeIf { it.isWindowsPackageVersion() })
        private fun readVersion(path: Path) = runCatching {
            DesktopVersion.parse(Files.readString(path).trim())?.takeIf { it.isWindowsPackageVersion() }
        }.getOrNull()

        private fun encode(value: String) = Base64.encode(value.toByteArray(Charsets.UTF_8))
        private fun ProcessBuilder.discardOutput() =
            redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD)
    }

    private interface Installer : StdCallLibrary {
        fun MsiEnumRelatedProductsW(upgradeCode: WString, reserved: Int, index: Int, productCode: CharArray): Int
        fun MsiGetProductInfoW(productCode: WString, property: WString, value: CharArray, size: IntByReference): Int
    }
}

/** Carries activation outcome and the optional startup acknowledgment to the Desktop UI. */
internal data class DesktopUpdateBoot(val acknowledgement: Path?, val version: String, val recovered: Boolean) {
    /** Confirms the new version only after its application workspace has loaded. */
    fun confirm() { acknowledgement?.let { writeRecord(it, version) } }
}

/** Replaces an update record atomically within its owning directory. */
private fun writeRecord(path: Path, value: String) {
    Files.createDirectories(path.parent)
    val temporary = Files.createTempFile(path.parent, ".record-", ".tmp")
    try {
        Files.writeString(temporary, value)
        Files.move(temporary, path, ATOMIC_MOVE, REPLACE_EXISTING)
    } finally {
        Files.deleteIfExists(temporary)
    }
}
