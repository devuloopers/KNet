package com.devuloopers.knet.ui.desktop.codeeditor.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.LocalTextContextMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.components.menu.KNetContextMenuArea
import com.devuloopers.knet.ui.desktop.codeeditor.api.CodeEditorStrings
import com.devuloopers.knet.ui.desktop.codeeditor.algorithm.FoldRegion
import com.devuloopers.knet.ui.desktop.codeeditor.algorithm.rememberAutoScrollController
import com.devuloopers.knet.ui.desktop.codeeditor.component.viewport.LazyCodeBodyContent
import com.devuloopers.knet.ui.desktop.codeeditor.document.EditorDocumentSnapshot
import com.devuloopers.knet.ui.desktop.codeeditor.document.EditorPosition
import com.devuloopers.knet.ui.desktop.codeeditor.document.EditorRange
import com.devuloopers.knet.ui.desktop.codeeditor.document.EditorSelection
import com.devuloopers.knet.ui.desktop.codeeditor.gesture.rememberSelectionGestureHandler
import com.devuloopers.knet.ui.desktop.codeeditor.language.EditorTokenizedDocument
import com.devuloopers.knet.ui.desktop.codeeditor.modifier.editorPointerInput
import com.devuloopers.knet.ui.desktop.codeeditor.search.EditorSearchResult
import com.devuloopers.knet.ui.desktop.codeeditor.theme.CodeEditorSemanticColors
import com.devuloopers.knet.ui.desktop.codeeditor.theme.CodeEditorTokens
import com.devuloopers.knet.ui.desktop.codeeditor.theme.LocalCodeEditorPalette
import com.devuloopers.knet.ui.desktop.codeeditor.viewport.EditorVisualLineMap
import com.devuloopers.knet.ui.desktop.codeeditor.viewport.EditorScrollbarAdapter
import com.devuloopers.knet.ui.desktop.codeeditor.viewport.rememberEditorLineHeights
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job

