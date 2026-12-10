package com.devuloopers.knet.ui.desktop.tools

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.*
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.*
import com.devuloopers.knet.application.contract.tools.*
import com.devuloopers.knet.application.usecase.tools.LoadToolsWorkspaceUseCase
import com.devuloopers.knet.application.usecase.tools.SaveToolsWorkspaceUseCase
import com.devuloopers.knet.application.usecase.tools.ToolsWorkspaceSession
import com.devuloopers.knet.ui.core.components.tabs.KNetTab
import com.devuloopers.knet.ui.core.components.tabs.KNetTabRow
import com.devuloopers.knet.ui.core.foundation.clipboard.setPlainText
import com.devuloopers.knet.ui.core.foundation.spacing.KNetSpacing
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import java.awt.EventQueue
import java.io.File
import kotlin.test.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class, ExperimentalCoroutinesApi::class)
class TextDiffScreenTest {
    @Test
    fun `paste default diff filter swap and clear render in a short workspace`() = EventQueue.invokeAndWait {
        val appliesToOtherTraffic = mutableStateOf(true)
        val clipboard = MemoryClipboard()
        val clock = TestCoroutineScheduler()
        val session = toolsSession(clock, ToolsWorkspaceSnapshot(ToolsWorkspacePreferences(ToolsView.TextDiff)))
        ImageComposeScene(540, 340, coroutineContext = UnconfinedTestDispatcher(clock), content = {
            KNetTheme {
                CompositionLocalProvider(LocalClipboard provides clipboard) {
                    Column(Modifier.fillMaxSize()) {
                        // Recompose the surrounding workspace as the device changes, using the same tool state.
                        KNetTabRow {
                            KNetTab("Other traffic", appliesToOtherTraffic.value, { appliesToOtherTraffic.value = true })
                            KNetTab("Test device", !appliesToOtherTraffic.value, { appliesToOtherTraffic.value = false })
                        }
                        ToolsWorkspaceScreen(session, Modifier.weight(1f))
                    }
                }
            }
        }).use { scene ->
            val driver = Driver(scene, clock)
            driver.frame()
            assertTrue(driver.has("Paste or type text to compare."))
            assertTrue(driver.node("Text").config[SemanticsProperties.Selected])
            runBlocking { clipboard.setPlainText("same\nquota=10") }
            driver.click("Paste Original text", description = true)
            runBlocking { clipboard.setPlainText("same\nquota=15\nretry=3") }
            driver.click("Paste Modified text", description = true)
            driver.await("1 changed · 1 added")
            assertFalse(driver.has("Decoded JWT"))
            assertTrue(driver.has("same"))
            assertTrue(driver.has("quota=15"))
            driver.save("text")
            driver.click("Changes only")
            assertFalse(driver.has("same"))
            driver.click("Test device")
            assertTrue(driver.node("Test device").config[SemanticsProperties.Selected])
            assertEquals("same\nquota=10", session.state.value?.draft?.original)
            assertEquals("same\nquota=15\nretry=3", session.state.value?.draft?.modified)
            driver.click("Swap")
            driver.await("1 changed · 1 removed")
            assertEquals("same\nquota=10", session.state.value?.draft?.modified)
            driver.click("Clear")
            assertTrue(driver.has("Paste or type text to compare."))
            assertTrue(checkNotNull(session.state.value).draft.isEmpty)
        }
        session.close()
    }

    @Test
    fun `decoded JWT is secondary and shows claim changes and signature status`() = EventQueue.invokeAndWait {
        val clock = TestCoroutineScheduler()
        val draft = TextDiffDraft(
            token("""{"scope":"read","aud":"qa","exp":1700000000}"""),
            token("""{"aud":"qa","exp":1700001800,"scope":"read write"}""", "different"),
        )
        val session = toolsSession(clock, ToolsWorkspaceSnapshot(ToolsWorkspacePreferences(ToolsView.TextDiff), draft))
        ImageComposeScene(760, 480, coroutineContext = UnconfinedTestDispatcher(clock), content = {
            KNetTheme { ToolsWorkspaceScreen(session) }
        }).use { scene ->
            val driver = Driver(scene, clock)
            driver.await("Decoded JWT")
            assertTrue(driver.node("Text").config[SemanticsProperties.Selected])
            driver.click("Decoded JWT")
            assertTrue(driver.has("2 changed"))
            assertTrue(driver.has("Signatures differ · Unverified"))
            assertTrue(driver.has("scope"))
            assertTrue(driver.has("aud"))
            driver.save("decoded-jwt")
            driver.click("Changes only")
            assertFalse(driver.has("aud"))
            session.setModified("opaque-value")
            driver.await("1 changed")
            assertFalse(driver.has("Decoded JWT"))
            assertTrue(driver.node("Text").config[SemanticsProperties.Selected])
        }
        session.close()
    }

