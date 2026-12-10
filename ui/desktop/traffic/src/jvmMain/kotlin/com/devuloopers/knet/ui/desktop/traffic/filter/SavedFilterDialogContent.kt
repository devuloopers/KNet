package com.devuloopers.knet.ui.desktop.traffic.filter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import com.devuloopers.knet.application.contract.traffic.HttpVersionFilter
import com.devuloopers.knet.application.contract.traffic.MethodFilter
import com.devuloopers.knet.application.contract.traffic.SchemeFilter
import com.devuloopers.knet.application.contract.traffic.StatusFilter
import com.devuloopers.knet.application.contract.traffic.TrafficFilterCriteria
import com.devuloopers.knet.application.contract.traffic.TrafficTypeFilter
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.components.button.KNetIconButton
import com.devuloopers.knet.ui.core.components.dialog.KNetDialog
import com.devuloopers.knet.ui.core.components.dialog.KNetDialogLayout
import com.devuloopers.knet.ui.core.components.divider.HorizontalDivider
import com.devuloopers.knet.ui.core.components.drop.KNetScrollableDialogBody
import com.devuloopers.knet.ui.core.components.input.InputFieldConfig
import com.devuloopers.knet.ui.core.components.input.InputFieldState
import com.devuloopers.knet.ui.core.components.input.KNetTextField
import com.devuloopers.knet.ui.core.components.surface.KNetSurface
import com.devuloopers.knet.ui.core.foundation.icons.KNetIcons
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.traffic.model.label

/**
 * Lets the user name the [criteria] snapshot and preview its active filters before [onSave].
 * A rejected save leaves the name and preview available for correction.
 */
@Composable
internal fun SaveTrafficFilterDialog(
    criteria: TrafficFilterCriteria,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onClearError: () -> Unit,
    onSave: (String) -> Unit,
) {
    val spacing = KNetTheme.spacing
    val colors = KNetTheme.colors
    val dimensions = KNetTheme.dimensions
    val focusRequester = remember { FocusRequester() }
    var name by remember { mutableStateOf("") }
    val canSave = name.isNotBlank() && !saving
    val dismiss = { if (!saving) onDismiss() }
    val submit = { if (canSave) onSave(name.trim()) }

    KNetDialog(onDismissRequest = dismiss, layout = KNetDialogLayout.CompactPanel) {
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
        LaunchedEffect(error, saving) {
            if (error != null && !saving) focusRequester.requestFocus()
        }
        Column(
            Modifier.testTag("Save filter dialog").onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.key != Key.Escape) return@onPreviewKeyEvent false
                dismiss()
                true
            },
        ) {
            SavedFilterDialogHeader("Save current filters", "Close save filter dialog", !saving, dismiss)
            KNetScrollableDialogBody(Modifier.weight(1f, fill = false).padding(spacing.lg)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text("Filter name", color = colors.textSecondary, style = KNetTheme.typography.labelMedium)
                    KNetTextField(
                        name,
                        {
                            name = it
                            onClearError()
                        },
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).testTag("Saved filter name")
                            .semantics { contentDescription = "Filter name" }
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                                    submit()
                                    true
                                } else false
                            },
                        config = InputFieldConfig(supportingText = error),
                        state = InputFieldState(readOnly = saving, isError = error != null),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text("Filter criteria", color = colors.textSecondary, style = KNetTheme.typography.labelMedium)
                    KNetSurface(
                        Modifier.fillMaxWidth(),
                        color = colors.surfaceVariant,
                        shape = KNetTheme.shapes.small,
                        border = BorderStroke(dimensions.borderWidth, colors.border),
                    ) {
                        SavedFilterCriteria(criteria, Modifier.padding(spacing.md), showDefaults = false)
                    }
                }
            }
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.End),
            ) {
                KNetButton(dismiss, variant = ButtonVariant.Secondary, enabled = !saving) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
                KNetButton(submit, enabled = canSave, loading = saving) {
                    Text("Save preset", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** Shared title and close control for the saved filter panel dialogs. */
@Composable
internal fun SavedFilterDialogHeader(title: String, closeDescription: String, enabled: Boolean, onClose: () -> Unit) {
    val spacing = KNetTheme.spacing
    Row(
        Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title, Modifier.weight(1f), style = KNetTheme.typography.titleMedium, color = KNetTheme.colors.textPrimary,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        KNetIconButton(onClose, KNetIcons.Close, closeDescription, enabled = enabled)
    }
    HorizontalDivider()
}

/** Renders filter values in the same order in the manager and the save preview. */
@Composable
internal fun SavedFilterCriteria(criteria: TrafficFilterCriteria, modifier: Modifier = Modifier, showDefaults: Boolean = true) {
    val rows = listOf(
        "Search" to criteria.search.takeIf(String::isNotBlank),
        "Scheme" to criteria.scheme.takeUnless { it == SchemeFilter.ALL }?.name,
        "Type" to criteria.type.takeUnless { it == TrafficTypeFilter.ALL }?.label,
        "Method" to criteria.method.takeUnless { it == MethodFilter.ALL }?.label,
        "Status" to criteria.status.takeUnless { it == StatusFilter.ALL }?.label,
        "Version" to criteria.version.takeUnless { it == HttpVersionFilter.ALL }?.label,
    )
    val visibleRows = if (showDefaults) rows else rows.filter { it.second != null }
    val colors = KNetTheme.colors
    val style = KNetTheme.typography.bodyMedium
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KNetTheme.spacing.xs)) {
        if (visibleRows.isEmpty()) Text("All traffic", style = style, color = colors.textPrimary,
            maxLines = 1, softWrap = false)
        visibleRows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(0.28f), style = style, color = colors.textSecondary,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                Text(value ?: "Any", Modifier.weight(0.72f),
                    style = if (label == "Search" && value != null) style.copy(fontFamily = FontFamily.Monospace) else style,
                    color = colors.textPrimary, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
