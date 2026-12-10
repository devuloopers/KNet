package com.devuloopers.knet.ui.core.components.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.devuloopers.knet.ui.core.components.popup.knetPopupProperties
import com.devuloopers.knet.ui.core.components.scrollbar.KNetVerticalScrollbar
import com.devuloopers.knet.ui.core.components.scrollbar.shouldShowScrollbar
import com.devuloopers.knet.ui.core.components.tooltip.KNetTooltipHost
import com.devuloopers.knet.ui.core.components.tooltip.KNetTooltipPlacement
import com.devuloopers.knet.ui.core.foundation.icons.KNetIcons
import com.devuloopers.knet.ui.core.foundation.pointer.handCursor
import com.devuloopers.knet.ui.core.foundation.pointer.platformContextMenuGesture
import com.devuloopers.knet.ui.core.foundation.pointer.platformHoverEvents
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme

/**
 * Data class representing a single action item inside a [KNetContextMenuArea].
 *
 * @param label Human-readable menu item text.
 * @param icon Optional leading icon.
 * @param shortcut Optional keyboard shortcut badge text (e.g. "Ctrl+C").
 * @param enabled True if item is interactive.
 * @param supportingText Optional short summary displayed below the label.
 * @param checked Whether the item represents the currently applied choice.
 * @param disabledHint Optional hover help explaining how to enable the item.
 * @param onClick Action callback executed when clicked.
 */
@Immutable
data class ContextMenuItem(
    val label: String,
    val icon: ImageVector? = null,
    val shortcut: String? = null,
    val enabled: Boolean = true,
    val supportingText: String? = null,
    val checked: Boolean = false,
    val disabledHint: String? = null,
    val onClick: () -> Unit
) : ContextMenuEntry

/**
 * Shared context menu with hover/click submenus, keyboard navigation and window-edge positioning.
 * Opening freezes this invocation's callbacks so incoming Traffic updates cannot replace an open action.
 * All child popups share one keyboard owner; leaf invocation dismisses the complete menu before executing.
 * @param items Typed actions, child menus and separators.
 * @param modifier Context target bounds and caller styling.
 * @param onOpen Updates caller focus/selection synchronously before the menu is displayed.
 * @param content Target receiving secondary-click or touch long-press gestures.
 */
@Composable
fun KNetContextMenuArea(
    items: List<ContextMenuEntry>,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var snapshot by remember { mutableStateOf<List<ContextMenuEntry>>(emptyList()) }
    var offset by remember { mutableStateOf(IntOffset.Zero) }
    val currentOnOpen by rememberUpdatedState(onOpen)
    fun dismiss() { expanded = false; snapshot = emptyList() }
    Box(modifier.platformContextMenuGesture(items) { pointer ->
        currentOnOpen()
        snapshot = items; offset = pointer; expanded = true
    }) {
        content()
        if (expanded && snapshot.isNotEmpty()) {
            KNetMenuPopup(snapshot, remember(offset) { ContextMenuPositionProvider(offset) }, onDismiss = ::dismiss)
        }
    }
}

/** Indexes the scrolling rows in the menu's keyboard order and bounds the whole popup. */
internal data class ContextMenuScrollSection(val rows: IntRange, val maximumMenuHeight: Dp)

/** Shared popup/navigation owner for secondary-click menus and anchored action dropdowns. */
@Composable
internal fun KNetMenuPopup(snapshot: List<ContextMenuEntry>, position: androidx.compose.ui.window.PopupPositionProvider,
    scrollSection: ContextMenuScrollSection? = null, onDismiss: () -> Unit) {
    var navigation by remember { mutableStateOf(ContextMenuNavigation()) }
    var keyboardSelection by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    fun invoke(item: ContextMenuItem) { if (item.enabled) { onDismiss(); item.onClick() } }
    fun activate() {
        when (val entry = navigation.activeEntry(snapshot)) {
            is ContextMenuItem -> invoke(entry)
            is ContextMenuSubmenu -> navigation = navigation.enter(snapshot)
            else -> Unit
        }
    }
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = knetPopupProperties(focusable = true)) {
        ContextMenuPanel(snapshot, emptyList(), navigation, { keyboardSelection = false; navigation = it }, ::invoke,
            Modifier.onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                    Key.DirectionDown -> { keyboardSelection = true; navigation = navigation.move(snapshot, 1); true }
                    Key.DirectionUp -> { keyboardSelection = true; navigation = navigation.move(snapshot, -1); true }
                    Key.DirectionRight -> { navigation = navigation.enter(snapshot); true }
                    Key.DirectionLeft -> { navigation = navigation.back(); true }
                    Key.Enter, Key.Spacebar -> { activate(); true }
                    Key.Escape -> { if (navigation.opened.isNotEmpty()) navigation = navigation.back() else onDismiss(); true }
                    else -> false
                }
            }.focusRequester(focus).focusable(), snapshot, scrollSection, keyboardSelection)
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}

