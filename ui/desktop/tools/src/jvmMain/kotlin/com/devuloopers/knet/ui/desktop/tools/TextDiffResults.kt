package com.devuloopers.knet.ui.desktop.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import com.devuloopers.knet.ui.core.components.inspector.KNetInspectorDisclosure
import com.devuloopers.knet.ui.core.components.scrollbar.KNetHorizontalOverflow
import com.devuloopers.knet.ui.core.components.scrollbar.KNetVerticalScrollbar
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.core.foundation.time.KNetDateTime

@Composable
internal fun ComparisonMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(KNetTheme.spacing.md), contentAlignment = Alignment.Center) {
        Text(text, color = KNetTheme.colors.textMuted, style = KNetTheme.typography.bodySmall,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun TextDiffResults(comparison: TextComparison, changesOnly: Boolean) {
    val rows = remember(comparison, changesOnly) {
        if (changesOnly) comparison.rows.filterNot { it.change == Change.Same } else comparison.rows
    }
    ComparisonResults(showClaimColumn = false, empty = rows.isEmpty()) {
        items(rows) { row ->
            ComparisonRow {
                LineCell(row.original, tint(row.change, original = true), Modifier.weight(1f).fillMaxHeight())
                ColumnDivider()
                LineCell(row.modified, tint(row.change, original = false), Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
internal fun JwtDiffResults(comparison: JwtComparison, changesOnly: Boolean) {
    var showHeader by remember { mutableStateOf(true) }
    var showPayload by remember { mutableStateOf(true) }
    val header = remember(comparison, changesOnly) {
        if (changesOnly) comparison.header.filterNot { it.change == Change.Same } else comparison.header
    }
    val payload = remember(comparison, changesOnly) {
        if (changesOnly) comparison.payload.filterNot { it.change == Change.Same } else comparison.payload
    }
    ComparisonResults(showClaimColumn = true, empty = header.isEmpty() && payload.isEmpty()) {
        claimSection(JwtSection.Header, header, showHeader) { showHeader = !showHeader }
        claimSection(JwtSection.Payload, payload, showPayload) { showPayload = !showPayload }
    }
}

private fun LazyListScope.claimSection(section: JwtSection, rows: List<ClaimDiff>, expanded: Boolean, toggle: () -> Unit) {
    if (rows.isEmpty()) return
    item(key = section) {
        KNetInspectorDisclosure(section.title, expanded, toggle, Modifier.background(KNetTheme.colors.surfaceVariant))
    }
    if (expanded) items(rows, key = { section.name + "/" + it.name }) { claim ->
        ComparisonRow {
            CodeCell(AnnotatedString(claim.name), Modifier.weight(0.55f).fillMaxHeight())
            ColumnDivider()
            ClaimCell(claim.original, tint(claim.change, original = true), Modifier.weight(1f).fillMaxHeight())
            ColumnDivider()
            ClaimCell(claim.modified, tint(claim.change, original = false), Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun ComparisonResults(showClaimColumn: Boolean, empty: Boolean, rows: LazyListScope.() -> Unit) {
    val colors = KNetTheme.colors
    val dimensions = KNetTheme.dimensions
    val scroll = rememberLazyListState()
    Column(Modifier.fillMaxSize().background(colors.surface)
            .border(dimensions.borderWidth, colors.border)) {
        ComparisonRow(Modifier.background(colors.panelHeader).padding(end = dimensions.scrollbarWidth)) {
            if (showClaimColumn) {
                ResultHeading("Claim", Modifier.weight(0.55f))
                ColumnDivider()
            }
            ResultHeading("Original", Modifier.weight(1f))
            ColumnDivider()
            ResultHeading("Modified", Modifier.weight(1f))
        }
        if (!empty) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SelectionContainer {
                    LazyColumn(
                        state = scroll,
                        modifier = Modifier.fillMaxSize().padding(end = dimensions.scrollbarWidth),
                        content = rows,
                    )
                }
                KNetVerticalScrollbar(scroll, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun ComparisonRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), content = content)
}

@Composable
private fun ColumnDivider() {
    Box(Modifier.fillMaxHeight().width(KNetTheme.dimensions.dividerThickness).background(KNetTheme.colors.border))
}

@Composable
private fun ResultHeading(text: String, modifier: Modifier) {
    Text(text, modifier.padding(KNetTheme.spacing.sm), style = KNetTheme.typography.labelSmall,
        color = KNetTheme.colors.textSecondary, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

private data class DiffTint(val marker: String, val color: Color)

@Composable
private fun tint(change: Change, original: Boolean): DiffTint? = when {
    original && (change == Change.Changed || change == Change.Removed) -> DiffTint("−", KNetTheme.colors.semantic.error)
    !original && (change == Change.Changed || change == Change.Added) -> DiffTint("+", KNetTheme.colors.semantic.success)
    else -> null
}

@Composable
private fun LineCell(line: ComparedLine?, tint: DiffTint?, modifier: Modifier) {
    val spacing = KNetTheme.spacing
    val typography = KNetTheme.typography
    val background = if (line == null) KNetTheme.colors.surfaceVariant else tint?.color?.copy(alpha = 0.13f) ?: Color.Transparent
    Row(modifier.background(background).defaultMinSize(minHeight = KNetTheme.dimensions.tableRowHeight)) {
        Row(Modifier.width(KNetTheme.dimensions.comparisonLineGutterWidth)
            .padding(horizontal = spacing.sm, vertical = spacing.xxs), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(line?.number?.toString().orEmpty(), style = typography.codeSmall, color = KNetTheme.colors.textMuted,
                maxLines = 1, softWrap = false)
            if (tint != null) Text(tint.marker, style = typography.codeSmall, color = tint.color, maxLines = 1, softWrap = false)
        }
        if (line != null) {
            val rendered = remember(line, tint) {
                buildAnnotatedString {
                    append(line.text)
                    if (tint != null) line.changedSpans.forEach { span ->
                        addStyle(SpanStyle(background = tint.color.copy(alpha = 0.32f)), span.first, span.last + 1)
                    }
                }
            }
            CodeCell(rendered, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ClaimCell(value: ClaimValue?, tint: DiffTint?, modifier: Modifier) {
    val date = value?.date?.let(KNetDateTime::utcTimestamp)
    val rendered = remember(value, date, tint) {
        buildAnnotatedString {
            if (tint != null) append("${tint.marker} ")
            if (date != null) append("$date · ")
            append(value?.json?.toString() ?: "—")
        }
    }
    CodeCell(rendered, modifier.background(tint?.color?.copy(alpha = 0.13f) ?: Color.Transparent))
}

@Composable
private fun CodeCell(text: AnnotatedString, modifier: Modifier) {
    KNetHorizontalOverflow(modifier.padding(horizontal = KNetTheme.spacing.sm, vertical = KNetTheme.spacing.xxs)) {
        Text(text, color = KNetTheme.colors.textPrimary, style = KNetTheme.typography.codeSmall, maxLines = 1, softWrap = false)
    }
}
