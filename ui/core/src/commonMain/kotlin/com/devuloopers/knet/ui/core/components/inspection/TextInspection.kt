package com.devuloopers.knet.ui.core.components.inspection

import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import com.devuloopers.knet.ui.core.components.popup.knetPopupProperties
import com.devuloopers.knet.ui.core.foundation.pointer.platformHoverEvents
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A local preview anchored to a character range in the displayed source. */
class TextPreview(
    /** Inclusive UTF-16 offsets into the original field or line. */ val range: IntRange,
    /** Read-only presentation rendered only while the popup is open. */ val content: @Composable () -> Unit,
)

/** Optional workspace inspection supplied by the desktop feature to shared fields and editors. */
interface TextInspector {
    /** Finds locally readable values within [text]. [fieldName] identifies structured fields such as cookies. */
    fun previews(text: String, fieldName: String? = null): List<TextPreview>
    /** Label for an explicit inspection of a text selection. */
    val selectionLabel: String
    /** Opens an explicit inspection of the selected [text]. */
    fun openSelection(text: String)
}

/** Inspector active in the current workspace, or null outside inspection surfaces. */
val LocalTextInspector = staticCompositionLocalOf<TextInspector?> { null }
private val LocalHover = staticCompositionLocalOf<PreviewHover?> { null }

/** Exposes the owning preview to interactive content inside the popup only. */
internal val LocalPreviewHover = staticCompositionLocalOf<PreviewHover?> { null }

/** A token and the visible text location that triggered its hover preview. */
internal data class PreviewHit(val preview: TextPreview, val anchor: InspectionAnchor)

/** Tracks one anchor per workspace, including the transition across the popup boundary. */
internal class PreviewHover(private val scope: CoroutineScope) {
    var visible by mutableStateOf<PreviewHit?>(null)
        private set
    private var pending: PreviewHit? = null
    private var insidePopup = false
    private var dismissMenu: (() -> Unit)? = null
    private var timer: Job? = null

    fun enter(hit: PreviewHit) {
        val same = pending?.preview === hit.preview
        pending = hit
        if (same) return
        timer?.cancel(cause = null)
        if (visible?.preview === hit.preview) return
        visible = null
        insidePopup = false
        dismissMenu = null
        // Follow the pointer during the hover delay, then freeze the anchor while the card is open.
        timer = scope.launch { delay(300); visible = pending }
    }

    fun move(hit: PreviewHit) {
        if (pending?.preview === hit.preview && visible == null) pending = hit
    }

    fun leave(preview: TextPreview) {
        if (pending?.preview !== preview) return
        pending = null
        scheduleClose()
    }

    fun popup(inside: Boolean) {
        insidePopup = inside
        if (inside) timer?.cancel(cause = null) else if (pending == null) scheduleClose()
    }

    // The menu is a separate popup and can receive the pointer outside the preview's bounds.
    fun menu(preview: PreviewHit, onDismiss: (() -> Unit)?) {
        if (visible !== preview) return
        dismissMenu = onDismiss
        if (onDismiss != null) timer?.cancel(cause = null) else if (pending == null) scheduleClose()
    }

    fun escape() {
        dismissMenu?.invoke() ?: dismiss()
    }

    private fun scheduleClose() {
        timer?.cancel(cause = null)
        if (!insidePopup && dismissMenu == null) timer = scope.launch { delay(200); dismiss() }
    }

    fun detach(previews: List<TextPreview>) {
        if (previews.any { it === pending?.preview || it === visible?.preview }) dismiss()
    }

    fun dismiss() {
        timer?.cancel(cause = null)
        pending = null
        insidePopup = false
        dismissMenu = null
        visible = null
    }
}

/** Window-level Escape dispatch also reaches read-only anchors with no focused descendant. */
class InspectionWindowKeys {
    internal var hover: PreviewHover? = null

    /** Consumes Escape for the active inspection menu or its containing preview. */
    fun handle(event: KeyEvent): Boolean {
        val current = hover ?: return false
        if (event.key != Key.Escape || event.type != KeyEventType.KeyDown || current.visible == null) return false
        current.escape()
        return true
    }
}

/** Supplied by the desktop window so previews can preserve focus in the underlying editor. */
val LocalInspectionWindowKeys = staticCompositionLocalOf<InspectionWindowKeys?> { null }

/** Maximum preview height relative to the owning window. Anchored previews also fit their workspace. */
@Composable
fun inspectionPreviewMaxHeight(): Dp {
    val height = LocalWindowInfo.current.containerSize.height
    val fraction = KNetTheme.dimensions.inspectionPreviewHeightFraction
    return with(LocalDensity.current) { height.toDp() * fraction }
}

