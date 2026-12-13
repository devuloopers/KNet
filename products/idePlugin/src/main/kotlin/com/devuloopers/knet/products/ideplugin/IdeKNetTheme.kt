package com.devuloopers.knet.products.ideplugin

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.devuloopers.knet.ui.core.foundation.color.Colors
import com.devuloopers.knet.ui.core.foundation.color.KNetDarkColors
import com.devuloopers.knet.ui.core.foundation.color.KNetLightColors
import com.devuloopers.knet.ui.core.foundation.theme.ThemeMode
import com.devuloopers.knet.ui.core.foundation.typography.KNetTypography
import com.devuloopers.knet.ui.core.foundation.typography.Typography
import com.devuloopers.knet.ui.desktop.codeeditor.theme.CodeEditorPalette
import com.devuloopers.knet.ui.desktop.codeeditor.theme.CodeEditorSemanticColors
import com.devuloopers.knet.ui.desktop.codeeditor.theme.CodeEditorStyle
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors as Syntax
import com.intellij.openapi.editor.colors.ColorKey
import com.intellij.openapi.editor.colors.EditorColors
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.editor.colors.EditorColorsScheme
import com.intellij.openapi.editor.colors.EditorFontType
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.ui.JBColor
import com.intellij.ui.scale.JBUIScale
import java.awt.Font
import javax.swing.UIManager

/** Snapshot of the IDE appearance supplied to the shared KNet theme. */
internal data class IdeKNetTheme(
    val mode: ThemeMode,
    val colors: Colors,
    val typography: Typography,
    val editor: CodeEditorPalette,
)

/** Reads the installed look and feel and its editor typography on the IDE event thread. */
internal fun readIdeKNetTheme(): IdeKNetTheme {
    val bright = JBColor.isBright()
    val baseline = if (bright) KNetLightColors else KNetDarkColors
    val editorScheme = EditorColorsManager.getInstance().globalScheme
    val panel = ideColor("Panel.background", baseline.surface)
    val table = ideColor("Table.background", panel)
    val header = ideColor("TableHeader.background", panel)
    val secondaryText = ideColor("Label.infoForeground", baseline.textSecondary)
    val disabledText = ideColor("Label.disabledForeground", baseline.textMuted)
    val accent = ideColor("Component.focusColor", baseline.accent)
    val selection = ideColor("Table.selectionBackground", baseline.interaction.selectedOverlay)
    val colors = baseline.copy(
        background = table,
        surface = panel,
        surfaceVariant = ideColor("TextField.background", baseline.surfaceVariant),
        panelHeader = header,
        border = ideColor("Component.borderColor", baseline.border),
        borderFocused = accent,
        textPrimary = ideColor("Label.foreground", baseline.textPrimary),
        textSecondary = secondaryText,
        // KNet uses muted text for enabled content such as Traffic headers and row numbers.
        textMuted = disabledText.takeIf { it.isReadableOn(table) && it.isReadableOn(header) } ?: secondaryText,
        accent = accent,
        semantic = baseline.semantic.copy(
            success = ideColor("Label.successForeground", baseline.semantic.success),
            error = ideColor("Label.errorForeground", baseline.semantic.error),
            warning = ideColor("Label.warningForeground", baseline.semantic.warning),
            info = accent,
            infoContainer = accent.copy(alpha = baseline.semantic.infoContainer.alpha),
        ),
        interaction = baseline.interaction.copy(
            hoverOverlay = ideColor("Table.hoverBackground", baseline.interaction.hoverOverlay),
            // KNet overlays selection on its existing text colors. Keep that text legible.
            selectedOverlay = selection.copy(alpha = baseline.interaction.selectedOverlay.alpha),
            focusRing = accent,
        ),
    )
    val labelFont = UIManager.getFont("Label.font") ?: Font(Font.DIALOG, Font.PLAIN, 13)
    val editorFont = editorScheme.getFont(EditorFontType.PLAIN)
    return IdeKNetTheme(
        if (bright) ThemeMode.Light else ThemeMode.Dark,
        colors,
        ideTypography(labelFont, editorFont),
        readIdeEditorPalette(editorScheme, colors, editorFont),
    )
}

