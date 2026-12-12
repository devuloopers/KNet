package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.usecase.traffic.ClearTrafficHistoryUseCase
import com.devuloopers.knet.application.usecase.traffic.TrafficHistoryClearedListener
import com.devuloopers.knet.connectivity.desktop.DesktopConnectivityRuntime
import com.devuloopers.knet.connectivity.desktop.discovery.CompanionDiscoveryPublisher
import com.devuloopers.knet.connectivity.desktop.gateway.AuthenticatedProxyGateway
import com.devuloopers.knet.connectivity.desktop.gateway.CompanionControlGatewayRuntime
import com.devuloopers.knet.connectivity.desktop.portal.DedicatedSetupPortal
import com.devuloopers.knet.connectivity.desktop.wifi.DesktopWifiSharingRuntime
import com.devuloopers.knet.core.logger.KNetLogger
import com.devuloopers.knet.data.desktop.inspection.DesktopSemanticInspectionRuntime
import com.devuloopers.knet.data.desktop.proxy.repository.DesktopProxyRuntimeAdapter
import com.devuloopers.knet.domain.settings.usecase.ObserveApplicationSettingsUseCase
import com.devuloopers.knet.products.desktop.config.DesktopConfiguration
import com.devuloopers.knet.products.desktop.di.DesktopRuntimeModules
import com.devuloopers.knet.products.desktop.lifecycle.ApplicationLifecycle
import com.devuloopers.knet.products.desktop.lifecycle.CoroutineScopeShutdownResource
import com.devuloopers.knet.products.desktop.lifecycle.ShutdownAware
import com.devuloopers.knet.storage.database.KNetDatabase
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.nio.channels.OverlappingFileLockException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/** Assembles and starts the KNet services independently of any application window. */
object DesktopRuntime {
    /**
     * Starts the application services and returns the configured dependency container.
     *
     * @param configuration Profile and listener configuration owned by this runtime.
     * @param startCompanion Enables Companion listeners and discovery. Local transport tests disable them.
     * @param historyClearedListener Optional host maintenance notification after capture history is cleared.
     * @throws IllegalStateException If the profile is already owned by another runtime.
     */
    fun start(
        configuration: DesktopConfiguration,
        startCompanion: Boolean = true,
        historyClearedListener: TrafficHistoryClearedListener? = null,
    ): Koin {
        acquireProfile(configuration)
        try {
            configureLogging(configuration)
            installExceptionHandler()
            ApplicationLifecycle.installShutdownHook()
            val koin = startDependencyInjection(configuration, historyClearedListener)
            registerLifecycleResources(koin, startCompanion)
            startStartupPolicies(koin)
            return koin
        } catch (failure: Exception) {
            ApplicationLifecycle.shutdown()
            stopKoin()
            throw failure
        }
    }

    /** Acquires the profile before opening its database, and releases it after all other resources close. */
    private fun acquireProfile(configuration: DesktopConfiguration) {
        Files.createDirectories(configuration.appDirectory)
        val channel = FileChannel.open(
            configuration.appDirectory.resolve("runtime.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE,
        )
        try {
            check(channel.tryLock() != null) { "This KNet profile is already in use." }
        } catch (failure: Exception) {
            channel.close()
            if (failure is OverlappingFileLockException) throw IllegalStateException("This KNet profile is already in use.", failure)
            throw failure
        }
        ApplicationLifecycle.registerResource("capture-profile", object : ShutdownAware {
            override fun close() = channel.close()
        })
    }

    private fun configureLogging(configuration: DesktopConfiguration) {
        KNetLogger.info(tag = "DesktopBootstrap") {
            "Logging pipeline initialized for environment [${configuration.environment.name}] at [${configuration.logDirectory}]"
        }
    }

    private fun installExceptionHandler() {
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            KNetLogger.error(tag = "DesktopBootstrap", throwable = throwable) {
                "Uncaught process exception on thread '${thread.name}': ${throwable.message}"
            }
        }
    }

    private fun startDependencyInjection(
        configuration: DesktopConfiguration,
        historyClearedListener: TrafficHistoryClearedListener?,
    ): Koin {
        val configModule = module {
            single { configuration }
            historyClearedListener?.let { listener -> single { listener } }
        }
        val koinApplication = startKoin {
            modules(listOf(configModule) + DesktopRuntimeModules.modules)
        }
        KNetLogger.info(tag = "DesktopBootstrap") {
            "Koin DI container initialized with ${DesktopRuntimeModules.modules.size + 1} runtime modules."
        }
        return koinApplication.koin
    }

