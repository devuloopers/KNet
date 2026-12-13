package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.traffic.TrafficFilterCriteria
import com.devuloopers.knet.ui.desktop.traffic.filter.SavedTrafficFilterActions
import com.devuloopers.knet.ui.desktop.traffic.filter.SavedTrafficFiltersMenu
import com.devuloopers.knet.ui.desktop.traffic.model.ColumnVisibilityState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import com.devuloopers.knet.application.contract.apistudio.CapturedApiStudioRequest
import com.devuloopers.knet.application.contract.desktopruntime.*
import com.devuloopers.knet.application.contract.export.CaptureExportSource
import com.devuloopers.knet.application.contract.networkconditions.NetworkConditionRuntimeSnapshot
import com.devuloopers.knet.application.contract.proxy.ProxyRuntimeState
import com.devuloopers.knet.application.contract.traffic.TrafficPageQuery
import com.devuloopers.knet.application.contract.traffic.TrafficRecordId
import com.devuloopers.knet.application.contract.traffic.captureWorkspace
import com.devuloopers.knet.application.usecase.breakpoint.PrepareBreakpointRuleDraftResult
import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.domain.workspace.model.TrafficTableColumnWidths
import com.devuloopers.knet.domain.workspace.model.TrafficAutoScrollSettings
import com.devuloopers.knet.domain.graphql.GraphQLHttpSource
import com.devuloopers.knet.engine.formatter.graphql.GraphQLHttpRequestFormatter
import com.devuloopers.knet.ui.core.components.split.HorizontalSplitPane
import com.devuloopers.knet.ui.core.components.split.SplitPaneDividerStyle
import com.devuloopers.knet.ui.core.foundation.border.KNetBorderEdges
import com.devuloopers.knet.ui.core.foundation.clipboard.setPlainText
import com.devuloopers.knet.ui.desktop.httppanel.model.InspectorSubTab
import com.devuloopers.knet.ui.desktop.httppanel.model.PayloadInspectionSpec
import com.devuloopers.knet.ui.desktop.httppanel.export.CaptureExportDialog
import com.devuloopers.knet.ui.desktop.networkconditions.view.NetworkConditionsQuickControl
import com.devuloopers.knet.ui.desktop.networkconditions.view.NetworkThroughputIndicator
import com.devuloopers.knet.ui.desktop.networkconditions.model.NetworkConditionsTab
import com.devuloopers.knet.ui.desktop.networkconditions.model.NetworkThroughputHistory
import com.devuloopers.knet.ui.desktop.networkconditions.model.NetworkThroughputSampler
import com.devuloopers.knet.ui.desktop.traffic.filter.TrafficFilterBar
import com.devuloopers.knet.ui.desktop.traffic.banner.TrafficErrorBanner
import com.devuloopers.knet.ui.desktop.traffic.filter.TrafficFilterBarActions
import com.devuloopers.knet.ui.desktop.traffic.filter.TrafficFilterBarState
import com.devuloopers.knet.ui.desktop.traffic.inspector.TrafficInspectorPanel
import com.devuloopers.knet.ui.desktop.traffic.model.*
import com.devuloopers.knet.ui.desktop.traffic.table.TrafficTable
import com.devuloopers.knet.ui.desktop.traffic.table.TrafficTableColumnResizeActions
import com.devuloopers.knet.ui.desktop.traffic.table.TrafficTableScrollActions
import com.devuloopers.knet.ui.desktop.traffic.toolbar.TrafficToolbar
import com.devuloopers.knet.ui.desktop.traffic.toolbar.TrafficToolbarActions
import com.devuloopers.knet.ui.desktop.traffic.toolbar.TrafficToolbarState
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shows retained traffic from the shared child process inside the IDE's themed tool window. */
@Composable
internal fun LiveTrafficWorkspace(
    runtime: KNetRuntimeClient,
    feed: LiveTrafficFeed,
    active: Boolean,
    onSendToStudio: (CapturedApiStudioRequest) -> Unit,
    startCaptureModifier: Modifier,
    policies: DockedTrafficPolicies? = null,
    onOpenImport: (() -> Unit)? = null,
    onOpenConditions: () -> Unit = {},
    interceptsControl: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    var splitRatio by remember { mutableFloatStateOf(0.6f) }
    val filter = feed.tabFilters.criteria
    var columnVisibility by remember { mutableStateOf(ColumnVisibilityState()) }
    var columnWidths by remember { mutableStateOf(TrafficTableColumnWidths()) }
    var scrollSettings by remember { mutableStateOf(TrafficAutoScrollSettings()) }
    var layoutEdited by remember { mutableStateOf(false) }
    var throughput by remember(feed) { mutableStateOf(NetworkThroughputHistory()) }
    LaunchedEffect(feed, active) {
        if (!active) return@LaunchedEffect
        val sampler = NetworkThroughputSampler()
        while (isActive) {
            val reply = runtime.request(RuntimeRequest.Throughput(feed.source)) as? RuntimeReply.Throughput
            reply?.value?.let { sample ->
                sampler.accept(NetworkConditionRuntimeSnapshot(
                    sampledAtNanos = sample.sampledAtNanos,
                    uploadedBytes = sample.uploadedBytes,
                    downloadedBytes = sample.downloadedBytes,
                ))?.let { throughput = it }
            }
            delay(1_000)
        }
    }
    LaunchedEffect(runtime) {
        val reply = runtime.request(RuntimeRequest.Setup(RuntimeSetupCommand.ReadTrafficLayout)) as? RuntimeReply.Setup
        val layout = (reply?.value as? RuntimeSetupResult.TrafficLayout)?.value
        if (layout != null && !layoutEdited) {
            columnWidths = layout.trafficTableColumnWidths
            scrollSettings = layout.trafficAutoScroll
        }
    }
    LaunchedEffect(feed, scrollSettings) { feed.updateScrollPreferences(scrollSettings) }
    fun saveLayout(scroll: TrafficAutoScrollSettings? = null, widths: TrafficTableColumnWidths? = null) {
        layoutEdited = true
        scope.launch {
            runtime.request(RuntimeRequest.Setup(RuntimeSetupCommand.UpdateTrafficLayout(scroll, widths)))
        }
    }
    val breakpointState = policies?.breakpoints?.uiState?.collectAsState()?.value
        ?.takeIf { it.workspace == feed.source.toSource().captureWorkspace() }
    val rows = remember(feed.records, breakpointState?.activeEvents, breakpointState?.activeMessageEvents, breakpointState?.requestDescriptors) {
        val descriptors = breakpointState?.requestDescriptors.orEmpty()
        val paused = breakpointState?.activeEvents.orEmpty().map { it.toTrafficRowUiState(descriptors[it.id]) } +
            breakpointState?.activeMessageEvents.orEmpty().map { it.toTrafficRowUiState(descriptors[it.id]) }
        (paused + feed.records.map { it.toRow() }).distinctBy { it.recordId }
    }
    val ids = remember(rows) { rows.map { it.recordId } }
    fun focusRow(row: TrafficRowUiState) {
        feed.focus = RuntimeTrafficKey.from(row.recordId)
        val paused = row.interception as? TrafficInterceptionUiState.Paused ?: return
        if (breakpointState?.activeMessageEvents.orEmpty().any { it.id == paused.pendingId }) {
            policies?.breakpoints?.selectActiveMessageEvent(paused.pendingId)
        } else {
            policies?.breakpoints?.selectActiveEvent(paused.pendingId)
        }
    }
    val selectedRecord = feed.records.firstOrNull { it.key == feed.focus }
    val protected = (selectedRecord as? RuntimeTrafficRecord.Opaque)?.toSnapshot()
    val selectedFlowId = protected?.id
    val protection = policies?.trafficProtection
    val observedHandling = protection?.uiState?.collectAsState()?.value
    LaunchedEffect(active, protection, selectedFlowId) {
        protection?.selectFlow(selectedFlowId.takeIf { active })
    }
    val handling = observedHandling?.takeIf { it.flowId == selectedFlowId }
        ?: TrafficProtectionState(flowId = selectedFlowId, isLoading = selectedFlowId != null)
    var preparedState by remember(feed) { mutableStateOf(InspectorPreparedState()) }
    var activeTab by remember(feed) { mutableStateOf(InspectorTab.OVERVIEW) }
    var requestTab by remember(feed) { mutableStateOf(InspectorSubTab.BODY) }
    var responseTab by remember(feed) { mutableStateOf(InspectorSubTab.BODY) }

    val manifestRevision = policies?.intercept?.manifestRevision?.collectAsState()?.value
    LaunchedEffect(feed, selectedRecord, manifestRevision, active) {
        if (!active) return@LaunchedEffect
        val record = selectedRecord as? RuntimeTrafficRecord.Http
        if (record == null) {
            preparedState = InspectorPreparedState()
        } else {
            val id = record.key.value
            if (preparedState.transactionId != id) preparedState = InspectorPreparedState.loading(id)
            val detail = runtime.request(RuntimeRequest.Inspect(feed.source, record.key)) as? RuntimeReply.Detail
            preparedState = withContext(Dispatchers.Default) { inspect(id, detail) }
        }
    }
    val runtimeFilters = filter.toRuntimeFilters()
    val exportSource = CaptureExportSource.Traffic(TrafficPageQuery(
        limit = 128,
        source = feed.source.toSource(),
        searchContains = runtimeFilters.search,
        methods = filter.method.toCanonicalMethods(),
        statuses = filter.status.toCanonicalStatuses(),
        schemes = filter.scheme.toCanonicalSchemes(),
        protocols = filter.version.toCanonicalProtocols(),
        recordFilter = runtimeFilters.record,
    ))
    val selectedIds = feed.selection.records
    fun addBreakpoint(id: String) {
        val host = policies ?: return
        scope.launch {
            when (val result = host.intercept.prepareRule(ExchangeId(id))) {
                is PrepareBreakpointRuleDraftResult.Found -> host.breakpoints.openPreparedDraft(
                    result.draft.rule, result.draft.protocolValues, result.draft.workspace,
                )
                else -> feed.error = "KNet could not prepare a rule for this request."
            }
        }
    }
    fun sendToStudio(id: String) {
        val selectedSource = feed.source
        scope.launch {
            val reply = runtime.request(RuntimeRequest.Studio(
                RuntimeStudioCommand.ImportTraffic(selectedSource, id),
            )) as? RuntimeReply.Studio
            if (selectedSource != feed.source) return@launch
            when (val value = reply?.value) {
                is RuntimeStudioResult.Captured -> onSendToStudio(value.toRequest())
                is RuntimeStudioResult.Failed -> feed.error = value.message
                else -> feed.error = "KNet could not open the captured request in API Studio."
            }
        }
    }
    LaunchedEffect(feed, runtimeFilters, active) {
        if (!active) return@LaunchedEffect
        delay(150)
        feed.applyFilters(runtimeFilters)
    }

    policies?.let { CaptureExportDialog(it.exports) }
    Column(Modifier.fillMaxSize()) {
        TrafficToolbar(
            state = TrafficToolbarState(
                captureState = when (feed.status?.capture) {
                    RuntimeCaptureState.STARTING -> CaptureState.STARTING
                    RuntimeCaptureState.CAPTURING -> CaptureState.CAPTURING
                    RuntimeCaptureState.PAUSED -> CaptureState.PAUSED
                    else -> CaptureState.STOPPED
                },
                engineState = feed.status?.proxy ?: ProxyRuntimeState.Stopped,
                scrollSettings = scrollSettings,
                isClearingHistory = feed.mutating,
                hasTraffic = feed.facets.hasSourceTraffic,
                exportAvailable = feed.count > 0,
                selectedCount = selectedIds.size,
                source = feed.source.toSource(),
            ),
            actions = TrafficToolbarActions(
                onStartCapture = { scope.launch { feed.capture(RuntimeCaptureAction.START) } },
                onPauseCapture = { scope.launch { feed.capture(RuntimeCaptureAction.PAUSE) } },
                onClearFeed = { feed.capture(RuntimeCaptureAction.CLEAR) },
                onImport = onOpenImport,
                onExport = policies?.let { host ->
                    {
                        if (selectedIds.isEmpty()) host.exports.open(exportSource, "Export traffic")
                        else host.exports.open(
                            CaptureExportSource.Selection(selectedIds.toList(), feed.source.toSource()), "Export selected traffic",
                        )
                    }
                },
                onAutoScrollModeSelected = { mode ->
                    scrollSettings = scrollSettings.copy(mode = mode)
                    saveLayout(scroll = scrollSettings)
                },
                onAutoScrollToggle = {
                    scrollSettings = scrollSettings.copy(manualEnabled = !scrollSettings.manualEnabled)
                    saveLayout(scroll = scrollSettings)
                },
            ),
            borderEdges = KNetBorderEdges.WITHOUT_TOP,
            startCaptureModifier = startCaptureModifier,
            interceptsControl = interceptsControl,
            networkConditionsControl = {
                policies?.conditions?.let { conditions ->
                    val state by conditions.quickControlState.collectAsState()
                    NetworkConditionsQuickControl(state.configuration, conditions::setEnabled,
                        conditions::activateGlobalProfile, onOpenConditions, state.errorMessage, conditions::clearError)
                }
            },
        )
        TrafficErrorBanner(errorMessage = feed.error, onDismiss = { feed.error = null })
        TrafficFilterBar(
            state = TrafficFilterBarState(
                criteria = filter,
                columnVisibility = columnVisibility,
                totalCount = feed.facets.total,
                httpCount = feed.facets.http,
                httpsCount = feed.facets.https,
            ),
            actions = TrafficFilterBarActions(
                onSearchChange = { value -> feed.editTabFilters { it.copy(search = value) } },
                onTypeSelected = { value -> feed.editTabFilters { it.copy(type = value) } },
                onSchemeSelected = { value -> feed.editTabFilters { it.copy(scheme = value) } },
                onHttpVersionSelected = { value -> feed.editTabFilters { it.copy(version = value) } },
                onMethodSelected = { value -> feed.editTabFilters { it.copy(method = value) } },
                onStatusSelected = { value -> feed.editTabFilters { it.copy(status = value) } },
                onToggleColumn = { columnVisibility = columnVisibility.toggle(it) },
                onResetColumnWidths = {
                    columnWidths = TrafficTableColumnWidths()
                    saveLayout(widths = columnWidths)
                },
            ),
            savedFilters = {
                if (active) {
                    SavedTrafficFiltersMenu(
                        filters = feed.tabFilters,
                        actions = SavedTrafficFilterActions(
                            load = {
                                val reply = runtime.request(RuntimeRequest.Setup(RuntimeSetupCommand.ReadSavedTrafficFilters))
                                val result = (reply as? RuntimeReply.Setup)?.value as? RuntimeSetupResult.SavedTrafficFilters
                                checkNotNull(result).values
                            },
                            change = { change ->
                                val reply = runtime.request(RuntimeRequest.Setup(RuntimeSetupCommand.ChangeSavedTrafficFilters(change)))
                                val result = (reply as? RuntimeReply.Setup)?.value as? RuntimeSetupResult.SavedTrafficFiltersChanged
                                checkNotNull(result).result
                            },
                            apply = feed::replaceTabFilters,
                        ),
                        tabKey = feed,
                    )
                }
            },
        )
        HorizontalSplitPane(
            splitRatio = splitRatio,
            onSplitRatioChange = { splitRatio = it },
            dividerStyle = SplitPaneDividerStyle.SINGLE_LINE,
            firstPane = { modifier ->
                TrafficTable(
                    transactions = rows,
                    selectedId = feed.focus?.value,
                    autoScroll = feed.followsLive,
                    onSelectTransaction = { id -> rows.firstOrNull { it.transactionId == id }?.let(::focusRow) },
                    formattedVisibleSize = visibleBytes(rows.sumOf { it.transferredBytes }),
                    totalAvailableCount = feed.count,
                    throughputIndicator = {
                        NetworkThroughputIndicator(throughput, onOpenOverview = {
                            policies?.conditions?.selectTab(NetworkConditionsTab.OVERVIEW)
                            onOpenConditions()
                        }, scopeDescription = "Observed proxy bytes for the selected device or Other traffic, including protocol framing.")
                    },
                    modifier = modifier,
                    columnVisibility = columnVisibility,
                    columnWidths = columnWidths,
                    columnResizeActions = TrafficTableColumnResizeActions(
                        onResize = { column, width ->
                            layoutEdited = true
                            columnWidths = columnWidths.withColumnWidth(column, width)
                        },
                        onResizeFinished = { saveLayout(widths = columnWidths) },
                        onReset = { column ->
                            columnWidths = columnWidths.resetColumn(column)
                            saveLayout(widths = columnWidths)
                        },
                    ),
                    scrollActions = TrafficTableScrollActions(
                        onUserViewportChanged = feed::userScrolled,
                        onVisibleRowsChanged = feed::viewed,
                        onJumpToLatest = {
                            feed.jumpToLatest()
                            scope.launch { feed.refresh() }
                        },
                        onLoadNewer = { scope.launch { feed.loadNewer() } },
                    ),
                    viewportKey = feed.source.deviceId.orEmpty(),
                    initialViewport = feed.viewport,
                    onRetainViewport = { feed.viewport = it },
                    reading = feed.reading,
                    canLoadNewer = feed.canLoadNewer,
                    canLoadMore = feed.canLoadMore,
                    onLoadMore = { scope.launch { feed.loadMore() } },
                    selection = feed.selection,
                    selectionActions = TrafficSelectionActions(
                        select = { id, gesture ->
                            val next = feed.selection.select(id, gesture, ids)
                            if (next == null) {
                                feed.error = "Select up to 10,000 items, or clear selection to export all filtered results."
                            } else {
                                feed.selection = next
                                rows.firstOrNull { it.recordId == id }?.let(::focusRow)
                            }
                        },
                        selectLoaded = { feed.selection = TrafficRowSelection(ids.toSet(), ids.firstOrNull(), initialized = true) },
                        clear = { feed.selection = feed.selection.clear() },
                        export = {
                            val selected = feed.selection.records.toList()
                            if (selected.isNotEmpty()) policies?.exports?.open(
                                CaptureExportSource.Selection(selected, feed.source.toSource()), "Export selected traffic",
                            )
                        },
                    ),
                    onExportItem = { record -> policies?.exports?.open(
                        CaptureExportSource.Selection(listOf(record), feed.source.toSource()), "Export traffic item",
                    ) },
                    rowActionsEnabled = feed.status != null && policies != null,
                    activeRules = breakpointState?.takeIf { it.isGlobalInterceptionEnabled }?.rules.orEmpty().filter { it.enabled },
                    rowCopyEnabled = feed.status != null,
                    rowStudioEnabled = feed.status != null,
                    onSendToApiStudio = ::sendToStudio,
                    onAddBreakpointRule = ::addBreakpoint,
                    onAddNetworkCondition = { id ->
                        policies?.conditions?.prepareFromTraffic(id)
                        onOpenConditions()
                    },
                    onProtectedTrafficAction = { record, action ->
                        feed.focus = RuntimeTrafficKey.from(record)
                        protection?.selectFlow((record as? TrafficRecordId.Opaque)?.id)
                        protection?.applyRecordAction(record, action) { feed.error = it }
                    },
                    onCopyDetails = { idsToCopy, preset ->
                        scope.launch {
                            when (val result = runtime.request(RuntimeRequest.Copy(
                                feed.source, idsToCopy.map(RuntimeTrafficKey::from), preset,
                            ))) {
                                is RuntimeReply.Text -> clipboard.setPlainText(result.value)
                                else -> feed.error = "KNet could not copy the selected traffic."
                            }
                        }
                    },
                )
            },
            secondPane = { modifier ->
                DockedProtocolMessages(
                    runtime, feed.source, (selectedRecord as? RuntimeTrafficRecord.Http)?.key?.value?.let(::ExchangeId), active,
                ) { messages, selectMessage, loadMessages ->
                    TrafficInspectorPanel(
                        selectedTransaction = rows.firstOrNull { it.recordId == feed.focus?.toRecordId() },
                        activeTab = activeTab,
                        activeRequestSubTab = requestTab,
                        activeResponseSubTab = responseTab,
                        preparedState = preparedState,
                        protocolMessages = messages,
                        onProtocolMessageSelected = selectMessage,
                        onLoadMoreProtocolMessages = loadMessages,
                        onTabSelected = { activeTab = it },
                        onRequestSubTabSelected = { requestTab = it },
                        onResponseSubTabSelected = { responseTab = it },
                        onSendToApiStudio = ::sendToStudio,
                        protectionState = handling,
                        protectionActions = protection?.let {
                            TrafficProtectionActions(
                                apply = { action -> it.applyDestinationAction(action, selectedFlowId) },
                                useDefault = { it.useDefaultHandling(selectedFlowId) },
                            )
                        },
                        modifier = modifier,
                    )
                }
            },
        )
    }
}

