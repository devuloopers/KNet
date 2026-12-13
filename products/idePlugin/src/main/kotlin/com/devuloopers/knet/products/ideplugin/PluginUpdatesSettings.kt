package com.devuloopers.knet.products.ideplugin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.settings.components.SettingsItem
import com.intellij.ide.BrowserUtil
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.ConfigurableWithId
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project

private const val PLUGINS_SETTINGS_ID = "preferences.pluginManager"
private const val KNET_MARKETPLACE_URL = "https://plugins.jetbrains.com/plugin/37039-knet"

/**
 * Shows update destinations using the host IDE's theme and the plugin's installed version.
 *
 * @param project IDE project whose Plugins settings can be opened.
 * @param installedVersion Version reported by the installed KNet plugin descriptor.
 * @param availableVersion Compatible update version reported by the host IDE, when available.
 * @param compact Whether the settings controls use the compact layout.
 */
@Composable
internal fun PluginUpdatesSettings(project: Project, installedVersion: String?, availableVersion: String?, compact: Boolean) {
    val colors = KNetTheme.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            text = "Updates",
            style = KNetTheme.typography.titleLarge.copy(color = colors.textPrimary),
            maxLines = 1,
            softWrap = false,
        )

        SettingsItem(
            title = "KNet plugin",
            description = when {
                availableVersion != null && installedVersion != null -> "Version $availableVersion is available. Installed version $installedVersion."
                availableVersion != null -> "Version $availableVersion is available."
                installedVersion != null -> "Version $installedVersion. Your IDE manages updates."
                else -> "Your IDE manages updates."
            },
            compact = compact,
            emphasized = availableVersion != null,
        ) {
            KNetButton(onClick = { openPluginsSettings(project) }) {
                Text("Open Plugin Settings", maxLines = 1, softWrap = false)
            }
        }

        SettingsItem(
            title = "JetBrains Marketplace",
            description = "View release notes and version history.",
            compact = compact,
        ) {
            KNetButton(onClick = { BrowserUtil.browse(KNET_MARKETPLACE_URL) }, variant = ButtonVariant.Secondary) {
                Text("View on Marketplace", maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Opens the host's Plugins settings for the given live [project]. */
internal fun openPluginsSettings(project: Project) {
    ApplicationManager.getApplication().invokeLater {
        if (!project.isDisposed) {
            ShowSettingsUtil.getInstance().showSettingsDialog(
                project,
                { configurable -> (configurable as? ConfigurableWithId)?.id == PLUGINS_SETTINGS_ID },
                null,
            )
        }
    }
}
