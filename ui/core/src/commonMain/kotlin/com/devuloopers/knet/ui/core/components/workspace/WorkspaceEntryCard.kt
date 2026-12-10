package com.devuloopers.knet.ui.core.components.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.devuloopers.knet.ui.core.components.surface.KNetSurface
import com.devuloopers.knet.ui.core.foundation.pointer.handCursor
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme

/** Labels and icons for a single destination in a card-based workspace. */
data class WorkspaceEntry(
    /** Primary card label. */ val title: String,
    /** Short description. Explicit newlines provide stable visual lines. */ val description: String,
    /** Leading icon in the accent tile. */ val icon: ImageVector,
    /** Visible label for the card's open action. */ val action: String,
    /** Optional icon for the open action. */ val actionIcon: ImageVector? = null,
)

/** Scrollable, wrapping layout shared by Connect Device and the Tools catalog. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KNetWorkspaceEntryGrid(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val spacing = KNetTheme.spacing
    FlowRow(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(spacing.xxxl),
        horizontalArrangement = Arrangement.spacedBy(spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) { content() }
}

/**
 * Square entry card with one accessible click target across its entire surface.
 *
 * @param entry Display content for the destination.
 * @param onOpen Navigates to the destination.
 * @param modifier Layout applied to the card.
 * @param status Optional status displayed above the open action.
 */
@Composable
fun KNetWorkspaceEntryCard(
    entry: WorkspaceEntry,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    status: (@Composable () -> Unit)? = null,
) {
    val colors = KNetTheme.colors
    val dimensions = KNetTheme.dimensions
    val spacing = KNetTheme.spacing
    val typography = KNetTheme.typography
    val shape = KNetTheme.shapes.large
    KNetSurface(
        modifier.size(dimensions.workspaceEntryCardSize).clip(shape).clickable(role = Role.Button, onClick = onOpen).handCursor(),
        color = colors.surfaceVariant,
        border = BorderStroke(dimensions.borderWidth, colors.border),
        shape = shape,
    ) {
        Column(Modifier.padding(spacing.xxl), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(dimensions.workspaceEntryIconTileSize), contentAlignment = Alignment.Center) {
                KNetSurface(Modifier.matchParentSize(), color = colors.semantic.infoContainer, shape = shape) {}
                Icon(entry.icon, null, Modifier.size(dimensions.workspaceEntryIconSize), tint = colors.accent)
            }
            Spacer(Modifier.height(spacing.xl))
            Text(entry.title, style = typography.titleMedium.copy(color = colors.textPrimary, fontWeight = FontWeight.Bold),
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(spacing.sm))
            for (line in entry.description.lines()) {
                Text(line, style = typography.bodySmall.copy(color = colors.textSecondary),
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            if (status != null) {
                Spacer(Modifier.height(dimensions.workspaceEntryActionGap))
                status()
            }
            Spacer(Modifier.height(dimensions.workspaceEntryActionGap))
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                entry.actionIcon?.let { Icon(it, null, Modifier.size(dimensions.iconSizeMedium), tint = colors.textSecondary) }
                Text(entry.action, style = typography.labelMedium.copy(color = colors.textSecondary),
                    maxLines = 1, softWrap = false)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(dimensions.iconSizeMedium),
                    tint = colors.textSecondary)
            }
        }
    }
}
