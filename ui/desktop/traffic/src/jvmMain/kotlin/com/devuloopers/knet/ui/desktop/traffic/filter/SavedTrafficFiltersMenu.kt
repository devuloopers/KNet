package com.devuloopers.knet.ui.desktop.traffic.filter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import com.devuloopers.knet.application.contract.traffic.HttpVersionFilter
import com.devuloopers.knet.application.contract.traffic.MethodFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChange
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChangeResult
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterId
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterProblem
import com.devuloopers.knet.application.contract.traffic.SchemeFilter
import com.devuloopers.knet.application.contract.traffic.StatusFilter
import com.devuloopers.knet.application.contract.traffic.TrafficFilterCriteria
import com.devuloopers.knet.application.contract.traffic.TrafficTypeFilter
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.components.dialog.KNetDialog
import com.devuloopers.knet.ui.core.components.drop.KNetScrollableDialogBody
import com.devuloopers.knet.ui.core.components.dropdown.KNetActionDropdown
import com.devuloopers.knet.ui.core.components.menu.ContextMenuItem
import com.devuloopers.knet.ui.core.foundation.icons.KNetIcons
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.traffic.model.TrafficTabFilters
import com.devuloopers.knet.ui.desktop.traffic.model.label
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Host bindings for profile storage and the selected Traffic tab. */
data class SavedTrafficFilterActions(
    /** Loads committed presets through the host's application boundary. */
    val load: suspend () -> List<SavedTrafficFilter>,
    /** Commits a single catalog edit and returns its result. */
    val change: suspend (SavedTrafficFilterChange) -> SavedTrafficFilterChangeResult,
    /** Replaces the working filters for the tab that opened the menu. */
    val apply: (TrafficTabFilters) -> Unit,
)

/**
 * Displays and edits the profile's shared presets. [tabKey] identifies the active Traffic tab so
 * menus, dialogs and pending edits close when the tab changes, while the catalog stays available.
 */
@Composable
fun SavedTrafficFiltersMenu(filters: TrafficTabFilters, actions: SavedTrafficFilterActions, tabKey: Any? = null) {
    var catalog by remember { mutableStateOf<List<SavedTrafficFilter>?>(null) }
    key(tabKey) {
        SavedTrafficFiltersForTab(filters, actions, catalog, onCatalogChanged = { catalog = it })
    }
}