    @Test
    fun `the catalog opens Text Diff and explicit back differs from leaving Tools`() = EventQueue.invokeAndWait {
        val clock = TestCoroutineScheduler()
        val session = toolsSession(clock, ToolsWorkspaceSnapshot())
        val showTools = mutableStateOf(true)
        ImageComposeScene(760, 520, coroutineContext = UnconfinedTestDispatcher(clock), content = {
            KNetTheme { if (showTools.value) ToolsWorkspaceScreen(session) }
        }).use { scene ->
            val driver = Driver(scene, clock)
            driver.frame()
            assertFalse(driver.has("Tools"))
            val card = driver.node("Open Text Diff").boundsInRoot
            assertEquals(KNetSpacing.xxxl.value, card.left, 0.5f)
            assertEquals(KNetSpacing.xxxl.value, card.top, 0.5f)
            driver.save("tools-catalog")
            driver.click("Open Text Diff")
            session.setDraft(TextDiffDraft("quota=10", "quota=15"))
            driver.await("1 changed")
            assertTrue(driver.has("Back to Tools"))
            showTools.value = false
            driver.frame()
            showTools.value = true
            driver.await("1 changed")
            assertTrue(driver.has("Back to Tools"))

            driver.click("Back to Tools")
            assertTrue(driver.has("Open Text Diff"))
            assertFalse(driver.has("Back to Tools"))
            showTools.value = false
            driver.frame()
            showTools.value = true
            driver.frame()
            assertTrue(driver.has("Open Text Diff"))
            driver.click("Open Text Diff")
            driver.await("1 changed")
            assertEquals(TextDiffDraft("quota=10", "quota=15"), session.state.value?.draft)
        }
        session.close()
    }

    private fun toolsSession(clock: TestCoroutineScheduler, initial: ToolsWorkspaceSnapshot): ToolsWorkspaceSession {
        val store = object : ToolsWorkspaceStore {
            override suspend fun load() = initial
            override suspend fun save(preferences: ToolsWorkspacePreferences, draftEdit: TextDiffDraftEdit) = ToolsStorageStatus.Saved
        }
        return ToolsWorkspaceSession(LoadToolsWorkspaceUseCase(store), SaveToolsWorkspaceUseCase(store), UnconfinedTestDispatcher(clock))
    }

    private class MemoryClipboard : Clipboard {
        private var entry: ClipEntry? = null
        override suspend fun getClipEntry() = entry
        override suspend fun setClipEntry(clipEntry: ClipEntry?) { entry = clipEntry }
    }

    private class Driver(private val scene: ImageComposeScene, private val clock: TestCoroutineScheduler) {
        private var time = 0L
        fun frame() { repeat(3) { scene.render(++time * 50_000_000L).close(); clock.runCurrent() } }

        fun save(name: String) {
            val directory = File("build/reports/text-diff").apply { mkdirs() }
            scene.render(++time * 50_000_000L).use { render ->
                requireNotNull(render.encodeToData()).use { File(directory, "$name.png").writeBytes(it.bytes) }
            }
        }

        fun await(label: String) {
            val deadline = System.nanoTime() + 3_000_000_000L
            do {
                clock.advanceTimeBy(150)
                frame()
                if (has(label)) return
                Thread.yield()
            } while (System.nanoTime() < deadline)
            node(label)
        }

        fun has(label: String): Boolean = nodes().any { it.matches(label) && it.boundsInRoot.height > 0 }

        fun node(label: String): SemanticsNode = assertNotNull(nodes().firstOrNull { it.matches(label) },
            "Missing UI label: $label")

        fun click(label: String, description: Boolean = false) {
            val action = nodes().firstNotNullOfOrNull {
                val matches = if (description) label in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                    else it.matches(label)
                if (matches) it.config.getOrNull(SemanticsActions.OnClick)?.action else null
            }
            assertTrue(assertNotNull(action, "Missing action: $label").invoke())
            frame()
        }

        private fun SemanticsNode.matches(label: String): Boolean =
            config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label }

        private fun nodes(): List<SemanticsNode> {
            fun descendants(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::descendants)
            return scene.semanticsOwners.flatMap { descendants(it.rootSemanticsNode) }
        }
    }
}
