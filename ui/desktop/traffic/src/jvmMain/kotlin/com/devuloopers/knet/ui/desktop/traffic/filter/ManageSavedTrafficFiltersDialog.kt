package com.devuloopers.knet.ui.desktop.traffic.filter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterId
import com.devuloopers.knet.application.contract.traffic.TrafficFilterCriteria
import com.devuloopers.knet.ui.core.components.button.ButtonDefaults
import com.devuloopers.knet.ui.core.components.button.ButtonSize
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.components.dialog.KNetDialog
import com.devuloopers.knet.ui.core.components.dialog.KNetDialogLayout
import com.devuloopers.knet.ui.core.components.divider.HorizontalDivider
import com.devuloopers.knet.ui.core.components.divider.VerticalDivider
import com.devuloopers.knet.ui.core.components.drop.KNetScrollableDialogBody
import com.devuloopers.knet.ui.core.components.dropdown.KNetDropdown
import com.devuloopers.knet.ui.core.components.dropdown.KNetDropdownSize
import com.devuloopers.knet.ui.core.components.input.InputFieldConfig
import com.devuloopers.knet.ui.core.components.input.InputFieldState
import com.devuloopers.knet.ui.core.components.input.KNetTextField
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme

/** The manager's catalog operations, bound to the host's existing persistence workflow. */
internal data class SavedTrafficFilterManagerActions(
    /** Dismisses the manager. */ val close: () -> Unit,
    /** Clears the last validation or storage error. */ val clearError: () -> Unit,
    /** Saves a new name for the selected preset. */ val rename: (SavedTrafficFilterId, String) -> Unit,
    /** Replaces the selected preset's criteria with the current tab's criteria. */ val update: (SavedTrafficFilterId) -> Unit,
    /** Opens confirmation for deleting the selected preset. */ val delete: (SavedTrafficFilter) -> Unit,
)

/**
 * Shows the selected preset beside its catalog on wide surfaces. Narrow surfaces use a selector.
 * Selection and the unsaved rename draft belong to the dialog, while [actions] own durable edits.
 */
@Composable
internal fun ManageSavedTrafficFiltersDialog(
    presets: List<SavedTrafficFilter>,
    initialSelection: SavedTrafficFilterId?,
    currentFilters: TrafficFilterCriteria,
    saving: Boolean,
    error: String?,
    actions: SavedTrafficFilterManagerActions,
) {
    val dimensions = KNetTheme.dimensions
    val spacing = KNetTheme.spacing
    val colors = KNetTheme.colors
    var selection by remember(initialSelection) { mutableStateOf(initialSelection) }
    val preset = presets.firstOrNull { it.id == selection } ?: presets.firstOrNull()
    // A successful rename updates the committed name. A rejected rename keeps the draft open.
    var draft by remember(preset?.id, preset?.name) { mutableStateOf<String?>(null) }
    val renaming = draft != null

    fun cancelRename() {
        draft = null
        actions.clearError()
    }

    fun select(next: SavedTrafficFilter) {
        selection = next.id
        actions.clearError()
    }

    KNetDialog(
        onDismissRequest = {
            if (!saving) {
                if (renaming) cancelRename() else actions.close()
            }
        },
        layout = KNetDialogLayout.Panel,
    ) {
        Column(Modifier.testTag("Saved filter manager")) {
            SavedFilterDialogHeader("Manage saved filters", "Close saved filter manager", !saving, actions.close)
            if (preset == null) {
                Text("No saved filters", Modifier.padding(spacing.lg), color = colors.textSecondary,
                    style = KNetTheme.typography.bodyMedium)
            } else {
                val startRename = {
                    actions.clearError()
                    draft = preset.name
                }
                val renderDetails: @Composable (Boolean) -> Unit = { showTitle ->
                    SavedFilterDetails(
                        preset = preset,
                        draft = draft,
                        saving = saving,
                        error = error,
                        showTitle = showTitle,
                        onStartRename = startRename,
                        onNameChange = { draft = it; actions.clearError() },
                        onCancelRename = ::cancelRename,
                        onSaveName = { actions.rename(preset.id, it) },
                    )
                }
                val renderActions: @Composable () -> Unit = {
                    SavedFilterActions(
                        enabled = !saving && !renaming,
                        canUpdate = preset.criteria != currentFilters,
                        onUpdate = { actions.update(preset.id) },
                        onDelete = { actions.delete(preset) },
                    )
                }
                BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                    val minimumDetail = dimensions.managerDialogDetailMinWidth * LocalDensity.current.fontScale.coerceAtLeast(1f)
                    if (maxWidth >= dimensions.managerDialogListWidth + minimumDetail + dimensions.dividerThickness) {
                        Row(Modifier.fillMaxWidth().height(dimensions.managerDialogBodyHeight)) {
                            KNetScrollableDialogBody(Modifier.width(dimensions.managerDialogListWidth).fillMaxHeight()) {
                                SavedFilterList(presets, preset.id, enabled = !saving && !renaming, onSelect = ::select)
                            }
                            VerticalDivider(thickness = dimensions.dividerThickness)
                            Column(Modifier.weight(1f).fillMaxHeight()) {
                                KNetScrollableDialogBody(Modifier.weight(1f)) { renderDetails(true) }
                                renderActions()
                            }
                        }
                    } else {
                        KNetScrollableDialogBody {
                            Row(
                                Modifier.fillMaxWidth().padding(start = spacing.lg, end = spacing.lg, top = spacing.lg),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                KNetDropdown(
                                    selectedItem = preset,
                                    items = presets,
                                    onItemSelected = ::select,
                                    modifier = Modifier.weight(1f).testTag("Saved filter selector"),
                                    enabled = !saving && !renaming,
                                    size = KNetDropdownSize.Compact,
                                    itemText = SavedTrafficFilter::name,
                                )
                                if (!renaming) RenameButton(startRename, saving)
                            }
                            renderDetails(false)
                            renderActions()
                        }
                    }
                }
            }
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm),
                horizontalArrangement = Arrangement.End,
            ) {
                KNetButton(actions.close, variant = ButtonVariant.Secondary, size = ButtonSize.Compact,
                    enabled = !saving) { Text("Done", maxLines = 1, softWrap = false) }
            }
        }
    }
}

