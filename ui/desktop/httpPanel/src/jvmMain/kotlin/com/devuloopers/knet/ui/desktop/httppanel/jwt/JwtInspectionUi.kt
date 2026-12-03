package com.devuloopers.knet.ui.desktop.httppanel.jwt

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.devuloopers.knet.engine.formatter.jwt.JwtDateClaim
import com.devuloopers.knet.engine.formatter.jwt.JwtDecoder
import com.devuloopers.knet.engine.formatter.jwt.JwtInspection
import com.devuloopers.knet.ui.core.components.button.ButtonSize
import com.devuloopers.knet.ui.core.components.button.ButtonVariant
import com.devuloopers.knet.ui.core.components.button.KNetButton
import com.devuloopers.knet.ui.core.components.button.KNetCopyButton
import com.devuloopers.knet.ui.core.components.button.KNetIconButton
import com.devuloopers.knet.ui.core.components.dialog.KNetDialog
import com.devuloopers.knet.ui.core.components.input.InputFieldConfig
import com.devuloopers.knet.ui.core.components.input.KNetTextField
import com.devuloopers.knet.ui.core.components.inspection.TextInspectionHost
import com.devuloopers.knet.ui.core.components.inspection.TextInspector
import com.devuloopers.knet.ui.core.components.inspection.TextPreview
import com.devuloopers.knet.ui.core.components.inspection.inspectionPreviewMaxHeight
import com.devuloopers.knet.ui.core.components.scrollbar.KNetVerticalScrollbar
import com.devuloopers.knet.ui.core.components.scrollbar.rememberVerticalScrollbarGutter
import com.devuloopers.knet.ui.core.foundation.icons.KNetIcons
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.core.foundation.time.KNetDateTime
import com.devuloopers.knet.ui.desktop.codeeditor.api.highlightJsonLine
import com.devuloopers.knet.ui.desktop.codeeditor.theme.CodeEditorSemanticColors
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.delay

/** Provides local JWT inspection and a transient selection dialog to an HTTP workspace. */
@Composable
fun JwtInspectionHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var selected by remember { mutableStateOf<String?>(null) }
    val inspector = remember { JwtTextInspector { selected = it } }
    TextInspectionHost(inspector, modifier, content)
    selected?.let { text ->
        JwtDecoderDialog(initial = text, onDismissRequest = { selected = null })
    }
}

/**
 * Opens the local paste decoder over its host. The token and decoded result are scoped to the dialog.
 *
 * @param initial Optional preselected token or Bearer value.
 * @param onDismissRequest Closes the dialog and removes its contents.
 */
