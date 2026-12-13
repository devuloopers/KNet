package com.devuloopers.knet.products.desktop.bootstrap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.size
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.devuloopers.knet.application.usecase.tools.ToolsWorkspaceSession
import com.devuloopers.knet.application.contract.traffic.CaptureSessionState
import com.devuloopers.knet.application.contract.traffic.WorkspaceCaptureSnapshot
import com.devuloopers.knet.application.usecase.traffic.ObserveTrafficCaptureStateUseCase
import com.devuloopers.knet.domain.config.AppMetadata
import com.devuloopers.knet.domain.collection.usecase.ObserveCollectionsUseCase
import com.devuloopers.knet.domain.settings.usecase.ObserveApplicationSettingsUseCase
import com.devuloopers.knet.products.desktop.config.DesktopConfiguration
import com.devuloopers.knet.products.desktop.di.DesktopModules
import com.devuloopers.knet.products.desktop.lifecycle.ApplicationLifecycle
import com.devuloopers.knet.products.desktop.lifecycle.ShutdownAware
import com.devuloopers.knet.products.desktop.platform.WindowsTrafficMemoryRecovery
import com.devuloopers.knet.products.desktop.runtime.DesktopRuntime
import com.devuloopers.knet.products.desktop.updates.DesktopUpdates
import com.devuloopers.knet.products.desktop.updates.DesktopUpdateInstaller
import com.devuloopers.knet.products.desktop.updates.DesktopInstallState
import com.devuloopers.knet.products.desktop.updates.DesktopUpdateBoot
import com.devuloopers.knet.products.desktop.updates.DesktopVersion
import com.devuloopers.knet.products.desktop.updates.DesktopUpdatesTab
import com.devuloopers.knet.products.desktop.updates.WindowsVersionedInstallation
import com.devuloopers.knet.products.desktop.window.NativeDeviceTitleBar
import com.devuloopers.knet.products.desktop.window.initialDesktopWindowBounds
import com.devuloopers.knet.products.desktop.window.installDesktopMinimumWidth
import com.devuloopers.knet.ui.core.components.inspection.InspectionWindowKeys
import com.devuloopers.knet.ui.core.components.inspection.LocalInspectionWindowKeys
import com.devuloopers.knet.ui.core.foundation.resources.kNetLogoPainter
import com.devuloopers.knet.ui.core.foundation.theme.KNetApplicationTheme
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.app.window.MainWindow
import com.devuloopers.knet.ui.desktop.app.workspace.WorkspaceUpdates
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.koin.core.module.Module
import kotlin.time.Duration.Companion.seconds

/** Starts the standalone KNet runtime and hosts its workspace in a native window. */
object DesktopBootstrap {
    /** Boots the Desktop application with the specified [configuration]. */
    fun start(configuration: DesktopConfiguration = DesktopConfiguration.load()) = start(configuration, emptyList())

