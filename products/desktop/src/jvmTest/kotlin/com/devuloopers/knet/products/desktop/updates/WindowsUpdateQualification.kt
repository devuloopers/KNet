package com.devuloopers.knet.products.desktop.updates

import com.devuloopers.knet.domain.collection.model.ApiCollection
import com.devuloopers.knet.domain.collection.model.CollectionFolder
import com.devuloopers.knet.domain.collection.model.RequestHeader
import com.devuloopers.knet.domain.collection.model.SavedApiRequest
import com.devuloopers.knet.domain.collection.repository.CollectionsRepository
import com.devuloopers.knet.domain.config.AppMetadata
import com.devuloopers.knet.domain.settings.model.ProxyPort
import com.devuloopers.knet.domain.settings.usecase.ObserveApplicationSettingsUseCase
import com.devuloopers.knet.domain.settings.usecase.UpdateApplicationSettingsUseCase
import com.devuloopers.knet.products.desktop.bootstrap.DesktopBootstrap
import com.devuloopers.knet.products.desktop.config.DesktopConfiguration
import com.devuloopers.knet.products.desktop.configurePlatformRendering
import com.devuloopers.knet.products.desktop.lifecycle.ApplicationLifecycle
import com.devuloopers.knet.products.desktop.runtime.DesktopRuntime
import com.devuloopers.knet.traffic.model.http.HttpMethod
import java.nio.file.Files
import java.nio.file.Path
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.koin.dsl.module

/** An alternate entry point used only by disposable MSI qualification packages. */
suspend fun main(args: Array<String>) {
    val configuration = DesktopConfiguration.load()
    val qualification = requireNotNull(System.getenv("KNET_WINDOWS_UPDATE_QUALIFICATION"))
    val directory = Path.of(qualification).toRealPath()
    check(configuration.appDirectory.toAbsolutePath().normalize().startsWith(directory))
    if (args.firstOrNull() in setOf("--seed-profile", "--check-profile")) {
        qualifyProfile(configuration, seed = args[0] == "--seed-profile")
        return
    }
    val installation = checkNotNull(WindowsVersionedInstallation.detect(configuration.appDirectory))
    if (installation.handleCommand(args.toList())) return
    val latest = checkNotNull(DesktopVersion.parse("0.2.8"))
    val bindings = module {
        single {
            DesktopUpdates(get(), get(), AppMetadata.APP_VERSION, Clock.System) { DesktopReleaseResult.Published(latest) }
        }
        single {
            DesktopUpdateInstaller(configuration.appDirectory.resolve("updates"), { version, progress ->
                check(version == latest)
                withContext(Dispatchers.IO) {
                    val asset = directory.resolve("KNet-${version.label}-windows-x64.zip")
                    val expected = Files.readString(directory.resolve("qualification.sha256")).trim()
                    val metadata = DesktopWindowsAsset(version, Files.size(asset), expected, WindowsUpdatePackage.APP_IMAGE)
                    val destination = Files.createTempDirectory(directory, "transfer-").resolve(metadata.name)
                    val staged = DownloadedDesktopPackage(metadata, destination)
                    try {
                        // Pace a real byte copy so Settings can be inspected before staging finishes.
                        Files.newInputStream(asset).use { input ->
                            copyVerifiedDesktopPackage(input, staged) {
                                progress(it)
                                Thread.sleep(110)
                            }
                        }
                    } catch (failure: Exception) {
                        staged.discard()
                        throw failure
                    }
                    delay(1200)
                    staged
                }
            }, installation, null)
        }
    }
    configurePlatformRendering()
    DesktopBootstrap.start(configuration, listOf(bindings), startCompanion = false)
}

private suspend fun qualifyProfile(configuration: DesktopConfiguration, seed: Boolean) {
    val runtime = DesktopRuntime.start(configuration, startCompanion = false)
    try {
        val collections = runtime.get<CollectionsRepository>()
        val requestIds = listOf("upgrade-read", "upgrade-search")
        if (seed) {
            runtime.get<UpdateApplicationSettingsUseCase>().execute {
                it.copy(proxyPort = ProxyPort(19387), apiStudioTimeout = 47.seconds)
            }
            for ((index, id) in requestIds.withIndex()) {
                val request = SavedApiRequest(
                    id = id, name = "Migration request $index", method = HttpMethod.GET,
                    url = "https://example.test/updates/$index", headers = listOf(RequestHeader("X-Update-Test", "$index")),
                )
                collections.saveUnsavedRequest(request)
                collections.saveUnsavedToNewCollectionTx(
                    ApiCollection("update-collection-$index", "Migration collection $index"),
                    CollectionFolder("update-folder-$index", "Requests"),
                    request.copy(id = "$id-saved"), id,
                )
            }
        }
        val settings = runtime.get<ObserveApplicationSettingsUseCase>().execute().first()
        check(settings.proxyPort == ProxyPort(19387) && settings.apiStudioTimeout == 47.seconds)
        val saved = collections.observeCollections().first().filter { it.id.startsWith("update-collection-") }
        check(saved.size == 2)
        val requests = requestIds.mapIndexed { index, id ->
            checkNotNull(collections.getRequestById("$id-saved")).also {
                check(it.name == "Migration request $index" && it.url == "https://example.test/updates/$index")
                check(it.headers == listOf(RequestHeader("X-Update-Test", "$index")))
            }
        }
        val evidence = listOf(settings.toString(), saved.joinToString("\n"), requests.joinToString("\n")).joinToString("\n")
        val directory = configuration.appDirectory
        val snapshot = directory.resolve("qualification-profile.txt")
        if (seed) Files.writeString(snapshot, evidence)
        else check(Files.readString(snapshot) == evidence) { "Settings or collections changed during the update." }
        Files.writeString(directory.resolve("qualified-${AppMetadata.APP_VERSION}.txt"), evidence)
    } finally {
        ApplicationLifecycle.shutdown()
    }
}
