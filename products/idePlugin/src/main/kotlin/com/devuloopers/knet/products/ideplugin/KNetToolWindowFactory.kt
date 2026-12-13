package com.devuloopers.knet.products.ideplugin

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.ComposePanel
import com.devuloopers.knet.ui.core.foundation.dimensions.KNetDimensions
import com.devuloopers.knet.ui.core.foundation.spacing.KNetSpacing
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.codeeditor.theme.LocalCodeEditorPalette
import com.intellij.ide.ui.LafManagerListener
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.colors.EditorColorsListener
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.content.ContentFactory

/** Hosts the KNet workspace in a project-scoped IDE tool window, including during indexing. */
@JvmDefaultWithoutCompatibility
class KNetToolWindowFactory : ToolWindowFactory, DumbAware {
    /** Creates workspace content and binds its renderer and theme listener to the content lifetime. */
    @OptIn(ExperimentalComposeUiApi::class)
    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val panel = ComposePanel().apply {
            // Docking and temporarily hiding the window can remove the Swing component.
            isDisposeOnRemove = false
        }
        var theme by mutableStateOf(readIdeKNetTheme())
        val showFixture = java.lang.Boolean.getBoolean("knet.ide.fixture")
        val runtime = if (showFixture) null else service<KNetRuntimeService>()
        val lifetime = Disposable { panel.dispose() }
        // Studio reads this separately from the KNet sidebar label and docking actions.
        toolWindow.component.putClientProperty("HideIdLabel", "true")
        val content = ContentFactory.getInstance().createContent(panel, "", false).apply {
            setDisposer(lifetime)
            setPreferredFocusableComponent(panel)
        }
        ApplicationManager.getApplication().messageBus.connect(lifetime).apply {
            subscribe(LafManagerListener.TOPIC, LafManagerListener { theme = readIdeKNetTheme() })
            subscribe(EditorColorsManager.TOPIC, EditorColorsListener { theme = readIdeKNetTheme() })
        }
        toolWindow.contentManager.addContent(content)
        val toolbar = installDockedIdeToolbar(toolWindow, panel, lifetime)
        val pluginVersion = knetPluginDescriptor()?.version?.takeIf(String::isNotBlank)
        val pluginUpdates = service<KNetPluginUpdates>()
        val dimensions = KNetDimensions.copy(workspaceTabGap = KNetSpacing.sm)
        panel.setContent {
            val availableVersion by pluginUpdates.availableVersion.collectAsState()
            KNetTheme(themeMode = theme.mode, colors = theme.colors, typography = theme.typography, dimensions = dimensions) {
                CompositionLocalProvider(LocalCodeEditorPalette provides theme.editor) {
                    DockedKNetWorkspace(
                        showFixture = showFixture,
                        pluginVersion = pluginVersion,
                        runtime = runtime,
                        tools = project.service<KNetToolsService>().session,
                        importPicker = IdeCaptureImportFilePicker(project),
                        updatesContent = { compact -> PluginUpdatesSettings(project, pluginVersion, availableVersion, compact) },
                        updateIndicatorDescription = availableVersion?.let { "Update available" },
                        headerActions = { toolbar?.Content() },
                    )
                }
            }
        }
    }
}
