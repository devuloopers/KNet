package com.devuloopers.knet.products.ideplugin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.devuloopers.knet.application.contract.breakpoint.BreakpointInteraction
import com.devuloopers.knet.application.contract.breakpoint.BreakpointProtocolRegistry
import com.devuloopers.knet.application.contract.breakpoint.ProtocolMessageBreakpointControl
import com.devuloopers.knet.application.contract.importcapture.CaptureImportFilePicker
import com.devuloopers.knet.application.contract.protectedtraffic.ProtectedTrafficRepository
import com.devuloopers.knet.application.contract.networkconditions.NetworkConditionProtocolRegistry
import com.devuloopers.knet.application.contract.networkconditions.NetworkConditionRuntimeTelemetry
import com.devuloopers.knet.application.contract.networkconditions.NetworkConditionsRepository
import com.devuloopers.knet.application.policy.WorkspacePolicyRepositories
import com.devuloopers.knet.application.usecase.breakpoint.*
import com.devuloopers.knet.application.usecase.graphql.ObserveGraphQLPersistedQueriesUseCase
import com.devuloopers.knet.application.usecase.networkconditions.ManageNetworkConditionsUseCase
import com.devuloopers.knet.application.usecase.networkconditions.NetworkConditionProtocolRuleUseCase
import com.devuloopers.knet.application.usecase.networkconditions.PrepareNetworkConditionRule
import com.devuloopers.knet.application.usecase.protectedtraffic.DeleteProtectedTrafficRuleUseCase
import com.devuloopers.knet.application.usecase.protectedtraffic.ObserveProtectedTrafficConfigurationUseCase
import com.devuloopers.knet.application.usecase.protectedtraffic.SetProtectedTrafficDefaultActionUseCase
import com.devuloopers.knet.application.usecase.protectedtraffic.UpsertProtectedTrafficRuleUseCase
import com.devuloopers.knet.application.usecase.traffic.PrepareCaptureExportUseCase
import com.devuloopers.knet.application.usecase.traffic.ReleaseCaptureExportUseCase
import com.devuloopers.knet.application.usecase.traffic.SaveCaptureExportUseCase
import com.devuloopers.knet.application.usecase.traffic.CloseCaptureImportUseCase
import com.devuloopers.knet.application.usecase.traffic.OpenCaptureImportUseCase
import com.devuloopers.knet.application.usecase.traffic.PrepareCaptureImportActionUseCase
import com.devuloopers.knet.application.usecase.traffic.ReadCaptureImportPageUseCase
import com.devuloopers.knet.application.usecase.traffic.ReadCaptureImportRecordUseCase
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import com.devuloopers.knet.domain.request.descriptor.HttpRequestDescriptorStrategy
import com.devuloopers.knet.domain.request.usecase.DescribeRequestUseCase
import com.devuloopers.knet.domain.rules.repository.RulesRepository
import com.devuloopers.knet.domain.rules.usecase.*
import com.devuloopers.knet.engine.formatter.descriptor.GraphQlRequestDescriptorStrategy
import com.devuloopers.knet.engine.graphqlwebsocket.breakpoint.GraphQLWebSocketBreakpointExtension
import com.devuloopers.knet.engine.graphqlwebsocket.descriptor.GraphQLWebSocketRequestDescriptorStrategy
import com.devuloopers.knet.engine.graphqlwebsocket.networkconditions.GraphQLWebSocketNetworkConditionExtension
import com.devuloopers.knet.engine.graphqlwebsocket.protocol.GraphQLWebSocketEnvelopeParser
import com.devuloopers.knet.engine.grpc.GrpcNetworkConditionExtension
import com.devuloopers.knet.engine.grpc.GrpcBreakpointExtension
import com.devuloopers.knet.engine.grpc.GrpcRequestDescriptorStrategy
import com.devuloopers.knet.engine.protocol.http.HttpNetworkConditionExtension
import com.devuloopers.knet.engine.protocol.inspector.graphql.GraphQLDocumentParser
import com.devuloopers.knet.engine.protocol.inspector.graphql.GraphQLNetworkConditionExtension
import com.devuloopers.knet.engine.protocol.inspector.graphql.GraphQLBreakpointExtension
import com.devuloopers.knet.engine.sse.breakpoint.SseBreakpointExtension
import com.devuloopers.knet.engine.websocket.WebSocketBreakpointExtension
import com.devuloopers.knet.engine.websocket.WebSocketNetworkConditionExtension
import com.devuloopers.knet.engine.websocket.WebSocketRequestDescriptorStrategy
import com.devuloopers.knet.ui.desktop.app.navigation.DesktopDestination
import com.devuloopers.knet.ui.desktop.breakpointmanager.view.BreakpointManagerScreen
import com.devuloopers.knet.ui.desktop.breakpointmanager.viewmodel.BreakpointManagerViewModel
import com.devuloopers.knet.ui.desktop.httppanel.export.CaptureExportViewModel
import com.devuloopers.knet.ui.desktop.httppanel.export.DesktopCaptureExportFilePicker
import com.devuloopers.knet.ui.desktop.networkconditions.view.NetworkConditionsRuntimeMonitoring
import com.devuloopers.knet.ui.desktop.networkconditions.view.NetworkConditionsScreen
import com.devuloopers.knet.ui.desktop.networkconditions.viewmodel.NetworkConditionsViewModel
import com.devuloopers.knet.ui.desktop.protectedtraffic.view.ProtectedTrafficScreen
import com.devuloopers.knet.ui.desktop.protectedtraffic.viewmodel.ProtectedTrafficViewModel
import com.devuloopers.knet.ui.desktop.traffic.importcapture.CaptureImportDialogViewModel
import com.devuloopers.knet.ui.desktop.traffic.viewmodel.TrafficProtectionViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/** Policy editors and the live queue stay alive as the user navigates the IDE workspace. */
internal data class DockedTrafficPolicies(
    val protection: ProtectedTrafficViewModel,
    val conditions: NetworkConditionsViewModel,
    val breakpoints: BreakpointManagerViewModel,
    val intercept: InterceptRuntimeClient,
    val exports: CaptureExportViewModel,
    val imports: CaptureImportDialogViewModel,
    val trafficProtection: TrafficProtectionViewModel,
)

