package com.devuloopers.knet.ui.desktop.settings.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.components.dialog.AlertDialog
import com.devuloopers.knet.ui.core.components.dialog.ConfirmDialog
import com.devuloopers.knet.ui.core.components.scrollbar.KNetVerticalScrollbar
import com.devuloopers.knet.ui.core.components.tabs.KNetTab
import com.devuloopers.knet.ui.core.components.tabs.KNetTabRow
import com.devuloopers.knet.ui.core.foundation.responsive.ResponsiveLayout
import com.devuloopers.knet.ui.core.foundation.responsive.WindowSizeClass
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.settings.components.ScriptingTab
import com.devuloopers.knet.ui.desktop.settings.components.NetworkProxyTab
import com.devuloopers.knet.ui.desktop.settings.components.SettingsFooterBar
import com.devuloopers.knet.ui.desktop.settings.components.SettingsSidebar
import com.devuloopers.knet.ui.desktop.settings.components.TrafficStorageTab
import com.devuloopers.knet.ui.desktop.settings.model.SettingsIntent
import com.devuloopers.knet.ui.desktop.settings.model.SettingsNoticeTone
import com.devuloopers.knet.ui.desktop.settings.model.SettingsState
import com.devuloopers.knet.ui.desktop.settings.model.SettingsTab
import com.devuloopers.knet.ui.desktop.settings.viewmodel.SettingsViewModel

/**
 * Connects the Settings ViewModel state and intent boundary to the desktop screen.
 *
 * @param viewModel Settings state and user intents.
 * @param modifier Modifier applied to the screen.
 * @param updatesContent Optional host-owned Updates content, receiving the compact layout state.
 * @param updatesIndicatorDescription Accessible description of the pending update shown on the Updates tab.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    updatesContent: (@Composable (compact: Boolean) -> Unit)? = null,
    updatesIndicatorDescription: String? = null,
) {
    val state by viewModel.uiState.collectAsState()
    SettingsScreenContent(
        state = state,
        onIntent = viewModel::processIntent,
        modifier = modifier,
        updatesContent = updatesContent,
        updatesIndicatorDescription = updatesIndicatorDescription,
    )
}

/** Pure Settings renderer used by the product screen and presentation tests. */
@Composable
internal fun SettingsScreenContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
    updatesContent: (@Composable (compact: Boolean) -> Unit)? = null,
    updatesIndicatorDescription: String? = null,
) {
    val colors = KNetTheme.colors
    val tabs = if (updatesContent == null) SettingsTab.entries - SettingsTab.UPDATES else SettingsTab.entries
    val activeTab = state.activeTab.takeIf(tabs::contains) ?: SettingsTab.NETWORK_PROXY

    ResponsiveLayout(modifier.fillMaxSize()) { windowInfo ->
        val compact = windowInfo.widthSizeClass == WindowSizeClass.Compact
        Column(Modifier.fillMaxSize().background(colors.background)) {
            if (compact) {
                KNetTabRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    tabs.forEach { tab ->
                        KNetTab(
                            title = tab.displayName,
                            selected = activeTab == tab,
                            onClick = { onIntent(SettingsIntent.SelectTab(tab)) },
                            indicatorDescription = updatesIndicatorDescription.takeIf { tab == SettingsTab.UPDATES },
                        )
                    }
                }
            }

            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (!compact) {
                    SettingsSidebar(
                        activeTab = activeTab,
                        tabs = tabs,
                        onTabSelected = { onIntent(SettingsIntent.SelectTab(it)) },
                        updatesIndicatorDescription = updatesIndicatorDescription,
                    )
                }

                key(activeTab) {
                    val scrollState = rememberScrollState()
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(
                                    horizontal = if (compact) 16.dp else 28.dp,
                                    vertical = 24.dp,
                                ),
                        ) {
                            when (activeTab) {
                                SettingsTab.NETWORK_PROXY -> NetworkProxyTab(
                                    state = state,
                                    onIntent = onIntent,
                                    compact = compact,
                                )
                                SettingsTab.TRAFFIC_STORAGE -> TrafficStorageTab(
                                    state = state,
                                    onIntent = onIntent,
                                    compact = compact,
                                )
                                SettingsTab.SCRIPTING -> ScriptingTab(
                                    state = state,
                                    onIntent = onIntent,
                                    compact = compact,
                                )
                                SettingsTab.UPDATES -> updatesContent?.invoke(compact)
                            }
                        }
                        KNetVerticalScrollbar(
                            scrollState = scrollState,
                            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        )
                    }
                }
            }

            if (activeTab != SettingsTab.UPDATES) {
                SettingsFooterBar(state = state, onIntent = onIntent)
            }
        }
    }

    if (state.isResetConfirmationVisible) {
        ConfirmDialog(
            title = "Reset application settings?",
            message = "This restores the proxy port, startup policy, scripting default, and request timeouts. An active proxy may restart on the default port.",
            confirmText = "Reset Defaults",
            onConfirm = { onIntent(SettingsIntent.ConfirmResetDefaults) },
            onDismissRequest = { onIntent(SettingsIntent.CancelResetDefaults) },
        )
    }

    state.notice?.details?.let { details ->
        AlertDialog(
            title = when (state.notice.tone) {
                SettingsNoticeTone.ERROR -> "Settings Error"
                SettingsNoticeTone.WARNING -> "Action Required"
                SettingsNoticeTone.INFO -> "Settings Information"
                SettingsNoticeTone.SUCCESS -> "Settings Updated"
            },
            message = details,
            onDismissRequest = { onIntent(SettingsIntent.DismissNotice) },
        )
    }
}
