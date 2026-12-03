package com.devuloopers.knet.products.ideplugin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.LiveInterceptDrawer
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.LiveInterceptDrawerActions
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.LiveInterceptDrawerState
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.ProtocolMessageInterceptDrawer
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.ProtocolMessageInterceptDrawerActions
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.ProtocolMessageInterceptDrawerState
import com.devuloopers.knet.ui.desktop.breakpointmanager.model.BreakpointManagerState
import com.devuloopers.knet.ui.desktop.breakpointmanager.view.BreakpointRuleEditor
import com.devuloopers.knet.ui.desktop.breakpointmanager.viewmodel.BreakpointManagerViewModel

/** Shares Desktop's paused request, response and framed-message decision surfaces. */
@Composable
internal fun DockedInterceptOverlays(viewModel: BreakpointManagerViewModel, state: BreakpointManagerState, showRuleEditor: Boolean) {
    if (showRuleEditor) BreakpointRuleEditor(viewModel, state)
    val active = state.activeEvent
    val message = state.activeMessageEvent
    LiveInterceptDrawer(
        state = LiveInterceptDrawerState(
            events = state.activeEvents, activeEvent = active, isVisible = active != null && message == null,
            resolvedPayloads = state.resolvedPayloads, requestDescriptors = state.requestDescriptors,
        ),
        actions = LiveInterceptDrawerActions(
            selectEvent = viewModel::selectActiveEvent,
            dropItem = viewModel::dropEvent,
            dropAll = viewModel::dropAllEvents,
            forwardRequest = { edit -> active?.let { viewModel.forwardRequest(it.id, edit) } },
            forwardResponse = { edit -> active?.let { viewModel.forwardResponse(it.id, edit) } },
            forwardUnchanged = { active?.let { viewModel.forwardUnchanged(it.id) } },
            drop = { active?.let { viewModel.dropEvent(it.id) } },
            disableRule = { active?.let { viewModel.disableMatchingRule(it.ruleId) } },
            dismiss = viewModel::dismissCurrentEvent,
        ),
        modifier = Modifier.fillMaxSize(),
    )
    ProtocolMessageInterceptDrawer(
        state = ProtocolMessageInterceptDrawerState(state.activeMessageEvents, message, message != null),
        actions = ProtocolMessageInterceptDrawerActions(
            selectEvent = viewModel::selectActiveMessageEvent,
            continueUnchanged = viewModel::continueProtocolMessage,
            replaceAndContinue = viewModel::replaceProtocolMessage,
            dropStream = viewModel::dropProtocolMessageStream,
            dismiss = viewModel::dropProtocolMessageStream,
        ),
        modifier = Modifier.fillMaxSize(),
    )
}