@Composable
fun JwtDecoderDialog(initial: String = "", onDismissRequest: () -> Unit) {
    val maxHeight = inspectionPreviewMaxHeight()
    KNetDialog(onDismissRequest = onDismissRequest) {
        val inputFocus = remember { FocusRequester() }
        LaunchedEffect(inputFocus) { inputFocus.requestFocus() }
        Column(
            modifier = Modifier.onPreviewKeyEvent { event ->
                if (event.key != Key.Escape || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                onDismissRequest()
                true
            },
            verticalArrangement = Arrangement.spacedBy(KNetTheme.spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "JWT decoder",
                    modifier = Modifier.weight(1f),
                    style = KNetTheme.typography.titleMedium,
                    color = KNetTheme.colors.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                KNetIconButton(onDismissRequest, KNetIcons.Close, "Close JWT decoder")
            }
            JwtDecoderForm(initial, maxHeight, Modifier.focusRequester(inputFocus))
        }
    }
}

internal class JwtTextInspector(private val select: (String) -> Unit) : TextInspector {
    override val selectionLabel = "Decode selected text as JWT"
    override fun openSelection(text: String) = select(text)

    override fun previews(text: String, fieldName: String?): List<TextPreview> {
        if (text.length > JwtDecoder.MAX_TOKEN_LENGTH + 16 || '.' !in text) return emptyList()
        val cookie = fieldName.equals("Cookie", true) || fieldName.equals("Set-Cookie", true)
        val ranges = if (cookie && '=' in text) cookieValues(text, fieldName.equals("Set-Cookie", true))
            else listOf(text.indices)
        return ranges.mapNotNull { range ->
            val value = text.substring(range).trim()
            val result = JwtDecoder.inspect(value) as? JwtInspection.Signed ?: return@mapNotNull null
            val token = if (value.startsWith("Bearer ", true)) value.substring(7).trimStart() else value
            val start = text.indexOf(token, range.first)
            TextPreview(start until start + token.length) { JwtCard(result) }
        }
    }

    private fun cookieValues(text: String, response: Boolean): List<IntRange> = buildList {
        var start = 0
        while (start < text.length) {
            val end = text.indexOf(';', start).let { if (it < 0) text.length else it }
            var equals = start
            while (equals < end && text[equals] != '=') equals++
            if (equals in start until end) {
                var from = equals + 1
                var until = end
                while (from < until && text[from].isWhitespace()) from++
                while (until > from && text[until - 1].isWhitespace()) until--
                if (until - from >= 2 && text[from] == '"' && text[until - 1] == '"') { from++; until-- }
                add(from until until)
            }
            if (response) break
            start = end + 1
        }
    }
}

/** Standalone local paste surface. Input and results live only while this screen is composed. */
@Composable
fun JwtDecoderScreen(modifier: Modifier = Modifier) {
    Column(modifier.padding(KNetTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(KNetTheme.spacing.md)) {
        Text("JWT decoder", style = KNetTheme.typography.heading, color = KNetTheme.colors.textPrimary)
        JwtDecoderForm("", inspectionPreviewMaxHeight())
    }
}

@Composable
private fun JwtDecoderForm(initial: String, maxPreviewHeight: Dp, inputModifier: Modifier = Modifier) {
    var text by remember(initial) { mutableStateOf(initial) }
    val result = remember(text) { JwtDecoder.inspect(text) }
    Column(Modifier.widthIn(max = KNetTheme.dimensions.dialogWidthLarge).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(KNetTheme.spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KNetTheme.spacing.sm)) {
            // A large selection can exceed the inspection budget. Keep it out of the single-line layout.
            KNetTextField(if (result == JwtInspection.TooLarge) "" else text, { text = it }, Modifier.weight(1f).then(inputModifier),
                config = InputFieldConfig(placeholder = "Paste a JWT or Bearer token", showHoverPopupOnOverflow = false))
            KNetButton(onClick = { text = "" }, enabled = text.isNotEmpty()) { Text("Clear") }
        }
        if (result == JwtInspection.TooLarge || text.isNotBlank()) when (result) {
            is JwtInspection.Signed -> JwtCard(result, Modifier.heightIn(max = maxPreviewHeight))
            else -> Text(when (result) {
                JwtInspection.Encrypted -> "Encrypted JWT. A decryption key is required to read the claims."
                JwtInspection.Unsigned -> "Unsigned JWT. This decoder previews signed tokens."
                JwtInspection.TooLarge -> "This value exceeds the 64 KiB token preview limit."
                else -> "No readable JWT claims found."
            }, style = KNetTheme.typography.bodySmall, color = KNetTheme.colors.textSecondary)
        }
    }
}

@Composable
private fun JwtCard(result: JwtInspection.Signed, modifier: Modifier = Modifier) = key(result) {
    val colors = KNetTheme.colors
    val spacing = KNetTheme.spacing
    val shape = KNetTheme.shapes.large
    var headerExpanded by remember { mutableStateOf(true) }
    var payloadExpanded by remember { mutableStateOf(true) }
    val header = remember { result.header.lines() }
    val payload = remember { result.payload.lines() }
    val listState = rememberLazyListState()
    val scrollbarGutter = rememberVerticalScrollbarGutter(listState)
    val syntax = remember(colors) {
        CodeEditorSemanticColors(property = colors.accent, string = colors.textPrimary,
            number = colors.semantic.info, boolean = colors.semantic.warning, separator = colors.textMuted)
    }
    Column(
        modifier.widthIn(max = KNetTheme.dimensions.dialogWidthMedium).fillMaxWidth()
            .clip(shape).background(colors.surfaceVariant).border(KNetTheme.dimensions.borderWidth, colors.border, shape),
    ) {
        JwtPreviewTitle()
        Box {
            SelectionContainer {
                LazyColumn(state = listState, contentPadding = PaddingValues(
                    start = spacing.md, end = maxOf(spacing.md, scrollbarGutter), bottom = spacing.md)) {
                    item(key = "dates") { JwtExpirySummary(result.dates) }
                    jwtSection("Payload", result.payload, payload, syntax, payloadExpanded, { payloadExpanded = !payloadExpanded })
                    jwtSection("Header", result.header, header, syntax, headerExpanded, { headerExpanded = !headerExpanded }, result.algorithm)
                }
            }
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                KNetVerticalScrollbar(listState, Modifier.fillMaxHeight().semantics { contentDescription = "Scroll JWT preview" })
            }
        }
    }
}

@Composable
private fun JwtPreviewTitle() {
    val colors = KNetTheme.colors
    val spacing = KNetTheme.spacing
    val warning = colors.semantic.warning
    val badgeShape = KNetTheme.shapes.medium
    Row(Modifier.fillMaxWidth().padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Icon(Icons.Default.DataObject, null, Modifier.size(KNetTheme.dimensions.iconSizeLarge), tint = colors.accent)
        Text("JWT preview", Modifier.weight(1f), style = KNetTheme.typography.titleMedium, color = colors.textPrimary,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Signature not verified", Modifier.background(warning.copy(alpha = 0.08f), badgeShape)
            .border(KNetTheme.dimensions.borderWidth, warning.copy(alpha = 0.45f), badgeShape)
            .padding(horizontal = spacing.sm, vertical = spacing.xxs),
            style = KNetTheme.typography.labelSmall, color = warning)
    }
}

