package com.devuloopers.knet.ui.desktop.httppanel.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.devuloopers.knet.engine.formatter.formatters.JsonBodyFormatter
import com.devuloopers.knet.engine.formatter.model.BodyFormat
import com.devuloopers.knet.engine.formatter.registry.BodyFormatterRegistry
import com.devuloopers.knet.ui.core.components.inspector.KNetInspectorContent
import com.devuloopers.knet.ui.core.components.placeholder.KNetContentLoadingPlaceholder
import com.devuloopers.knet.ui.core.components.placeholder.KNetEmptyStatePlaceholder
import com.devuloopers.knet.ui.desktop.codeeditor.api.CodeEditorConfiguration
import com.devuloopers.knet.ui.desktop.codeeditor.api.EditorMode
import com.devuloopers.knet.ui.desktop.codeeditor.api.KNetCodeEditor
import com.devuloopers.knet.ui.desktop.codeeditor.model.CodeLanguage
import com.devuloopers.knet.ui.desktop.httppanel.model.PayloadInspectionSpec
import com.devuloopers.knet.ui.desktop.httppanel.model.toCodeLanguage
import com.devuloopers.knet.ui.desktop.httppanel.model.toInspectionText

/**
 * Polymorphic, strongly-typed body viewer composable that resolves payload format
 * via [BodyFormatterRegistry] and renders the appropriate dedicated viewer.
 *
 * Supported formats:
 * - GraphQL: [GraphQLBodyViewer] with Query, Variables, Extensions, and Raw JSON sub-tabs.
 * - Form Data (URL-encoded / multipart): [FormDataViewer] structured key-value parameters.
 * - Structured Text (JSON, XML, HTML, JS, CSS, CBOR, Protobuf): [KNetCodeEditor] with accurate language syntax highlighting.
 * - Raw/Plain Text: [KNetCodeEditor] in plain text mode.
 *
 * @param spec Strongly-typed [PayloadInspectionSpec] holding headers, raw payload, and preparation state.
 * @param emptyTitle Title for empty state placeholder.
 * @param emptySubtitle Subtitle for empty state placeholder.
 * @param modifier Composable layout modifier.
 * @param graphQLSubTab Optional controlled GraphQL query/variables/extensions selection.
 * @param onGraphQLSubTabSelected Publishes user changes to the controlled GraphQL viewer.
 * @param scrollingHeader Optional content that scrolls with the active body viewer, below any sub-tabs.
 */
@Composable
fun SmartBodyViewer(
    spec: PayloadInspectionSpec,
    emptyTitle: String = "No Body Payload",
    emptySubtitle: String = "This transaction contained no request or response body payload.",
    modifier: Modifier = Modifier,
    graphQLSubTab: GraphQLBodySubTab? = null,
    onGraphQLSubTabSelected: (GraphQLBodySubTab) -> Unit = {},
    scrollingHeader: (@Composable () -> Unit)? = null,
) {
    if (spec.isPreparing || spec.isEmpty) {
        val placeholder: @Composable (Modifier) -> Unit = { layout ->
            if (spec.isPreparing) KNetContentLoadingPlaceholder(layout)
            else KNetEmptyStatePlaceholder(emptyTitle, emptySubtitle, layout)
        }
        if (scrollingHeader == null) placeholder(modifier.fillMaxSize())
        else KNetInspectorContent(modifier.fillMaxSize()) {
            scrollingHeader()
            placeholder(Modifier)
        }
        return
    }

    val headersMap = remember(spec.headers) { spec.headers.toMap() }
    val format = spec.resolvedFormat ?: remember(spec.headers, spec.rawBody) {
        BodyFormatterRegistry.resolveFormat(headersMap, spec.rawBody)
    }

    when (format) {
        is BodyFormat.GraphQL -> {
            val formattedJson = remember(spec.rawBody) {
                JsonBodyFormatter.prettyPrintJson(spec.rawBody)
            }
            GraphQLBodyViewer(
                format = format,
                rawJsonText = formattedJson,
                modifier = modifier.fillMaxSize(),
                activeSubTab = graphQLSubTab,
                onSubTabSelected = onGraphQLSubTabSelected,
                scrollingHeader = scrollingHeader,
            )
        }

        is BodyFormat.FormData -> {
            FormDataViewer(
                pairs = format.pairs,
                modifier = modifier.fillMaxSize(),
                scrollingHeader = scrollingHeader,
            )
        }

        else -> {
            val displayText = format.toInspectionText(spec.rawBody)
            val codeLanguage = format.toCodeLanguage()

            KNetCodeEditor(
                code = displayText,
                configuration = CodeEditorConfiguration(
                    mode = EditorMode.ReadOnly,
                    language = codeLanguage
                ),
                modifier = modifier.fillMaxSize(),
                scrollingHeader = scrollingHeader,
            )
        }
    }
}
