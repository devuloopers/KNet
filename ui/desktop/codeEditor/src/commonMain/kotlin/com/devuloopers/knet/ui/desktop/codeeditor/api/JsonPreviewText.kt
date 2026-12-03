package com.devuloopers.knet.ui.desktop.codeeditor.api

import androidx.compose.ui.text.AnnotatedString
import com.devuloopers.knet.ui.desktop.codeeditor.language.builtin.BuiltInEditorLanguages
import com.devuloopers.knet.ui.desktop.codeeditor.model.CodeLanguage
import com.devuloopers.knet.ui.desktop.codeeditor.render.SemanticTokenRenderer
import com.devuloopers.knet.ui.desktop.codeeditor.theme.CodeEditorSemanticColors

/** Styles one complete JSON [line] for a read-only preview using the editor's tokenizer and [colors]. */
fun highlightJsonLine(line: String, colors: CodeEditorSemanticColors): AnnotatedString {
    val tokenizer = BuiltInEditorLanguages.registry.resolve(CodeLanguage.JSON).tokenizer ?: return AnnotatedString(line)
    val tokens = tokenizer.tokenizeLine(line, tokenizer.initialState).tokens
    return SemanticTokenRenderer.renderLine(line, tokens, emptyList(), null, colors)
}
