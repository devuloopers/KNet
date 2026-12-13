package com.devuloopers.knet.products.desktop.updates

import androidx.compose.ui.graphics.toArgb
import com.devuloopers.knet.domain.config.AppMetadata
import com.devuloopers.knet.ui.core.foundation.color.KNetDarkColors
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.encoding.Base64

/** Launches the updater outside KNet's installation so Windows can replace its files. */
internal class WindowsMsiInstallation private constructor(private val launcher: Path) {
    /** Waits for the updater window before allowing the application to shut down. */
    fun startUpgrade(staged: DownloadedDesktopPackage, receipt: Path) {
        val system = System.getenv("SystemRoot")?.let { Path.of(it, "System32") }
            ?: throw IOException("The Windows system directory is unavailable.")
        val powershell = system.resolve("WindowsPowerShell/v1.0/powershell.exe")
        val source = WindowsMsiInstallation::class.java.getResourceAsStream("/updates/WindowsUpdateWindow.cs")
            ?.use { it.readBytes() } ?: throw IOException("The Windows updater resource is missing.")
        val encoded = Base64.encode(bootstrap.toByteArray(Charsets.UTF_16LE))
        val helper = ProcessBuilder(
            powershell.toString(), "-NoLogo", "-NoProfile", "-NonInteractive", "-STA",
            "-WindowStyle", "Hidden", "-EncodedCommand", encoded,
        ).directory(system.toFile())
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .apply {
                environment()["KNET_UPDATE_PARENT"] = ProcessHandle.current().pid().toString()
                environment()["KNET_UPDATE_PACKAGE"] = staged.path.toAbsolutePath().toString()
                environment()["KNET_UPDATE_HASH"] = staged.asset.sha256
                environment()["KNET_UPDATE_VERSION"] = staged.asset.version.label
                environment()["KNET_UPDATE_FROM_VERSION"] = AppMetadata.APP_VERSION
                environment()["KNET_UPDATE_LAUNCHER"] = launcher.toString()
                environment()["KNET_UPDATE_RECEIPT"] = receipt.toAbsolutePath().toString()
                mapOf(
                    "BACKGROUND" to KNetDarkColors.background,
                    "SURFACE" to KNetDarkColors.surfaceVariant,
                    "BORDER" to KNetDarkColors.border,
                    "TEXT" to KNetDarkColors.textPrimary,
                    "SECONDARY" to KNetDarkColors.textSecondary,
                    "ACCENT" to KNetDarkColors.accent,
                ).forEach { (name, color) -> environment()["KNET_UPDATE_COLOR_$name"] = color.toArgb().toString() }
            }.start()
        var ready = false
        try {
            helper.outputStream.use { it.write(source) }
            val output = helper.inputReader()
            repeat(300) {
                if (output.ready() && output.readLine() == "KNet updater ready") {
                    ready = true
                    return
                }
                if (helper.waitFor(100, TimeUnit.MILLISECONDS)) throw IOException("The Windows updater exited during startup.")
            }
            throw IOException("The Windows updater did not become ready.")
        } finally {
            if (!ready) helper.destroyForcibly()
            helper.inputStream.close()
        }
    }

    companion object {
        fun detect(): WindowsMsiInstallation? {
            if (!System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)) return null
            if (System.getProperty("os.arch").orEmpty().lowercase() !in setOf("amd64", "x86_64")) return null
            val configuredLauncher = System.getProperty("jpackage.app-path") ?: return null
            return runCatching {
                val launcher = Path.of(configuredLauncher).toRealPath()
                launcher.takeIf(Files::isRegularFile)?.let(::WindowsMsiInstallation)
            }.getOrNull()
        }

        // Read the bundled source from the pipe so no executable script is left in the download folder.
        private val bootstrap = """
            ${'$'}ErrorActionPreference = 'Stop'
            ${'$'}ProgressPreference = 'SilentlyContinue'
            [Console]::InputEncoding = [Text.Encoding]::UTF8
            Add-Type -TypeDefinition ([Console]::In.ReadToEnd()) -ReferencedAssemblies System.Windows.Forms, System.Drawing
            [KNet.WindowsUpdateWindow]::Run(
                [int]${'$'}env:KNET_UPDATE_PARENT, ${'$'}env:KNET_UPDATE_PACKAGE, ${'$'}env:KNET_UPDATE_HASH,
                ${'$'}env:KNET_UPDATE_VERSION, ${'$'}env:KNET_UPDATE_LAUNCHER, ${'$'}env:KNET_UPDATE_RECEIPT)
        """.trimIndent()
    }
}
