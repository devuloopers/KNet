package com.devuloopers.knet.ui.desktop.traffic.model

import com.devuloopers.knet.application.contract.traffic.HttpVersionFilter
import com.devuloopers.knet.application.contract.traffic.MethodFilter
import com.devuloopers.knet.application.contract.traffic.SchemeFilter
import com.devuloopers.knet.application.contract.traffic.StatusFilter
import com.devuloopers.knet.application.contract.traffic.TrafficTypeFilter
import com.devuloopers.knet.ui.desktop.httppanel.model.InspectorSubTab
import com.devuloopers.knet.traffic.id.ProtocolMessageId


/**
 * Sealed interface representing all user intents / interactions in `:ui:desktop:traffic`.
 */
sealed interface TrafficIntent {
    data object StartCapture : TrafficIntent
    data object PauseCapture : TrafficIntent
    data object ClearFeed : TrafficIntent
    /** Toggles the explicit Manual control without changing modes. */
    data object ToggleAutoScroll : TrafficIntent
    /** Selects the saved Smart or Manual scrolling strategy. */
    data class SetAutoScrollMode(val mode: com.devuloopers.knet.domain.workspace.model.TrafficAutoScrollMode) : TrafficIntent
    /** Reveals and acknowledges latest traffic without changing the Manual switch. */
    data object JumpToLatest : TrafficIntent
    data object DismissEngineError : TrafficIntent
    /** Reports a failed row action only while its original source is still displayed. */
    data class ReportActionError(val source: com.devuloopers.knet.application.contract.traffic.TrafficSource, val message: String) : TrafficIntent
    data object LoadNextPage : TrafficIntent
    /** Loads the next adjacent block toward the actual newest record, preserving the visible anchor. */
    data object LoadNewerPage : TrafficIntent

    data class Search(val query: String) : TrafficIntent
    data class FilterByType(val type: TrafficTypeFilter) : TrafficIntent
    data class FilterByScheme(val scheme: SchemeFilter) : TrafficIntent
    data class FilterByHttpVersion(val version: HttpVersionFilter) : TrafficIntent
    data class FilterByMethod(val method: MethodFilter) : TrafficIntent
    data class FilterByStatus(val status: StatusFilter) : TrafficIntent

    data class SelectTransaction(val id: String?) : TrafficIntent
    /** Selects canonical rows without teaching pointer/keyboard details to the ViewModel. */
    data class SelectTraffic(val id: com.devuloopers.knet.application.contract.traffic.TrafficRecordId, val gesture: TrafficSelectionGesture) : TrafficIntent
    /** Explicitly selects only metadata currently loaded, retaining the bounded table contract. */
    data object SelectLoadedTraffic : TrafficIntent
    /** Clears the export selection without resetting inspector state. */
    data object ClearTrafficSelection : TrafficIntent
    data class SelectInspectorTab(val tab: InspectorTab) : TrafficIntent
    data class SelectProtocolMessage(val id: ProtocolMessageId) : TrafficIntent
    data object LoadNextProtocolMessagePage : TrafficIntent
    data class SelectRequestSubTab(val subTab: InspectorSubTab) : TrafficIntent
    data class SelectResponseSubTab(val subTab: InspectorSubTab) : TrafficIntent
    data class ToggleColumn(val column: TrafficColumn) : TrafficIntent

    /** Applies one constrained, presentation-only column width during a drag gesture. */
    data class ResizeColumn(val column: TrafficColumn, val widthDp: Float) : TrafficIntent

    /** Persists the current column-width snapshot after a resize gesture finishes. */
    data object CommitColumnWidths : TrafficIntent

    /** Restores and persists one column's default sizing mode. */
    data class ResetColumnWidth(val column: TrafficColumn) : TrafficIntent

    /** Restores and persists all Traffic column defaults. */
    data object ResetColumnWidths : TrafficIntent
}
