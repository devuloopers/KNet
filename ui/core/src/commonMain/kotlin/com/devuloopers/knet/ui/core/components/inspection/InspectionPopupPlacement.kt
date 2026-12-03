package com.devuloopers.knet.ui.core.components.inspection

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider

/** Visible text under the pointer in window pixels. Wrapped text reserves its horizontal span for reading. */
internal data class InspectionAnchor(val line: IntRect, val pointerX: Int, val wrappedText: IntRect?)

/** Measures and places an interactive text preview within the same inset workspace bounds. */
internal class InspectionPopupPlacement(
    private val workspace: IntRect,
    private val anchor: InspectionAnchor,
    widthLimit: Int,
    heightLimit: Int,
    margin: Int,
    private val gap: Int,
) : PopupPositionProvider {
    private val viewport = workspace.deflate(minOf(margin, workspace.width / 2, workspace.height / 2))
    val maxWidth = minOf(widthLimit, viewport.width)
    private val above = (anchor.line.top - gap - viewport.top).coerceAtLeast(0)
    private val below = (viewport.bottom - anchor.line.bottom - gap).coerceAtLeast(0)
    private val besideLeft = anchor.wrappedText?.left?.let { it - gap - viewport.left >= maxWidth } == true
    private val besideRight = anchor.wrappedText?.right?.let { viewport.right - gap - it >= maxWidth } == true
    val maxHeight = minOf(heightLimit, viewport.height, if (besideLeft || besideRight) viewport.height else maxOf(above, below))

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection,
        popupContentSize: IntSize): IntOffset {
        val width = popupContentSize.width
        val height = popupContentSize.height
        val wrapped = anchor.wrappedText
        val preferred = if (wrapped != null && (besideLeft || besideRight)) {
            val onRight = besideRight && (!besideLeft || layoutDirection == LayoutDirection.Ltr)
            val x = if (onRight) wrapped.right + gap else wrapped.left - gap - width
            IntOffset(x, anchor.line.center.y - height / 2)
        } else {
            val start = if (layoutDirection == LayoutDirection.Ltr) anchor.line.left else anchor.line.right - width
            val inset = minOf(gap, width / 2)
            val x = start.coerceIn(anchor.pointerX - width + inset, anchor.pointerX - inset)
            val y = if (height <= below) anchor.line.bottom + gap else anchor.line.top - gap - height
            IntOffset(x, y)
        }
        val x = preferred.x.coerceIn(viewport.left, maxOf(viewport.left, viewport.right - width))
        val y = preferred.y.coerceIn(viewport.top, maxOf(viewport.top, viewport.bottom - height))
        // Compose passes the host origin relative to the popup's usable window (after platform insets).
        return anchorBounds.topLeft + (IntOffset(x, y) - workspace.topLeft)
    }
}
