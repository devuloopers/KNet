package com.devuloopers.knet.products.desktop.bootstrap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.size
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.devuloopers.knet.domain.config.AppMetadata
import com.devuloopers.knet.products.desktop.config.DesktopConfiguration
import com.devuloopers.knet.products.desktop.di.DesktopModules
import com.devuloopers.knet.products.desktop.lifecycle.ApplicationLifecycle
import com.devuloopers.knet.products.desktop.platform.WindowsTrafficMemoryRecovery
import com.devuloopers.knet.products.desktop.runtime.DesktopRuntime
import com.devuloopers.knet.products.desktop.window.NativeDeviceTitleBar
import com.devuloopers.knet.products.desktop.window.initialDesktopWindowBounds
import com.devuloopers.knet.ui.core.components.inspection.InspectionWindowKeys
import com.devuloopers.knet.ui.core.components.inspection.LocalInspectionWindowKeys
import com.devuloopers.knet.ui.core.foundation.resources.kNetLogoPainter
import com.devuloopers.knet.ui.core.foundation.theme.KNetApplicationTheme
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.app.window.MainWindow

/** Starts the standalone KNet runtime and hosts its workspace in a native window. */
object DesktopBootstrap {
    /** Boots the Desktop application with the specified [configuration]. */
    fun start(configuration: DesktopConfiguration = DesktopConfiguration.load()) {
        val memoryRecovery = if (System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)) {
            WindowsTrafficMemoryRecovery()
        } else null
        val runtime = try {
            DesktopRuntime.start(configuration, historyClearedListener = memoryRecovery)
        } catch (failure: Exception) {
            memoryRecovery?.close()
            throw failure
        }
        memoryRecovery?.let { ApplicationLifecycle.registerResource("traffic-memory", it) }
        runtime.loadModules(DesktopModules.presentation)
        launchDesktopApplication()
    }

    private fun launchDesktopApplication() {
        application {
            val initialBounds = remember { initialDesktopWindowBounds() }
            val windowState = rememberWindowState(
                position = WindowPosition.Absolute(initialBounds.left, initialBounds.top),
                size = initialBounds.size,
            )
            val inspectionKeys = remember { InspectionWindowKeys() }
            Window(
                onPreviewKeyEvent = inspectionKeys::handle,
                onCloseRequest = {
                    ApplicationLifecycle.shutdownAsync()
                    exitApplication()
                },
                state = windowState,
                title = AppMetadata.APP_DISPLAY_TITLE,
                icon = kNetLogoPainter()
            ) {
                KNetApplicationTheme {
                    WindowBackgroundFlashingWorkaround(themeBackground = KNetTheme.colors.background)
                    CompositionLocalProvider(LocalInspectionWindowKeys provides inspectionKeys) {
                        NativeDeviceTitleBar {
                            MainWindow(titleBarInsetStart = insetStart, titleBarInsetEnd = insetEnd,
                                onTitleBarInteractiveBoundsChanged = onInteractiveBoundsChanged,
                                titleBarWrapper = { content -> TitleBar(content) })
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
