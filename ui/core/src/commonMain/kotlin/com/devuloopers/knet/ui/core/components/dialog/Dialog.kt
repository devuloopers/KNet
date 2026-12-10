package com.devuloopers.knet.ui.core.components.dialog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.components.surface.KNetSurface
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme

/** Surface layouts for a dialog with standard padding or full-width sections. */
enum class KNetDialogLayout {
    Standard,
    CompactPanel,
    Panel,
}

/**
 * Responsive KNet dialog shell.
 *
 * @param onDismissRequest Invoked for outside-click, Escape, and explicit dismissal.
 * @param modifier Modifier applied inside the responsive dialog width bound.
 * @param title Optional dialog heading.
 * @param layout Panel layouts provide a bounded surface for dialogs that supply their own header and footer.
 * @param content Dialog body.
 */
@Composable
fun KNetDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    layout: KNetDialogLayout = KNetDialogLayout.Standard,
    content: @Composable () -> Unit
) {
    val themeColors = KNetTheme.colors
    val typography = KNetTheme.typography
    val shapes = KNetTheme.shapes
    val isPanel = layout != KNetDialogLayout.Standard

    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = !isPanel)) {
        Box(if (isPanel) Modifier.fillMaxWidth(0.9f) else Modifier, contentAlignment = Alignment.Center) {
            val dimensions = KNetTheme.dimensions
            val surfaceWidth = when (layout) {
                KNetDialogLayout.Standard -> Modifier.fillMaxWidth(0.9f).widthIn(max = dimensions.dialogWidthMedium)
                KNetDialogLayout.CompactPanel -> Modifier.widthIn(max = dimensions.dialogWidthCompact).fillMaxWidth()
                KNetDialogLayout.Panel -> Modifier.widthIn(max = dimensions.dialogWidthLarge).fillMaxWidth()
            }
            KNetSurface(
                modifier = surfaceWidth.then(modifier),
                color = themeColors.surface,
                border = BorderStroke(1.dp, themeColors.border),
                shape = shapes.medium
            ) {
                Column(modifier = if (isPanel) Modifier else Modifier.padding(KNetTheme.spacing.lg)) {
                    if (title != null) {
                        Text(
                            text = title,
                            style = typography.titleMedium.copy(color = themeColors.textPrimary),
                            modifier = Modifier.padding(bottom = KNetTheme.spacing.md)
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        content()
                    }
                }
            }
        }
    }
}

/**
 * Confirmation dialog with explicit confirm and dismiss actions.
 *
 * [onConfirm] owns the post-confirm state transition, including dismissal when appropriate.
 * @param confirmVariant Style of the confirm action, including [ButtonVariant.Danger] for destructive actions.
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    confirmText: String = "Confirm",
    dismissText: String = "Cancel",
    confirmVariant: ButtonVariant = ButtonVariant.Primary,
) {
    val themeColors = KNetTheme.colors
    val typography = KNetTheme.typography

    KNetDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        title = title
    ) {
        Column {
            Text(
                text = message,
                style = typography.bodyMedium.copy(color = themeColors.textSecondary),
                modifier = Modifier.padding(bottom = KNetTheme.spacing.lg)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KNetButton(
                    onClick = onDismissRequest,
                    variant = ButtonVariant.Secondary,
                    modifier = Modifier.weight(1f).padding(end = 4.dp)
                ) {
                    Text(dismissText)
                }
                KNetButton(
                    onClick = onConfirm,
                    variant = confirmVariant,
                    modifier = Modifier.weight(1f).padding(start = 4.dp)
                ) {
                    Text(confirmText)
                }
            }
        }
    }
}

/** Single-action informational dialog. */
@Composable
fun AlertDialog(
    title: String,
    message: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    KNetDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        title = title
    ) {
        val themeColors = KNetTheme.colors
        val typography = KNetTheme.typography
        Column {
            Text(
                text = message,
                style = typography.bodyMedium.copy(color = themeColors.textSecondary),
                modifier = Modifier.padding(bottom = KNetTheme.spacing.lg)
            )
            KNetButton(
                onClick = onDismissRequest,
                variant = ButtonVariant.Primary,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("OK")
            }
        }
    }
}

/** Dialog shell without a predefined title or action layout. */
@Composable
fun CustomDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    KNetDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        content = content
    )
}
