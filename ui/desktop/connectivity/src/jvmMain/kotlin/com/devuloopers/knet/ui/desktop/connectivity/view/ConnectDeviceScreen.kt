package com.devuloopers.knet.ui.desktop.connectivity.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ExperimentalComposeApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import com.devuloopers.knet.ui.core.components.workspace.KNetWorkspaceEntryGrid
import com.devuloopers.knet.ui.core.foundation.clipboard.setPlainText
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.connectivity.components.WifiProxySetupCard
import com.devuloopers.knet.ui.desktop.connectivity.components.WifiProxySetupDrawer
import com.devuloopers.knet.ui.desktop.connectivity.components.CompanionConnectionCard
import com.devuloopers.knet.ui.desktop.connectivity.components.CompanionConnectionDrawer
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceIntent
import com.devuloopers.knet.ui.desktop.connectivity.model.ConnectDeviceUiState
import com.devuloopers.knet.ui.desktop.connectivity.viewmodel.ConnectDeviceViewModel
import kotlinx.coroutines.launch

/** Renders the connectivity-method grid and its mutually exclusive feature drawers. */
@Composable
fun ConnectDeviceScreen(
    viewModel: ConnectDeviceViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    ConnectDeviceScreenContent(
        state = state,
        onIntent = viewModel::processIntent,
        modifier = modifier,
    )
}

/**
 * Renders the shared setup cards and right-side drawers under the current host theme.
 *
 * @param state Proxy, Wi-Fi, and invitation presentation supplied by the host.
 * @param onIntent Receives the setup actions dispatched by either card or drawer.
 * @param modifier Bounds the workspace in a desktop window or a docked tool window.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalComposeApi::class, ExperimentalLayoutApi::class)
@Composable
fun ConnectDeviceScreenContent(
    state: ConnectDeviceUiState,
    onIntent: (ConnectDeviceIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KNetTheme.colors
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val session = state.activeSharing?.session
    LaunchedEffect(state.activeDrawer, session, state.companionListenersReady) {
        if (state.activeDrawer != null && session != null) onIntent(ConnectDeviceIntent.InspectLanFirewall)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        KNetWorkspaceEntryGrid(Modifier.align(Alignment.TopStart)) {
            WifiProxySetupCard(
                state = state,
                onClick = { onIntent(ConnectDeviceIntent.OpenWifiSetup) },
            )
            CompanionConnectionCard(
                state = state,
                onClick = { onIntent(ConnectDeviceIntent.OpenCompanionConnection) },
            )
        }
        WifiProxySetupDrawer(
            state = state,
            onIntent = onIntent,
            onCopy = { value -> coroutineScope.launch { clipboard.setPlainText(value) } },
            modifier = Modifier.fillMaxSize(),
        )
        CompanionConnectionDrawer(
            state = state,
            onIntent = onIntent,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
