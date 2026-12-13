package com.devuloopers.knet.products.ideplugin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import com.devuloopers.knet.application.contract.apistudio.CapturedApiStudioRequest
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeTrafficSource
import com.devuloopers.knet.application.contract.importcapture.CaptureImportActionDraft
import com.devuloopers.knet.application.contract.importcapture.CaptureImportFilePicker
import com.devuloopers.knet.domain.request.descriptor.RequestKindId
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import com.devuloopers.knet.identity.RegisteredDeviceId
import com.devuloopers.knet.ui.core.components.divider.HorizontalDivider
import com.devuloopers.knet.ui.core.components.inspection.InspectionWindowKeys
import com.devuloopers.knet.ui.core.components.inspection.LocalInspectionWindowKeys
import com.devuloopers.knet.ui.core.components.layout.KNetWorkspaceScaffold
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.desktop.breakpointmanager.view.InterceptsQuickControl
import com.devuloopers.knet.ui.core.components.policy.RuleReplacementNotice
import androidx.compose.ui.Alignment
import com.devuloopers.knet.ui.desktop.app.navigation.DesktopDestination
import com.devuloopers.knet.ui.desktop.tools.ToolsWorkspaceScreen
import com.devuloopers.knet.application.usecase.tools.ToolsWorkspaceSession
import com.devuloopers.knet.ui.desktop.app.navigation.rememberNavigationState
import com.devuloopers.knet.ui.desktop.app.workspace.workspaceDeviceTabLabels
import com.devuloopers.knet.ui.desktop.httppanel.jwt.JwtInspectionHost
import com.devuloopers.knet.ui.desktop.traffic.importcapture.CaptureImportDropHost
import kotlin.math.roundToInt
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Hosts the docked navigation, Traffic inspection, API Studio, Tools, and Connect Device. */
@OptIn(ExperimentalUuidApi::class)
@Composable
internal fun DockedKNetWorkspace(
    showFixture: Boolean,
    importPicker: CaptureImportFilePicker,
    pluginVersion: String?,
    tools: ToolsWorkspaceSession,
    updatesContent: @Composable (compact: Boolean) -> Unit,
    updateIndicatorDescription: String? = null,
    runtime: KNetRuntimeClient? = null,
    headerActions: @Composable () -> Unit = {},
) {
    val inspectionKeys = remember { InspectionWindowKeys() }
    val navigation = rememberNavigationState()
    val deviceWorkspaces = remember(runtime) { DockedDeviceWorkspaces() }
    var destination by remember(runtime) { mutableStateOf<DesktopDestination>(DesktopDestination.Traffic) }
    var studioOpened by remember(runtime) { mutableStateOf(false) }
    var capturedImport by remember(runtime) { mutableStateOf<CapturedApiStudioRequest?>(null) }
    val showApiStudio = destination == DesktopDestination.ApiStudio
    val showTools = destination == DesktopDestination.Tools
    val showConnectDevice = runtime != null && destination == DesktopDestination.ConnectDevice
    val showSetup = runtime != null && destination in setupDestinations
    val showPolicy = runtime != null && destination in policyDestinations
    val showTraffic = destination == DesktopDestination.Traffic
    val workspace = deviceWorkspaces.source.deviceId?.let { PolicyWorkspace.Device(RegisteredDeviceId(it)) }
        ?: PolicyWorkspace.Other
    val workspaceName = (workspace as? PolicyWorkspace.Device)?.let {
        workspaceDeviceTabLabels(deviceWorkspaces.tabs)[it.id]?.fullLabel
    } ?: "Other traffic"
    val feeds = remember(runtime) { mutableMapOf<RuntimeTrafficSource, LiveTrafficFeed>() }
    val feed = remember(runtime, deviceWorkspaces.source) {
        runtime?.let { client -> feeds.getOrPut(deviceWorkspaces.source) { LiveTrafficFeed(deviceWorkspaces.source, client) } }
    }
    LaunchedEffect(feed, showTraffic) {
        if (feed == null) return@LaunchedEffect
        while (isActive) {
            val revision = deviceWorkspaces.revision
            feed.refresh(loadHistory = showTraffic)
            feed.status?.let {
                deviceWorkspaces.updateRoster(it.devices, revision)
                val retainedDevices = deviceWorkspaces.tabs.mapTo(HashSet()) { entry -> entry.id.value }
                feeds.keys.removeIf { source -> source.deviceId != null && source.deviceId !in retainedDevices }
            }
            delay(if (feed.status == null) 2_000 else 750)
        }
    }
    val dimensions = KNetTheme.dimensions
    val spacing = KNetTheme.spacing
    val railWidth = dimensions.navigationWidth + dimensions.dividerThickness
    var workspaceCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var startCaptureTopInset by remember { mutableStateOf<Int?>(null) }
    val railTopPadding = with(LocalDensity.current) {
        // The sidebar item already includes its own vertical padding. Match in pixels before converting back to dp.
        startCaptureTopInset?.let { (it - spacing.xxs.roundToPx()).coerceAtLeast(0).toDp() } ?: spacing.sm
    }
    DockedPolicyHost(runtime, workspace, destination, importPicker) { policies ->
        val breakpointState = policies?.breakpoints?.uiState?.collectAsState()?.value
        CompositionLocalProvider(LocalInspectionWindowKeys provides inspectionKeys) {
            val workspaceContent: @Composable () -> Unit = {
                Column(
                    Modifier.fillMaxSize().onPreviewKeyEvent { event ->
                        inspectionKeys.handle(event) || navigation.handleKeyEvent(event)
                    }
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(KNetTheme.colors.background)
                            .padding(horizontal = KNetTheme.spacing.sm),
                    ) {
                        DockedDeviceWorkspaceTabs(deviceWorkspaces, Modifier.weight(1f), breakpointState?.pendingByWorkspace.orEmpty())
                        headerActions()
                    }
                    // Place the divider below the Swing toolbar so both tabs and actions share the same line.
                    HorizontalDivider(thickness = dimensions.dividerThickness)
                    Box(Modifier.fillMaxWidth().weight(1f).onPlaced { workspaceCoordinates = it }) {
                        KNetWorkspaceScaffold(Modifier.padding(start = railWidth)) {
                            // Keep Traffic composed so its source, filters, and selection survive navigation.
                            Layout(modifier = Modifier.fillMaxSize(), content = {
                                JwtInspectionHost(Modifier.fillMaxSize()) {
                                    if (runtime == null || feed == null) DockedTrafficWorkspace(showFixture)
                                    else LiveTrafficWorkspace(
                                        runtime = runtime,
                                        feed = feed,
                                        active = showTraffic,
                                        startCaptureModifier = Modifier.onGloballyPositioned { button ->
                                            workspaceCoordinates?.takeIf { it.isAttached }?.let { workspace ->
                                                startCaptureTopInset = workspace.localPositionOf(button, Offset.Zero).y.roundToInt()
                                            }
                                        },
                                        onSendToStudio = { captured ->
                                            capturedImport = captured
                                            studioOpened = true
                                            destination = DesktopDestination.ApiStudio
                                        },
                                        policies = policies,
                                        onOpenImport = policies?.let { host -> { host.imports.show(workspace, workspaceName) } },
                                        onOpenConditions = { destination = DesktopDestination.NetworkConditions },
                                        interceptsControl = {
                                            if (policies != null && breakpointState != null) {
                                                InterceptsQuickControl(breakpointState, workspace,
                                                    policies.breakpoints::toggleGlobalInterception, policies.breakpoints::clearError)
                                            }
                                        },
                                    )
                                }
                                if (runtime != null && studioOpened) {
                                    DockedApiStudioWorkspace(
                                        runtime, active = showApiStudio, capturedImport = capturedImport,
                                        onCapturedImportConsumed = { capturedImport = null },
                                    )
                                }
                                if (showConnectDevice) {
                                    Box(Modifier.fillMaxSize()) { DockedConnectDeviceWorkspace(runtime::request) }
                                }
                                if (showSetup) {
                                    DockedSetupWorkspace(runtime, destination, updatesContent, updateIndicatorDescription)
                                }
                                if (showPolicy && policies != null) DockedPolicyScreen(policies, destination)
                                if (showTools) ToolsWorkspaceScreen(tools)
                            }) { children, constraints ->
                                val visible = when {
                                    showTools || showConnectDevice || showSetup || showPolicy -> children.last()
                                    showApiStudio -> children[1]
                                    else -> children.first()
                                }.measure(constraints)
                                layout(visible.width, visible.height) { visible.placeRelative(0, 0) }
                            }
                        }
                        DockedNavigationRail(
                            navigation = navigation,
                            collapsedWidth = railWidth,
                            topPadding = railTopPadding,
                            pluginVersion = pluginVersion,
                            updateIndicatorDescription = updateIndicatorDescription,
                            onShowTraffic = { destination = DesktopDestination.Traffic },
                            onApiStudio = if (runtime == null) null else {
                                {
                                    studioOpened = true
                                    destination = DesktopDestination.ApiStudio
                                }
                            },
                            onConnectDevice = if (runtime == null) null else {
                                {
                                    destination = DesktopDestination.ConnectDevice
                                }
                            },
                            currentDestination = destination,
                            additionalDestinations = availableDestinations(runtime).associateWith { target ->
                                { destination = target }
                            },
                        )
                        if (policies != null && breakpointState != null) {
                            DockedInterceptOverlays(policies.breakpoints, breakpointState, showTraffic)
                            val replacement = when (destination) {
                                DesktopDestination.Traffic, DesktopDestination.Breakpoints -> breakpointState.replacementNotice
                                DesktopDestination.NetworkConditions -> policies.conditions.state.collectAsState().value.replacementNotice
                                DesktopDestination.ProtectedTraffic -> policies.protection.state.collectAsState().value.replacementNotice
                                else -> null
                            }
                            RuleReplacementNotice(replacement, Modifier.align(Alignment.BottomCenter).padding(KNetTheme.spacing.lg))
                        }
                    }
                }
            }
            if (policies == null) workspaceContent() else CaptureImportDropHost(
                viewModel = policies.imports,
                workspace = workspace,
                workspaceName = workspaceName,
                onReady = { draft ->
                    destination = when (draft) {
                        is CaptureImportActionDraft.ApiStudio -> {
                            capturedImport = CapturedApiStudioRequest(Uuid.random().toString(), RequestKindId.HTTP, draft.request)
                            studioOpened = true
                            DesktopDestination.ApiStudio
                        }
                        is CaptureImportActionDraft.Intercept -> {
                            policies.breakpoints.openImportedDraft(draft)
                            DesktopDestination.Breakpoints
                        }
                        is CaptureImportActionDraft.NetworkConditions -> {
                            policies.conditions.openImportedDraft(draft)
                            DesktopDestination.NetworkConditions
                        }
                        is CaptureImportActionDraft.ProtectedTraffic -> {
                            policies.protection.openImportedDraft(draft)
                            DesktopDestination.ProtectedTraffic
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            ) { workspaceContent() }
            if (runtime != null) {
                DockedDeviceCloseDialog(deviceWorkspaces, runtime) { cleared ->
                    feeds[cleared]?.historyCleared()
                }
            }
        }
    }
}

private val setupDestinations = setOf(DesktopDestination.Certificate, DesktopDestination.Settings)
private val policyDestinations = setOf(DesktopDestination.ProtectedTraffic, DesktopDestination.NetworkConditions, DesktopDestination.Breakpoints)

private fun availableDestinations(runtime: KNetRuntimeClient?): Set<DesktopDestination> =
    if (runtime == null) setOf(DesktopDestination.Tools) else setupDestinations + policyDestinations + DesktopDestination.Tools
