package com.devuloopers.knet.products.desktop.di.proxy

import com.devuloopers.knet.application.contract.proxy.ProxyRuntime
import com.devuloopers.knet.application.contract.traffic.CaptureSessionControl
import com.devuloopers.knet.application.usecase.proxy.ObserveProxyRuntimeStateUseCase
import com.devuloopers.knet.application.usecase.proxy.StartLoopbackProxyUseCase
import com.devuloopers.knet.application.usecase.proxy.StopProxyRuntimeUseCase
import com.devuloopers.knet.application.usecase.traffic.ObserveTrafficCaptureStateUseCase
import com.devuloopers.knet.data.desktop.capture.CanonicalCaptureSessionFactory
import com.devuloopers.knet.data.desktop.proxy.repository.DesktopProxyRuntimeAdapter
import com.devuloopers.knet.data.desktop.runtime.CertificateRuntimeRepository
import com.devuloopers.knet.data.desktop.runtime.ProxyRuntimeRepository
import com.devuloopers.knet.engine.certificate.CertificateManager
import com.devuloopers.knet.traffic.model.IngressAttributionLookup
import com.devuloopers.knet.engine.grpc.GrpcStreamInspectorFactory
import com.devuloopers.knet.engine.grpc.GrpcMessageBreakpointTransformerFactory
import com.devuloopers.knet.engine.websocket.WebSocketBreakpointTransformerFactory
import com.devuloopers.knet.engine.websocket.WebSocketDuplexInspectorFactory
import com.devuloopers.knet.engine.websocket.WebSocketSemanticBreakpointLayer
import com.devuloopers.knet.engine.graphqlwebsocket.breakpoint.GraphQLWebSocketBreakpointLayer
import com.devuloopers.knet.engine.websocket.WebSocketNetworkConditionTransformerFactory
import com.devuloopers.knet.engine.sse.capture.SseStreamInspectorFactory
import com.devuloopers.knet.engine.sse.breakpoint.SseBreakpointTransformerFactory
import com.devuloopers.knet.application.contract.breakpoint.ProtocolMessageBreakpointGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.dsl.onClose
import com.devuloopers.knet.engine.simulator.NetworkConditionEngine

/** Proxy transport runtime, breakpoint gate, capture session, and proxy-control composition. */
internal val proxyBindings: Module = module {
    single { com.devuloopers.knet.data.desktop.traffic.SourceTrafficMeters(System::nanoTime) }
    single<com.devuloopers.knet.traffic.model.TrafficTransferObserver> { get<com.devuloopers.knet.data.desktop.traffic.SourceTrafficMeters>() }
    single<com.devuloopers.knet.application.contract.device.SourceTrafficTelemetry> { get<com.devuloopers.knet.data.desktop.traffic.SourceTrafficMeters>() }
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }.onClose { it?.cancel() }
    single { GraphQLWebSocketBreakpointLayer(get()) } bind WebSocketSemanticBreakpointLayer::class
    single {
        GrpcMessageBreakpointTransformerFactory(
            gate = get<ProtocolMessageBreakpointGate>(),
            scope = get(),
        )
    }
    single {
        SseBreakpointTransformerFactory(
            gate = get<ProtocolMessageBreakpointGate>(),
            scope = get(),
            limits = get(),
        )
    }
    single {
        WebSocketBreakpointTransformerFactory(
            gate = get<ProtocolMessageBreakpointGate>(),
            scope = get(),
            semanticLayers = getAll<WebSocketSemanticBreakpointLayer>(),
        )
    }
    single {
        WebSocketNetworkConditionTransformerFactory(
            engine = get(),
            semanticResolver = get(),
            scope = get(),
        )
    }
    single {
        val certificates: CertificateRuntimeRepository = get()
        val certificateManager: CertificateManager = get()
        ProxyRuntimeRepository(
            serverTlsContextProvider = certificates.serverTlsContextProvider(),
            keyManagerProvider = certificateManager::getKeyManagerFactory,
            breakpointGate = get(),
            ingressAttribution = get<IngressAttributionLookup>(),
            transferObserver = get(),
            streamInspectorFactories = listOf(GrpcStreamInspectorFactory(), SseStreamInspectorFactory(get())),
            streamTransformerFactories = listOf(
                get<GrpcMessageBreakpointTransformerFactory>(),
                get<SseBreakpointTransformerFactory>(),
            ),
            duplexInspectorFactories = listOf(WebSocketDuplexInspectorFactory()),
            duplexTransformerFactories = listOf(
                get<WebSocketBreakpointTransformerFactory>(),
                get<WebSocketNetworkConditionTransformerFactory>(),
            ),
            networkConditionEngine = get<NetworkConditionEngine>(),
            networkConditionSemanticResolver = get(),
            tlsInterceptionPolicy = get(),
        )
    }
    single {
        CanonicalCaptureSessionFactory(
            database = get(),
            deletionReconciler = get(),
            bodyStore = get(),
            bodyStoreMaintenance = get(),
        )
    }
    single {
        DesktopProxyRuntimeAdapter(
            proxyRuntimeRepository = get(),
            canonicalCaptureSessionFactory = get(),
            breakpointCaptureAvailability = get(),
            automaticTlsFallback = get(),
        )
    }
    single<ProxyRuntime> { get<DesktopProxyRuntimeAdapter>() }
    single<CaptureSessionControl> { get<DesktopProxyRuntimeAdapter>() }
    factory { StartLoopbackProxyUseCase(get()) }
    factory { StopProxyRuntimeUseCase(get()) }
    factory { ObserveProxyRuntimeStateUseCase(runtime = get()) }
    factory { ObserveTrafficCaptureStateUseCase(captureControl = get()) }
}
