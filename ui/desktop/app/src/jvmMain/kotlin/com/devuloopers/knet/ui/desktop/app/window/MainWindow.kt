package com.devuloopers.knet.ui.desktop.app.window

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.foundation.theme.KNetApplicationTheme
import com.devuloopers.knet.ui.desktop.app.workspace.KNetApplicationWorkspace
import com.devuloopers.knet.ui.desktop.app.workspace.WorkspaceUpdates

/**
 * Hosts the shared KNet workspace inside the standalone desktop window.
 *
 * @param appState Owns the window and navigation state.
 * @param modifier Layout modifier.
 * @param onTitleBarInteractiveBoundsChanged Receives the interactive bounds used by the native title bar.
 * @param titleBarInsetStart Space for native controls before the device tabs.
 * @param titleBarInsetEnd Space for native controls after the device tabs.
 * @param titleBarWrapper Places the device tabs in the desktop title bar.
 * @param updates Optional update notice and Settings content supplied by the desktop host.
 */
@Composable
fun MainWindow(
    appState: MainWindowState = rememberMainWindowState(),
    modifier: Modifier = Modifier,
    onTitleBarInteractiveBoundsChanged: (List<Rect>) -> Unit = {},
    titleBarInsetStart: Dp = 0.dp,
    titleBarInsetEnd: Dp = 0.dp,
    titleBarWrapper: @Composable (@Composable () -> Unit) -> Unit = { content -> content() },
    updates: WorkspaceUpdates? = null,
) {
    KNetApplicationTheme {
        KNetApplicationWorkspace(
            navigationController = appState.navigationController,
            modifier = modifier,
            onTitleBarInteractiveBoundsChanged = onTitleBarInteractiveBoundsChanged,
            titleBarInsetStart = titleBarInsetStart,
            titleBarInsetEnd = titleBarInsetEnd,
            titleBarWrapper = titleBarWrapper,
            updates = updates,
        )
    }
}
