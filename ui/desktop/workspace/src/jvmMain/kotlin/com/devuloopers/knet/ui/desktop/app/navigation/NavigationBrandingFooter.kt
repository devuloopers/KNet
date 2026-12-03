package com.devuloopers.knet.ui.desktop.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devuloopers.knet.domain.config.AppMetadata
import com.devuloopers.knet.ui.core.components.tooltip.KNetTooltipHost
import com.devuloopers.knet.ui.core.foundation.border.KNetBorderEdges
import com.devuloopers.knet.ui.core.foundation.border.knetBorder
import com.devuloopers.knet.ui.core.foundation.resources.KNetDesktopLogo
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme

/**
 * Displays the KNet logo and version in a footer aligned with the Traffic statistics bar.
 *
 * @param presentation The rail's animated label opacity and offset.
 * @param modifier Layout modifier applied to the fixed-height footer.
 * @param iconRailWidth Width used to center the logo over the navigation icons.
 * @param version The host product's version, or null when unavailable.
 * @param showVersionTooltip Whether hovering over the logo reveals the version.
 */
@Composable
fun NavigationBrandingFooter(
    presentation: NavigationPresentation,
    modifier: Modifier = Modifier,
    iconRailWidth: Dp = KNetTheme.spacing.giant,
    version: String? = AppMetadata.APP_VERSION,
    showVersionTooltip: Boolean = false,
) {
    val colors = KNetTheme.colors
    val typography = KNetTheme.typography
    val iconSlot = 42.dp
    val versionLabel = version?.let(AppMetadata::versionLabel)
    val tooltip = versionLabel?.takeIf { showVersionTooltip }?.let { "${AppMetadata.APP_NAME} $it" }

    Row(
        modifier = modifier.fillMaxWidth()
            .height(KNetTheme.dimensions.statisticsBarHeight)
            .knetBorder(KNetBorderEdges.TOP)
            .padding(start = ((iconRailWidth - iconSlot) / 2).coerceAtLeast(0.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(iconSlot), contentAlignment = Alignment.Center) {
            KNetTooltipHost(description = tooltip) {
                KNetDesktopLogo(
                    description = tooltip ?: AppMetadata.APP_NAME,
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)),
                )
            }
        }
        if (presentation.labelAlpha > 0.01f) {
            Column(
                Modifier.padding(start = 6.dp, end = KNetTheme.spacing.sm)
                    .offset(x = presentation.labelOffset).alpha(presentation.labelAlpha)
            ) {
                Text(
                    text = AppMetadata.APP_NAME,
                    style = typography.caption.copy(color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                if (versionLabel != null) {
                    Text(
                        text = versionLabel,
                        style = typography.caption.copy(color = colors.textSecondary, fontSize = 9.sp),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
