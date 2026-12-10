package com.devuloopers.knet.application.contract.desktopruntime

import com.devuloopers.knet.application.contract.certificate.CertificateAuthoritySummary
import com.devuloopers.knet.application.contract.certificate.ClientCertificateSummary
import com.devuloopers.knet.application.contract.certificate.MtlsRuleSpec
import com.devuloopers.knet.application.contract.certificate.TrustInstallationResult
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChange
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChangeResult
import com.devuloopers.knet.domain.settings.model.ApplicationSettings
import com.devuloopers.knet.domain.workspace.model.TrafficAutoScrollSettings
import com.devuloopers.knet.domain.workspace.model.TrafficTableColumnWidths
import com.devuloopers.knet.domain.workspace.model.WorkspaceLayoutSettings
import kotlinx.serialization.Serializable

/** Application preferences and certificate management over the private runtime pipe. */
@Serializable
public sealed interface RuntimeSetupCommand {
    /** Reads application settings stored by the capture runtime. */
    @Serializable public data object ReadSettings : RuntimeSetupCommand

    /** Reads saved Traffic presentation preferences in this product profile. */
    @Serializable public data object ReadTrafficLayout : RuntimeSetupCommand

    /** Reads the shared preset catalog for the runtime's product profile. */
    @Serializable public data object ReadSavedTrafficFilters : RuntimeSetupCommand

    /** Applies a catalog edit without changing any Traffic tab's active query. */
    @Serializable public data class ChangeSavedTrafficFilters(public val change: SavedTrafficFilterChange) : RuntimeSetupCommand

    /** Updates only Traffic layout fields, leaving other workspace settings to their owning screens. */
    @Serializable public data class UpdateTrafficLayout(
        public val scroll: TrafficAutoScrollSettings? = null,
        public val widths: TrafficTableColumnWidths? = null,
    ) : RuntimeSetupCommand

    /** Updates settings only when the runtime still holds the expected baseline. */
    @Serializable public data class WriteSettings(
        public val expected: ApplicationSettings,
        public val updated: ApplicationSettings,
    ) : RuntimeSetupCommand

    /** Reads the runtime's root authority summary. */
    @Serializable public data object ReadAuthority : RuntimeSetupCommand

    /** Reads the root authority's OS trust status. */
    @Serializable public data object ReadTrust : RuntimeSetupCommand

    /** Runs the shared root authority installation workflow. */
    @Serializable public data object InstallAuthority : RuntimeSetupCommand

    /** Lists metadata for stored client certificates. */
    @Serializable public data object ListCertificates : RuntimeSetupCommand

    /** Imports a certificate from a local file selected by the user. */
    @Serializable public data class ImportCertificate(
        public val path: String,
        public val alias: String,
        public val passphrase: String,
    ) : RuntimeSetupCommand {
        override fun toString(): String = "ImportCertificate"
    }

    /** Exports one stored certificate to a user-selected file. */
    @Serializable public data class ExportCertificate(public val alias: String, public val path: String) : RuntimeSetupCommand

    /** Deletes the selected certificate from the runtime profile. */
    @Serializable public data class DeleteCertificate(public val alias: String) : RuntimeSetupCommand

    /** Activates or deactivates the selected client certificate. */
    @Serializable public data class EnableCertificate(public val alias: String, public val enabled: Boolean) : RuntimeSetupCommand

    /** Lists the runtime's mTLS rules. */
    @Serializable public data object ListMtlsRules : RuntimeSetupCommand

    /** Creates or edits an mTLS rule. */
    @Serializable public data class SaveMtlsRule(public val rule: MtlsRuleSpec, public val editing: Boolean) : RuntimeSetupCommand

    /** Deletes the named mTLS rule. */
    @Serializable public data class DeleteMtlsRule(public val ruleName: String) : RuntimeSetupCommand
}

/** Typed settings and certificate replies without key material. */
@Serializable
public sealed interface RuntimeSetupResult {
    /** Current settings, including the competing value after a stale write. */
    @Serializable public data class Settings(public val value: ApplicationSettings) : RuntimeSetupResult

    /** Workspace layout shared with the standalone presentation. */
    @Serializable public data class TrafficLayout(public val value: WorkspaceLayoutSettings) : RuntimeSetupResult

    /** Saved presets available to any Traffic tab in the profile. */
    @Serializable public data class SavedTrafficFilters(public val values: List<SavedTrafficFilter>) : RuntimeSetupResult

    /** Result of a committed or rejected edit to the saved preset catalog. */
    @Serializable public data class SavedTrafficFiltersChanged(public val result: SavedTrafficFilterChangeResult) : RuntimeSetupResult

    /** Root authority summary. */
    @Serializable public data class Authority(public val value: CertificateAuthoritySummary) : RuntimeSetupResult

    /** Observed trust status. */
    @Serializable public data class Trust(public val trusted: Boolean) : RuntimeSetupResult

    /** Result of the operating system trust workflow. */
    @Serializable public data class Installation(public val result: TrustInstallationResult) : RuntimeSetupResult

    /** Stored certificate summaries. */
    @Serializable public data class Certificates(public val values: List<ClientCertificateSummary>) : RuntimeSetupResult

    /** Configured certificate-selection rules. */
    @Serializable public data class MtlsRules(public val values: List<MtlsRuleSpec>) : RuntimeSetupResult

    /** A mutation committed without a returned body. */
    @Serializable public data object Accepted : RuntimeSetupResult
}