/** Hosts the Desktop policy editors with scoped runtime state and a panel lifetime. */
@Composable
internal fun DockedPolicyHost(
    runtime: KNetRuntimeClient?, workspace: PolicyWorkspace, destination: DesktopDestination, importPicker: CaptureImportFilePicker,
    content: @Composable (DockedTrafficPolicies?) -> Unit,
) {
    if (runtime == null) {
        content(null)
        return
    }
    val client = remember(runtime) { PolicyRuntimeClient(runtime) }
    val intercept = remember(runtime) { InterceptRuntimeClient(runtime) }
    val scope = rememberCoroutineScope()
    val studio = remember(runtime) { StudioRuntimeClient(runtime, scope) }
    val application = remember(client) {
        koinApplication { modules(policyBindings(client, intercept, studio, ImportRuntimeClient(runtime), importPicker)) }
    }
    val owner = remember(application) { object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    } }
    DisposableEffect(application) {
        onDispose {
            owner.viewModelStore.clear()
            application.close()
        }
    }
    val showNetworkConditions = destination == DesktopDestination.NetworkConditions
    val networkWorkspace = workspace.takeIf { showNetworkConditions }
    LaunchedEffect(client, networkWorkspace) {
        while (isActive) {
            client.refresh(networkWorkspace)
            delay(750)
        }
    }
    LaunchedEffect(intercept) {
        while (isActive) {
            intercept.refresh()
            delay(450)
        }
    }
    KoinIsolatedContext(application) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            val policies = DockedTrafficPolicies(
                koinViewModel(), koinViewModel(), koinViewModel(), intercept, koinViewModel(), koinViewModel(), koinViewModel(),
            )
            LaunchedEffect(workspace) {
                policies.conditions.selectWorkspace(workspace)
                policies.protection.selectWorkspace(workspace)
                policies.breakpoints.selectWorkspace(workspace)
            }
            NetworkConditionsRuntimeMonitoring(policies.conditions, active = showNetworkConditions)
            content(policies)
        }
    }
}

/** Selects one of the shared policy manager screens. */
@Composable
internal fun DockedPolicyScreen(policies: DockedTrafficPolicies, destination: DesktopDestination) {
    when (destination) {
        DesktopDestination.NetworkConditions -> NetworkConditionsScreen(policies.conditions, Modifier.fillMaxSize())
        DesktopDestination.ProtectedTraffic -> ProtectedTrafficScreen(policies.protection, Modifier.fillMaxSize())
        DesktopDestination.Breakpoints -> BreakpointManagerScreen(policies.breakpoints, Modifier.fillMaxSize())
        else -> Unit
    }
}

