package com.devuloopers.knet.application.contract.traffic

import kotlinx.serialization.Serializable

/** The six Traffic controls that define a filter, independent of its device, rows, or layout. */
@Serializable
public data class TrafficFilterCriteria(
    /** Text entered into the Traffic search field. */ public val search: String = "",
    /** Semantic capture record type. */ public val type: TrafficTypeFilter = TrafficTypeFilter.ALL,
    /** Original HTTP or HTTPS scheme. */ public val scheme: SchemeFilter = SchemeFilter.ALL,
    /** Negotiated HTTP application version. */ public val version: HttpVersionFilter = HttpVersionFilter.ALL,
    /** HTTP request method. */ public val method: MethodFilter = MethodFilter.ALL,
    /** HTTP response status family. */ public val status: StatusFilter = StatusFilter.ALL,
)

/** Semantic record types selectable in the Traffic toolbar. */
@Serializable
public enum class TrafficTypeFilter {
    ALL, DECRYPTED, TLS_TUNNEL, OPAQUE_TCP, UDP_QUIC, PROTECTED, FAILED,
}

/** Scheme choices, independent of HTTP version. */
@Serializable
public enum class SchemeFilter { ALL, HTTP, HTTPS }

/** Negotiated HTTP application version choices. */
@Serializable
public enum class HttpVersionFilter { ALL, HTTP_1_0, HTTP_1_1, HTTP_2, HTTP_3 }

/** Request method choices. */
@Serializable
public enum class MethodFilter { ALL, GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS }

/** Response status family choices. */
@Serializable
public enum class StatusFilter { ALL, STATUS_2XX, STATUS_3XX, STATUS_4XX, STATUS_5XX }

/** Stable profile-local identity for a saved preset, independent of its display name. */
@Serializable
@JvmInline
public value class SavedTrafficFilterId(public val value: String)

/** A named snapshot that any Traffic tab in the product profile can apply. */
@Serializable
public data class SavedTrafficFilter(
    /** Stable identity for edits. */ public val id: SavedTrafficFilterId,
    /** User-facing name. */ public val name: String,
    /** Complete snapshot, including defaults. */ public val criteria: TrafficFilterCriteria,
)

/** Atomic edits accepted by the saved Traffic filter catalog. */
@Serializable
public sealed interface SavedTrafficFilterChange {
    /** Creates a named snapshot. */
    @Serializable
    public data class Create(public val name: String, public val criteria: TrafficFilterCriteria) : SavedTrafficFilterChange

    /** Changes the name while preserving the criteria. */
    @Serializable
    public data class Rename(public val id: SavedTrafficFilterId, public val name: String) : SavedTrafficFilterChange

    /** Replaces a preset's criteria with the current tab's snapshot. */
    @Serializable
    public data class Update(public val id: SavedTrafficFilterId, public val criteria: TrafficFilterCriteria) : SavedTrafficFilterChange

    /** Removes the preset from the profile catalog. */
    @Serializable
    public data class Delete(public val id: SavedTrafficFilterId) : SavedTrafficFilterChange
}

/** Validation failures that leave the catalog untouched. */
@Serializable
public enum class SavedTrafficFilterProblem { EMPTY_NAME, DUPLICATE_NAME, MISSING_PRESET }

/** Result of a catalog edit after the storage transaction finishes. */
@Serializable
public sealed interface SavedTrafficFilterChangeResult {
    /** The complete catalog after a successful edit. */
    @Serializable
    public data class Saved(public val presets: List<SavedTrafficFilter>) : SavedTrafficFilterChangeResult

    /** The edit was rejected and can be corrected or retried. */
    @Serializable
    public data class Rejected(public val problem: SavedTrafficFilterProblem) : SavedTrafficFilterChangeResult
}

/** Profile-local storage for saved Traffic filter snapshots. */
public interface SavedTrafficFilterStore {
    /** Reads the latest committed catalog. */
    public suspend fun load(): List<SavedTrafficFilter>

    /** Applies [transform] to the latest catalog atomically and returns the committed result. */
    public suspend fun update(transform: (List<SavedTrafficFilter>) -> List<SavedTrafficFilter>): List<SavedTrafficFilter>
}
