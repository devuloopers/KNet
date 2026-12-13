package com.devuloopers.knet.products.ideplugin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.devuloopers.knet.application.contract.certificate.CertificateManagement
import com.devuloopers.knet.domain.settings.repository.ApplicationSettingsRepository
import com.devuloopers.knet.domain.settings.usecase.ObserveApplicationSettingsUseCase
import com.devuloopers.knet.domain.settings.usecase.UpdateApplicationSettingsUseCase
import com.devuloopers.knet.ui.desktop.app.navigation.DesktopDestination
import com.devuloopers.knet.ui.desktop.certificate.view.CertificateManagerScreen
import com.devuloopers.knet.ui.desktop.certificate.viewmodel.CertificateViewModel
import com.devuloopers.knet.ui.desktop.settings.platform.SettingsPlatformActions
import com.devuloopers.knet.ui.desktop.settings.view.SettingsScreen
import com.devuloopers.knet.ui.desktop.settings.viewmodel.SettingsViewModel
import com.intellij.openapi.application.PathManager
import java.awt.Desktop
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/** Hosts the shared Desktop Settings and Certificates screens with IDE-owned lifecycle and runtime adapters. */
@Composable
internal fun DockedSetupWorkspace(
    runtime: KNetRuntimeClient,
    destination: DesktopDestination,
    updatesContent: @Composable (compact: Boolean) -> Unit,
    updateIndicatorDescription: String?,
) {
    val application = remember(runtime) { koinApplication { modules(setupBindings(SetupRuntimeClient(runtime))) } }
    val owner = remember(application) { object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    } }
    DisposableEffect(application) {
        onDispose {
            owner.viewModelStore.clear()
            application.close()
        }
    }
    KoinIsolatedContext(application) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            if (destination == DesktopDestination.Certificate) {
                CertificateManagerScreen(koinViewModel(), Modifier.fillMaxSize())
            } else {
                SettingsScreen(
                    viewModel = koinViewModel(),
                    modifier = Modifier.fillMaxSize(),
                    updatesContent = updatesContent,
                    updatesIndicatorDescription = updateIndicatorDescription,
                )
            }
        }
    }
}

private fun setupBindings(client: SetupRuntimeClient) = module {
    single<CertificateManagement> { client }
    single<ApplicationSettingsRepository> { client }
    single<SettingsPlatformActions> { IdeSettingsPlatformActions() }
    factory { ObserveApplicationSettingsUseCase(get()) }
    factory { UpdateApplicationSettingsUseCase(get()) }
    viewModel { CertificateViewModel(get()) }
    viewModel { SettingsViewModel(get(), get(), get(), get(), Dispatchers.IO) }
}

private class IdeSettingsPlatformActions : SettingsPlatformActions {
    private val directory = PathManager.getConfigDir().resolve("knet-runtime")

    override val dataDirectory: String get() = directory.toString()

    override suspend fun openDataDirectory(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            Desktop.getDesktop().open(Files.createDirectories(directory).toFile())
            true
        }.getOrDefault(false)
    }
}
