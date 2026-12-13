package com.devuloopers.knet.ui.desktop.app.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import com.devuloopers.knet.application.contract.traffic.TrafficSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.ui.core.components.surface.KNetSurface
import com.devuloopers.knet.ui.core.foundation.pointer.handCursor
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.apistudio.view.ApiStudioScreen
import com.devuloopers.knet.ui.desktop.apistudio.viewmodel.ApiStudioViewModel
import com.devuloopers.knet.ui.desktop.apistudio.viewmodel.CollectionsViewModel
import com.devuloopers.knet.ui.desktop.apistudio.protocol.ApiStudioWorkspaceContribution
import com.devuloopers.knet.ui.desktop.app.navigation.DesktopDestination
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.AddEditBreakpointRuleDrawer
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.LiveInterceptDrawerActions
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.LiveInterceptDrawerState
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.LiveInterceptDrawer
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.ProtocolMessageInterceptDrawer
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.ProtocolMessageInterceptDrawerActions
import com.devuloopers.knet.ui.desktop.breakpointmanager.components.ProtocolMessageInterceptDrawerState
import com.devuloopers.knet.ui.desktop.breakpointmanager.view.BreakpointManagerScreen
import com.devuloopers.knet.ui.desktop.breakpointmanager.view.InterceptsQuickControl
import com.devuloopers.knet.ui.desktop.breakpointmanager.viewmodel.BreakpointManagerViewModel
import com.devuloopers.knet.ui.desktop.certificate.view.CertificateManagerScreen
import com.devuloopers.knet.ui.desktop.certificate.viewmodel.CertificateViewModel
import com.devuloopers.knet.ui.desktop.connectivity.view.ConnectDeviceScreen
import com.devuloopers.knet.ui.desktop.connectivity.viewmodel.ConnectDeviceViewModel
import com.devuloopers.knet.ui.desktop.httppanel.jwt.JwtInspectionHost
import com.devuloopers.knet.ui.desktop.traffic.view.TrafficScreen
import com.devuloopers.knet.ui.desktop.traffic.model.TrafficInterceptionUiState
import com.devuloopers.knet.ui.desktop.traffic.viewmodel.TrafficViewModel
import com.devuloopers.knet.ui.desktop.networkconditions.view.NetworkConditionsScreen
import com.devuloopers.knet.ui.desktop.networkconditions.view.NetworkConditionsQuickControl
import com.devuloopers.knet.ui.desktop.networkconditions.view.NetworkConditionsRuntimeMonitoring
import com.devuloopers.knet.ui.desktop.networkconditions.view.NetworkThroughputIndicator
import com.devuloopers.knet.ui.desktop.networkconditions.model.NetworkConditionsTab
import com.devuloopers.knet.ui.desktop.networkconditions.viewmodel.NetworkConditionsViewModel
import com.devuloopers.knet.ui.desktop.protectedtraffic.view.ProtectedTrafficScreen
import com.devuloopers.knet.ui.desktop.protectedtraffic.viewmodel.ProtectedTrafficViewModel
import com.devuloopers.knet.ui.desktop.tools.ToolsWorkspaceScreen
import com.devuloopers.knet.domain.request.descriptor.RequestKindId
import org.koin.compose.viewmodel.koinViewModel
import org.koin.compose.getKoin
import org.koin.compose.koinInject

/**
 * IDE Workspace Host composable routing active destinations to feature workspaces.
 *
 * @param updatesContent Optional content supplied by the host for Settings → Updates.
 * @param updatesIndicatorDescription Accessible description of the pending update shown on the Updates tab.
 * @param openInitialUpdateTab Selects Updates when the desktop reopens after installing a release.
 * @param onInitialUpdateTabOpened Consumes the one-time update navigation request.
 */