@Composable
private fun SavedFilterList(
    presets: List<SavedTrafficFilter>,
    selectedId: SavedTrafficFilterId,
    enabled: Boolean,
    onSelect: (SavedTrafficFilter) -> Unit,
) {
    val colors = KNetTheme.colors
    val dimensions = KNetTheme.dimensions
    val spacing = KNetTheme.spacing
    Column(Modifier.fillMaxWidth().selectableGroup().testTag("Saved filter list")) {
        presets.forEach { preset ->
            key(preset.id) {
                val isSelected = preset.id == selectedId
                Row(
                    Modifier.fillMaxWidth().height(dimensions.managerTableRowHeight)
                        .background(if (isSelected) colors.interaction.selectedOverlay else Color.Transparent)
                        .selectable(isSelected, enabled = enabled, role = Role.Tab, onClick = { onSelect(preset) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(dimensions.borderWidth * 2).fillMaxHeight()
                        .background(if (isSelected) colors.accent else Color.Transparent))
                    Text(
                        preset.name, Modifier.padding(horizontal = spacing.md), style = KNetTheme.typography.bodyMedium,
                        color = if (isSelected) colors.textPrimary else colors.textSecondary,
                        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SavedFilterDetails(
    preset: SavedTrafficFilter,
    draft: String?,
    saving: Boolean,
    error: String?,
    showTitle: Boolean,
    onStartRename: () -> Unit,
    onNameChange: (String) -> Unit,
    onCancelRename: () -> Unit,
    onSaveName: (String) -> Unit,
) {
    val spacing = KNetTheme.spacing
    val colors = KNetTheme.colors
    Column(Modifier.fillMaxWidth().padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        if (draft != null) {
            InlinePresetName(
                name = draft, original = preset.name, saving = saving, invalid = error != null,
                onChange = onNameChange, onCancel = onCancelRename, onSave = onSaveName,
            )
        } else if (showTitle) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically) {
                Text(
                    preset.name, Modifier.weight(1f), style = KNetTheme.typography.titleMedium,
                    color = colors.textPrimary, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
                RenameButton(onStartRename, saving)
            }
        }
        error?.let {
            Text(it, color = colors.semantic.error, style = KNetTheme.typography.bodySmall)
        }
        HorizontalDivider()
        SavedFilterCriteria(preset.criteria)
    }
}

@Composable
private fun RenameButton(onRename: () -> Unit, saving: Boolean) {
    KNetButton(onRename, variant = ButtonVariant.Secondary, size = ButtonSize.Compact,
        enabled = !saving) { Text("Rename", maxLines = 1, softWrap = false) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedFilterActions(enabled: Boolean, canUpdate: Boolean, onUpdate: () -> Unit, onDelete: () -> Unit) {
    val spacing = KNetTheme.spacing
    FlowRow(
        Modifier.fillMaxWidth().padding(start = spacing.lg, end = spacing.lg, bottom = spacing.lg),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        val deleteColors = ButtonDefaults.colors(ButtonVariant.Secondary).copy(contentColor = KNetTheme.colors.semantic.error)
        KNetButton(onDelete, variant = ButtonVariant.Secondary, size = ButtonSize.Compact,
            colors = deleteColors, enabled = enabled) {
            Text("Delete preset", maxLines = 1, softWrap = false)
        }
        KNetButton(onUpdate, size = ButtonSize.Compact, enabled = enabled && canUpdate) {
            Text("Update from current tab", maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun InlinePresetName(
    name: String,
    original: String,
    saving: Boolean,
    invalid: Boolean,
    onChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: (String) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val trimmed = name.trim()
    val canSave = !saving && trimmed.isNotEmpty() && trimmed != original
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KNetTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KNetTextField(
            name, onChange,
            Modifier.weight(1f).focusRequester(focusRequester).testTag("Rename filter name").onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Enter, Key.NumPadEnter -> {
                        if (canSave) onSave(trimmed)
                        true
                    }
                    Key.Escape -> {
                        if (!saving) onCancel()
                        true
                    }
                    else -> false
                }
            },
            config = InputFieldConfig(placeholder = "Filter name", autoSelectAllOnFocus = true),
            state = InputFieldState(enabled = !saving, isError = invalid),
        )
        KNetButton(onCancel, variant = ButtonVariant.Secondary, size = ButtonSize.Compact,
            enabled = !saving) { Text("Cancel", maxLines = 1, softWrap = false) }
        KNetButton({ onSave(trimmed) }, size = ButtonSize.Compact, enabled = canSave, loading = saving) {
            Text("Save", maxLines = 1, softWrap = false)
        }
    }
}
