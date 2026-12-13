package com.devuloopers.knet.products.desktop

import com.devuloopers.knet.domain.config.AppMetadata
import com.devuloopers.knet.products.desktop.bootstrap.DesktopBootstrap
import com.devuloopers.knet.products.desktop.config.DesktopConfiguration
import com.devuloopers.knet.products.desktop.updates.WindowsVersionedInstallation

/**
 * Desktop JVM application entry point.
 *
 * Configures platform-specific hardware acceleration and rendering pipeline properties
 * prior to Compose Desktop window creation, then starts the [DesktopBootstrap] lifecycle.
 */
suspend fun main(args: Array<String>) {
    val configuration = DesktopConfiguration.load()
    val installation = WindowsVersionedInstallation.detect(configuration.appDirectory)
    if (installation?.handleCommand(args.toList()) == true) return
    configurePlatformRendering()
    DesktopBootstrap.start(configuration)
}

/**
 * Configures platform-specific rendering flags, hardware acceleration pipelines,
 * fixed native macOS appearance and live window resizing before Compose Desktop initializes its first window.
 *
 * @param osName Operating system name string, defaulting to the JVM `os.name` system property.
 */
fun configurePlatformRendering(osName: String = System.getProperty("os.name").orEmpty()) {
    System.setProperty("apple.awt.application.name", AppMetadata.APP_NAME)
    // AWT reads the native appearance during toolkit startup, before the first Compose window exists.
    if (osName.contains("mac", ignoreCase = true)) {
        System.setProperty("apple.awt.application.appearance", "NSAppearanceNameDarkAqua")
    }
    enableSynchronousMetalWindowResize(osName)
    configureWindowsRenderingPipeline(osName)
}

/**
 * Keeps the native macOS window and the Compose Metal surface in the same live-resize transaction.
 * This property must be configured before Compose creates its first desktop window.
 *
 * @param osName Operating system name string.
 */
fun enableSynchronousMetalWindowResize(osName: String = System.getProperty("os.name").orEmpty()) {
    if (osName.contains("mac", ignoreCase = true)) {
        System.setProperty("skiko.rendering.macos.metalSynchronousLiveResize", "true")
    }
}

/**
 * Configures the Skiko renderer and matching Java2D pipeline before creating a Windows window.
 *
 * The software renderer avoids device-context allocations that remain committed after traffic is cleared.
 * OpenGL and DirectX remain available through the Skiko system property.
 *
 * @param osName Operating system name string.
 * @param preferredRenderApi Skiko backend to use. An existing `skiko.renderApi` property overrides the software default.
 */
fun configureWindowsRenderingPipeline(
    osName: String = System.getProperty("os.name").orEmpty(),
    preferredRenderApi: String = System.getProperty("skiko.renderApi") ?: "SOFTWARE"
) {
    if (osName.contains("windows", ignoreCase = true)) {
        System.setProperty("skiko.renderApi", preferredRenderApi)
        System.setProperty("skiko.vsync.enabled", "false")
        System.setProperty("sun.java2d.noddraw", "true")
        System.setProperty("sun.awt.noerasebackground", "true")
        System.setProperty("sun.awt.erasebackgroundonresize", "false")

        if (preferredRenderApi.equals("OPENGL", ignoreCase = true)) {
            System.setProperty("sun.java2d.opengl", "true")
            System.setProperty("sun.java2d.opengl.fbobject", "true")
            System.setProperty("sun.java2d.d3d", "false")
        } else if (preferredRenderApi.equals("DIRECTX", ignoreCase = true)) {
            System.setProperty("sun.java2d.d3d", "true")
            System.setProperty("sun.java2d.opengl", "false")
        } else if (preferredRenderApi.equals("SOFTWARE", ignoreCase = true)) {
            System.setProperty("sun.java2d.d3d", "false")
            System.setProperty("sun.java2d.opengl", "false")
        }
    }
}

