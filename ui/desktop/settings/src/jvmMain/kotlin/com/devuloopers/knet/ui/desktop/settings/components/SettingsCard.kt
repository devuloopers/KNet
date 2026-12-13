package com.devuloopers.knet.ui.desktop.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.components.surface.KNetSurface
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme

/**
 * Reusable surface card container for settings items.
 *
 * @param modifier Layout modifier.
 * @param emphasized Whether an actionable state uses the theme's accent border and tint.
 * @param content Settings card content.
 */
@Composable
fun SettingsCard(
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = KNetTheme.colors
    KNetSurface(
        modifier = modifier.fillMaxWidth(),
        color = if (emphasized) colors.accent.copy(alpha = 0.10f).compositeOver(colors.surface) else colors.surface,
        shape = KNetTheme.shapes.medium,
        border = BorderStroke(1.dp, if (emphasized) colors.accent else colors.border),
    ) {
        Box(Modifier.fillMaxWidth().padding(20.dp)) { content() }
    }
}
