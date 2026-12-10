package com.devuloopers.knet.ui.core.components.scrollbar

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds

/**
 * Keeps single-line content readable in a bounded column by scrolling to any clipped portion.
 *
 * @param modifier Bounded layout for the content and its scrollbar.
 * @param content Content measured at its natural width.
 */
@Composable
fun KNetHorizontalOverflow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    Column(modifier.clipToBounds()) {
        Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) { content() }
        KNetHorizontalScrollbar(scroll)
    }
}
