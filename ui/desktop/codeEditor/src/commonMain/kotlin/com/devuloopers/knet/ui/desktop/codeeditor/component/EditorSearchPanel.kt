package com.devuloopers.knet.ui.desktop.codeeditor.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.ButtonSize
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.components.button.KNetIconButton
import com.devuloopers.knet.ui.core.components.divider.VerticalDivider
import com.devuloopers.knet.ui.core.components.input.InputFieldConfig
import com.devuloopers.knet.ui.core.components.input.InputFieldSlots
import com.devuloopers.knet.ui.core.components.input.InputFieldState
import com.devuloopers.knet.ui.core.components.input.KNetTextField
import com.devuloopers.knet.ui.core.components.menu.ContextMenuItem
import com.devuloopers.knet.ui.core.components.menu.KNetActionMenu
import com.devuloopers.knet.ui.core.components.tooltip.KNetTooltipHost
import com.devuloopers.knet.ui.core.foundation.icons.KNetIcons
import com.devuloopers.knet.ui.core.foundation.pointer.handCursor
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.codeeditor.api.CodeEditorState
import com.devuloopers.knet.ui.desktop.codeeditor.api.CodeEditorStrings
import com.devuloopers.knet.ui.desktop.codeeditor.search.EditorSearchFailure
import com.devuloopers.knet.ui.desktop.codeeditor.theme.LocalCodeEditorPalette

/**
 * Full-width Find toolbar with an optional Replace row for editable documents.
 * @param state Editor session owning the query, matches and replacement.
 * @param visible Whether controls are interactive, including while the toolbar animates out.
 * @param isEditable Whether to show the Replace row.
 * @param strings Labels used by this editor instance.
 * @param findFocus Focus target for opening Find and returning to the field with the shortcut.
 * @param onNavigate Moves to and reveals the previous or next match.
 * @param onClose Closes Find and restores focus to the document.
 */
@Composable
internal fun EditorSearchPanel(
    state: CodeEditorState,
    visible: Boolean,
    isEditable: Boolean,
    strings: CodeEditorStrings,
    findFocus: FocusRequester,
    onNavigate: (previous: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val colors = KNetTheme.colors
    val dimensions = KNetTheme.dimensions
    val spacing = KNetTheme.spacing
    val palette = LocalCodeEditorPalette.current
    val options = state.searchOptions
    val result = state.searchResult?.takeIf { it.options == options && it.documentVersion == state.snapshot.version }
    val resultCount = result?.matches?.size ?: 0
    val failure = result?.failure as? EditorSearchFailure.InvalidRegularExpression
    val matchLabel = when {
        result == null -> ""
        failure != null -> strings.invalidRegularExpression
        resultCount == 0 -> strings.noMatches
        else -> "${state.activeSearchMatchIndex + 1} of $resultCount"
    }
    val optionsControls = listOf(
        SearchToggle("Aa", strings.matchCase, options.matchCase) {
            state.updateSearchOptions(options.copy(matchCase = !options.matchCase))
        },
        SearchToggle("W", strings.wholeWord, options.wholeWord) {
            state.updateSearchOptions(options.copy(wholeWord = !options.wholeWord))
        },
        SearchToggle(".*", strings.regularExpression, options.useRegularExpression) {
            state.updateSearchOptions(options.copy(useRegularExpression = !options.useRegularExpression))
        },
    )

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = spacing.sm).onPreviewKeyEvent { event ->
            if (!visible || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when {
                event.key == Key.Escape -> {
                    onClose()
                    true
                }
                event.key == Key.F && (event.isCtrlPressed || event.isMetaPressed) -> {
                    findFocus.requestFocus()
                    true
                }
                else -> false
            }
        },
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Run after the constrained row has composed and attached the input focus target.
            LaunchedEffect(visible, state) {
                if (visible) findFocus.requestFocus()
            }
            val inlineOptions = maxWidth >= dimensions.editorSearchToolbarExpandedMinWidth
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorSearchField(
                    value = options.query,
                    label = strings.find,
                    enabled = visible,
                    onValueChange = { state.updateSearchOptions(options.copy(query = it)) },
                    onEnter = { if (resultCount > 0) onNavigate(it) },
                    modifier = Modifier.weight(1f).focusRequester(findFocus),
                    showSearchIcon = true,
                    isError = failure != null,
                )
                KNetTooltipHost(failure?.description, enabled = visible) { _ ->
                    Text(
                        text = matchLabel,
                        modifier = Modifier.widthIn(
                            min = dimensions.toolbarButtonMinWidth * 2,
                            max = dimensions.toolbarButtonMinWidth * 3,
                        ),
                        color = if (failure != null) colors.semantic.error else palette.secondaryText,
                        style = KNetTheme.typography.caption,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                EditorSearchIconAction(KNetIcons.ChevronUp, strings.previousMatch, visible && resultCount > 0) {
                    onNavigate(true)
                }
                EditorSearchIconAction(KNetIcons.ChevronDown, strings.nextMatch, visible && resultCount > 0) {
                    onNavigate(false)
                }
                VerticalDivider(color = palette.border, modifier = Modifier.height(dimensions.iconSizeMedium))
                if (inlineOptions) {
                    Row(
                        modifier = Modifier.border(dimensions.borderWidth, palette.border, KNetTheme.shapes.small),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        optionsControls.forEachIndexed { index, option ->
                            if (index > 0) VerticalDivider(
                                color = palette.border, modifier = Modifier.height(dimensions.buttonHeightCompact),
                            )
                            EditorSearchToggle(option, visible)
                        }
                    }
                } else {
                    KNetActionMenu(
                        items = optionsControls.map { ContextMenuItem(it.description, checked = it.checked, onClick = it.toggle) },
                        ownerKey = state,
                        enabled = visible,
                    ) { open ->
                        EditorSearchIconAction(
                            KNetIcons.More, strings.searchOptions, visible,
                            selected = optionsControls.any { it.checked }, onClick = open,
                        )
                    }
                }
                EditorSearchIconAction(KNetIcons.Close, strings.closeSearch, visible, outlined = false, onClick = onClose)
            }
        }

        if (isEditable) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorSearchField(
                    value = state.searchReplacement,
                    label = strings.replaceWith,
                    enabled = visible,
                    onValueChange = state::updateSearchReplacement,
                    onEnter = { previous ->
                        if (resultCount > 0) {
                            if (previous) onNavigate(true) else state.replaceActiveSearchMatch(state.searchReplacement)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                KNetButton(
                    onClick = { state.replaceActiveSearchMatch(state.searchReplacement) },
                    enabled = visible && resultCount > 0,
                    variant = ButtonVariant.Secondary,
                    size = ButtonSize.Compact,
                ) { Text(strings.replace, maxLines = 1, softWrap = false) }
                KNetButton(
                    onClick = { state.replaceAllSearchMatches(state.searchReplacement) },
                    enabled = visible && resultCount > 0,
                    variant = ButtonVariant.Secondary,
                    size = ButtonSize.Compact,
                ) { Text(strings.replaceAll, maxLines = 1, softWrap = false) }
            }
        }
    }
}

@Composable
private fun EditorSearchField(
    value: String,
    label: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    onEnter: (previous: Boolean) -> Unit,
    modifier: Modifier,
    showSearchIcon: Boolean = false,
    isError: Boolean = false,
) {
    KNetTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .semantics { contentDescription = label }
            .onPreviewKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown || event.key != Key.Enter) return@onPreviewKeyEvent false
                onEnter(event.isShiftPressed)
                true
            },
        config = InputFieldConfig(
            placeholder = label,
            showHoverPopupOnOverflow = false,
            inspectValue = false,
            fieldHeight = KNetTheme.dimensions.inputHeightCompact,
        ),
        state = InputFieldState(enabled = enabled, isError = isError),
        slots = InputFieldSlots(prefix = if (showSearchIcon) {
            {
                Icon(
                    KNetIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.padding(end = KNetTheme.spacing.xs).size(KNetTheme.dimensions.iconSizeSmall),
                    tint = KNetTheme.colors.textSecondary,
                )
            }
        } else null),
    )
}

