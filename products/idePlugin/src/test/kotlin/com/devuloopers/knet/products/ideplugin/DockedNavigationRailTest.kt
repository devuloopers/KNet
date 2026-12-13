package com.devuloopers.knet.products.ideplugin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.app.navigation.DesktopDestination
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationState
import java.awt.EventQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Verifies docked sidebar spacing, setup shortcuts, and Settings update status. */
@OptIn(ExperimentalComposeUiApi::class)
class DockedNavigationRailTest {
    @Test
    fun `rail insets match and setup shortcuts stay reachable when docked`() = EventQueue.invokeAndWait {
        for (height in listOf(600, 190)) {
            val compact = height == 190
            val density = Density(if (compact) 1f else 1.25f)
            val navigation = NavigationState().apply { if (!compact) onPointerEnter() }
            var footerHeight = 0
            var activated: DesktopDestination? = null
            ImageComposeScene(300, height, density, content = {
                KNetTheme {
                    footerHeight = with(LocalDensity.current) { KNetTheme.dimensions.statisticsBarHeight.roundToPx() }
                    DockedNavigationRail(
                        navigation = navigation,
                        collapsedWidth = KNetTheme.dimensions.navigationWidth,
                        topPadding = if (compact) KNetTheme.spacing.md else KNetTheme.spacing.sm,
                        pluginVersion = null,
                        onShowTraffic = {},
                        onConnectDevice = { activated = DesktopDestination.ConnectDevice },
                        onApiStudio = {},
                        additionalDestinations = mapOf(
                            DesktopDestination.Certificate to { activated = DesktopDestination.Certificate },
                            DesktopDestination.Settings to {},
                        ),
                    )
                }
            }).use { scene ->
                scene.render(1_000_000_000L).close()
                val settings = scene.item("Settings").boundsInWindow
                val trafficTop = scene.item("Traffic").boundsInWindow.top
                assertEquals(trafficTop, height - footerHeight - settings.bottom, "Rail insets at $density")
                if (compact) {
                    val scroll = scene.nodes().single { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null }
                    assertTrue(assertNotNull(scroll.config.getOrNull(SemanticsActions.ScrollBy)?.action).invoke(0f, 500f))
                    repeat(5) { scene.render((it + 2) * 1_000_000_000L).close() }
                }

                val certificates = scene.item("Certificates")
                val connectDevice = scene.item("Connect Device")
                val certificateBounds = certificates.boundsInWindow
                val deviceBounds = connectDevice.boundsInWindow
                assertTrue(certificateBounds.height > 0f)
                assertEquals(certificateBounds.height, deviceBounds.height)
                assertTrue(certificateBounds.bottom <= deviceBounds.top)
                assertEquals(deviceBounds.top - certificateBounds.bottom, settings.top - deviceBounds.bottom)
                assertEquals(settings, scene.item("Settings").boundsInWindow)

                assertTrue(assertNotNull(certificates.config.getOrNull(SemanticsActions.OnClick)?.action).invoke())
                assertEquals(DesktopDestination.Certificate, activated)
                assertTrue(assertNotNull(connectDevice.config.getOrNull(SemanticsActions.OnClick)?.action).invoke())
                assertEquals(DesktopDestination.ConnectDevice, activated)
            }
        }
    }

    @Test
    fun `settings shortcut keeps its pending update indicator when selected`() = EventQueue.invokeAndWait {
        var destination by mutableStateOf<DesktopDestination>(DesktopDestination.Traffic)
        var updateIndicator by mutableStateOf<String?>(null)
        ImageComposeScene(250, 500, content = {
            KNetTheme {
                DockedNavigationRail(
                    navigation = remember { NavigationState() },
                    collapsedWidth = KNetTheme.dimensions.navigationWidth,
                    topPadding = KNetTheme.spacing.sm,
                    pluginVersion = "0.2.5",
                    onShowTraffic = { destination = DesktopDestination.Traffic },
                    onConnectDevice = null,
                    onApiStudio = null,
                    currentDestination = destination,
                    additionalDestinations = mapOf(DesktopDestination.Settings to { destination = DesktopDestination.Settings }),
                    updateIndicatorDescription = updateIndicator,
                )
            }
        }).use { scene ->
            var timeNanos = 0L
            fun render() { scene.render(++timeNanos * 1_000_000_000L).close() }
            fun settingsIndicator() = scene.item("Settings").config.getOrNull(SemanticsProperties.StateDescription)

            render()
            assertNull(settingsIndicator())
            updateIndicator = "Update available"
            render()
            assertEquals(updateIndicator, settingsIndicator())
            val chooseSettings = assertNotNull(scene.item("Settings").config.getOrNull(SemanticsActions.OnClick)?.action)
            assertTrue(chooseSettings())
            render()
            assertEquals(DesktopDestination.Settings, destination)
            assertEquals(updateIndicator, settingsIndicator())
            updateIndicator = null
            render()
            assertNull(settingsIndicator())
        }
    }

    private fun ImageComposeScene.item(label: String): SemanticsNode = nodes().single {
        label in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    }

    private fun ImageComposeScene.nodes(): List<SemanticsNode> =
        semanticsOwners.flatMap { descendants(it.rootSemanticsNode) }

    private fun descendants(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::descendants)
}
