package com.devuloopers.knet.products.ideplugin

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionToolbar
import com.intellij.openapi.actionSystem.ActionToolbarListener
import com.intellij.openapi.actionSystem.DataSink
import com.intellij.openapi.actionSystem.PlatformDataKeys
import com.intellij.openapi.actionSystem.UiDataProvider
import com.intellij.openapi.actionSystem.toolbarLayout.ToolbarLayoutStrategy
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ex.ToolWindowEx
import java.awt.GridBagLayout
import javax.swing.JPanel

/** Displays the IDE's tool-window action group alongside KNet's device tabs. */
internal class DockedIdeToolbar(
    toolWindow: ToolWindow,
    toolbar: ActionToolbar,
    lifetime: Disposable,
) {
    private var preferredWidth by mutableIntStateOf(1)
    private val host = object : JPanel(GridBagLayout()), UiDataProvider {
        override fun uiDataSnapshot(sink: DataSink) {
            sink[PlatformDataKeys.TOOL_WINDOW] = toolWindow
        }
    }.apply {
        name = "KNet tool window actions"
        add(toolbar.component)
    }

    init {
        toolbar.targetComponent = host
        toolbar.addListener(object : ActionToolbarListener {
            override fun actionsUpdated() {
                preferredWidth = toolbar.component.preferredSize.width.coerceAtLeast(1)
            }
        }, lifetime)
    }

    /** Uses the real Swing toolbar and reserves its measured width in the Compose row. */
    @Suppress("DEPRECATION") // Studio 261 provides the SwingPanel overload with a background color.
    @Composable
    fun Content() {
        SwingPanel(
            background = KNetTheme.colors.background,
            factory = { host },
            modifier = Modifier.width(preferredWidth.dp).height(KNetTheme.dimensions.workspaceTabHeight),
        )
    }
}

/** Hides the native header once its action group has a host, with the native row as a fallback. */
internal fun installDockedIdeToolbar(toolWindow: ToolWindow, lifetime: Disposable): DockedIdeToolbar? {
    val window = toolWindow as? ToolWindowEx ?: return null
    return try {
        val decorator = window.decorator
        val nativeHeaderVisible = decorator.isHeaderVisible
        val toolbar = ActionManager.getInstance().createActionToolbar(
            ActionPlaces.TOOLWINDOW_TITLE,
            decorator.headerToolbar.actionGroup,
            true,
        ).apply {
            layoutStrategy = ToolbarLayoutStrategy.NOWRAP_STRATEGY
            setReservePlaceAutoPopupIcon(false)
            component.isOpaque = false
        }
        val replacement = DockedIdeToolbar(window, toolbar, lifetime)
        decorator.setHeaderVisible(false)
        Disposer.register(lifetime) {
            if (!window.isDisposed) decorator.setHeaderVisible(nativeHeaderVisible)
        }
        replacement
    } catch (_: LinkageError) {
        // Keep the original header if an IDE build changes its decorator API.
        null
    }
}