private data class SearchToggle(val label: String, val description: String, val checked: Boolean, val toggle: () -> Unit)

@Composable
private fun EditorSearchToggle(option: SearchToggle, enabled: Boolean) {
    val palette = LocalCodeEditorPalette.current
    val colors = KNetTheme.colors
    val dimensions = KNetTheme.dimensions
    KNetTooltipHost(option.description, enabled = enabled) { interaction ->
        val hovered by interaction.collectIsHoveredAsState()
        val focused by interaction.collectIsFocusedAsState()
        val background = when {
            option.checked -> palette.accent.copy(alpha = 0.2f)
            hovered && enabled -> colors.interaction.hoverOverlay
            else -> palette.controlFill
        }
        Box(
            modifier = Modifier
                .size(dimensions.buttonHeightCompact)
                .background(background, KNetTheme.shapes.small)
                .then(if (focused) Modifier.border(dimensions.borderWidth, colors.borderFocused, KNetTheme.shapes.small) else Modifier)
                .semantics { contentDescription = option.description }
                .toggleable(
                    value = option.checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    interactionSource = interaction,
                    indication = null,
                    onValueChange = { option.toggle() },
                )
                .handCursor(enabled),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = option.label,
                color = if (option.checked) palette.accent else palette.secondaryText,
                style = KNetTheme.typography.caption,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun EditorSearchIconAction(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    outlined: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalCodeEditorPalette.current
    val dimensions = KNetTheme.dimensions
    val shape = KNetTheme.shapes.small
    KNetTooltipHost(description, enabled = enabled) { _ ->
        KNetIconButton(
            onClick = onClick,
            icon = icon,
            contentDescription = description,
            enabled = enabled,
            size = dimensions.buttonHeightCompact,
            tint = if (selected) palette.accent else palette.secondaryText,
            modifier = if (outlined) Modifier
                .background(if (selected) palette.accent.copy(alpha = 0.2f) else palette.controlFill, shape)
                .border(dimensions.borderWidth, palette.border, shape) else Modifier,
        )
    }
}