/** Reads editor colors from the scheme independently of the IDE's window and control colors. */
@OptIn(ExperimentalTextApi::class)
private fun readIdeEditorPalette(scheme: EditorColorsScheme, colors: Colors, font: Font): CodeEditorPalette {
    val background = Color(scheme.defaultBackground.rgb)
    val foreground = Color(scheme.defaultForeground.rgb)
    fun color(key: ColorKey, fallback: Color) = scheme.getColor(key)?.let { Color(it.rgb) } ?: fallback
    fun token(key: TextAttributesKey) = scheme.getAttributes(key)?.foregroundColor?.let { Color(it.rgb) } ?: foreground
    fun match(key: TextAttributesKey, fallback: Color) =
        scheme.getAttributes(key)?.backgroundColor?.let { Color(it.rgb) } ?: fallback

    return CodeEditorPalette(
        style = CodeEditorStyle(
            backgroundColor = background,
            semanticColors = CodeEditorSemanticColors(
                keyword = token(Syntax.KEYWORD),
                string = token(Syntax.STRING),
                number = token(Syntax.NUMBER),
                boolean = token(Syntax.KEYWORD),
                comment = token(Syntax.LINE_COMMENT),
                identifier = foreground,
                property = token(Syntax.INSTANCE_FIELD),
                separator = token(Syntax.OPERATION_SIGN),
                tag = token(Syntax.MARKUP_TAG),
                attribute = token(Syntax.MARKUP_ATTRIBUTE),
                directive = token(Syntax.KEYWORD),
                variable = token(Syntax.LOCAL_VARIABLE),
                type = token(Syntax.CLASS_NAME),
                declaration = token(Syntax.CONSTANT),
                searchMatch = match(EditorColors.TEXT_SEARCH_RESULT_ATTRIBUTES, colors.semantic.warning.copy(alpha = 0.3f)),
                activeSearchMatch = match(EditorColors.SEARCH_RESULT_ATTRIBUTES, colors.semantic.warning.copy(alpha = 0.55f)),
                activeSearchMatchText = scheme.getAttributes(EditorColors.SEARCH_RESULT_ATTRIBUTES)
                    ?.foregroundColor?.let { Color(it.rgb) } ?: Color.Unspecified,
            ),
        ),
        surface = color(EditorColors.GUTTER_BACKGROUND, background),
        border = colors.border,
        accent = colors.accent,
        caret = color(EditorColors.CARET_COLOR, foreground),
        text = foreground,
        secondaryText = token(Syntax.LINE_COMMENT),
        mutedText = color(EditorColors.LINE_NUMBERS_COLOR, foreground),
        activeLine = color(EditorColors.CARET_ROW_COLOR, background),
        selection = color(EditorColors.SELECTION_BACKGROUND_COLOR, colors.interaction.selectedOverlay),
        controlFill = colors.interaction.hoverOverlay,
        fontFamily = FontFamily(font.family),
    )
}

private fun ideColor(key: String, fallback: Color): Color =
    UIManager.getColor(key)?.let { Color(it.rgb) } ?: fallback

private fun Color.isReadableOn(background: Color): Boolean {
    val foregroundLuminance = compositeOver(background).luminance()
    val backgroundLuminance = background.luminance()
    val contrast = (maxOf(foregroundLuminance, backgroundLuminance) + 0.05f) /
        (minOf(foregroundLuminance, backgroundLuminance) + 0.05f)
    return contrast >= 4.5f
}

@OptIn(ExperimentalTextApi::class)
private fun ideTypography(labelFont: Font, editorFont: Font): Typography {
    val baseline = KNetTypography
    val labelFamily = FontFamily(labelFont.family)
    val editorFamily = FontFamily(editorFont.family)
    val labelScale = labelFont.size2D / JBUIScale.scale(baseline.bodyMedium.fontSize.value)
    val editorScale = editorFont.size2D / JBUIScale.scale(baseline.codeMedium.fontSize.value)
    fun label(style: TextStyle) = style.copy(
        fontFamily = labelFamily,
        fontSize = style.fontSize * labelScale,
        lineHeight = style.lineHeight * labelScale,
    )
    fun code(style: TextStyle) = style.copy(
        fontFamily = editorFamily,
        fontSize = style.fontSize * editorScale,
        lineHeight = style.lineHeight * editorScale,
    )
    return Typography(
        hero = label(baseline.hero),
        display = label(baseline.display),
        heading = label(baseline.heading),
        titleLarge = label(baseline.titleLarge),
        titleMedium = label(baseline.titleMedium),
        titleSmall = label(baseline.titleSmall),
        bodyLarge = label(baseline.bodyLarge),
        bodyMedium = label(baseline.bodyMedium),
        bodySmall = label(baseline.bodySmall),
        labelMedium = label(baseline.labelMedium),
        labelSmall = label(baseline.labelSmall),
        caption = label(baseline.caption),
        codeMedium = code(baseline.codeMedium),
        codeSmall = code(baseline.codeSmall),
    )
}
