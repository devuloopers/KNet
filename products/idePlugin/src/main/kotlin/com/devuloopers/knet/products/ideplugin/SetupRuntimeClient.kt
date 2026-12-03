package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.certificate.CertificateManagement
import com.devuloopers.knet.application.contract.certificate.MtlsRuleSpec
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeSetupCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeSetupResult
import com.devuloopers.knet.domain.settings.model.ApplicationSettings
import com.devuloopers.knet.domain.settings.repository.ApplicationSettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.retryWhen

/** Remote implementations of the settings and certificate contracts used by the standalone screens. */
internal class SetupRuntimeClient(private val runtime: KNetRuntimeClient) : CertificateManagement, ApplicationSettingsRepository {
    override val settings = flow {
        while (true) {
            emit(readSettings())
            delay(750)
        }
    }.retryWhen { _, _ ->
        delay(750)
        true
    }.distinctUntilChanged()

    override suspend fun update(transform: (ApplicationSettings) -> ApplicationSettings) {
        var current = readSettings()
        repeat(5) {
            val next = transform(current)
            if (next == current) return
            current = request<RuntimeSetupResult.Settings>(RuntimeSetupCommand.WriteSettings(current, next)).value
            if (current == next) return
        }
        error("Settings changed repeatedly. Try saving again.")
    }

    override suspend fun authoritySummary() = request<RuntimeSetupResult.Authority>(RuntimeSetupCommand.ReadAuthority).value

    override suspend fun installRootCertificate() =
        request<RuntimeSetupResult.Installation>(RuntimeSetupCommand.InstallAuthority).result

    override suspend fun isRootCertificateTrusted() = request<RuntimeSetupResult.Trust>(RuntimeSetupCommand.ReadTrust).trusted

    override suspend fun clientCertificates() =
        request<RuntimeSetupResult.Certificates>(RuntimeSetupCommand.ListCertificates).values

    override suspend fun importClientCertificate(path: String, alias: String, passphrase: String) =
        mutate(RuntimeSetupCommand.ImportCertificate(path, alias, passphrase))

    override suspend fun exportClientCertificate(alias: String, destinationPath: String) =
        mutate(RuntimeSetupCommand.ExportCertificate(alias, destinationPath))

    override suspend fun deleteClientCertificate(alias: String) = mutate(RuntimeSetupCommand.DeleteCertificate(alias))

    override suspend fun setClientCertificateEnabled(alias: String, enabled: Boolean) =
        mutate(RuntimeSetupCommand.EnableCertificate(alias, enabled))

    override suspend fun mtlsRules() = request<RuntimeSetupResult.MtlsRules>(RuntimeSetupCommand.ListMtlsRules).values

    override suspend fun addMtlsRule(rule: MtlsRuleSpec) = mutate(RuntimeSetupCommand.SaveMtlsRule(rule, editing = false))

    override suspend fun editMtlsRule(rule: MtlsRuleSpec) = mutate(RuntimeSetupCommand.SaveMtlsRule(rule, editing = true))

    override suspend fun deleteMtlsRule(ruleName: String) = mutate(RuntimeSetupCommand.DeleteMtlsRule(ruleName))

    private suspend fun readSettings() = request<RuntimeSetupResult.Settings>(RuntimeSetupCommand.ReadSettings).value

    private suspend fun mutate(command: RuntimeSetupCommand) {
        request<RuntimeSetupResult.Accepted>(command)
    }

    private suspend inline fun <reified Result : RuntimeSetupResult> request(command: RuntimeSetupCommand): Result {
        val reply = runtime.request(RuntimeRequest.Setup(command))
        return (reply as? RuntimeReply.Setup)?.value as? Result ?: error(when ((reply as? RuntimeReply.Error)?.code) {
            "invalid-request" -> "The KNet runtime rejected the settings or certificate values."
            "operation-failed" -> "The KNet runtime could not complete the settings or certificate operation."
            else -> "The KNet runtime is unavailable. Try again."
        })
    }
}
