package com.devuloopers.knet.products.desktop.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.components.button.KNetTextButton
import com.devuloopers.knet.ui.core.components.dialog.ConfirmDialog
import com.devuloopers.knet.ui.core.components.switch.KNetSwitch
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.core.foundation.time.KNetDateTime
import com.devuloopers.knet.ui.desktop.settings.components.SettingsItem
import com.devuloopers.knet.ui.desktop.settings.components.SettingsCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Renders the release, automatic preference, and manual check controls in Desktop Settings.
 *
 * @param updates Standalone update actions and installed version.
 * @param state Current update presentation state.
 * @param compact Whether controls use the compact Settings layout.
 * @param scope Application UI scope, keeping checks alive while the user switches workspaces.
 * @param installer Native Windows download and installer handoff state.
 * @param onInstall Quits KNet after the verified installer has been scheduled.
 */
@Composable
internal fun DesktopUpdatesTab(
    updates: DesktopUpdates,
    state: DesktopUpdateState,
    compact: Boolean,
    scope: CoroutineScope,
    installer: DesktopUpdateInstaller,
    boot: DesktopUpdateBoot? = null,
    onInstall: (DesktopVersion) -> Unit,
) {
    val colors = KNetTheme.colors
    val typography = KNetTheme.typography
    val uriHandler = LocalUriHandler.current
    val available = state.availableVersion
    val installState by installer.state.collectAsState()
    var releaseOpenFailed by remember(available) { mutableStateOf(false) }
    var confirmInstall by remember(available) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Updates", style = typography.titleLarge.copy(color = colors.textPrimary), maxLines = 1, softWrap = false)
            Text(
                "Installed version ${updates.installedVersion}",
                style = typography.bodyMedium.copy(color = colors.textSecondary),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (boot != null) {
            SettingsItem(
                title = if (boot.recovered) "Couldn’t start KNet ${boot.version}" else "KNet ${boot.version} installed",
                description = if (boot.recovered) "KNet reopened the previous version." else "The update is complete.",
                compact = compact,
            ) {}
        }
        if (available != null) {
            val downloading = installState as? DesktopInstallState.Downloading
            val installing = installState as? DesktopInstallState.Installing
            val ready = (installState as? DesktopInstallState.Ready)?.version == available
            val starting = installState is DesktopInstallState.Starting
            SettingsItem(
                title = "KNet ${available.label} is available",
                description = when {
                    starting -> "Closing KNet for installation…"
                    downloading?.progress == 1f -> "Verifying the installer…"
                    downloading != null -> "Downloading update · ${(downloading.progress * 100).toInt()}%"
                    installing != null -> installing.progress?.let { "Installing update · ${(it * 100).toInt()}%" }
                        ?: "Preparing the new version…"
                    ready && installer.installsWhileRunning -> "Ready to restart."
                    ready -> "Download verified. Ready to install."
                    installer.canInstall -> "Download the Windows update while you keep working."
                    else -> "Choose a package for your installation from the release page."
                },
                compact = compact,
                emphasized = true,
            ) {
                Column(horizontalAlignment = if (compact) Alignment.Start else Alignment.End) {
                    if (installer.canInstall) {
                        KNetButton(
                            onClick = {
                                if (ready) confirmInstall = true
                                else scope.launch { installer.download(available) }
                            },
                            enabled = downloading == null && installing == null && !starting,
                        ) {
                            val action = when {
                                ready && installer.installsWhileRunning -> "Restart now"
                                ready || starting -> "Install and restart"
                                installer.installsWhileRunning -> "Update and restart"
                                else -> "Download update"
                            }
                            Text(action, maxLines = 1, softWrap = false)
                        }
                        if (downloading != null) {
                            KNetTextButton(onClick = installer::cancelDownload) {
                                Text("Cancel download", maxLines = 1, softWrap = false)
                            }
                        }
                    } else {
                        KNetButton(onClick = {
                            releaseOpenFailed = runCatching {
                                uriHandler.openUri(GitHubDesktopReleases.releasePage(available).toString())
                            }.isFailure
                        }) {
                            Text("View release & download", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
            val progress = if (downloading != null && downloading.progress < 1f) downloading.progress else installing?.progress
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.accent,
                    trackColor = colors.surfaceVariant,
                )
            } else if (downloading != null || installing != null) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.accent,
                    trackColor = colors.surfaceVariant,
                )
            }
            if (confirmInstall && ready) {
                ConfirmDialog(
                    title = "Install KNet ${available.label}?",
                    message = if (installer.installsWhileRunning) {
                        "KNet will save its state, stop active capture, and reopen with the new version."
                    } else "KNet will close and stop active capture while Windows Installer applies the update.",
                    confirmText = if (installer.installsWhileRunning) "Restart now" else "Install and restart",
                    onConfirm = { confirmInstall = false; onInstall(available) },
                    onDismissRequest = { confirmInstall = false },
                )
            }
            state.releaseNotes?.let { notes ->
                SettingsCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Release notes", style = typography.titleSmall.copy(color = colors.textPrimary))
                        Text(notes.replace("**", ""), style = typography.bodyMedium.copy(color = colors.textSecondary))
                    }
                }
            }
        } else if (boot == null && (state.lastChecked != null || state.checking)) {
            SettingsItem(
                title = if (state.checking) "Checking for updates…" else "You’re up to date",
                description = "KNet checks published Desktop releases on GitHub.",
                compact = compact,
            ) { }
        }

        SettingsItem(
            title = "Check for updates automatically",
            description = "Check at startup, up to once a day.",
            compact = compact,
        ) {
            KNetSwitch(checked = state.automaticChecks, onCheckedChange = { enabled ->
                scope.launch { updates.setAutomaticChecks(enabled) }
            })
        }

        SettingsItem(
            title = "Last checked",
            description = state.lastChecked?.toEpochMilliseconds()?.let(::lastCheckedLabel) ?: "No successful check yet",
            compact = compact,
        ) {
            KNetButton(onClick = { scope.launch { updates.checkNow() } }, variant = ButtonVariant.Secondary, loading = state.checking) {
                Text("Check for updates", maxLines = 1, softWrap = false)
            }
        }

        val message = (installState as? DesktopInstallState.Failed)?.message ?: state.failure?.message
            ?: if (releaseOpenFailed) "Couldn’t open the release page." else null
        if (message != null) {
            Text(message, style = typography.bodySmall.copy(color = colors.semantic.warning), maxLines = 1,
                softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun lastCheckedLabel(epochMillis: Long): String {
    val date = if (KNetDateTime.dateKey(epochMillis) == KNetDateTime.currentDateKey()) "Today" else KNetDateTime.humanDate(epochMillis)
    return "$date, ${KNetDateTime.time(epochMillis)}"
}