@Composable
private fun JwtExpirySummary(dates: Map<JwtDateClaim, Instant?>) {
    val colors = KNetTheme.colors
    val spacing = KNetTheme.spacing
    val expiry = dates[JwtDateClaim.Expiration]
    val now by produceState(Clock.System.now(), expiry) {
        if (expiry != null) while (true) {
            value = Clock.System.now()
            delay(1000)
        }
    }
    val expired = expiry != null && now >= expiry
    Row(Modifier.padding(top = spacing.xs, bottom = spacing.sm), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Icon(KNetIcons.Schedule, null, Modifier.size(KNetTheme.dimensions.iconSizeMedium),
            tint = if (expired) colors.semantic.error else colors.textSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(expiryLabel(dates, now), style = KNetTheme.typography.labelMedium,
                color = if (expired) colors.semantic.error else colors.textPrimary)
            for ((claim, date) in dates) {
                if (claim == JwtDateClaim.Expiration && date == null) continue
                if (claim != JwtDateClaim.Expiration) {
                    Text(if (claim == JwtDateClaim.IssuedAt) "Issued at" else "Not before",
                        Modifier.padding(top = spacing.xs), style = KNetTheme.typography.labelMedium, color = colors.textPrimary)
                }
                if (date == null) JwtDateText("Invalid timestamp") else JwtTimestampRows(date)
            }
        }
    }
}

@Composable
private fun JwtTimestampRows(date: Instant) {
    val timestamps = remember(date) { KNetDateTime.displayTimestamps(date) }
    val local = timestamps.local
    Row(horizontalArrangement = Arrangement.spacedBy(KNetTheme.spacing.sm)) {
        Column {
            JwtDateText(if (local == null) "Local / UTC" else "UTC")
            if (local != null) JwtDateText("Local")
        }
        Column(Modifier.weight(1f, fill = false)) {
            JwtDateText(timestamps.utc)
            if (local != null) JwtDateText(local)
        }
    }
}

@Composable
private fun JwtDateText(text: String) {
    Text(text, style = KNetTheme.typography.bodySmall, color = KNetTheme.colors.textSecondary,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

private fun LazyListScope.jwtSection(
    label: String, text: String, lines: List<String>, syntax: CodeEditorSemanticColors,
    expanded: Boolean, onToggle: () -> Unit, algorithm: String? = null,
) {
    item(key = label) {
        val spacing = KNetTheme.spacing
        val colors = KNetTheme.colors
        DisableSelection {
            HorizontalDivider(Modifier.padding(top = spacing.xs), color = colors.border)
            Row(Modifier.fillMaxWidth().padding(vertical = spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                KNetButton(onClick = onToggle, variant = ButtonVariant.Ghost, size = ButtonSize.Compact,
                    modifier = Modifier.weight(1f).semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Icon(if (expanded) KNetIcons.ChevronDown else KNetIcons.ChevronRight, null,
                            Modifier.size(KNetTheme.dimensions.iconSizeSmall), tint = colors.textSecondary)
                        Text(label, style = KNetTheme.typography.labelMedium, color = colors.textPrimary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (algorithm != null) Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                            Text(algorithm, style = KNetTheme.typography.codeSmall,
                                color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                KNetCopyButton(textToCopy = text, contentDescription = "Copy JWT ${label.lowercase()}",
                    label = "Copy", size = KNetTheme.dimensions.iconSizeSmall)
            }
        }
    }
    if (!expanded) return
    items(lines.size, key = { "$label-$it" }) { index ->
        val spacing = KNetTheme.spacing
        val shapes = KNetTheme.shapes
        val shape = when {
            lines.size == 1 -> shapes.medium
            index == 0 -> shapes.medium.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)
            index == lines.lastIndex -> shapes.medium.copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize)
            else -> shapes.none
        }
        val line = lines[index]
        Text(remember(line, syntax) { highlightJsonLine(line, syntax) },
            Modifier.fillMaxWidth().background(KNetTheme.colors.background, shape).padding(
                start = spacing.md, end = spacing.md, top = if (index == 0) spacing.xs else spacing.none,
                bottom = if (index == lines.lastIndex) spacing.xs else spacing.none),
            style = KNetTheme.typography.codeMedium,
            color = KNetTheme.colors.textPrimary)
    }
}

internal fun expiryLabel(dates: Map<JwtDateClaim, Instant?>, now: Instant): String {
    if (JwtDateClaim.Expiration !in dates) return "No expiry claim"
    val expiry = dates[JwtDateClaim.Expiration] ?: return "Invalid expiry claim"
    val expired = now >= expiry
    val elapsed = (expiry - now).absoluteValue
    val (amount, unit) = when {
        elapsed.inWholeDays > 0 -> elapsed.inWholeDays to "day"
        elapsed.inWholeHours > 0 -> elapsed.inWholeHours to "hour"
        elapsed.inWholeMinutes > 0 -> elapsed.inWholeMinutes to "minute"
        else -> elapsed.inWholeSeconds to "second"
    }
    if (amount == 0L) return if (expired) "Expired just now" else "Expires in less than a second"
    val duration = "$amount $unit${if (amount == 1L) "" else "s"}"
    return if (expired) "Expired $duration ago" else "Expires in $duration"
}
