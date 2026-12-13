package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.contract.desktopruntime.*
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallOutcome
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallStatus
import com.devuloopers.knet.application.contract.connectivity.DeviceLanMethod
import com.devuloopers.knet.application.contract.device.DevicePresenceReader
import com.devuloopers.knet.application.contract.device.DevicePresenceStatus
import com.devuloopers.knet.application.contract.device.SourceTrafficTelemetry
import com.devuloopers.knet.application.contract.export.CaptureExportSource
import com.devuloopers.knet.application.contract.proxy.ProxyRuntimeState
import com.devuloopers.knet.application.contract.proxy.ProxyStartResult
import com.devuloopers.knet.application.contract.proxy.ProxyStopReason
import com.devuloopers.knet.application.contract.traffic.*
import com.devuloopers.knet.application.usecase.connectivity.wifi.ObserveWifiSharingUseCase
import com.devuloopers.knet.application.usecase.connectivity.CheckDeviceLanFirewallUseCase
import com.devuloopers.knet.application.usecase.device.ObserveDeviceWorkspacesUseCase
import com.devuloopers.knet.application.usecase.device.SetDeviceWorkspaceOpenUseCase
import com.devuloopers.knet.application.usecase.inspection.ObserveInspectionAnnotationsUseCase
import com.devuloopers.knet.application.usecase.pairing.CreatePairingOnboardingUseCase
import com.devuloopers.knet.application.usecase.pairing.ObservePairingOnboardingUseCase
import com.devuloopers.knet.application.usecase.pairing.PairingOnboardingAvailability
import com.devuloopers.knet.application.usecase.proxy.ObserveProxyRuntimeStateUseCase
import com.devuloopers.knet.application.usecase.proxy.StartLoopbackProxyUseCase
import com.devuloopers.knet.application.usecase.proxy.StopProxyRuntimeUseCase
import com.devuloopers.knet.application.usecase.traffic.*
import com.devuloopers.knet.connectivity.model.WifiSharingState
import com.devuloopers.knet.connectivity.desktop.gateway.AuthenticatedProxyGateway
import com.devuloopers.knet.connectivity.desktop.gateway.CompanionControlGatewayState
import com.devuloopers.knet.connectivity.desktop.gateway.CompanionControlGatewayRuntime
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import com.devuloopers.knet.engine.formatter.graphql.GraphQLHttpRequestFormatter
import com.devuloopers.knet.identity.RegisteredDeviceId
import com.devuloopers.knet.companion.model.CompanionBootstrapId
import com.devuloopers.knet.traffic.id.ConnectionId
import com.devuloopers.knet.traffic.model.absoluteUrl
import com.devuloopers.knet.traffic.model.http.ApplicationProtocol
import com.devuloopers.knet.traffic.model.http.HttpMethod
import com.devuloopers.knet.traffic.model.http.HttpScheme
import com.devuloopers.knet.traffic.model.http.HttpStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.koin.core.Koin