/** One themed popup surface; nested non-focusable popups keep pointer and keyboard ancestry intact. */
@Composable
private fun ContextMenuPanel(items: List<ContextMenuEntry>, prefix: List<Int>, navigation: ContextMenuNavigation,
    onNavigate: (ContextMenuNavigation) -> Unit, onInvoke: (ContextMenuItem) -> Unit,
    modifier: Modifier = Modifier, root: List<ContextMenuEntry>, scrollSection: ContextMenuScrollSection? = null,
    keyboardSelection: Boolean = false) {
    val colors = KNetTheme.colors
    val spacing = KNetTheme.spacing
    val dimensions = KNetTheme.dimensions
    val renderRow: @Composable (Int, Boolean) -> Unit = { index, bringIntoView ->
        ContextMenuRow(items[index], prefix + index, navigation, onNavigate, onInvoke, root, bringIntoView)
    }
    Column(modifier.shadow(KNetTheme.elevation.level3, KNetTheme.shapes.medium)
        .background(colors.surfaceVariant, KNetTheme.shapes.medium)
        .border(dimensions.borderWidth, colors.border, KNetTheme.shapes.medium)
        .widthIn(min = dimensions.contextMenuMinWidth, max = dimensions.contextMenuMaxWidth)
        .heightIn(max = scrollSection?.maximumMenuHeight ?: Dp.Unspecified)
        .padding(vertical = spacing.xs)) {
        if (scrollSection == null) {
            items.indices.forEach { renderRow(it, false) }
        } else {
            val rows = scrollSection.rows
            (0 until rows.first).forEach { renderRow(it, false) }
            // Column measures the fixed actions first. The list receives the remaining height.
            val scroll = rememberScrollState()
            val hasOverflow = shouldShowScrollbar(scroll.viewportSize, scroll.maxValue)
            val gutter = if (hasOverflow) dimensions.scrollbarWidth + spacing.sm else spacing.none
            Box(Modifier.weight(1f, fill = false).heightIn(max = dimensions.actionDropdownListMaxHeight).fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(end = gutter).verticalScroll(scroll)) {
                    rows.forEach { renderRow(it, keyboardSelection) }
                }
                Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                    KNetVerticalScrollbar(scroll, Modifier.fillMaxHeight()
                        .padding(end = spacing.xs, top = spacing.xs, bottom = spacing.xs)
                        .background(colors.interaction.hoverOverlay, KNetTheme.shapes.small)
                        .semantics { contentDescription = "Scroll menu items" })
                }
            }
            (rows.last + 1 until items.size).forEach { renderRow(it, false) }
        }
    }
}

@Composable
private fun ContextMenuRow(
    entry: ContextMenuEntry,
    path: List<Int>,
    navigation: ContextMenuNavigation,
    onNavigate: (ContextMenuNavigation) -> Unit,
    onInvoke: (ContextMenuItem) -> Unit,
    root: List<ContextMenuEntry>,
    keyboardSelection: Boolean,
) {
    val colors = KNetTheme.colors
    val spacing = KNetTheme.spacing
    val dimensions = KNetTheme.dimensions
    if (entry == ContextMenuSeparator) {
        Box(Modifier.fillMaxWidth().padding(vertical = spacing.xs).height(dimensions.dividerThickness).background(colors.border))
        return
    }
    val submenu = entry as? ContextMenuSubmenu
    val action = entry as? ContextMenuItem
    val enabled = submenu?.enabled ?: action!!.enabled
    val label = submenu?.label ?: action!!.label
    val prefix = path.dropLast(1)
    val selected = navigation.active == path || navigation.opened.take(path.size) == path
    val checked = action?.checked == true
    val disabledHint = action?.disabledHint?.takeUnless { enabled }
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(keyboardSelection && selected) {
        if (keyboardSelection && selected) requester.bringIntoView()
    }
    val render: @Composable (MutableInteractionSource?) -> Unit = { interactionSource ->
        Row(Modifier.fillMaxWidth().bringIntoViewRequester(requester)
            .background(when {
                selected -> colors.interaction.hoverOverlay
                checked -> colors.interaction.selectedOverlay
                else -> androidx.compose.ui.graphics.Color.Transparent
            })
            .platformHoverEvents(onEnter = { onNavigate(navigation.hover(root, prefix, path.last())) }, onMove = {}, onExit = {})
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current, enabled = enabled, role = Role.Button) {
                if (submenu != null) onNavigate(navigation.hover(root, prefix, path.last())) else onInvoke(action!!)
            }.then(if (checked || disabledHint != null) Modifier.semantics {
                if (checked) this.selected = true
                if (disabledHint != null) stateDescription = disabledHint
            } else Modifier)
            .handCursor(enabled).padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            (submenu?.icon ?: action?.icon)?.let { icon ->
                Icon(icon, null, Modifier.size(dimensions.iconSizeSmall), tint = if (enabled) colors.accent else colors.textMuted)
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = KNetTheme.typography.bodySmall, color = if (enabled) colors.textPrimary else colors.textMuted,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                action?.supportingText?.let { summary ->
                    Text(summary, style = KNetTheme.typography.labelSmall, color = colors.textMuted,
                        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
            if (submenu != null) Icon(KNetIcons.ChevronRight, null, Modifier.size(dimensions.iconSizeSmall), tint = colors.textSecondary)
            else if (checked) Icon(KNetIcons.Check, null, Modifier.size(dimensions.iconSizeSmall), tint = colors.accent)
            else action?.shortcut?.takeIf { it.isNotEmpty() }?.let { shortcut ->
                Text(shortcut, color = colors.textMuted, fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)
            }
        }
        if (submenu != null && enabled && navigation.opened.take(path.size) == path) {
            Popup(popupPositionProvider = remember { ContextMenuPositionProvider() },
                onDismissRequest = { onNavigate(navigation.copy(opened = prefix, active = path)) },
                properties = knetPopupProperties(focusable = false)) {
                ContextMenuPanel(submenu.items, path, navigation, onNavigate, onInvoke, root = root)
            }
        }
    }
    if (disabledHint == null) {
        Box { render(null) }
    } else {
        KNetTooltipHost(disabledHint, placement = KNetTooltipPlacement.Beside) { interactionSource -> render(interactionSource) }
    }
}
