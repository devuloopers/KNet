package com.devuloopers.knet.ui.desktop.codeeditor.component

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.codeeditor.api.CodeEditorConfiguration
import com.devuloopers.knet.ui.desktop.codeeditor.api.CodeEditorState
import com.devuloopers.knet.ui.desktop.codeeditor.api.KNetCodeEditor
import com.devuloopers.knet.ui.desktop.codeeditor.api.rememberCodeEditorState
import com.devuloopers.knet.ui.desktop.codeeditor.model.CodeLanguage
import com.devuloopers.knet.ui.desktop.codeeditor.search.EditorSearchOptions
import java.awt.EventQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Exercises search animation, shortcuts and fold navigation in the shared Compose editor. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class EditorSearchToolbarTest {
    @Test
    fun `find animates open and closed and returns keyboard focus to the editor`() = fixture(600) { editor ->
        val closedTop = editor.headerTop()
        editor.onEdt { state.openSearch(EditorSearchOptions("needle")) }
        val opening = List(14) { editor.frame(); editor.headerTop() }
        val openTop = opening.last()
        assertTrue(openTop > closedTop)
        assertTrue(opening.any { it > closedTop && it < openTop }, "Opening should animate")
        assertTrue(editor.onEdt { scene.findDescription("Match case") != null })
        assertTrue(editor.onEdt { scene.isFindFocused() })

        editor.onEdt { scene.sendKeyEvent(KeyEvent(Key.Escape, KeyEventType.KeyDown)) }
        val closing = List(14) { editor.frame(); editor.headerTop() }
        assertTrue(closing.any { it > closedTop && it < openTop }, "Closing should animate")
        assertEquals(closedTop, closing.last())
        assertFalse(editor.onEdt { state.isSearchVisible })
        assertTrue(editor.onEdt { scene.findDescription("Close search") == null })
        editor.onEdt { scene.sendKeyEvent(KeyEvent(Key.F, KeyEventType.KeyDown, isCtrlPressed = true)) }
        editor.await { state.isSearchVisible && scene.isFindFocused() }
    }

    @Test
    fun `narrow find keeps navigation and applies options from the overflow menu`() = fixture(320) { editor ->
        editor.onEdt { state.openSearch(EditorSearchOptions("needle")) }
        editor.await { scene.findText("1 of 2") != null && scene.isFindFocused() }
        editor.onEdt {
            assertNotNull(scene.findDescription("Previous match"))
            assertNotNull(scene.findDescription("Next match"))
            assertTrue(scene.findDescription("Match case") == null)
            scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyDown))
        }
        editor.await { scene.findText("2 of 2") != null }
        editor.onEdt { scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyDown, isShiftPressed = true)) }
        editor.await { scene.findText("1 of 2") != null }
        editor.onEdt { scene.findDescription("Search options")!!.click() }
        editor.await { scene.findText("Match case") != null }
        editor.onEdt { scene.findText("Match case")!!.click() }
        editor.await { state.searchOptions.matchCase && scene.findText("1 of 1") != null }
    }

    @Test
    fun `navigation reveals only the JSON folds containing a match`() = fixture(600) { editor ->
        editor.await {
            scene.findText("Collapse All")?.let { !it.config.contains(SemanticsProperties.Disabled) } == true
        }
        editor.onEdt { scene.findText("Collapse All")!!.click() }
        editor.await { scene.findText("needle", contains = true) == null }
        editor.onEdt { state.openSearch(EditorSearchOptions("needle")) }
        editor.await {
            scene.findText("1 of 2") != null && scene.findText("\"needle\"", contains = true) != null &&
                scene.findText("\"Needle\"", contains = true) == null
        }
        editor.onEdt { scene.findDescription("Next match")!!.click() }
        editor.await { scene.findText("2 of 2") != null && scene.findText("\"Needle\"", contains = true) != null }
    }

    private fun fixture(width: Int, check: (EditorFixture) -> Unit) {
        val fixture = EditorFixture()
        fixture.onEdt {
            scene = ImageComposeScene(width, 320, Density(1f)) {
                KNetTheme {
                    state = rememberCodeEditorState(sample)
                    KNetCodeEditor(state, configuration = CodeEditorConfiguration(language = CodeLanguage.JSON))
                }
            }
        }
        try {
            repeat(3) { fixture.frame() }
            check(fixture)
        } finally {
            fixture.onEdt { scene.close() }
        }
    }

    private class EditorFixture {
        lateinit var scene: ImageComposeScene
        lateinit var state: CodeEditorState
        private var frameTime = 0L

        fun frame() = onEdt { scene.render(++frameTime * 16_000_000).close() }
        fun headerTop(): Float = onEdt { scene.findText("8 lines")!!.boundsInRoot.top }

        fun await(condition: EditorFixture.() -> Boolean) {
            val deadline = System.nanoTime() + 5_000_000_000L
            do {
                frame()
                if (onEdt(condition)) return
                Thread.sleep(10)
            } while (System.nanoTime() < deadline)
            assertTrue(onEdt(condition), "Expected editor state was not reached")
        }

        fun <T> onEdt(block: EditorFixture.() -> T): T {
            var result: Result<T>? = null
            EventQueue.invokeAndWait { result = runCatching { block() } }
            return checkNotNull(result).getOrThrow()
        }
    }

    private companion object {
        val sample = """
            {
              "first": {
                "needle": 1
              },
              "second": {
                "Needle": 2
              }
            }
        """.trimIndent()

        fun ImageComposeScene.nodes(): Sequence<SemanticsNode> {
            fun visit(node: SemanticsNode): Sequence<SemanticsNode> =
                sequenceOf(node) + node.children.asSequence().flatMap(::visit)
            return semanticsOwners.asSequence().flatMap { visit(it.rootSemanticsNode) }
        }

        fun ImageComposeScene.findText(text: String, contains: Boolean = false) =
            nodes().firstOrNull { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any {
                    if (contains) text in it.text else it.text == text
                } == true
            }

        fun ImageComposeScene.findDescription(description: String) =
            nodes().firstOrNull { description in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

        fun ImageComposeScene.isFindFocused() = nodes().any {
            it.config.contains(SemanticsProperties.EditableText) && it.config.getOrNull(SemanticsProperties.Focused) == true
        }

        fun SemanticsNode.click() {
            assertTrue(config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true)
        }
    }
}