/** Executes request/reply commands on the runtime's existing, typed business operations. */
internal class RuntimeCommandServer(
    private val koin: Koin,
    private val scope: CoroutineScope,
    companionEnabled: Boolean,
) {
    private val studio = RuntimeStudioServer(koin, scope)
    private val setup = RuntimeSetupServer(koin)
    private val policy = RuntimePolicyServer(koin, scope)
    private val intercept = RuntimeInterceptServer(koin)
    private val imports = RuntimeImportServer(koin, scope)
    private val proxy = koin.get<ObserveProxyRuntimeStateUseCase>().execute()
    private val capture = koin.get<CaptureSessionControl>().workspaceCaptureState
    private val query = koin.get<QueryTrafficPageUseCase>()
    private val queryFacets = koin.get<QueryTrafficFacetsUseCase>()
    private val traffic = koin.get<TrafficQuery>()
    private val wifi = if (companionEnabled) koin.get<ObserveWifiSharingUseCase>().execute() else null
    private val control = if (companionEnabled) koin.get<CompanionControlGatewayRuntime>().state else null
    private val gateway = if (companionEnabled) koin.get<AuthenticatedProxyGateway>() else null
    private val firewall = if (companionEnabled) koin.get<CheckDeviceLanFirewallUseCase>() else null
    private var firewallRepair: Pair<DeviceLanMethod, Deferred<DeviceLanFirewallStatus>>? = null
    private val devices = koin.get<ObserveDeviceWorkspacesUseCase>().execute().map { entries ->
        entries.map { RuntimeDevice(it.device.id.value, it.device.displayName, it.status) }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Resolves one authorized local command. Its request and reply are never logged. */
    suspend fun execute(request: RuntimeRequest): RuntimeReply = try {
        when (request) {
            is RuntimeRequest.Status -> state(request.source)
            is RuntimeRequest.Throughput -> RuntimeReply.Throughput(koin.get<SourceTrafficTelemetry>().snapshot(request.source.toSource()))
            is RuntimeRequest.Page -> page(request)
            is RuntimeRequest.Inspect -> inspect(request)
            is RuntimeRequest.Capture -> capture(request)
            is RuntimeRequest.CloseDevice -> closeDevice(request.deviceId)
            is RuntimeRequest.Copy -> RuntimeReply.Text(koin.get<PrepareTrafficDetailsUseCase>().execute(
                CaptureExportSource.Selection(request.keys.map { it.toRecordId() }, request.source.toSource()), request.preset,
            ))
            RuntimeRequest.DeviceSetup -> deviceSetup()
            RuntimeRequest.StartDeviceProxy -> startDeviceProxy()
            is RuntimeRequest.DeviceFirewall -> RuntimeReply.DeviceFirewall(deviceFirewall(request))
            is RuntimeRequest.Studio -> RuntimeReply.Studio(studio.execute(request.command))
            is RuntimeRequest.Setup -> applySetup(request.command)
            is RuntimeRequest.Policy -> RuntimeReply.Policy(policy.execute(request.command))
            is RuntimeRequest.Intercept -> RuntimeReply.Intercept(intercept.execute(request.command))
            is RuntimeRequest.Import -> RuntimeReply.Import(imports.execute(request.command))
            is RuntimeRequest.Stream -> RuntimeReply.Stream(stream(request.source, request.command))
            is RuntimeRequest.InvitationStatus -> RuntimeReply.InvitationStatus(
                koin.get<ObservePairingOnboardingUseCase>().execute(CompanionBootstrapId(request.bootstrapId)).first()
                    == PairingOnboardingAvailability.AVAILABLE,
            )
            RuntimeRequest.PairCompanion -> {
                if (!companionReady()) RuntimeReply.Error("companion-network-unavailable")
                else {
                    val invite = koin.get<CreatePairingOnboardingUseCase>().execute()
                    RuntimeReply.Invitation(
                        invite.qrPayload, invite.expiresAtEpochMillis, invite.bootstrapId.value,
                        invite.desktopDisplayName.value, invite.controlEndpoint.host, invite.controlEndpoint.port,
                    )
                }
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: IllegalArgumentException) {
        logCommandFailure(request, failure)
        RuntimeReply.Error("invalid-request")
    } catch (failure: Exception) {
        logCommandFailure(request, failure)
        RuntimeReply.Error("operation-failed")
    }

    private fun logCommandFailure(request: RuntimeRequest, failure: Exception) {
        // Payloads, user paths, and exception messages can contain captured traffic. Report only code locations.
        val location = failure.stackTrace.firstOrNull { it.className.startsWith("com.devuloopers.knet.") }
        System.err.println("KNet runtime ${request::class.simpleName} failed: ${failure.javaClass.simpleName} at $location")
    }

    private suspend fun applySetup(command: RuntimeSetupCommand): RuntimeReply.Setup {
        val result = setup.execute(command)
        if (command is RuntimeSetupCommand.WriteSettings && result is RuntimeSetupResult.Settings &&
            result.value == command.updated && command.updated.proxyPort != command.expected.proxyPort &&
            proxy.value is ProxyRuntimeState.Running) {
            // Keep the capture choices in the runtime's reconfiguration path as Desktop does.
            koin.get<StopProxyRuntimeUseCase>().execute(ProxyStopReason.CONFIGURATION_CHANGED)
            koin.get<StartLoopbackProxyUseCase>().execute(result.value.proxyPort.value)
        }
        return RuntimeReply.Setup(result)
    }

    private fun state(source: RuntimeTrafficSource): RuntimeReply.State {
        val sourceState = capture.value.stateFor(source.workspace())
        val proxyState = proxy.value
        return RuntimeReply.State(RuntimeState(
            capture = when (sourceState) {
                CaptureSessionState.Inactive -> RuntimeCaptureState.STOPPED
                CaptureSessionState.Starting -> RuntimeCaptureState.STARTING
                is CaptureSessionState.Capturing -> RuntimeCaptureState.CAPTURING
                CaptureSessionState.Paused -> RuntimeCaptureState.PAUSED
                is CaptureSessionState.Failed -> RuntimeCaptureState.FAILED
            },
            localProxyPort = (proxyState as? ProxyRuntimeState.Running)?.handle?.endpoints?.endpoints?.firstOrNull()?.port,
            companionReady = companionReady(),
            devices = devices.value,
            failureCode = (sourceState as? CaptureSessionState.Failed)?.code ?: (proxyState as? ProxyRuntimeState.Failed)?.code,
            proxy = proxyState,
        ))
    }

    private fun companionReady(): Boolean = wifi?.value is WifiSharingState.Active &&
        control?.value is CompanionControlGatewayState.Listening && gateway?.boundPort != null

    private suspend fun deviceSetup() = RuntimeReply.DeviceSetup(
        proxy.value, wifi?.value ?: WifiSharingState.Disabled(emptyList()), setup.readSettings().proxyPort.value, companionReady(),
    )

    private suspend fun startDeviceProxy(): RuntimeReply {
        if (proxy.value is ProxyRuntimeState.Running) return deviceSetup()
        val result = capture(RuntimeRequest.Capture(RuntimeTrafficSource(), RuntimeCaptureAction.START))
        return if (result is RuntimeReply.Error) result else deviceSetup()
    }

    private suspend fun deviceFirewall(request: RuntimeRequest.DeviceFirewall): DeviceLanFirewallStatus {
        val check = firewall ?: return DeviceLanFirewallStatus(DeviceLanFirewallOutcome.NOT_APPLICABLE)
        val active = firewallRepair
        val repairing = DeviceLanFirewallStatus(DeviceLanFirewallOutcome.REPAIRING)
        return when (request.action) {
            RuntimeDeviceFirewallAction.INSPECT -> check.execute(request.method)
            RuntimeDeviceFirewallAction.REPAIR -> {
                if (active?.second?.isActive == true) {
                    if (active.first == request.method) repairing else DeviceLanFirewallStatus(DeviceLanFirewallOutcome.PENDING)
                } else {
                    // UAC can wait for user input. Keep serving other commands on the runtime pipe during the prompt.
                    firewallRepair = request.method to scope.async { check.execute(request.method, repair = true) }
                    repairing
                }
            }
            RuntimeDeviceFirewallAction.REPAIR_STATUS -> {
                if (active?.first != request.method) DeviceLanFirewallStatus(DeviceLanFirewallOutcome.UNKNOWN)
                else if (!active.second.isCompleted) repairing
                else active.second.await()
            }
        }
    }

    private suspend fun capture(request: RuntimeRequest.Capture): RuntimeReply {
        when (request.action) {
            RuntimeCaptureAction.START -> {
                val resumed = koin.get<ResumeTrafficCaptureUseCase>().execute(request.source.workspace())
                if (resumed is CaptureResumeResult.Failed) return RuntimeReply.Error(resumed.code)
                if (resumed == CaptureResumeResult.ProxyInactive) {
                    val started = koin.get<StartLoopbackProxyUseCase>().execute(setup.readSettings().proxyPort.value)
                    if (started is ProxyStartResult.Failed) return RuntimeReply.Error(started.code)
                }
            }
            RuntimeCaptureAction.PAUSE -> koin.get<PauseTrafficCaptureUseCase>().execute(request.source.workspace())
            RuntimeCaptureAction.CLEAR -> clear(request.source)
        }
        return state(request.source)
    }

    private suspend fun clear(source: RuntimeTrafficSource) {
        source.deviceId?.let { id ->
            if (devices.value.any { it.id == id }) {
                koin.get<SetDeviceWorkspaceOpenUseCase>().execute(RegisteredDeviceId(id), true)
            }
        }
        koin.get<ClearTrafficHistoryUseCase>().execute(source.toSource())
    }

    private suspend fun closeDevice(deviceId: String): RuntimeReply {
        val id = RegisteredDeviceId(deviceId)
        val entry = devices.value.firstOrNull { it.id == deviceId } ?: return RuntimeReply.Error("device-unavailable")
        val presence = koin.get<DevicePresenceReader>().presence
        fun isOnline(): Boolean = presence.value[id]?.status?.let { it != DevicePresenceStatus.OFFLINE } == true
        val keepOpen = entry.status != DevicePresenceStatus.OFFLINE || isOnline()
        val source = RuntimeTrafficSource(deviceId)
        clear(source)
        if (!keepOpen && !isOnline()) {
            val preferences = koin.get<SetDeviceWorkspaceOpenUseCase>()
            preferences.execute(id, false)
            if (isOnline()) preferences.execute(id, true)
        }
        return state(source)
    }

    private suspend fun page(request: RuntimeRequest.Page): RuntimeReply.Traffic {
        val filters = request.filters
        val window = request.window
        val criteria = TrafficPageQuery(
            cursor = request.cursor?.let(::TrafficPageCursor),
            limit = PAGE_SIZE,
            source = request.source.toSource(),
            searchContains = filters.search?.take(1_000)?.trim()?.takeIf(String::isNotEmpty),
            methods = setOfNotNull(filters.method?.let(HttpMethod::fromToken)),
            statuses = filters.statuses.map(::HttpStatus).toSet(),
            schemes = setOfNotNull(filters.scheme?.let(HttpScheme::fromToken)),
            protocols = setOfNotNull(filters.protocol?.let(ApplicationProtocol::fromToken)),
            recordFilter = filters.record,
            direction = if (window.newerThan != null) TrafficSortDirection.OLDEST_FIRST else TrafficSortDirection.NEWEST_FIRST,
            newerThan = window.newerThan,
            olderThan = window.olderThan,
            arrivalsAfter = window.arrivalsAfter,
            windowThrough = window.through,
            seenThrough = window.seenThrough,
        )
        val page = query.execute(criteria)
        val facets = if (request.cursor == null && window.olderThan == null && window.newerThan == null) queryFacets.execute(TrafficFacetQuery(
            searchContains = criteria.searchContains,
            methods = criteria.methods,
            statuses = criteria.statuses,
            protocols = criteria.protocols,
            source = criteria.source,
        )).let { counts ->
            RuntimeTrafficFacets(counts.totalCount, counts.httpCount, counts.httpsCount, counts.hasSourceTraffic)
        } else null
        val rows = page.items.map { it.readPoint to it.exchange.toRuntimeRecord(it.historySequence.value, detail = false) } +
            page.opaqueItems.map { it.readPoint to it.flow.toRuntimeRecord(it.historySequence.value) }
        val ordered = rows.sortedByDescending { it.first }
        return RuntimeReply.Traffic(
            rows = ordered.map { it.second },
            count = page.totalCount,
            nextCursor = page.nextCursor?.value,
            facets = facets,
            positions = ordered.map { it.first },
            arrivals = page.arrivals,
            latest = page.latest,
        )
    }

    private suspend fun inspect(request: RuntimeRequest.Inspect): RuntimeReply.Detail = when (val id = request.key.toRecordId()) {
        is TrafficRecordId.Opaque -> {
            val flow = traffic.getOpaqueFlow(id.id)?.takeIf { belongsTo(request.source, it.connectionId) }
            RuntimeReply.Detail(flow?.toRuntimeRecord(0))
        }
        is TrafficRecordId.Exchange -> {
            val exchange = traffic.getExchange(id.id)?.takeIf { belongsTo(request.source, it.connectionId) }
            if (exchange == null) RuntimeReply.Detail(null)
            else when (val result = koin.get<LoadTrafficExchangeDetailsUseCase>().execute(exchange.id, PREVIEW_LIMIT)) {
                LoadTrafficExchangeDetailsResult.Missing -> RuntimeReply.Detail(null)
                is LoadTrafficExchangeDetailsResult.Found -> with(result.details) {
                    val preview = requestBody.toRuntimePreview()
                    val requestHead = this.exchange.request.head
                    val graphQl = GraphQLHttpRequestFormatter.inspect(
                        method = requestHead.method.token,
                        url = this.exchange.request.absoluteUrl(),
                        contentType = requestHead.headers.firstOrNull { it.name.value.equals("Content-Type", true) }?.value.orEmpty(),
                        body = preview?.bytes,
                        bodyComplete = requestBody == TrafficBodyPreview.Empty || preview?.truncated == false,
                        learnCaptured = true,
                    )?.takeUnless { it.batchEntries.isNotEmpty() }
                    RuntimeReply.Detail(
                        record = this.exchange.toRuntimeRecord(0, detail = true),
                        requestBody = preview,
                        responseBody = responseBody.toRuntimePreview(),
                        graphQl = graphQl,
                        annotations = koin.get<ObserveInspectionAnnotationsUseCase>().execute(exchange.id).first(),
                    )
                }
            }
        }
    }

    private suspend fun stream(source: RuntimeTrafficSource, command: RuntimeStreamCommand): RuntimeStreamResult {
        val exchangeId = when (command) {
            is RuntimeStreamCommand.Revision -> command.exchange
            is RuntimeStreamCommand.Page -> command.query.exchangeId
            is RuntimeStreamCommand.Body -> command.exchange
        }
        val exchange = traffic.getExchange(exchangeId)?.takeIf { belongsTo(source, it.connectionId) }
            ?: return RuntimeStreamResult.Unavailable
        return when (command) {
            is RuntimeStreamCommand.Revision -> RuntimeStreamResult.Revision(
                koin.get<ObserveProtocolMessageChangesUseCase>().execute(exchangeId).first(),
            )
            is RuntimeStreamCommand.Page -> RuntimeStreamResult.Page(
                koin.get<QueryProtocolMessagesUseCase>().execute(command.query),
            )
            is RuntimeStreamCommand.Body -> {
                val message = koin.get<ProtocolMessageQuery>().getMessage(exchangeId, command.message)
                    ?: return RuntimeStreamResult.Unavailable
                when (val result = koin.get<LoadProtocolMessageBodyUseCase>().execute(message, exchange)) {
                    LoadProtocolMessageBodyResult.Empty -> RuntimeStreamResult.Body(null)
                    LoadProtocolMessageBodyResult.Unavailable -> RuntimeStreamResult.Unavailable
                    is LoadProtocolMessageBodyResult.Available -> RuntimeStreamResult.Body(
                        RuntimeBodyPreview(result.bytes, result.truncated), result.presentation,
                    )
                }
            }
        }
    }

    private suspend fun belongsTo(source: RuntimeTrafficSource, connection: ConnectionId?): Boolean =
        TrafficSource.fromIngress(connection?.let { traffic.getConnectionIngress(it)?.ingress }) == source.toSource()

    private fun RuntimeTrafficSource.workspace(): PolicyWorkspace = when (val source = toSource()) {
        is TrafficSource.Device -> PolicyWorkspace.Device(source.id)
        else -> PolicyWorkspace.Other
    }

    private companion object {
        const val PAGE_SIZE: Int = 100
        val PREVIEW_LIMIT = BodyPreviewLimit.Default
    }
}