/** Gives [content] one interactive hover preview. Escape dismisses it without moving editor focus. */
@Composable
fun TextInspectionHost(inspector: TextInspector?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val hover = remember(inspector) { PreviewHover(scope) }
    var workspace by remember { mutableStateOf(IntRect.Zero) }
    val keys = LocalInspectionWindowKeys.current
    DisposableEffect(hover, keys) {
        keys?.hover = hover
        onDispose {
            if (keys?.hover === hover) keys.hover = null
            hover.dismiss()
        }
    }
    Box(modifier.onGloballyPositioned { workspace = it.boundsInWindow().roundToIntRect() }.onPreviewKeyEvent {
        if (it.key == Key.Escape && it.type == KeyEventType.KeyDown && hover.visible != null) {
            hover.escape()
            true
        } else false
    }) {
        CompositionLocalProvider(LocalTextInspector provides inspector, LocalHover provides hover) { content() }
        val preview = hover.visible
        if (preview != null && !workspace.isEmpty) {
            // A desktop popup creates a new owner. Keep copy actions on the originating window's clipboard.
            val clipboard = LocalClipboard.current
            val density = LocalDensity.current
            val dimensions = KNetTheme.dimensions
            val spacing = KNetTheme.spacing
            val heightLimit = inspectionPreviewMaxHeight()
            val position = remember(preview, workspace, density, dimensions, spacing, heightLimit) {
                with(density) {
                    InspectionPopupPlacement(workspace, preview.anchor, dimensions.dialogWidthMedium.roundToPx(),
                        heightLimit.roundToPx(), spacing.sm.roundToPx(), spacing.xs.roundToPx())
                }
            }
            Popup(popupPositionProvider = position, properties = knetPopupProperties(focusable = false),
                onDismissRequest = hover::dismiss) {
                Box(Modifier.widthIn(max = with(density) { position.maxWidth.toDp() })
                    .heightIn(max = with(density) { position.maxHeight.toDp() })
                    .platformHoverEvents({ hover.popup(true) }, {}, { hover.popup(false) })) {
                    CompositionLocalProvider(LocalClipboard provides clipboard, LocalPreviewHover provides hover) {
                        preview.preview.content()
                    }
                }
            }
        }
    }
}

/** Memoizes field detection on the complete value even when its presentation is ellipsized. */
@Composable
fun rememberFieldPreviews(text: String, fieldName: String? = null): List<TextPreview> {
    val inspector = LocalTextInspector.current
    return remember(inspector, text, fieldName) { inspector?.previews(text, fieldName).orEmpty() }
}

private class AnchorPosition {
    var coordinates: LayoutCoordinates? = null
    var bounds: IntRect? = null
}

private fun TextLayoutResult.previewLineBounds(range: IntRange, line: Int): Rect? {
    val start = maxOf(range.first, getLineStart(line))
    val end = minOf(range.last, getLineEnd(line, visibleEnd = true) - 1)
    if (start > end) return null
    return Rect(getBoundingBox(start).topLeft, getBoundingBox(end).bottomRight)
}

private fun TextLayoutResult.hitTest(previews: List<TextPreview>, point: Offset, node: LayoutCoordinates): PreviewHit? {
    // The nearest caret boundary may be just past the glyph under the pointer.
    val caret = getOffsetForPosition(point)
    val offset = when {
        caret < layoutInput.text.length && getBoundingBox(caret).contains(point) -> caret
        caret > 0 && getBoundingBox(caret - 1).contains(point) -> caret - 1
        else -> return null
    }
    val preview = previews.firstOrNull { offset in it.range } ?: return null
    val line = previewLineBounds(preview.range, getLineForOffset(offset)) ?: return null
    val textBounds = node.boundsInWindow()
    val bounds = Rect(node.localToWindow(line.topLeft), node.localToWindow(line.bottomRight)).intersect(textBounds)
    val wrapped = getLineForOffset(preview.range.first) != getLineForOffset(minOf(preview.range.last, layoutInput.text.lastIndex))
    return PreviewHit(preview, InspectionAnchor(bounds.roundToIntRect(), node.localToWindow(point).round().x,
        if (wrapped) textBounds.roundToIntRect() else null))
}

/** Adds non-consuming hover hit testing to [previews]. [layout] is relative to this text node. */
fun Modifier.inspectionHover(previews: List<TextPreview>, layout: () -> TextLayoutResult?): Modifier {
    if (previews.isEmpty()) return this
    return composed {
        val hover = LocalHover.current ?: return@composed this
        val currentLayout by rememberUpdatedState(layout)
        val position = remember { AnchorPosition() }
        val color = KNetTheme.colors.accent
        val dots = remember { PathEffect.dashPathEffect(floatArrayOf(2f, 3f)) }
        DisposableEffect(previews, hover) { onDispose { hover.detach(previews) } }
        this.onGloballyPositioned {
            position.coordinates = it
            val bounds = it.boundsInWindow().roundToIntRect()
            if (position.bounds != null && position.bounds != bounds) hover.detach(previews)
            position.bounds = bounds
        }.drawWithContent {
            drawContent()
            val text = currentLayout()
            if (text != null) {
                for (preview in previews) {
                    if (preview.range.last >= text.layoutInput.text.length) continue
                    for (line in text.getLineForOffset(preview.range.first)..text.getLineForOffset(preview.range.last)) {
                        val bounds = text.previewLineBounds(preview.range, line) ?: continue
                        val y = bounds.bottom - 1
                        drawLine(color, Offset(bounds.left, y), Offset(bounds.right, y), pathEffect = dots)
                    }
                }
            }
        }.pointerInput(hover, previews) {
            var previous: TextPreview? = null
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type != PointerEventType.Enter && event.type != PointerEventType.Move && event.type != PointerEventType.Exit) continue
                    val point = event.changes.firstOrNull()?.position ?: continue
                    val node = position.coordinates?.takeIf { it.isAttached } ?: continue
                    val hit = if (event.type == PointerEventType.Exit) null else currentLayout()?.hitTest(previews, point, node)
                    if (previous !== hit?.preview) {
                        previous?.let(hover::leave)
                        if (hit != null) hover.enter(hit)
                        previous = hit?.preview
                    } else if (hit != null) hover.move(hit)
                }
            }
        }
    }
}
