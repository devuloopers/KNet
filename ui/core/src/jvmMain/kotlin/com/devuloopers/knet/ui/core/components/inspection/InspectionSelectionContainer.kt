package com.devuloopers.knet.ui.core.components.inspection

import androidx.compose.foundation.ContextMenuRepresentation
import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalContextMenuRepresentation
import androidx.compose.foundation.text.LocalTextContextMenu
import androidx.compose.foundation.text.TextContextMenu
import androidx.compose.foundation.text.TextContextMenuArea
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.round
import com.devuloopers.knet.ui.core.components.menu.ContextMenuItem
import com.devuloopers.knet.ui.core.components.menu.ContextMenuPositionProvider
import com.devuloopers.knet.ui.core.components.menu.KNetMenuPopup
import com.devuloopers.knet.ui.core.foundation.clipboard.setPlainText
import kotlinx.coroutines.launch
import androidx.compose.foundation.ContextMenuItem as ComposeMenuItem

/**
 * Lets users select and copy read-only inspection [content] using KNet's context menu.
 * An open menu holds its containing hover preview while the pointer crosses popup boundaries.
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun InspectionSelectionContainer(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTextContextMenu provides InspectionSelectionMenu) {
        SelectionContainer(content = content)
    }
}

@OptIn(ExperimentalFoundationApi::class)
private object InspectionSelectionMenu : TextContextMenu {
    @Composable
    override fun Area(textManager: TextContextMenu.TextManager, state: ContextMenuState, content: @Composable () -> Unit) {
        val representation = remember(textManager) { InspectionSelectionMenuRepresentation(textManager) }
        CompositionLocalProvider(LocalContextMenuRepresentation provides representation) {
            TextContextMenuArea(textManager, items = { emptyList() }, state, content)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private class InspectionSelectionMenuRepresentation(
    private val textManager: TextContextMenu.TextManager,
) : ContextMenuRepresentation {
    @Composable
    override fun Representation(state: ContextMenuState, items: () -> List<ComposeMenuItem>) {
        val clipboard = LocalClipboard.current
        val scope = rememberCoroutineScope()
        val open = state.status as? ContextMenuState.Status.Open ?: return
        // Desktop and the IDE expose the selected text through the same API, even when their Copy action types differ.
        val selectedText = remember(state, open) { textManager.selectedText.text }
        val copy = ContextMenuItem(label = "Copy", shortcut = "Ctrl/Cmd+C", enabled = selectedText.isNotEmpty()) {
            scope.launch { clipboard.setPlainText(selectedText) }
        }
        val hover = LocalPreviewHover.current
        val preview = hover?.visible
        val dismiss = remember(state) { { state.status = ContextMenuState.Status.Closed } }
        if (preview != null) {
            DisposableEffect(hover, preview, dismiss) {
                hover.menu(preview, dismiss)
                onDispose { hover.menu(preview, null) }
            }
        }
        KNetMenuPopup(listOf(copy), remember(open) { ContextMenuPositionProvider(open.rect.topLeft.round()) }, onDismiss = dismiss)
    }
}
