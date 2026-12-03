package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.desktopruntime.RuntimeCaptureAction
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeFrames
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeFrameTooLargeException
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.PathManager
import com.intellij.openapi.components.Service
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Private typed request channel used by the docked workspace. */
internal fun interface KNetRuntimeClient {
    suspend fun request(command: RuntimeRequest): RuntimeReply
}

/** Owns one shared child process for all docked KNet windows in this IDE instance. */
@Service(Service.Level.APP)
internal class KNetRuntimeService : Disposable, KNetRuntimeClient {
    private val lifecycle = Any()
    private val commands = Mutex()
    private val watchdog = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "KNet runtime watchdog").apply { isDaemon = true }
    }
    private var session: Session? = null
    private var disposed = false

    override suspend fun request(command: RuntimeRequest): RuntimeReply = withContext(Dispatchers.IO) {
        commands.withLock {
            val existing = synchronized(lifecycle) {
                if (disposed) return@withLock RuntimeReply.Error("runtime-closed")
                session?.takeIf { it.process.isAlive }
            }
            val current = existing ?: try {
                // Stage the classpath and launch Java on IO before adopting the session.
                val started = start()
                synchronized(lifecycle) {
                    if (disposed) {
                        started.process.destroyForcibly()
                        return@withLock RuntimeReply.Error("runtime-closed")
                    }
                    session = started
                }
                started
            } catch (_: Exception) {
                return@withLock RuntimeReply.Error("runtime-start-failed")
            }
            val timeout = synchronized(lifecycle) {
                if (disposed) return@withLock RuntimeReply.Error("runtime-closed")
                watchdog.schedule({ current.process.destroyForcibly() }, runtimeRequestTimeoutSeconds(command), TimeUnit.SECONDS)
            }
            try {
                RuntimeFrames.writeRequest(current.output, command)
                RuntimeFrames.readReply(current.input)
            } catch (_: RuntimeFrameTooLargeException) {
                RuntimeReply.Error("frame-too-large")
            } catch (_: Exception) {
                current.process.destroyForcibly()
                RuntimeReply.Error("runtime-unavailable")
            } finally {
                timeout.cancel(false)
            }
        }
    }

    private fun start(): Session {
        val plugin = checkNotNull(knetPluginDescriptor())
        val bundledLibraries = plugin.pluginPath.resolve("runtime/lib")
        val profile = Files.createDirectories(PathManager.getConfigDir().resolve("knet-runtime"))
        val javaName = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "java.exe" else "java"
        val java = Path.of(System.getProperty("java.home"), "bin", javaName)
        val proxyPort = System.getProperty("knet.ide.proxyPort")?.toIntOrNull() ?: 8280
        // Windows keeps JVM classpath JARs open. A launch copy lets the IDE replace the plugin ZIP's
        // files while its old child finishes flushing storage and exits.
        val libraries = prepareRuntimeLibraries(bundledLibraries, Path.of(System.getProperty("java.io.tmpdir")))
        try {
            val child = ProcessBuilder(
                java.toString(), "-Djava.awt.headless=true", "-cp", libraries.toString() + File.separator + "*",
                "com.devuloopers.knet.products.desktop.runtime.DesktopRuntimeMainKt", profile.toString(), proxyPort.toString(),
            ).redirectError(profile.resolve("runtime.log").toFile()).start()
            child.onExit().thenRun { libraries.toFile().deleteRecursively() }
            return Session(child)
        } catch (failure: Exception) {
            libraries.toFile().deleteRecursively()
            throw failure
        }
    }

    /** Closes the control pipe off the IDE thread and gives the runtime time to flush and stop. */
    override fun dispose() {
        synchronized(lifecycle) {
            disposed = true
            session?.let { current ->
                watchdog.execute { runCatching { current.output.close() } }
                watchdog.schedule({
                    if (current.process.isAlive) current.process.destroyForcibly()
                }, 8, TimeUnit.SECONDS)
            }
            session = null
            watchdog.shutdown()
        }
    }

    private class Session(val process: Process) {
        val input = DataInputStream(process.inputStream.buffered())
        val output = DataOutputStream(process.outputStream.buffered())
    }
}

/** Bulk history maintenance may drain the writer and commit many bounded storage transactions. */
internal fun runtimeRequestTimeoutSeconds(command: RuntimeRequest): Long = when (command) {
    is RuntimeRequest.CloseDevice -> TRAFFIC_MAINTENANCE_TIMEOUT_SECONDS
    is RuntimeRequest.Capture -> if (command.action == RuntimeCaptureAction.CLEAR) {
        TRAFFIC_MAINTENANCE_TIMEOUT_SECONDS
    } else {
        COMMAND_TIMEOUT_SECONDS
    }
    else -> COMMAND_TIMEOUT_SECONDS
}

private const val COMMAND_TIMEOUT_SECONDS = 20L
private const val TRAFFIC_MAINTENANCE_TIMEOUT_SECONDS = 300L

/** Copies the packaged child classpath into a disposable directory owned by one JVM launch. */
internal fun prepareRuntimeLibraries(bundledLibraries: Path, temporaryRoot: Path): Path {
    val libraries = Files.createTempDirectory(temporaryRoot, "knet-runtime-")
    try {
        Files.newDirectoryStream(bundledLibraries, "*.jar").use { jars ->
            for (jar in jars) {
                check(Files.isRegularFile(jar)) { "Invalid packaged runtime library." }
                Files.copy(jar, libraries.resolve(jar.fileName))
            }
        }
        check(Files.isRegularFile(libraries.resolve("desktopRuntime.jar"))) { "Packaged runtime is missing its entry point." }
        return libraries
    } catch (failure: Exception) {
        libraries.toFile().deleteRecursively()
        throw failure
    }
}