    /** Boots Desktop with host-only bindings for an isolated qualification application. */
    internal fun start(configuration: DesktopConfiguration, hostBindings: List<Module>, startCompanion: Boolean = true) {
        val memoryRecovery = if (System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)) {
            WindowsTrafficMemoryRecovery()
        } else null
        val runtime = try {
            DesktopRuntime.start(configuration, startCompanion, historyClearedListener = memoryRecovery)
        } catch (failure: Exception) {
            memoryRecovery?.close()
            throw failure
        }
        memoryRecovery?.let { ApplicationLifecycle.registerResource("traffic-memory", it) }
        runtime.loadModules(DesktopModules.presentation)
        if (hostBindings.isNotEmpty()) runtime.loadModules(hostBindings)
        val tools = runtime.get<ToolsWorkspaceSession>()
        ApplicationLifecycle.registerResource("tools-workspace", object : ShutdownAware {
            override fun close() { tools.drainOnShutdown(4.seconds) }
        })
        val boot = WindowsVersionedInstallation.detect(configuration.appDirectory)?.startupResult()
        launchDesktopApplication(
            tools, runtime.get<DesktopUpdates>(), runtime.get<DesktopUpdateInstaller>(),
            runtime.get<ObserveTrafficCaptureStateUseCase>().executeWorkspaces(), boot,
        ) {
            if (boot != null) {
                runtime.get<ObserveApplicationSettingsUseCase>().execute().first()
                runtime.get<ObserveCollectionsUseCase>().execute().first()
                withContext(Dispatchers.IO) { boot.confirm() }
            }
        }
    }

    private fun launchDesktopApplication(
        tools: ToolsWorkspaceSession,
        updates: DesktopUpdates,
        installer: DesktopUpdateInstaller,
        capture: StateFlow<WorkspaceCaptureSnapshot>,
        boot: DesktopUpdateBoot?,
        confirmBoot: suspend () -> Unit,
    ) {
        application {
            val scope = rememberCoroutineScope()
            val updateState by updates.state.collectAsState()
            val installState by installer.state.collectAsState()
            val captureState by capture.collectAsState()
            var confirmedBoot by remember { mutableStateOf<DesktopUpdateBoot?>(null) }
            LaunchedEffect(updates) { updates.checkAtStartup() }
            var closing by remember { mutableStateOf(false) }
            suspend fun closeApplication() {
                installer.close()
                tools.closeAndJoin()
                ApplicationLifecycle.shutdownAsync()
                exitApplication()
            }
            fun install(version: DesktopVersion) {
                if (closing || version != updateState.availableVersion) return
                closing = true
                scope.launch {
                    if (installer.prepareInstall(version)) closeApplication() else closing = false
                }
            }
            val ready = (installState as? DesktopInstallState.Ready)?.version
            val idle = captureState.sessionState == CaptureSessionState.Inactive
            LaunchedEffect(ready, idle, updateState.availableVersion) {
                if (installer.installsWhileRunning && ready != null && idle) install(ready)
            }
            val initialBounds = remember { initialDesktopWindowBounds() }
            val windowState = rememberWindowState(
                position = WindowPosition.Absolute(initialBounds.left, initialBounds.top),
                size = initialBounds.size,
            )
            val inspectionKeys = remember { InspectionWindowKeys() }
            Window(
                onPreviewKeyEvent = inspectionKeys::handle,
                onCloseRequest = {
                    if (!closing) {
                        closing = true
                        scope.launch { closeApplication() }
                    }
                },
                state = windowState,
                title = AppMetadata.APP_DISPLAY_TITLE,
                icon = kNetLogoPainter()
            ) {
                DisposableEffect(window) {
                    val registration = window.installDesktopMinimumWidth()
                    onDispose { registration.close() }
                }
                LaunchedEffect(boot) {
                    confirmBoot()
                    confirmedBoot = boot
                }
                KNetApplicationTheme {
                    WindowBackgroundFlashingWorkaround(themeBackground = KNetTheme.colors.background)
                    CompositionLocalProvider(LocalInspectionWindowKeys provides inspectionKeys) {
                        NativeDeviceTitleBar {
                            MainWindow(titleBarInsetStart = insetStart, titleBarInsetEnd = insetEnd,
                                onTitleBarInteractiveBoundsChanged = onInteractiveBoundsChanged,
                                titleBarWrapper = { content -> TitleBar(content) },
                                updates = WorkspaceUpdates(updateState.availableVersion != null, openOnStartup = boot != null) { compact ->
                                    DesktopUpdatesTab(updates, updateState, compact, scope, installer, confirmedBoot, ::install)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Synchronizes the native AWT window and contentPane background colors with the active Compose
     * [themeBackground] to eliminate white flashes and unpainted areas during live window resizing.
     *
     * @param themeBackground The active theme background color.
     */
    @Composable
    private fun FrameWindowScope.WindowBackgroundFlashingWorkaround(themeBackground: Color) {
        val awtColor = remember(themeBackground) { java.awt.Color(themeBackground.toArgb()) }
        LaunchedEffect(window, awtColor) {
            window.background = awtColor
            window.contentPane.background = awtColor
        }
    }
}