private fun policyBindings(client: PolicyRuntimeClient, intercept: InterceptRuntimeClient, studio: StudioRuntimeClient,
    imports: ImportRuntimeClient,
    importPicker: CaptureImportFilePicker,
) = module {
    single { WorkspacePolicyRepositories(client) }
    single<ProtectedTrafficRepository> { get<WorkspacePolicyRepositories>().protection() }
    factory { ObserveProtectedTrafficConfigurationUseCase(get()) }
    factory { SetProtectedTrafficDefaultActionUseCase(get()) }
    factory { UpsertProtectedTrafficRuleUseCase(get()) }
    factory { DeleteProtectedTrafficRuleUseCase(get()) }
    viewModel { ProtectedTrafficViewModel(get(), get(), get(), get()) }
    viewModel {
        TrafficProtectionViewModel(client::observeFlowHandling, client::protectFlow, client::protectDestination, client::resetFlow)
    }
    single<NetworkConditionsRepository> { get<WorkspacePolicyRepositories>().network() }
    single<NetworkConditionRuntimeTelemetry> { client.telemetry }
    single<PrepareNetworkConditionRule> { client.prepareCondition }
    single {
        val parser = GraphQLDocumentParser()
        NetworkConditionProtocolRegistry(listOf(
            HttpNetworkConditionExtension(),
            GraphQLNetworkConditionExtension(parser),
            GrpcNetworkConditionExtension(),
            WebSocketNetworkConditionExtension(),
            GraphQLWebSocketNetworkConditionExtension(GraphQLWebSocketEnvelopeParser(graphQLParser = parser)),
        ))
    }
    factory { NetworkConditionProtocolRuleUseCase(get()) }
    factory { ManageNetworkConditionsUseCase(get()) }
    viewModel { NetworkConditionsViewModel(get(), get(), get(), get()) }
    single<RulesRepository> { get<WorkspacePolicyRepositories>().rules() }
    single<BreakpointInteraction> { intercept }
    single<ProtocolMessageBreakpointControl> { intercept }
    single {
        val parser = GraphQLDocumentParser()
        BreakpointProtocolRegistry(listOf(
            GraphQLBreakpointExtension(parser),
            GrpcBreakpointExtension(),
            WebSocketBreakpointExtension(),
            GraphQLWebSocketBreakpointExtension(GraphQLWebSocketEnvelopeParser(graphQLParser = parser)),
            SseBreakpointExtension(),
        ))
    }
    factory { ObserveGraphQLPersistedQueriesUseCase(intercept.manifestRevision) }
    factory { ObservePendingBreakpointsUseCase(get()) }
    factory { ObservePendingProtocolMessageBreakpointsUseCase(get()) }
    factory { ResolveBreakpointUseCase(get()) }
    factory { ResolveProtocolMessageBreakpointUseCase(get()) }
    factory { ClearPendingBreakpointsUseCase(get()) }
    factory { BreakpointProtocolRuleUseCase(get()) }
    factory { GetRulesUseCase(get()) }
    factory { SaveRuleUseCase(get()) }
    factory { ToggleRuleUseCase(get()) }
    factory { DeleteRuleUseCase(get()) }
    factory { ObserveGlobalInterceptionUseCase(get()) }
    factory { ToggleGlobalInterceptionUseCase(get()) }
    viewModel {
        CaptureExportViewModel(
            PrepareCaptureExportUseCase(studio.exports),
            SaveCaptureExportUseCase(studio.exports, DesktopCaptureExportFilePicker()),
            ReleaseCaptureExportUseCase(studio.exports),
        )
    }
    viewModel {
        CaptureImportDialogViewModel(
            OpenCaptureImportUseCase(imports, importPicker),
            ReadCaptureImportPageUseCase(imports),
            ReadCaptureImportRecordUseCase(imports),
            PrepareCaptureImportActionUseCase(imports, get(), get()),
            CloseCaptureImportUseCase(imports),
        )
    }
    factory { DescribeRequestUseCase(listOf(
        GraphQlRequestDescriptorStrategy(), GrpcRequestDescriptorStrategy(), GraphQLWebSocketRequestDescriptorStrategy(),
        WebSocketRequestDescriptorStrategy(), HttpRequestDescriptorStrategy(),
    )) }
    viewModel {
        BreakpointManagerViewModel(
            getRulesUseCase = get(), observeGlobalInterceptionUseCase = get(), observePendingBreakpointsUseCase = get(),
            observePendingProtocolMessageBreakpointsUseCase = get(), saveRuleUseCase = get(), toggleRuleUseCase = get(),
            deleteRuleUseCase = get(), toggleGlobalInterceptionUseCase = get(), resolveBreakpointUseCase = get(),
            clearPendingBreakpointsUseCase = get(), resolveProtocolMessageBreakpointUseCase = get(),
            breakpointProtocolRuleUseCase = get(), describeRequestUseCase = get(), observeGraphQLPersistedQueriesUseCase = get(),
            ioDispatcher = Dispatchers.Default,
        )
    }
}
