package com.devuloopers.knet.ui.desktop.codeeditor.viewport

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.v2.ScrollbarAdapter

/**
 * Maps thumb movements through stable document geometry instead of the visible rows' average height.
 * This remains continuous when a single wrapped row is taller than the entire viewport.
 */
internal class EditorScrollbarAdapter(
    private val listState: LazyListState,
    private val heights: EditorLineHeightIndex,
    private val headerItemCount: Int = 0,
    private val headerHeight: () -> Int = { 0 },
) : ScrollbarAdapter {
    override val viewportSize: Double get() = listState.layoutInfo.viewportSize.height.toDouble()
    override val contentSize: Double get() = (heights.totalHeight + headerHeight()).toDouble().coerceAtLeast(viewportSize)
    override val scrollOffset: Double get() {
        val maximum = (contentSize - viewportSize).coerceAtLeast(0.0)
        if (!listState.canScrollForward && listState.canScrollBackward) return maximum
        val firstItem = listState.firstVisibleItemIndex
        val preceding = if (firstItem < headerItemCount) 0L
            else headerHeight() + heights.prefixHeight((firstItem - headerItemCount).coerceAtMost(heights.rowCount))
        return (preceding + listState.firstVisibleItemScrollOffset).toDouble().coerceIn(0.0, maximum)
    }

    override suspend fun scrollTo(scrollOffset: Double) {
        val maximum = (contentSize - viewportSize).coerceAtLeast(0.0)
        val target = scrollOffset.coerceIn(0.0, maximum)
        if (target == maximum && maximum > 0) {
            // Let LazyColumn clamp against the real final item, including subpixel text rounding.
            listState.scrollToItem(heights.rowCount + headerItemCount - 1, Int.MAX_VALUE)
        } else if (target < headerHeight()) {
            listState.scrollToItem(0, target.toInt())
        } else {
            val position = heights.locate(target - headerHeight())
            listState.scrollToItem(position.row + headerItemCount, position.offset)
        }
    }
}