    /** Registers process resources in dependency order so reverse shutdown closes the proxy before storage. */
    private fun registerLifecycleResources(koin: Koin, startCompanion: Boolean) {
        val database = koin.get<KNetDatabase>()
        ApplicationLifecycle.registerResource("database", object : ShutdownAware {
            override fun close() {
                database.close()
            }
        })

        // Reverse teardown closes ingress/proxy first, drains shared policy/transform observers next,
        // then closes SQLite. Cancellation alone would race a transaction's final rollback/commit.
        ApplicationLifecycle.registerResource("proxy-policy-scope", CoroutineScopeShutdownResource(koin.get()))

        val rulesRepository = koin.get<com.devuloopers.knet.data.desktop.policy.PolicyRepositoryViews>()
        ApplicationLifecycle.registerResource("rules-repository", object : ShutdownAware {
            override fun close() {
                rulesRepository.close()
            }
        })

        val proxyRuntime = koin.get<DesktopProxyRuntimeAdapter>()
        ApplicationLifecycle.registerResource("proxy-runtime", object : ShutdownAware {
            override fun close() {
                proxyRuntime.close()
            }
        })

        val inspectionRuntime = koin.get<DesktopSemanticInspectionRuntime>()
        ApplicationLifecycle.registerResource("inspection-runtime", object : ShutdownAware {
            override fun close() {
                inspectionRuntime.close()
            }
        })

        if (startCompanion) registerCompanionListeners(koin)
        val connectivityRuntime = koin.get<DesktopConnectivityRuntime>()
        ApplicationLifecycle.registerResource("connectivity-runtime", object : ShutdownAware {
            override fun close() {
                connectivityRuntime.close()
            }
        })

        if (startCompanion) {
            val wifiSharingRuntime = koin.get<DesktopWifiSharingRuntime>()
            ApplicationLifecycle.registerResource("wifi-sharing-runtime", object : ShutdownAware {
                override fun close() {
                    wifiSharingRuntime.close()
                }
            })
        }
    }

    /** Starts the process-owned Companion listeners and registers their shutdown resources. */
    private fun registerCompanionListeners(koin: Koin) {
        val setupPortal = koin.get<DedicatedSetupPortal>()
        runCatching(setupPortal::start).onFailure { failure ->
            KNetLogger.warn("DesktopBootstrap") {
                "Dedicated setup portal is unavailable: ${failure::class.simpleName}"
            }
        }
        ApplicationLifecycle.registerResource("setup-portal", object : ShutdownAware {
            override fun close() {
                setupPortal.close()
            }
        })

        val authenticatedGateway = koin.get<AuthenticatedProxyGateway>()
        runCatching(authenticatedGateway::start).onFailure { failure ->
            KNetLogger.warn("DesktopBootstrap") {
                "Authenticated companion gateway is unavailable: ${failure::class.simpleName}"
            }
        }
        ApplicationLifecycle.registerResource("authenticated-proxy-gateway", object : ShutdownAware {
            override fun close() {
                authenticatedGateway.close()
            }
        })

        val companionControlGateway = koin.get<CompanionControlGatewayRuntime>()
        runCatching(companionControlGateway::start).onFailure { failure ->
            KNetLogger.warn("DesktopBootstrap") {
                "Companion control gateway runtime is unavailable: ${failure::class.simpleName}"
            }
        }
        ApplicationLifecycle.registerResource("companion-control-gateway", object : ShutdownAware {
            override fun close() {
                companionControlGateway.close()
            }
        })

        val companionDiscovery = koin.get<CompanionDiscoveryPublisher>()
        runCatching(companionDiscovery::start).onFailure { failure ->
            KNetLogger.warn("DesktopBootstrap") {
                "Companion discovery advertisement is unavailable: ${failure::class.simpleName}"
            }
        }
        ApplicationLifecycle.registerResource("companion-discovery", object : ShutdownAware {
            override fun close() {
                companionDiscovery.close()
            }
        })

    }

    /** Starts process-owned policies once, independently from whether a feature screen is composed. */
    private fun startStartupPolicies(koin: Koin) {
        val policyScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        ApplicationLifecycle.registerResource("startup-policy-scope", CoroutineScopeShutdownResource(policyScope))
        koin.get<ApplicationSettingsRuntimeSynchronizer>().start(policyScope)
        koin.get<com.devuloopers.knet.data.desktop.capture.BodyDeletionWorker>().start(policyScope)
        policyScope.launch {
            try {
                // Recovery belongs to startup, not to the user's next Start Capture click. The factory shares
                // this once-only gate with capture startup and Clear, so these operations can safely overlap.
                koin.get<com.devuloopers.knet.data.desktop.capture.CanonicalCaptureSessionFactory>().recoverStartupStateOnce()
                val settings = koin.get<ObserveApplicationSettingsUseCase>().execute().first()
                if (settings.autoClearTrafficOnStartup) {
                    koin.get<ClearTrafficHistoryUseCase>().execute()
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                KNetLogger.error("DesktopBootstrap", failure) {
                    "Startup traffic-history policy failed."
                }
            }
        }
    }

}
