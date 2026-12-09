package com.devuloopers.knet.ui.core.components.dialog

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.use
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import java.awt.EventQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class ConfirmDialogTest {
    @Test
    fun `long device confirmation message stays above both actions`() = EventQueue.invokeAndWait {
        val message = "Remove the saved traffic for a long device name that wraps onto several lines. Its pairing will remain saved."
        for (action in listOf("Clear and close", "Clear traffic")) {
            var confirmed = false
            ImageComposeScene(380, 260, content = {
                KNetTheme {
                    ConfirmDialog(
                        title = "Clear device traffic?",
                        message = message,
                        onConfirm = { confirmed = true },
                        onDismissRequest = {},
                        confirmText = action,
                        confirmVariant = ButtonVariant.Danger,
                    )
                }
            }).use { scene ->
                repeat(3) { scene.render(it * 1_000_000_000L).close() }
                val nodes = scene.semanticsOwners.flatMap { it.rootSemanticsNode.descendants() }
                fun node(text: String) = nodes.single {
                    it.config.getOrNull(SemanticsProperties.Text)?.singleOrNull()?.text == text
                }
                val body = node(message).boundsInWindow
                val cancel = node("Cancel").boundsInWindow
                val confirm = node(action)
                assertTrue(body.height > 20f)
                assertTrue(body.bottom < cancel.top)
                assertEquals(cancel.top, confirm.boundsInWindow.top)
                confirm.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke()
                assertTrue(confirmed)
            }
        }
    }

    private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }
}
