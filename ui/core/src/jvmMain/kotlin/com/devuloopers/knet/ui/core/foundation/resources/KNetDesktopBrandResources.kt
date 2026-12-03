package com.devuloopers.knet.ui.core.foundation.resources

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.res.loadSvgPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import java.net.URI
import knet.ui.core.generated.resources.Res

/**
 * Draws the shared KNet SVG with the Compose renderer supplied by the JVM host.
 * @param description Accessible name for the graphic.
 * @param modifier Layout and clipping for the logo.
 */
@Composable
@Suppress("DEPRECATION") // Studio 261's Painter lacks the stability field expected by Compose Resources.
fun KNetDesktopLogo(description: String, modifier: Modifier = Modifier) {
    Box(
        modifier.semantics {
            role = Role.Image
            contentDescription = description
        }.drawWithCache {
            val logo = URI(Res.getUri("drawable/knet_logo.svg")).toURL().openStream().use { loadSvgPainter(it, this) }
            // Keep the Painter inside the draw scope to avoid a version-dependent composable call.
            onDrawBehind { with(logo) { draw(size) } }
        }
    )
}
