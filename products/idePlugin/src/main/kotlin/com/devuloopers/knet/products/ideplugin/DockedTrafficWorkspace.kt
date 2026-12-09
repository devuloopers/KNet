package com.devuloopers.knet.products.ideplugin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.devuloopers.knet.ui.core.components.split.HorizontalSplitPane
import com.devuloopers.knet.ui.core.components.split.SplitPaneDividerStyle
import com.devuloopers.knet.ui.core.components.surface.KNetSurface
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.httppanel.model.InspectorSubTab
import com.devuloopers.knet.ui.desktop.traffic.inspector.TrafficInspectorPanel
import com.devuloopers.knet.ui.desktop.traffic.model.InspectorLoadState
import com.devuloopers.knet.ui.desktop.traffic.model.InspectorPreparedState
import com.devuloopers.knet.ui.desktop.traffic.model.InspectorTab
import com.devuloopers.knet.ui.desktop.traffic.model.toTrafficRowUiState
import com.devuloopers.knet.ui.desktop.traffic.table.TrafficTable

/** Embeds the shared Traffic table and inspector, with sample exchanges for local IDE verification. */
@Composable
internal fun DockedTrafficWorkspace(showFixture: Boolean) {
    val exchanges = remember(showFixture) { if (showFixture) sampleTraffic() else emptyList() }
    val rows = remember(exchanges) {
        exchanges.mapIndexed { index, exchange -> exchange.toTrafficRowUiState(index + 1L) }
    }
    var selectedId by remember { mutableStateOf(rows.firstOrNull()?.transactionId) }
    var splitRatio by remember { mutableFloatStateOf(0.6f) }
    var activeTab by remember { mutableStateOf(InspectorTab.OVERVIEW) }
    var requestTab by remember { mutableStateOf(InspectorSubTab.BODY) }
    var responseTab by remember { mutableStateOf(InspectorSubTab.BODY) }
    val exchange = exchanges.firstOrNull { it.id.value == selectedId }
    val prepared = remember(exchange) {
        if (exchange == null) InspectorPreparedState()
        else InspectorPreparedState(
            transactionId = exchange.id.value,
            exchange = exchange,
            loadState = InspectorLoadState.READY,
        )
    }

    Column(Modifier.fillMaxSize()) {
        KNetSurface(modifier = Modifier.fillMaxWidth(), color = KNetTheme.colors.panelHeader) {
            Text(
                text = if (showFixture) "Sample traffic" else "Capture runtime disconnected",
                modifier = Modifier.padding(KNetTheme.spacing.md),
                style = KNetTheme.typography.labelMedium,
                color = KNetTheme.colors.textSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalSplitPane(
            splitRatio = splitRatio,
            onSplitRatioChange = { splitRatio = it },
            dividerStyle = SplitPaneDividerStyle.SINGLE_LINE,
            firstPane = { modifier ->
                TrafficTable(
                    transactions = rows,
                    selectedId = selectedId,
                    autoScroll = false,
                    onSelectTransaction = { selectedId = it },
                    formattedVisibleSize = "0 B",
                    totalAvailableCount = rows.size.toLong(),
                    modifier = modifier,
                    rowActionsEnabled = false,
                )
            },
            secondPane = { modifier ->
                TrafficInspectorPanel(
                    selectedTransaction = rows.firstOrNull { it.transactionId == selectedId },
                    activeTab = activeTab,
                    activeRequestSubTab = requestTab,
                    activeResponseSubTab = responseTab,
                    preparedState = prepared,
                    summaryInOverview = true,
                    onTabSelected = { activeTab = it },
                    onRequestSubTabSelected = { requestTab = it },
                    onResponseSubTabSelected = { responseTab = it },
                    modifier = modifier,
                )
            },
        )
    }
}