@Composable
fun KNetWorkspaceHost(
    destination: DesktopDestination,
    onNavigateToDestination: (DesktopDestination) -> Unit = {},
    modifier: Modifier = Modifier,
    onClearTraffic: (suspend (TrafficSource) -> Boolean)? = null,
    importDialogViewModel: com.devuloopers.knet.ui.desktop.traffic.importcapture.CaptureImportDialogViewModel = koinViewModel(key = "capture-import-dialog"),
    updatesContent: (@Composable (compact: Boolean) -> Unit)? = null,
    updatesIndicatorDescription: String? = null,
    openInitialUpdateTab: Boolean = false,
    onInitialUpdateTabOpened: () -> Unit = {},
) {
    val apiStudioViewModel: ApiStudioViewModel = koinViewModel()
    val collectionsViewModel: CollectionsViewModel = koinViewModel()
    val koin = getKoin()
    val apiStudioProtocolContributions = remember(koin) { koin.getAll<ApiStudioWorkspaceContribution>() }
    var capturedProtocolImport by remember {
        mutableStateOf<com.devuloopers.knet.application.contract.apistudio.CapturedApiStudioRequest?>(null)
    }
    val breakpointViewModel: BreakpointManagerViewModel = koinViewModel()
    val breakpointState by breakpointViewModel.uiState.collectAsState()
    val trafficViewModel: TrafficViewModel = koinViewModel()
    val trafficProtectionViewModel: com.devuloopers.knet.ui.desktop.traffic.viewmodel.TrafficProtectionViewModel = koinViewModel()
    val networkConditionsViewModel: NetworkConditionsViewModel = koinViewModel()
    NetworkConditionsRuntimeMonitoring(networkConditionsViewModel,
        active = destination == DesktopDestination.Traffic || destination == DesktopDestination.NetworkConditions)
    val protectedTrafficViewModel: ProtectedTrafficViewModel = koinViewModel()
    val trafficState by trafficViewModel.hostState.collectAsState()
    val deviceWorkspaces: DeviceWorkspaceViewModel = koinViewModel()
    val deviceWorkspaceState by deviceWorkspaces.navigationState.collectAsState()
    val workspace = when (val source = deviceWorkspaceState.source) {
        is com.devuloopers.knet.application.contract.traffic.TrafficSource.Device -> com.devuloopers.knet.domain.policy.PolicyWorkspace.Device(source.id)
        else -> com.devuloopers.knet.domain.policy.PolicyWorkspace.Other
    }
    val importWorkspaceName = (deviceWorkspaceState.source as? com.devuloopers.knet.application.contract.traffic.TrafficSource.Device)?.let { source ->
        deviceWorkspaceState.devices.firstOrNull { it.device.id == source.id }?.device?.displayName
    } ?: "Other traffic"
    val showImport = remember(importDialogViewModel, workspace, importWorkspaceName) {
        { importDialogViewModel.show(workspace, importWorkspaceName) }
    }
    LaunchedEffect(deviceWorkspaceState.source) {
        trafficViewModel.selectSource(deviceWorkspaceState.source)
        breakpointViewModel.selectWorkspace(workspace)
        networkConditionsViewModel.selectWorkspace(workspace)
        protectedTrafficViewModel.selectWorkspace(workspace)
    }
    LaunchedEffect(trafficState.prefilledBreakpointRule?.id) {
        trafficState.prefilledBreakpointRule?.let { prepared ->
            breakpointViewModel.openPreparedDraft(prepared, trafficState.prefilledBreakpointProtocolValues, trafficState.breakpointWorkspace)
            trafficViewModel.closeBreakpointDrawer()
        }
    }
    DisposableEffect(destination) {
        deviceWorkspaces.setMonitoring(destination == DesktopDestination.Traffic)
        onDispose { deviceWorkspaces.setMonitoring(false) }
    }
    val drawerEvent = breakpointState.activeEvent?.takeIf { event ->
        trafficState.paused[event.candidate.exchangeId.value] == event.id
    }
    val messageDrawerEvent = breakpointState.activeMessageEvent?.takeIf { event ->
        trafficState.paused[event.candidate.exchangeId.value] == event.id
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (destination) {
            DesktopDestination.Traffic -> {
                JwtInspectionHost(Modifier.fillMaxSize()) {
                    TrafficScreen(
                        onImportCapture = showImport,
                        interceptsControl = {
                            InterceptsQuickControl(breakpointState, workspace,
                                breakpointViewModel::toggleGlobalInterception, breakpointViewModel::clearError)
                        },
                        onClearFeed = onClearTraffic,
                        protectionViewModel = trafficProtectionViewModel,
                        viewModel = trafficViewModel,
                        networkConditionsControl = {
                            val networkConditionsState by networkConditionsViewModel.quickControlState.collectAsState()
                            NetworkConditionsQuickControl(
                                configuration = networkConditionsState.configuration,
                                onEnabledChange = networkConditionsViewModel::setEnabled,
                                onActivateProfile = networkConditionsViewModel::activateGlobalProfile,
                                onOpenNetworkConditions = { onNavigateToDestination(DesktopDestination.NetworkConditions) },
                                errorMessage = networkConditionsState.errorMessage,
                                onDismissError = networkConditionsViewModel::clearError,
                            )
                        },
                        throughputIndicator = {
                            val liveDeviceState by deviceWorkspaces.state.collectAsState()
                            NetworkThroughputIndicator(liveDeviceState.throughput, onOpenOverview = {
                                networkConditionsViewModel.selectTab(NetworkConditionsTab.OVERVIEW)
                                onNavigateToDestination(DesktopDestination.NetworkConditions)
                            }, scopeDescription = "Observed proxy bytes for the selected device or Other traffic, including protocol framing. Open the global Network Conditions Overview.")
                        },
                        onSendToApiStudio = { captured ->
                            if (captured.kind == RequestKindId.WEBSOCKET ||
                                captured.kind == RequestKindId.GRAPHQL_WEBSOCKET
                            ) {
                                capturedProtocolImport = captured
                            } else {
                                apiStudioViewModel.importRequestSpec(captured.spec)
                            }
                            onNavigateToDestination(DesktopDestination.ApiStudio)
                        },
                        onAddNetworkCondition = { exchangeId ->
                            networkConditionsViewModel.prepareFromTraffic(exchangeId)
                            onNavigateToDestination(DesktopDestination.NetworkConditions)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                AddEditBreakpointRuleDrawer(
                    visible = breakpointState.isAddEditDrawerVisible,
                    rule = breakpointState.editingRule,
                    isEditingExistingRule = breakpointState.editingContext.expectedRevision != null,
                    libraryContent = {
                        com.devuloopers.knet.ui.core.components.policy.RuleLibraryEditor(
                            com.devuloopers.knet.ui.core.components.policy.RuleLibraryEditorState(breakpointState.editingWorkspaceName,
                                if (breakpointState.editingContext.availability == com.devuloopers.knet.domain.policy.RuleAvailability.Shared)
                                    com.devuloopers.knet.ui.core.components.policy.RuleLibraryLocation.SHARED
                                else com.devuloopers.knet.ui.core.components.policy.RuleLibraryLocation.PRIVATE,
                                breakpointState.editingContext.expectedRevision != null, breakpointState.editingUsageNames,
                                sharedDefinition = breakpointState.editingContext.originalAvailability == com.devuloopers.knet.domain.policy.RuleAvailability.Shared),
                            breakpointViewModel::setDraftShared, breakpointViewModel::duplicateDraft)
                    },
                    saving = breakpointState.isSaving,
                    protocolDefinitions = breakpointState.protocolDefinitions,
                    initialProtocolValues = breakpointState.editingProtocolValues,
                    onDismiss = breakpointViewModel::closeDrawer,
                    onSave = { urlPattern, portCriteria, method, phase, enabled, protocolId, protocolValues ->
                        breakpointViewModel.saveRule(
                            urlPattern,
                            method,
                            phase,
                            enabled,
                            portCriteria,
                            protocolId,
                            protocolValues,
                        )
                    },
                )
            }

            DesktopDestination.ConnectDevice -> {
                val connectDeviceViewModel: ConnectDeviceViewModel = koinViewModel()
                ConnectDeviceScreen(
                    viewModel = connectDeviceViewModel,
                    modifier = Modifier.fillMaxSize(),
                )
            }


            DesktopDestination.ApiStudio -> JwtInspectionHost(Modifier.fillMaxSize()) {
                ApiStudioScreen(
                    viewModel = apiStudioViewModel,
                    collectionsViewModel = collectionsViewModel,
                    protocolContributions = apiStudioProtocolContributions,
                    capturedImport = capturedProtocolImport,
                    onCapturedImportConsumed = { capturedProtocolImport = null },
                    modifier = Modifier.fillMaxSize()
                )
            }

            DesktopDestination.Tools -> ToolsWorkspaceScreen(koinInject())

            DesktopDestination.NetworkConditions -> {
                NetworkConditionsScreen(
                    viewModel = networkConditionsViewModel,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            DesktopDestination.ProtectedTraffic -> {
                ProtectedTrafficScreen(
                    viewModel = protectedTrafficViewModel,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            DesktopDestination.Certificate -> {
                val certificateViewModel: CertificateViewModel = koinViewModel()
                CertificateManagerScreen(
                    viewModel = certificateViewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }

            DesktopDestination.Breakpoints -> {
                BreakpointManagerScreen(
                    viewModel = breakpointViewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }

            DesktopDestination.Settings -> {
                val settingsViewModel: com.devuloopers.knet.ui.desktop.settings.viewmodel.SettingsViewModel =
                    koinViewModel()
                androidx.compose.runtime.LaunchedEffect(openInitialUpdateTab) {
                    if (openInitialUpdateTab) {
                        settingsViewModel.processIntent(com.devuloopers.knet.ui.desktop.settings.model.SettingsIntent.SelectTab(
                            com.devuloopers.knet.ui.desktop.settings.model.SettingsTab.UPDATES,
                        ))
                        onInitialUpdateTabOpened()
                    }
                }
                com.devuloopers.knet.ui.desktop.settings.view.SettingsScreen(
                    viewModel = settingsViewModel,
                    modifier = Modifier.fillMaxSize(),
                    updatesContent = updatesContent,
                    updatesIndicatorDescription = updatesIndicatorDescription,
                )
            }

            else -> {
                PlaceholderWorkspaceScreen(
                    destination = destination,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Live Intercept Side Drawer Overlay
        LiveInterceptDrawer(
            state = LiveInterceptDrawerState(
                events = breakpointState.activeEvents,
                activeEvent = drawerEvent,
                isVisible = drawerEvent != null && messageDrawerEvent == null,
                resolvedPayloads = breakpointState.resolvedPayloads,
                requestDescriptors = breakpointState.requestDescriptors,
            ),
            actions = LiveInterceptDrawerActions(
                selectEvent = breakpointViewModel::selectActiveEvent,
                dropItem = breakpointViewModel::dropEvent,
                dropAll = breakpointViewModel::dropAllEvents,
                forwardRequest = { modifiedRequest ->
                    breakpointState.activeEvent?.let { event ->
                        breakpointViewModel.forwardRequest(event.id, modifiedRequest)
                    }
                },
                forwardResponse = { modifiedResponse ->
                    breakpointState.activeEvent?.let { event ->
                        breakpointViewModel.forwardResponse(event.id, modifiedResponse)
                    }
                },
                forwardUnchanged = {
                    breakpointState.activeEvent?.let { event ->
                        breakpointViewModel.forwardUnchanged(event.id)
                    }
                },
                drop = {
                    breakpointState.activeEvent?.let { event -> breakpointViewModel.dropEvent(event.id) }
                },
                disableRule = {
                    breakpointState.activeEvent?.let { event ->
                        breakpointViewModel.disableMatchingRule(event.ruleId)
                    }
                },
                dismiss = breakpointViewModel::dismissCurrentEvent,
            ),
            modifier = Modifier.fillMaxSize()
        )

        ProtocolMessageInterceptDrawer(
            state = ProtocolMessageInterceptDrawerState(
                events = breakpointState.activeMessageEvents,
                activeEvent = messageDrawerEvent,
                isVisible = messageDrawerEvent != null,
            ),
            actions = ProtocolMessageInterceptDrawerActions(
                selectEvent = breakpointViewModel::selectActiveMessageEvent,
                continueUnchanged = breakpointViewModel::continueProtocolMessage,
                replaceAndContinue = breakpointViewModel::replaceProtocolMessage,
                dropStream = breakpointViewModel::dropProtocolMessageStream,
                dismiss = breakpointViewModel::dropProtocolMessageStream,
            ),
            modifier = Modifier.fillMaxSize(),
        )

        val replacementNotice = when (destination) {
            DesktopDestination.Traffic, DesktopDestination.Breakpoints -> breakpointState.replacementNotice
            DesktopDestination.NetworkConditions -> {
                val networkState by networkConditionsViewModel.state.collectAsState()
                networkState.replacementNotice
            }
            DesktopDestination.ProtectedTraffic -> {
                val protectionState by protectedTrafficViewModel.state.collectAsState()
                protectionState.replacementNotice
            }
            else -> null
        }
        com.devuloopers.knet.ui.core.components.policy.RuleReplacementNotice(replacementNotice,
            Modifier.align(Alignment.BottomCenter).padding(KNetTheme.spacing.lg))


    }
}

@Composable
private fun PlaceholderWorkspaceScreen(
    destination: DesktopDestination,
    modifier: Modifier = Modifier
) {
    val themeColors = KNetTheme.colors
    val typography = KNetTheme.typography

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(themeColors.surfaceVariant)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(600.dp)
        ) {
            val (title, description, icon) = when (destination) {
                DesktopDestination.ApiStudio -> Triple(
                    "API Testing Studio",
                    "API request authoring, collections, and environment variables.",
                    Icons.Default.Build
                )

                DesktopDestination.Inspector -> Triple(
                    "Transaction Inspector",
                    "Header, query parameters, timeline, and payload metadata view.",
                    Icons.Default.Info
                )

                DesktopDestination.Certificate -> Triple(
                    "PKI Certificates Manager",
                    "Root certificate generation, trust stores, and CA management.",
                    Icons.Default.Lock
                )

                else -> Triple("KNet Workspace", "Developer suite workspace.", Icons.Default.Info)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp).padding(end = 8.dp),
                    tint = themeColors.accent
                )
                Text(
                    text = title,
                    style = typography.heading.copy(color = themeColors.textPrimary)
                )
            }

            Text(
                text = description,
                style = typography.bodyMedium.copy(color = themeColors.textSecondary),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 28.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionCard(
                    title = "Open Collection",
                    subtitle = "Load local project collection",
                    icon = "📁",
                    modifier = Modifier.weight(1f),
                    onClick = {}
                )
                QuickActionCard(
                    title = "Import Collection",
                    subtitle = "Postman, OpenAPI, Curl",
                    icon = "↑",
                    modifier = Modifier.weight(1f),
                    onClick = {}
                )
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeColors = KNetTheme.colors
    val typography = KNetTheme.typography
    val shapes = KNetTheme.shapes

    KNetSurface(
        modifier = modifier
            .clip(shapes.medium)
            .clickable(onClick = onClick)
            .handCursor(),
        color = themeColors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, themeColors.border),
        shape = shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = icon, style = typography.titleLarge, modifier = Modifier.padding(bottom = 4.dp))
            Text(text = title, style = typography.titleSmall.copy(color = themeColors.textPrimary))
            Text(
                text = subtitle,
                style = typography.caption.copy(color = themeColors.textMuted),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
