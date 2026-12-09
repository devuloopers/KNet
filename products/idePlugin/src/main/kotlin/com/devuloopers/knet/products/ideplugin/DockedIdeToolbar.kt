package com.devuloopers.knet.products.ideplugin

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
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
import java.awt.Color
import java.awt.GridBagLayout
import javax.swing.JLayeredPane
import javax.swing.JPanel
import kotlin.math.roundToInt

/** Displays the IDE's tool-window action group alongside KNet's device tabs. */
internal class DockedIdeToolbar(
    toolWindow: ToolWindow,
    toolbar: ActionToolbar,
    panel: ComposePanel,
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
        // Realizing the Swing toolbar triggers an immediate action update.
        panel.add(host, JLayeredPane.PALETTE_LAYER as Any)
        Disposer.register(lifetime) { panel.remove(host) }
    }

    /** Reserves the toolbar's native width and positions it in the same row as the device tabs. */
    @Composable
    fun Content() {
        val pixelScale = LocalDensity.current.density
        val background = KNetTheme.colors.background.toArgb()
        SideEffect { host.background = Color(background, true) }
        Spacer(Modifier.width(preferredWidth.dp).height(KNetTheme.dimensions.workspaceTabHeight)
            .onGloballyPositioned { slot ->
                val bounds = slot.boundsInRoot()
                val left = (bounds.left / pixelScale).roundToInt()
                val top = (bounds.top / pixelScale).roundToInt()
                val right = (bounds.right / pixelScale).roundToInt()
                val bottom = (bounds.bottom / pixelScale).roundToInt()
                host.setBounds(left, top, right - left, bottom - top)
            })
    }
}

/** Hides the native header once its action group has a host, with the native row as a fallback. */
internal fun installDockedIdeToolbar(toolWindow: ToolWindow, panel: ComposePanel, lifetime: Disposable): DockedIdeToolbar? {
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
        val replacement = DockedIdeToolbar(window, toolbar, panel, lifetime)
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