/**
 * Virtualized editor viewport over immutable document, language, fold, and search projections.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LazyCodeBody(
    snapshot: EditorDocumentSnapshot,
    mode: LazyCodeBodyMode,
    tokenizedDocument: EditorTokenizedDocument?,
    searchResult: EditorSearchResult?,
    activeSearchMatch: EditorRange?,
    semanticColors: CodeEditorSemanticColors,
    strings: CodeEditorStrings,
    foldRegions: List<FoldRegion>,
    collapsedFoldStartLines: Set<Int>,
    onToggleFold: (originalLineIndex: Int) -> Unit,
    isFoldingEnabled: Boolean,
    isWordWrapEnabled: Boolean,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    caret: EditorPosition,
    onCaretChange: (EditorPosition) -> Unit,
    selection: EditorSelection?,
    onSelectionChange: (EditorSelection?) -> Unit,
    onDeleteSelection: () -> Boolean,
    onDeleteCurrentLine: () -> Unit,
    onPaste: (String) -> Unit,
    onSelectAll: () -> Unit,
    onSelectionTextInput: (String) -> Unit,
    onLineChanged: (lineIndex: Int, newText: String) -> Unit,
    onLineSplit: (lineIndex: Int, colIndex: Int) -> Unit,
    onLineMerge: (lineIndex: Int) -> Unit,
    onMultiLinePaste: (lineIndex: Int, caretCol: Int, pastedText: String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleComment: (() -> Unit)?,
    shouldRequestEditorFocus: Boolean,
    onOpenSearch: (() -> Unit)?,
    onCloseSearch: (() -> Unit)?,
    modifier: Modifier = Modifier,
    lazyListState: LazyListState = rememberLazyListState(),
    scrollingHeader: (@Composable () -> Unit)? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val horizontalScrollState = rememberScrollState()
    val visualLineMap = remember(snapshot.lineCount, foldRegions, collapsedFoldStartLines, isFoldingEnabled) {
        EditorVisualLineMap.build(
            documentLineCount = snapshot.lineCount,
            foldRegions = if (isFoldingEnabled) foldRegions else emptyList(),
            collapsedStarts = if (isFoldingEnabled) collapsedFoldStartLines else emptySet()
        )
    }


    val maximumDigits = remember(snapshot.lineCount) { snapshot.lineCount.toString().length.coerceAtLeast(3) }
    val gutterWidth = remember(maximumDigits) {
        CodeEditorTokens.GutterDigitWidth * maximumDigits + CodeEditorTokens.GutterWidthPadding
    }
    val palette = LocalCodeEditorPalette.current
    val scrollbarStyle = remember(palette.border, palette.accent) {
        ScrollbarStyle(
            minimalHeight = CodeEditorTokens.ScrollbarMinimumHeight,
            thickness = CodeEditorTokens.ScrollbarThickness,
            shape = RoundedCornerShape(CodeEditorTokens.ScrollbarCornerRadius),
            hoverDurationMillis = 150,
            unhoverColor = palette.border.copy(alpha = 0.5f),
            hoverColor = palette.accent
        )
    }
    val copyAction = rememberClipboardCopyAction()
    val pasteAction = rememberClipboardPasteAction()
    val density = LocalDensity.current
    val lineHeightPixels = remember(density, lineHeight) { with(density) { lineHeight.toPx() } }
    val characterWidthPixels = remember(density, fontSize) { with(density) { (fontSize.value * 0.6f).sp.toPx() } }
    val totalGutterWidth = remember(gutterWidth, isFoldingEnabled) {
        if (isFoldingEnabled) {
            CodeEditorTokens.FoldArrowBoxSize + CodeEditorTokens.FoldArrowPaddingEnd +
                gutterWidth + CodeEditorTokens.GutterPaddingEnd
        }
        else gutterWidth + CodeEditorTokens.GutterPaddingEnd
    }
    val gutterWidthPixels = remember(density, totalGutterWidth) { with(density) { totalGutterWidth.toPx() } }
    val autoScrollThresholdPixels = remember(density) {
        with(density) { CodeEditorTokens.AutoScrollActivationZone.toPx() }
    }
    val autoScrollController = rememberAutoScrollController()
    val selectionGestureHandler = rememberSelectionGestureHandler()
    val isSelectionGestureActive = selectionGestureHandler.isGestureActive
    var selectionInputOwnsFocus by remember { mutableStateOf(false) }
    var containerHeightPixels by remember { mutableStateOf(0f) }
    var containerWidthPixels by remember { mutableStateOf(0f) }
    val currentSelection by rememberUpdatedState(selection)
    val currentCaret by rememberUpdatedState(caret)
    val lineTextLayouts = remember { mutableMapOf<Int, TextLayoutResult>() }
    var textWidthPixels by remember { mutableStateOf(0) }
    val scrollbarInteractions = remember { MutableInteractionSource() }
    val isScrollbarDragged by scrollbarInteractions.collectIsDraggedAsState()
    val effectiveCollapsedStarts = if (isFoldingEnabled) collapsedFoldStartLines else emptySet()
    // New fold analysis with no collapsed regions does not change displayed source geometry.
    val geometryFolds = if (effectiveCollapsedStarts.isEmpty()) emptyList() else foldRegions
    val geometryMap = remember(snapshot.lineCount, geometryFolds, effectiveCollapsedStarts) {
        EditorVisualLineMap.build(snapshot.lineCount, geometryFolds, effectiveCollapsedStarts)
    }
    val heights = rememberEditorLineHeights(snapshot, geometryMap, textWidthPixels, isWordWrapEnabled,
        fontSize, lineHeight, tokenizedDocument, semanticColors, isScrollbarDragged)
    val headerItemCount = if (scrollingHeader == null) 0 else 1
    val headerHeight = remember(headerItemCount) { mutableStateOf(0) }
    val measuredAdapter = remember(lazyListState, heights, headerItemCount) {
        heights?.let { EditorScrollbarAdapter(lazyListState, it, headerItemCount) { headerHeight.value } }
    }
    // Keep the fallback's composition independent of line measurement.
    val fallbackAdapter = if (headerItemCount > 0) rememberScrollbarAdapter(lazyListState) else null
    val verticalAdapter = measuredAdapter ?: fallbackAdapter
    val scrollbarGutter = CodeEditorTokens.ScrollbarHitZoneWidth
    val bottomGutter = if (isWordWrapEnabled) 0.dp else scrollbarGutter
    var caretRevealJob by remember { mutableStateOf<Job?>(null) }
    val currentMap by rememberUpdatedState(visualLineMap)
    // A scrolling header should stay visible until the user navigates the document.
    var lastRevealedCaret by remember { mutableStateOf(caret.takeIf { headerItemCount > 0 }) }
    val searchTargetRow = activeSearchMatch?.takeIf { it.end == caret }
        ?.let { visualLineMap.toVisibleLine(it.end.line) }

    // Reveal search again when focus is inside a newly opened fold, even if the caret has not moved.
    LaunchedEffect(caret, searchTargetRow) {
        if (lastRevealedCaret == caret && searchTargetRow == null) return@LaunchedEffect
        lastRevealedCaret = caret
        if (isScrollbarDragged || isSelectionGestureActive) return@LaunchedEffect
        val documentEnd = EditorPosition(snapshot.lineCount - 1, snapshot.line(snapshot.lineCount - 1).length)
        if (!shouldRevealCaretForSelection(selection, documentEnd)) return@LaunchedEffect
        caretRevealJob = currentCoroutineContext().job
        val targetRow = (currentMap.toVisibleLine(caret.line) ?: return@LaunchedEffect) + headerItemCount
        if (lazyListState.layoutInfo.visibleItemsInfo.none { it.index == targetRow }) {
            lazyListState.scrollToItem(targetRow)
            withFrameNanos { }
        }
        val item = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetRow }
            ?: return@LaunchedEffect
        val layout = lineTextLayouts[caret.line] ?: return@LaunchedEffect
        val visualLine = layout.getLineForOffset(caret.column.coerceIn(0, layout.layoutInput.text.length))
        val top = item.offset + layout.getLineTop(visualLine)
        val bottom = item.offset + layout.getLineBottom(visualLine)
        val viewportHeight = lazyListState.layoutInfo.viewportSize.height
        if (top < 0) lazyListState.scrollBy(top)
        else if (bottom > viewportHeight) lazyListState.scrollBy(bottom - viewportHeight)
    }
    LaunchedEffect(isScrollbarDragged, isSelectionGestureActive) {
        if (isScrollbarDragged || isSelectionGestureActive) caretRevealJob?.cancel(null)
    }
    val searchMatchesByLine: Map<Int, List<EditorRange>> = remember(searchResult) {
        searchResult?.matches.orEmpty().groupBy({ it.range.start.line }, { it.range })
    }
    val selectedText = remember(snapshot, selection) {
        selection?.takeUnless { it.isEmpty }?.let { snapshot.text(it.range) }.orEmpty()
    }
    val selectAllAction = {
        onSelectAll()
        runCatching { focusRequester.requestFocus() }
        Unit
    }

    LaunchedEffect(mode, selection, isSelectionGestureActive, shouldRequestEditorFocus) {
        selectionInputOwnsFocus = shouldSelectionInputBridgeOwnFocus(
            isEditable = mode == LazyCodeBodyMode.Editable,
            hasSelection = selection != null,
            isSelectionGestureActive = isSelectionGestureActive,
            editorMayRequestFocus = shouldRequestEditorFocus,
        )
    }
    val contextMenuItems = rememberEditorContextMenuItems(
        snapshot = snapshot,
        selection = selection,
        mode = mode,
        strings = strings,
        copyAction = copyAction,
        pasteAction = pasteAction,
        onDeleteSelection = { onDeleteSelection() },
        onPaste = onPaste,
        onSelectAll = selectAllAction
    )

    CompositionLocalProvider(LocalTextContextMenu provides EmptyTextContextMenu) {
        KNetContextMenuArea(items = contextMenuItems, modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester)
                    .focusable()
                    .onSizeChanged { size ->
                        containerWidthPixels = size.width.toFloat()
                        containerHeightPixels = size.height.toFloat()
                    }
                    .editorPointerInput(
                        snapshot = snapshot,
                        visualLineMap = visualLineMap,
                        containerHeightPx = containerHeightPixels,
                        containerWidthPx = containerWidthPixels,
                        gutterWidthPx = gutterWidthPixels,
                        lineHeightPx = lineHeightPixels,
                        charWidthPx = characterWidthPixels,
                        autoScrollThresholdPx = autoScrollThresholdPixels,
                        hasHorizontalScrollbar = !isWordWrapEnabled,
                        lazyListState = lazyListState,
                        headerItemCount = headerItemCount,
                        lineTextLayoutMap = lineTextLayouts,
                        selectionGestureHandler = selectionGestureHandler,
                        autoScrollController = autoScrollController,
                        currentSelectionState = currentSelection,
                        currentCaret = currentCaret,
                        updateCaret = { position ->
                            onCaretChange(position)
                            runCatching { focusRequester.requestFocus() }
                        },
                        updateSelection = onSelectionChange,
                        onManualScroll = { caretRevealJob?.cancel(null) }
                    )
                    .pointerHoverIcon(PointerIcon.Text)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val commandModifier = event.isMetaPressed || event.isCtrlPressed
                        if (commandModifier) {
                            when (event.key) {
                                Key.A -> {
                                    selectAllAction()
                                    true
                                }
                                Key.C -> {
                                    if (selectedText.isNotEmpty()) copyAction(selectedText)
                                    else copyAction(snapshot.line(caret.line) + "\n")
                                    true
                                }
                                Key.X -> {
                                    if (mode == LazyCodeBodyMode.ReadOnly) return@onPreviewKeyEvent false
                                    if (selectedText.isNotEmpty()) {
                                        copyAction(selectedText)
                                        onDeleteSelection()
                                    } else {
                                        copyAction(snapshot.line(caret.line) + "\n")
                                        onDeleteCurrentLine()
                                    }
                                    true
                                }
                                Key.V -> {
                                    if (mode == LazyCodeBodyMode.ReadOnly) return@onPreviewKeyEvent false
                                    pasteAction(onPaste)
                                    true
                                }
                                Key.Z -> {
                                    if (event.isShiftPressed) onRedo() else onUndo()
                                    true
                                }
                                Key.Y -> {
                                    onRedo()
                                    true
                                }
                                Key.F -> {
                                    onOpenSearch?.invoke()
                                    onOpenSearch != null
                                }
                                Key.Slash -> {
                                    onToggleComment?.invoke()
                                    onToggleComment != null
                                }
                                else -> false
                            }
                        } else if (
                            mode == LazyCodeBodyMode.Editable &&
                            (event.key == Key.Backspace || event.key == Key.Delete)
                        ) {
                            onDeleteSelection()
                        } else if (event.key == Key.Escape && onCloseSearch != null) {
                            onCloseSearch()
                            true
                        } else {
                            false
                        }
                    }
            ) {
                SelectionTextInputBridge(
                    active = selectionInputOwnsFocus,
                    onCommittedText = onSelectionTextInput,
                    modifier = Modifier.align(Alignment.TopStart)
                )

                LazyCodeBodyContent(
                    modifier = Modifier.fillMaxSize().padding(end = scrollbarGutter, bottom = bottomGutter),
                    snapshot = snapshot,
                    visualLineMap = visualLineMap,
                    mode = mode,
                    tokenizedDocument = tokenizedDocument,
                    searchMatchesByLine = searchMatchesByLine,
                    activeSearchMatch = activeSearchMatch,
                    semanticColors = semanticColors,
                    strings = strings,
                    isFoldingEnabled = isFoldingEnabled,
                    isWordWrapEnabled = isWordWrapEnabled,
                    gutterWidthDp = gutterWidth,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    lazyListState = lazyListState,
                    horizontalScrollState = horizontalScrollState,
                    caret = caret,
                    onCaretChange = onCaretChange,
                    selection = selection,
                    isSelectionGestureActive = isSelectionGestureActive,
                    isSelectionGestureActiveNow = { selectionGestureHandler.isGestureActive },
                    onLineInputFocused = { selectionInputOwnsFocus = false },
                    shouldRequestEditorFocus = shouldRequestEditorFocus,
                    onToggleFold = onToggleFold,
                    onLineChanged = onLineChanged,
                    onLineSplit = onLineSplit,
                    onLineMerge = onLineMerge,
                    onMultiLinePaste = onMultiLinePaste,
                    onUndo = onUndo,
                    onRedo = onRedo,
                    scrollingHeader = scrollingHeader,
                    onHeaderHeightChanged = { headerHeight.value = it },
                    onTextLayout = { lineIndex, layout ->
                        if (layout == null) lineTextLayouts.remove(lineIndex) else {
                            lineTextLayouts[lineIndex] = layout
                            textWidthPixels = layout.layoutInput.constraints.maxWidth
                        }
                    }
                )

                if (verticalAdapter != null) {
                    VerticalScrollbar(
                        adapter = verticalAdapter,
                        interactionSource = scrollbarInteractions,
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(bottom = bottomGutter)
                            .pointerHoverIcon(PointerIcon.Default),
                        style = scrollbarStyle
                    )
                }
                if (!isWordWrapEnabled) {
                    HorizontalScrollbar(
                        adapter = rememberScrollbarAdapter(horizontalScrollState),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(end = scrollbarGutter)
                            .height(CodeEditorTokens.ScrollbarThickness)
                            .pointerHoverIcon(PointerIcon.Default),
                        style = scrollbarStyle
                    )
                }
            }
        }
    }
}

/**
 * Resolves whether a selection-driven caret change should move the editor viewport.
 *
 * A whole-document selection keeps the current viewport because Ctrl/Cmd+A is a range operation rather than a
 * navigation request. Partial selections still reveal their active endpoint, preserving search-result and
 * ordinary keyboard-selection behavior.
 *
 * @param selection Current directional selection, or `null` when only the caret is active.
 * @param documentEnd Position immediately after the document's final character.
 * @return `true` when the viewport should reveal the active caret.
 */
internal fun shouldRevealCaretForSelection(
    selection: EditorSelection?,
    documentEnd: EditorPosition
): Boolean {
    val range = selection?.range ?: return true
    return range.start != EditorPosition(0, 0) || range.end != documentEnd
}

/**
 * Resolves whether the invisible document-selection input may own focus.
 *
 * Search and other editor-owned controls set [editorMayRequestFocus] to false. A programmatic
 * selection update must never steal focus from those controls while results are recomputed.
 */
internal fun shouldSelectionInputBridgeOwnFocus(
    isEditable: Boolean,
    hasSelection: Boolean,
    isSelectionGestureActive: Boolean,
    editorMayRequestFocus: Boolean,
): Boolean = isEditable && hasSelection && !isSelectionGestureActive && editorMayRequestFocus
