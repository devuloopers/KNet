package com.devuloopers.knet.ui.desktop.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.devuloopers.knet.application.contract.tools.TextDiffMode
import com.devuloopers.knet.application.contract.tools.ToolsView
import com.devuloopers.knet.application.contract.tools.ToolsWorkspaceSnapshot
import com.devuloopers.knet.application.usecase.tools.ToolsWorkspaceSession
import com.devuloopers.knet.ui.core.components.button.ButtonSize
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.components.checkbox.KNetCheckbox
import com.devuloopers.knet.ui.core.components.divider.HorizontalDivider
import com.devuloopers.knet.ui.core.components.tabs.KNetTab
import com.devuloopers.knet.ui.core.components.tabs.KNetTabRow
import com.devuloopers.knet.ui.core.foundation.clipboard.readPlainText
import com.devuloopers.knet.ui.core.foundation.icons.KNetIcons
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.codeeditor.api.CodeEditorActions
import com.devuloopers.knet.ui.desktop.codeeditor.api.CodeEditorConfiguration
import com.devuloopers.knet.ui.desktop.codeeditor.api.CodeEditorHeaderConfiguration
import com.devuloopers.knet.ui.desktop.codeeditor.api.EditorMode
import com.devuloopers.knet.ui.desktop.codeeditor.api.KNetCodeEditor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_COMPARISON_CHARS = 256 * 1024
private const val EDIT_DEBOUNCE_MILLIS = 120L

private data class Analysis(val text: TextComparison, val jwt: JwtComparison?)

@Composable
internal fun TextDiffScreen(session: ToolsWorkspaceSession, state: ToolsWorkspaceSnapshot, modifier: Modifier = Modifier) {
    val original = state.draft.original
    val modified = state.draft.modified
    val hasInput = !state.draft.isEmpty
    val exceedsLimit = original.length > MAX_COMPARISON_CHARS || modified.length > MAX_COMPARISON_CHARS
    var inputGeneration by remember { mutableIntStateOf(0) }
    var analysis by remember(original, modified) { mutableStateOf<Analysis?>(null) }
    LaunchedEffect(original, modified) {
        if (!hasInput || exceedsLimit) return@LaunchedEffect
        delay(EDIT_DEBOUNCE_MILLIS)
        val compared = withContext(Dispatchers.Default) {
            Analysis(compareText(original, modified, coroutineContext.job), compareJwt(original, modified))
        }
        analysis = compared
    }

    val mode = if (analysis?.jwt != null) state.preferences.mode else TextDiffMode.Text
    val jwt = analysis?.jwt?.takeIf { mode == TextDiffMode.DecodedJwt }
    val changesOnly = state.preferences.changesOnly
    val spacing = KNetTheme.spacing
    val colors = KNetTheme.colors
    val dimensions = KNetTheme.dimensions
    BoxWithConstraints(modifier.fillMaxSize().background(colors.background)) {
        val inputHeight = minOf(dimensions.comparisonInputHeight, maxHeight * dimensions.comparisonInputHeightFraction)
        Column(Modifier.fillMaxSize().padding(horizontal = spacing.lg)) {
            Row(Modifier.fillMaxWidth().heightIn(min = dimensions.screenHeaderMinHeight),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                KNetButton({ session.selectView(ToolsView.Catalog) }, variant = ButtonVariant.Secondary) {
                    Icon(KNetIcons.Back, contentDescription = null, modifier = Modifier.size(dimensions.iconSizeMedium))
                    Spacer(Modifier.width(spacing.xs))
                    Text("Back to Tools", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                Text("Text Diff", Modifier.weight(1f), color = colors.textPrimary, style = KNetTheme.typography.titleMedium,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                KNetButton(
                    onClick = {
                        session.swapDraft()
                        inputGeneration++
                    },
                    variant = ButtonVariant.Secondary,
                    enabled = hasInput,
                ) { Text("Swap") }
                KNetButton(
                    onClick = {
                        session.clearDraft()
                        inputGeneration++
                    },
                    variant = ButtonVariant.Secondary,
                    enabled = hasInput || state.status.isProblem,
                ) { Text("Clear") }
            }

            key(inputGeneration) {
                Row(Modifier.fillMaxWidth().height(inputHeight), horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    DiffInput("Original", original, session::setOriginal, Modifier.weight(1f))
                    DiffInput("Modified", modified, session::setModified, Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = spacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                KNetTabRow(Modifier.weight(1f, fill = false)) {
                    KNetTab("Text", mode == TextDiffMode.Text, { session.selectMode(TextDiffMode.Text) })
                    if (analysis?.jwt != null) {
                        KNetTab("Decoded JWT", mode == TextDiffMode.DecodedJwt, { session.selectMode(TextDiffMode.DecodedJwt) })
                    }
                }
                val summary = jwt?.counts?.summary ?: analysis?.text?.counts?.summary
                if (summary != null) {
                    Text(summary, Modifier.padding(horizontal = spacing.sm),
                        style = KNetTheme.typography.labelSmall, color = colors.textPrimary,
                        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                KNetCheckbox(changesOnly, session::setChangesOnly,
                    Modifier.padding(start = spacing.md), label = "Changes only", enabled = analysis != null)
            }
            HorizontalDivider()
            key(mode, changesOnly) {
                Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = spacing.sm)) {
                    val compared = analysis
                    when {
                        exceedsLimit -> ComparisonMessage("Each input can contain up to 262,144 characters.")
                        !hasInput -> ComparisonMessage("Paste or type text to compare.")
                        compared == null -> ComparisonMessage("Comparing…")
                        jwt != null -> JwtDiffResults(jwt, changesOnly)
                        else -> TextDiffResults(compared.text, changesOnly)
                    }
                }
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().height(dimensions.statusBarHeight), verticalAlignment = Alignment.CenterVertically) {
                val status = if (jwt != null) {
                    val signature = if (jwt.signaturesDiffer) "Signatures differ" else "Signatures match"
                    "$signature · Unverified"
                } else if (analysis?.text?.bounded == true) "Large changed sections aligned by position" else ""
                Text(status, Modifier.weight(1f), style = KNetTheme.typography.caption, color = colors.textMuted,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                Text(state.status.label(hasInput), style = KNetTheme.typography.caption,
                    color = if (state.status.isProblem) colors.semantic.warning else colors.textMuted,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun DiffInput(title: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val colors = KNetTheme.colors
    val spacing = KNetTheme.spacing
    val fieldName = "$title text"
    Column(modifier.fillMaxHeight().background(colors.surface, KNetTheme.shapes.small)
        .border(KNetTheme.dimensions.borderWidth, colors.border, KNetTheme.shapes.small)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = spacing.sm, vertical = spacing.xxs),
            verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), color = colors.textPrimary, style = KNetTheme.typography.labelSmall,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            KNetButton(
                onClick = { scope.launch { clipboard.readPlainText()?.let(onChange) } },
                modifier = Modifier.semantics { contentDescription = "Paste $fieldName" },
                variant = ButtonVariant.Secondary, size = ButtonSize.Compact,
            ) { Text("Paste") }
        }
        KNetCodeEditor(
            code = value,
            configuration = CodeEditorConfiguration(
                mode = EditorMode.Editable,
                isFoldingEnabled = false,
                isWordWrapEnabled = false,
                header = CodeEditorHeaderConfiguration(showLineCount = false, showFoldActions = false),
            ),
            actions = CodeEditorActions(onTextChange = onChange),
            modifier = Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = fieldName },
        )
    }
}
