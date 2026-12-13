package com.devuloopers.knet.ui.core.foundation.responsive

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.devuloopers.knet.ui.core.foundation.dimensions.Dimensions
import com.devuloopers.knet.ui.core.foundation.dimensions.KNetDimensions

/**
 * Resolves the native floating window's width floor for a single monitor.
 *
 * @param workAreaWidth Usable monitor width in logical dp.
 * @param dimensions Design-system window constraints.
 * @return Minimum floating width, capped to the monitor's usable width.
 */
fun minimumFloatingWindowWidth(workAreaWidth: Dp, dimensions: Dimensions = KNetDimensions): Dp =
    (workAreaWidth * dimensions.minimumFloatingWindowWidthFraction).coerceAtMost(workAreaWidth)

/**
 * Sizes and centers an initial floating window inside the screen's usable logical bounds.
 *
 * @param workArea Screen bounds after excluding native taskbar, dock and menu reservations, in logical dp.
 * @param dimensions Shared startup fraction and readable minimum dimensions.
 * @return Centered initial bounds at the configured screen fraction, enlarged to the shared minimums where
 * possible and capped to the work area on small displays.
 * @throws IllegalArgumentException If either usable screen dimension is non-positive.
 */
fun initialWindowBounds(workArea: DpRect, dimensions: Dimensions = KNetDimensions): DpRect {
    require(workArea.width > 0.dp && workArea.height > 0.dp) { "The usable screen area must have positive dimensions." }
    val width = (workArea.width * dimensions.initialWindowScreenFraction)
        .coerceIn(minimumFloatingWindowWidth(workArea.width, dimensions), workArea.width)
    val height = (workArea.height * dimensions.initialWindowScreenFraction)
        .coerceIn(dimensions.minimumWindowHeight.coerceAtMost(workArea.height), workArea.height)
    val left = workArea.left + (workArea.width - width) / 2
    val top = workArea.top + (workArea.height - height) / 2
    return DpRect(left, top, left + width, top + height)
}
