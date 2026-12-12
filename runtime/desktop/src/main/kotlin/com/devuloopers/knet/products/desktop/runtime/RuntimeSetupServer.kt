package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.contract.certificate.CertificateManagement
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeSetupCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeSetupResult
import com.devuloopers.knet.application.usecase.traffic.ChangeSavedTrafficFiltersUseCase
import com.devuloopers.knet.application.usecase.traffic.LoadSavedTrafficFiltersUseCase
import com.devuloopers.knet.domain.settings.usecase.ObserveApplicationSettingsUseCase
import com.devuloopers.knet.domain.settings.usecase.UpdateApplicationSettingsUseCase
import com.devuloopers.knet.domain.workspace.usecase.GetWorkspaceLayoutUseCase
import com.devuloopers.knet.domain.workspace.usecase.UpdateWorkspaceLayoutUseCase
import kotlinx.coroutines.flow.first
import org.koin.core.Koin

/** Connects the private setup protocol to Desktop's certificate and settings services. */
internal class RuntimeSetupServer(private val koin: Koin) {
    private val certificates: CertificateManagement get() = koin.get()

    /** Reads the same validated listener preferences as Desktop. */
    suspend fun readSettings() = koin.get<ObserveApplicationSettingsUseCase>().execute().first()

    /** Executes one setup request against the runtime's own profile. */
    suspend fun execute(command: RuntimeSetupCommand): RuntimeSetupResult = when (command) {
        RuntimeSetupCommand.ReadSettings -> RuntimeSetupResult.Settings(readSettings())
        RuntimeSetupCommand.ReadTrafficLayout -> RuntimeSetupResult.TrafficLayout(
            koin.get<GetWorkspaceLayoutUseCase>().execute().first(),
        )
        RuntimeSetupCommand.ReadSavedTrafficFilters -> RuntimeSetupResult.SavedTrafficFilters(
            koin.get<LoadSavedTrafficFiltersUseCase>().execute(),
        )
        is RuntimeSetupCommand.ChangeSavedTrafficFilters -> RuntimeSetupResult.SavedTrafficFiltersChanged(
            koin.get<ChangeSavedTrafficFiltersUseCase>().execute(command.change),
        )
        is RuntimeSetupCommand.UpdateTrafficLayout -> {
            koin.get<UpdateWorkspaceLayoutUseCase>().execute { current ->
                current.copy(
                    trafficAutoScroll = command.scroll ?: current.trafficAutoScroll,
                    trafficTableColumnWidths = command.widths ?: current.trafficTableColumnWidths,
                )
            }
            RuntimeSetupResult.Accepted
        }
        is RuntimeSetupCommand.WriteSettings -> {
            koin.get<UpdateApplicationSettingsUseCase>().execute { current ->
                if (current == command.expected) command.updated else current
            }
            RuntimeSetupResult.Settings(readSettings())
        }
        RuntimeSetupCommand.ReadAuthority -> RuntimeSetupResult.Authority(certificates.authoritySummary())
        RuntimeSetupCommand.ReadTrust -> RuntimeSetupResult.Trust(certificates.isRootCertificateTrusted())
        RuntimeSetupCommand.InstallAuthority -> RuntimeSetupResult.Installation(certificates.installRootCertificate())
        RuntimeSetupCommand.ListCertificates -> RuntimeSetupResult.Certificates(certificates.clientCertificates())
        is RuntimeSetupCommand.ImportCertificate -> mutate { importClientCertificate(command.path, command.alias, command.passphrase) }
        is RuntimeSetupCommand.ExportCertificate -> mutate { exportClientCertificate(command.alias, command.path) }
        is RuntimeSetupCommand.DeleteCertificate -> mutate { deleteClientCertificate(command.alias) }
        is RuntimeSetupCommand.EnableCertificate -> mutate { setClientCertificateEnabled(command.alias, command.enabled) }
        RuntimeSetupCommand.ListMtlsRules -> RuntimeSetupResult.MtlsRules(certificates.mtlsRules())
        is RuntimeSetupCommand.SaveMtlsRule -> mutate {
            if (command.editing) editMtlsRule(command.rule) else addMtlsRule(command.rule)
        }
        is RuntimeSetupCommand.DeleteMtlsRule -> mutate { deleteMtlsRule(command.ruleName) }
    }

    private suspend fun mutate(operation: suspend CertificateManagement.() -> Unit): RuntimeSetupResult {
        certificates.operation()
        return RuntimeSetupResult.Accepted
    }
}
