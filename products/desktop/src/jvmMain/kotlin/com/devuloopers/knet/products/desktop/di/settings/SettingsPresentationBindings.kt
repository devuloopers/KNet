package com.devuloopers.knet.products.desktop.di.settings

import com.devuloopers.knet.application.contract.certificate.CertificateManagement
import com.devuloopers.knet.domain.config.AppMetadata
import com.devuloopers.knet.products.desktop.platform.DesktopSettingsPlatformActions
import com.devuloopers.knet.products.desktop.config.DesktopConfiguration
import com.devuloopers.knet.products.desktop.updates.DesktopUpdateInstaller
import com.devuloopers.knet.products.desktop.updates.DesktopUpdates
import com.devuloopers.knet.products.desktop.updates.GitHubDesktopReleases
import com.devuloopers.knet.products.desktop.updates.GitHubDesktopDownloader
import com.devuloopers.knet.products.desktop.updates.WindowsMsiInstallation
import com.devuloopers.knet.products.desktop.updates.WindowsUpdatePackage
import com.devuloopers.knet.products.desktop.updates.WindowsVersionedInstallation
import com.devuloopers.knet.ui.desktop.settings.platform.SettingsPlatformActions
import com.devuloopers.knet.ui.desktop.settings.viewmodel.SettingsViewModel
import java.net.http.HttpClient
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** View models and host adapters used by the Desktop workspace. */
internal val settingsPresentationBindings: Module = module {
    single<SettingsPlatformActions> { DesktopSettingsPlatformActions(get()) }
    single { HttpClient.newBuilder().connectTimeout(5.seconds.toJavaDuration()).build() }
    single { GitHubDesktopReleases(get()) }
    single {
        val profile = get<DesktopConfiguration>().appDirectory.toAbsolutePath().normalize()
        val directory = profile.resolve("updates")
        val versioned = WindowsVersionedInstallation.detect(profile)
        val migration = if (versioned == null) WindowsMsiInstallation.detect() else null
        val kind = when {
            versioned != null -> WindowsUpdatePackage.APP_IMAGE
            migration != null -> WindowsUpdatePackage.MSI
            else -> null
        }
        val download = kind?.let { GitHubDesktopDownloader(get(), directory, it)::download }
        DesktopUpdateInstaller(directory, download, versioned, migration?.let { it::startUpgrade })
    }
    single { DesktopUpdates(get(), get(), AppMetadata.APP_VERSION, Clock.System, get<GitHubDesktopReleases>()::latest) }
    viewModel {
        SettingsViewModel(
            observeApplicationSettings = get(),
            updateApplicationSettings = get(),
            certificateManager = get<CertificateManagement>(),
            platformActions = get(),
            ioDispatcher = Dispatchers.IO,
        )
    }
}
