package com.devuloopers.knet.ui.desktop.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.devuloopers.knet.application.contract.tools.ToolsStorageStatus
import com.devuloopers.knet.application.contract.tools.ToolsView
import com.devuloopers.knet.application.usecase.tools.ToolsWorkspaceSession
import com.devuloopers.knet.ui.core.components.workspace.KNetWorkspaceEntryCard
import com.devuloopers.knet.ui.core.components.workspace.KNetWorkspaceEntryGrid
import com.devuloopers.knet.ui.core.components.workspace.WorkspaceEntry
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme

/** Renders the remembered Tools destination from the profile-owned [session]. */
@Composable
fun ToolsWorkspaceScreen(session: ToolsWorkspaceSession, modifier: Modifier = Modifier) {
    val snapshot by session.state.collectAsState()
    val state = snapshot
    when {
        state == null -> Box(modifier.fillMaxSize()) { ComparisonMessage("Restoring Tools…") }
        state.preferences.view == ToolsView.TextDiff -> TextDiffScreen(session, state, modifier)
        else -> ToolsCatalog(state.status, onOpenTextDiff = { session.selectView(ToolsView.TextDiff) }, modifier)
    }
}

@Composable
private fun ToolsCatalog(status: ToolsStorageStatus, onOpenTextDiff: () -> Unit, modifier: Modifier) {
    val spacing = KNetTheme.spacing
    val colors = KNetTheme.colors
    Column(modifier.fillMaxSize().background(colors.background)) {
        KNetWorkspaceEntryGrid(Modifier.weight(1f)) {
            KNetWorkspaceEntryCard(
                WorkspaceEntry(
                    title = "Text Diff",
                    description = "Compare text or inspect changes\nbetween two JWTs.",
                    icon = Icons.Default.Compare,
                    action = "Open Text Diff",
                ),
                onOpen = onOpenTextDiff,
            )
        }
        if (status.isProblem) {
            Text(status.label(hasDraft = false), Modifier.padding(horizontal = spacing.xxxl, vertical = spacing.sm),
                color = colors.semantic.warning, style = KNetTheme.typography.caption, maxLines = 1,
                softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

internal val ToolsStorageStatus.isProblem: Boolean
    get() = this != ToolsStorageStatus.Saved && this != ToolsStorageStatus.Saving

internal fun ToolsStorageStatus.label(hasDraft: Boolean): String = when (this) {
    ToolsStorageStatus.Saved -> if (hasDraft) "Draft saved locally" else "Processed locally"
    ToolsStorageStatus.Saving -> "Saving locally…"
    ToolsStorageStatus.DraftUnavailable -> "Protected draft unavailable"
    ToolsStorageStatus.DraftTooLarge -> "Draft exceeds the local save limit"
    ToolsStorageStatus.SaveFailed -> "Tools changes could not be saved"
}
