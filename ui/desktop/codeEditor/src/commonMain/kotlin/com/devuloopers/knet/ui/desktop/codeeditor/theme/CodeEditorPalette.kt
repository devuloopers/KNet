package com.devuloopers.knet.ui.desktop.codeeditor.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/** Colors and font supplied by an editor host. Defaults preserve the standalone editor style. */
@Immutable
data class CodeEditorPalette(
    /** Default container style and syntax colors. */
    val style: CodeEditorStyle = CodeEditorStyle(),
    /** Background of the search and editor controls. */
    val surface: Color = Color(0xFF161B22),
    /** Outline and scrollbar track color. */
    val border: Color = Color(0xFF30363D),
    /** Tint of active editor controls. */
    val accent: Color = Color(0xFF2F81F7),
    /** Insert caret color. */
    val caret: Color = accent,
    /** Foreground for plain or temporarily unhighlighted text. */
    val text: Color = Color.White,
    /** Foreground for toolbar text and inactive controls. */
    val secondaryText: Color = Color(0xFF8B949E),
    /** Foreground for line numbers and disabled controls. */
    val mutedText: Color = Color(0xFF484F58),
    /** Background of the current line. */
    val activeLine: Color = Color(0xFF161B22),
    /** Background behind a text selection. */
    val selection: Color = Color(0x73264F78),
    /** Subtle fill on editor toolbar buttons. */
    val controlFill: Color = Color.White.copy(alpha = 0.05f),
    /** Font shared by rendering and wrapped-line measurement. */
    val fontFamily: FontFamily = FontFamily.Monospace,
)

/** Provides the current host's palette to editor instances without owning their state. */
val LocalCodeEditorPalette = staticCompositionLocalOf { CodeEditorPalette() }
