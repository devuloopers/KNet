package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.contract.desktopruntime.RuntimeFrames
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeFrameTooLargeException
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.domain.settings.model.ProxyPort
import com.devuloopers.knet.products.desktop.config.DesktopCompanionPorts
import com.devuloopers.knet.products.desktop.config.DesktopConfiguration
import com.devuloopers.knet.products.desktop.lifecycle.ApplicationLifecycle
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.Path
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import org.koin.core.context.stopKoin

/**
 * Runs KNet as a child process. Standard input and the original standard output are the private protocol pipes.
 *
 * @param arguments Absolute capture profile, local proxy port, and optional local-only test mode.
 * The next four ports serve Companion setup, forwarding, control, and the fallback setup page.
 */
suspend fun main(arguments: Array<String>) {
    require(arguments.size in 2..3) { "Expected runtime profile, proxy port and optional local-only mode." }
    val profile = Path.of(arguments[0])
    require(profile.isAbsolute) { "Runtime profile must be absolute." }
    val listenPort = arguments[1].toInt()
    require(listenPort in 1..65535) { "Invalid local proxy port." }
    require(arguments.size == 2 || arguments[2] == "--local-only") { "Unknown runtime mode." }
    val companionEnabled = arguments.getOrNull(2) != "--local-only"
    require(!companionEnabled || listenPort <= 65_531) { "The Companion listeners require four ports after the proxy." }
    val output = DataOutputStream(BufferedOutputStream(System.out))
    System.setOut(System.err) // Third-party logging must not enter the framed protocol.
    val configuration = DesktopConfiguration(
        appDirectory = profile,
        companionPorts = if (companionEnabled) DesktopCompanionPorts(
            setup = listenPort + 1, proxy = listenPort + 2, control = listenPort + 3, wifiSetupFallback = listenPort + 4,
        ) else DesktopCompanionPorts(),
        companionDisplayName = "KNet in Android Studio",
        defaultProxyPort = ProxyPort(listenPort),
    )
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val services = DesktopRuntime.start(configuration, startCompanion = companionEnabled)
    try {
        val server = RuntimeCommandServer(services, scope, companionEnabled)
        // The suspend JVM entry point has no Job. Give Room transactions a structured command owner
        // and keep the blocking pipe reads on the IO dispatcher.
        withContext(Dispatchers.IO) {
            DataInputStream(BufferedInputStream(System.`in`)).use { input ->
                while (true) {
                    val request = RuntimeFrames.readRequest(input) ?: break
                    val reply = server.execute(request)
                    try {
                        RuntimeFrames.writeReply(output, reply)
                    } catch (_: RuntimeFrameTooLargeException) {
                        RuntimeFrames.writeReply(output, RuntimeReply.Error("frame-too-large"))
                    } catch (failure: IllegalArgumentException) {
                        val location = failure.stackTrace.firstOrNull { it.className.startsWith("com.devuloopers.knet.") }
                        System.err.println("KNet runtime reply could not be encoded: ${failure.javaClass.simpleName} at $location")
                        RuntimeFrames.writeReply(output, RuntimeReply.Error("reply-encoding-failed"))
                    }
                }
            }
        }
    } finally {
        scope.cancel()
        ApplicationLifecycle.shutdown()
        stopKoin()
    }
}
