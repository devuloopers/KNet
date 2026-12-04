package com.devuloopers.knet.products.desktop

import com.devuloopers.knet.products.desktop.bootstrap.DesktopBootstrap
import com.devuloopers.knet.products.desktop.config.DesktopConfiguration
import org.koin.core.context.stopKoin
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Test Suite for [DesktopBootstrap] Composition Root.
 * Verifies startup orchestrator initialization and environment loading.
 */
class DesktopBootstrapTest {

    @BeforeTest
    fun setUp() {
        stopKoin()
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun testDesktopBootstrapObjectIsNotNull() {
        assertNotNull(DesktopBootstrap)
    }

    @Test
    fun testDesktopConfigurationLoadsSuccessfully() {
        val config = DesktopConfiguration.load()
        assertNotNull(config)
        assertNotNull(config.environment)
    }

    @Test
    fun testConfigureWindowsRenderingPipelineSetsOpenGLPropertiesWhenSpecified() {
        configureWindowsRenderingPipeline(osName = "Windows 11", preferredRenderApi = "OPENGL")
        kotlin.test.assertEquals("OPENGL", System.getProperty("skiko.renderApi"))
        kotlin.test.assertEquals("false", System.getProperty("skiko.vsync.enabled"))
        kotlin.test.assertEquals("true", System.getProperty("sun.java2d.opengl"))
        kotlin.test.assertEquals("false", System.getProperty("sun.java2d.d3d"))
        kotlin.test.assertEquals("true", System.getProperty("sun.java2d.noddraw"))
    }

    /** A normal Windows launch uses software rendering for both Skiko and Java2D. */
    @Test
    fun testConfigureWindowsRenderingPipelineDefaultsToSoftware() {
        val previous = System.getProperties().clone() as java.util.Properties
        try {
            System.clearProperty("skiko.renderApi")
            System.setProperty("sun.java2d.d3d", "true")
            System.setProperty("sun.java2d.opengl", "true")

            configureWindowsRenderingPipeline(osName = "Windows 11")

            assertEquals("SOFTWARE", System.getProperty("skiko.renderApi"))
            assertEquals("false", System.getProperty("sun.java2d.d3d"))
            assertEquals("false", System.getProperty("sun.java2d.opengl"))
        } finally {
            System.setProperties(previous)
        }
    }

    /** A renderer selected by the launcher still takes precedence over the software default. */
    @Test
    fun testConfigureWindowsRenderingPipelineHonorsAnExistingOverride() {
        val previous = System.getProperties().clone() as java.util.Properties
        try {
            System.setProperty("skiko.renderApi", "ANGLE")

            configureWindowsRenderingPipeline(osName = "Windows 11")

            assertEquals("ANGLE", System.getProperty("skiko.renderApi"))
        } finally {
            System.setProperties(previous)
        }
    }

    @Test
    fun testConfigureWindowsRenderingPipelineSetsDirectXPropertiesWhenSpecified() {
        configureWindowsRenderingPipeline(osName = "Windows 11", preferredRenderApi = "DIRECTX")
        kotlin.test.assertEquals("DIRECTX", System.getProperty("skiko.renderApi"))
        kotlin.test.assertEquals("false", System.getProperty("skiko.vsync.enabled"))
        kotlin.test.assertEquals("true", System.getProperty("sun.java2d.d3d"))
        kotlin.test.assertEquals("false", System.getProperty("sun.java2d.opengl"))
        kotlin.test.assertEquals("true", System.getProperty("sun.java2d.noddraw"))
    }

    @Test
    fun testEnableSynchronousMetalWindowResizeSetsPropertyOnMac() {
        enableSynchronousMetalWindowResize(osName = "Mac OS X")
        kotlin.test.assertEquals("true", System.getProperty("skiko.rendering.macos.metalSynchronousLiveResize"))
    }

    @Test
    fun testConfigurePlatformRenderingAppliesApplicationName() {
        configurePlatformRendering(osName = "Windows 10")
        kotlin.test.assertEquals(
            com.devuloopers.knet.domain.config.AppMetadata.APP_NAME,
            System.getProperty("apple.awt.application.name")
        )
    }

    @Test
    fun `mac startup overrides system appearance before native window creation`() {
        val property = "apple.awt.application.appearance"
        val previous = System.getProperty(property)
        try {
            System.setProperty(property, "system")
            configurePlatformRendering(osName = "Mac OS X")
            kotlin.test.assertEquals("NSAppearanceNameDarkAqua", System.getProperty(property))
        } finally {
            if (previous == null) System.clearProperty(property) else System.setProperty(property, previous)
        }
    }
}
