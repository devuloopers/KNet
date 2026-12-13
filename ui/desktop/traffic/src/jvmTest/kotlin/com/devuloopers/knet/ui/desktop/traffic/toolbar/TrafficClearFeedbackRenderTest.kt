package com.devuloopers.knet.ui.desktop.traffic.toolbar

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.use
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import java.awt.EventQueue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Covers Clear's timing, stable layout, and interaction with the shared Traffic toolbar. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class, ExperimentalCoroutinesApi::class)
class TrafficClearFeedbackRenderTest {
    @Test
    fun `empty workspace disables Clear and stored traffic enables it even when export is unavailable`() =
        EventQueue.invokeAndWait {
            fixture { toolbar ->
                toolbar.state.value = TrafficToolbarState()
                toolbar.frame()
                assertFalse(toolbar.button("Clear").enabled())
                toolbar.button("Clear").click()
                assertEquals(0, toolbar.clearCalls)

                toolbar.state.value = TrafficToolbarState(hasTraffic = true)
                toolbar.frame()
                assertTrue(toolbar.button("Clear").enabled())
                assertFalse(toolbar.button("Export").enabled())
            }
        }

    @Test
    fun `fast clear updates traffic immediately and holds feedback without moving controls`() = EventQueue.invokeAndWait {
        fixture { toolbar ->
            val initial = toolbar.positions()
            toolbar.clearResult.complete(true)
            toolbar.button("Clear").click()
            assertEquals(1, toolbar.clearCalls)
            assertFalse(toolbar.state.value.exportAvailable)
            toolbar.frame()
            assertEquals("Traffic cleared", toolbar.description())
            assertFalse(toolbar.button("Clear").enabled())
            assertFalse(toolbar.button("Export").enabled())
            assertFalse(toolbar.hasProgressIndicator())
            toolbar.frame(750)
            assertEquals("Traffic cleared", toolbar.description())
            assertEquals(initial, toolbar.positions())

            toolbar.state.value = toolbar.state.value.copy(hasTraffic = true)
            toolbar.frame()
            assertTrue(toolbar.button("Clear").enabled())
            toolbar.clearResult = CompletableDeferred(true)
            toolbar.button("Clear").click()
            toolbar.frame()
            toolbar.frame(600)
            assertEquals(2, toolbar.clearCalls)
            assertEquals("Traffic cleared", toolbar.description())
            toolbar.frame(500)
            toolbar.frame()
            assertNull(toolbar.description())
            assertFalse(toolbar.button("Clear").enabled())
            assertEquals(initial, toolbar.positions())
        }
    }

    @Test
    fun `slow clear shows progress and prevents a second clear or premature export`() = EventQueue.invokeAndWait {
        fixture { toolbar ->
            val initial = toolbar.positions()
            toolbar.button("Clear").click()
            toolbar.frame()
            assertEquals("Clearing traffic", toolbar.description())
            assertFalse(toolbar.button("Clear").enabled())
            assertFalse(toolbar.hasProgressIndicator())
            toolbar.button("Clear").click()
            toolbar.state.value = toolbar.state.value.copy(exportAvailable = false, selectedCount = 0)
            toolbar.frame()
            toolbar.button("Export (3)").click()
            assertEquals(0, toolbar.exportCalls)
            assertEquals(1, toolbar.clearCalls)

            toolbar.frame(300)
            toolbar.frame()
            assertTrue(toolbar.hasProgressIndicator())
            assertEquals(initial, toolbar.positions())
            toolbar.clearResult.complete(true)
            toolbar.frame()
            assertEquals("Traffic cleared", toolbar.description())
            assertFalse(toolbar.button("Clear").enabled())
            assertEquals(initial, toolbar.positions())
        }
    }

    @Test
    fun `failed clear restores the button without confirming deletion or disabling export`() = EventQueue.invokeAndWait {
        fixture { toolbar ->
            toolbar.button("Clear").click()
            toolbar.frame()
            toolbar.clearResult.complete(false)
            toolbar.frame(400)
            toolbar.frame()
            assertNull(toolbar.description())
            assertTrue(toolbar.button("Clear").enabled())
            toolbar.button("Export (3)").click()
            assertEquals(1, toolbar.exportCalls)
        }
    }

    private fun fixture(check: (ToolbarFixture) -> Unit) {
        val toolbar = ToolbarFixture()
        toolbar.scene.use {
            toolbar.frame()
            toolbar.frame(250)
            check(toolbar)
        }
    }

    private class ToolbarFixture {
        private val clock = TestCoroutineScheduler()
        val state = mutableStateOf(TrafficToolbarState(hasTraffic = true, exportAvailable = true, selectedCount = 3))
        var clearResult = CompletableDeferred<Boolean>()
        var clearCalls = 0
        var exportCalls = 0
        val scene = ImageComposeScene(1200, 100, coroutineContext = UnconfinedTestDispatcher(clock)) {
            KNetTheme {
                TrafficToolbar(state.value, TrafficToolbarActions(
                    onImport = {},
                    onExport = { exportCalls++ },
                    onClearFeed = {
                        clearCalls++
                        state.value = state.value.copy(isClearingHistory = true)
                        val succeeded = clearResult.await()
                        state.value = state.value.copy(
                            isClearingHistory = false,
                            hasTraffic = !succeeded,
                            exportAvailable = !succeeded,
                            selectedCount = if (succeeded) 0 else state.value.selectedCount,
                        )
                        succeeded
                    },
                ))
            }
        }

        fun frame(millis: Long = 16) {
            clock.advanceTimeBy(millis)
            clock.runCurrent()
            scene.render(clock.currentTime * 1_000_000).close()
        }

        fun positions() = listOf("Clear", "Stopped", "Import", "Auto scroll").map { label(it).boundsInRoot }
        fun description() = button("Clear").config.getOrNull(SemanticsProperties.StateDescription)
        fun hasProgressIndicator() = nodes().any { it.config.contains(SemanticsProperties.ProgressBarRangeInfo) }

        fun button(text: String): SemanticsNode {
            val center = label(text).boundsInRoot.center
            return nodes().filter { it.config.contains(SemanticsActions.OnClick) && it.boundsInRoot.contains(center) }
                .minBy { it.boundsInRoot.width * it.boundsInRoot.height }
        }

        private fun label(text: String) = nodes().first { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }
        }

        private fun nodes(): List<SemanticsNode> {
            fun descendants(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::descendants)
            return scene.semanticsOwners.flatMap { descendants(it.rootSemanticsNode) }
        }
    }

    private companion object {
        fun SemanticsNode.click() = config[SemanticsActions.OnClick].action!!.invoke()
        fun SemanticsNode.enabled() = !config.contains(SemanticsProperties.Disabled)
    }
}