@Composable
private fun SavedTrafficFiltersForTab(
    filters: TrafficTabFilters,
    actions: SavedTrafficFilterActions,
    catalog: List<SavedTrafficFilter>?,
    onCatalogChanged: (List<SavedTrafficFilter>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var loading by remember(expanded) { mutableStateOf(expanded) }
    var loadFailed by remember(expanded) { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<PresetDialog?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Refresh on open. A restored tab can resolve its applied name before the first menu opening.
    val hasPreset = filters.presetId != null
    LaunchedEffect(expanded, hasPreset) {
        if (!expanded && (!hasPreset || catalog != null)) return@LaunchedEffect
        try {
            onCatalogChanged(actions.load())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadFailed = true
        } finally {
            loading = false
        }
    }

    fun show(next: PresetDialog?) {
        error = null
        dialog = next
    }

    fun commit(change: SavedTrafficFilterChange, afterSave: PresetDialog?) {
        if (saving) return
        saving = true
        error = null
        scope.launch {
            try {
                when (val result = actions.change(change)) {
                    is SavedTrafficFilterChangeResult.Saved -> {
                        onCatalogChanged(result.presets)
                        show(afterSave)
                    }
                    is SavedTrafficFilterChangeResult.Rejected -> error = result.problem.message
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Could not save changes to Traffic filters."
            } finally {
                saving = false
            }
        }
    }

    val appliedPreset = catalog?.firstOrNull { it.id == filters.presetId && it.criteria == filters.criteria }
    val available = catalog.takeUnless { loading || loadFailed }
    val hasActiveFilters = filters.criteria.copy(search = filters.criteria.search.trim()) != TrafficFilterCriteria()
    val items = when {
        loadFailed -> listOf(ContextMenuItem("Could not load saved filters", enabled = false) {})
        available == null -> listOf(ContextMenuItem("Loading saved filters…", enabled = false) {})
        available.isEmpty() -> listOf(ContextMenuItem("No saved filters", enabled = false) {})
        else -> available.map { preset ->
            ContextMenuItem(preset.name, supportingText = preset.criteria.summary, checked = preset.id == appliedPreset?.id) {
                actions.apply(TrafficTabFilters(preset.criteria, preset.id))
            }
        }
    }
    KNetActionDropdown(
        label = appliedPreset?.name ?: "Saved filters",
        highlighted = appliedPreset != null,
        items = items,
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.testTag("Saved filters dropdown"),
        header = ContextMenuItem(
            "Save current filters…",
            icon = KNetIcons.Add,
            enabled = available != null && hasActiveFilters,
            disabledHint = if (hasActiveFilters) null else "Enter a search or choose a filter to save a preset",
        ) {
            show(PresetDialog.Name(filters.criteria))
        },
        footer = listOf(
            ContextMenuItem("Manage saved filters…", enabled = !available.isNullOrEmpty()) {
                show(PresetDialog.Manage(filters.presetId))
            },
            ContextMenuItem("Reset filters", enabled = filters != TrafficTabFilters()) {
                actions.apply(TrafficTabFilters())
            },
        ),
    )

    val presented = dialog ?: return
    key(presented) {
        when (presented) {
            is PresetDialog.Manage -> ManageSavedTrafficFiltersDialog(
                presets = catalog.orEmpty(),
                initialSelection = presented.selection,
                currentFilters = filters.criteria,
                saving = saving,
                error = error,
                actions = SavedTrafficFilterManagerActions(
                    close = { show(null) },
                    clearError = { error = null },
                    rename = { id, name -> commit(SavedTrafficFilterChange.Rename(id, name), presented) },
                    update = { id -> commit(SavedTrafficFilterChange.Update(id, filters.criteria), presented) },
                    delete = { show(PresetDialog.ConfirmDelete(it)) },
                ),
            )
            is PresetDialog.Name -> SaveTrafficFilterDialog(
                criteria = presented.criteria,
                saving = saving,
                error = error,
                onDismiss = { show(null) },
                onClearError = { error = null },
                onSave = { name -> commit(SavedTrafficFilterChange.Create(name, presented.criteria), null) },
            )
            is PresetDialog.ConfirmDelete -> PresetDialogBody(
                title = "Delete saved filter?",
                saving = saving,
                error = error,
                onDismiss = { show(PresetDialog.Manage(presented.preset.id)) },
            ) {
                Text(presented.preset.name, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                PresetDialogButtons(
                    action = "Delete",
                    variant = ButtonVariant.Danger,
                    saving = saving,
                    onCancel = { show(PresetDialog.Manage(presented.preset.id)) },
                    onConfirm = { commit(SavedTrafficFilterChange.Delete(presented.preset.id), PresetDialog.Manage(null)) },
                )
            }
        }
    }
}

@Composable
private fun PresetDialogBody(
    title: String,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    KNetDialog(onDismissRequest = { if (!saving) onDismiss() }, title = title) {
        KNetScrollableDialogBody {
            content()
            error?.let { Text(it, color = KNetTheme.colors.semantic.error, style = KNetTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun PresetDialogButtons(
    action: String,
    variant: ButtonVariant,
    saving: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    enabled: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KNetTheme.spacing.sm, androidx.compose.ui.Alignment.End)) {
        KNetButton(onCancel, variant = ButtonVariant.Secondary, enabled = !saving) { Text("Cancel") }
        KNetButton(onConfirm, variant = variant, loading = saving, enabled = enabled) { Text(action) }
    }
}

private val TrafficFilterCriteria.summary: String
    get() = buildList {
        if (search.isNotBlank()) add(search)
        if (scheme != SchemeFilter.ALL) add(scheme.name)
        if (type != TrafficTypeFilter.ALL) add(type.label)
        if (method != MethodFilter.ALL) add(method.label)
        if (status != StatusFilter.ALL) add(status.label)
        if (version != HttpVersionFilter.ALL) add(version.label)
    }.joinToString(" · ").ifEmpty { "All traffic" }

private val SavedTrafficFilterProblem.message: String
    get() = when (this) {
        SavedTrafficFilterProblem.EMPTY_NAME -> "Enter a filter name."
        SavedTrafficFilterProblem.DUPLICATE_NAME -> "A saved filter already uses that name."
        SavedTrafficFilterProblem.MISSING_PRESET -> "This saved filter was removed. Reopen the menu to refresh the list."
    }

private sealed interface PresetDialog {
    data class Manage(val selection: SavedTrafficFilterId?) : PresetDialog
    data class Name(val criteria: TrafficFilterCriteria) : PresetDialog
    data class ConfirmDelete(val preset: SavedTrafficFilter) : PresetDialog
}