private fun RuntimeTrafficRecord.toRow(): TrafficRowUiState = when (this) {
    is RuntimeTrafficRecord.Http -> toSnapshot().toTrafficRowUiState(sequence)
    is RuntimeTrafficRecord.Opaque -> toSnapshot().toTrafficRowUiState(sequence)
}

/** Encodes an entire tab's criteria for one private runtime page query. */
internal fun TrafficFilterCriteria.toRuntimeFilters(): RuntimeTrafficFilters = RuntimeTrafficFilters(
    search = search.trim().takeIf(String::isNotEmpty),
    method = method.toCanonicalMethods().singleOrNull()?.token,
    statuses = status.toCanonicalStatuses().map { it.code }.toSet(),
    scheme = scheme.toCanonicalSchemes().singleOrNull()?.token,
    protocol = version.toCanonicalProtocols().singleOrNull()?.token,
    record = type.toCanonicalRecordFilter(),
)

private fun inspect(id: String, detail: RuntimeReply.Detail?): InspectorPreparedState {
    val record = detail?.record as? RuntimeTrafficRecord.Http
        ?: return InspectorPreparedState(transactionId = id, loadState = InspectorLoadState.MISSING)
    val exchange = record.toSnapshot()
    val requestHeaders = record.request.headers.map { it.name to it.value }
    val responseHeaders = record.response?.headers.orEmpty().map { it.name to it.value }
    val graphQl = detail.graphQl
    val graphQlFormat = graphQl?.let(GraphQLHttpRequestFormatter::format)
    val requestSpec = PayloadInspectionSpec.fromBytes(detail.requestBody?.bytes, requestHeaders)
    return InspectorPreparedState(
        transactionId = id,
        exchange = exchange,
        requestPayloadSpec = if (graphQlFormat != null && graphQl.source != GraphQLHttpSource.URL_PARAMETERS) {
            requestSpec.copy(resolvedFormat = graphQlFormat)
        } else requestSpec,
        responsePayloadSpec = PayloadInspectionSpec.fromBytes(detail.responseBody?.bytes, responseHeaders),
        requestParameterSpec = if (graphQlFormat != null && graphQl.source == GraphQLHttpSource.URL_PARAMETERS) {
            PayloadInspectionSpec.EMPTY.copy(resolvedFormat = graphQlFormat)
        } else PayloadInspectionSpec.EMPTY,
        requestBodyTruncated = detail.requestBody?.truncated == true,
        responseBodyTruncated = detail.responseBody?.truncated == true,
        annotations = detail.annotations,
        loadState = InspectorLoadState.READY,
    )
}

private fun visibleBytes(bytes: Long): String = when {
    bytes < 1_024 -> "$bytes B"
    bytes < 1_048_576 -> String.format(Locale.ROOT, "%.2f KB", bytes / 1_024.0)
    else -> String.format(Locale.ROOT, "%.2f MB", bytes / 1_048_576.0)
}
