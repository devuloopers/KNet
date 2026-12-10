package com.devuloopers.knet.ui.desktop.tools

import com.devuloopers.knet.engine.formatter.jwt.JwtDateClaim
import com.devuloopers.knet.engine.formatter.jwt.JwtDecoder
import com.devuloopers.knet.engine.formatter.jwt.JwtInspection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlin.time.Instant

internal enum class JwtSection(val title: String) { Header("Header"), Payload("Payload") }

/** Keeps the source value distinct from any formatted timestamp. JSON null is a present value. */
internal data class ClaimValue(val json: JsonElement, val date: Instant?)

internal data class ClaimDiff(
    val name: String,
    val original: ClaimValue?,
    val modified: ClaimValue?,
    val change: Change,
)

internal data class JwtComparison(
    val header: List<ClaimDiff>,
    val payload: List<ClaimDiff>,
    val signaturesDiffer: Boolean,
    val counts: ChangeCounts,
)

/** Uses the existing structural decoder and compares header and payload keys independent of their order. */
internal fun compareJwt(original: String, modified: String): JwtComparison? {
    val before = JwtDecoder.inspect(original) as? JwtInspection.Signed ?: return null
    val after = JwtDecoder.inspect(modified) as? JwtInspection.Signed ?: return null
    val header = compareClaims(before.header, after.header)
    val payload = compareClaims(before.payload, after.payload, before.dates, after.dates)
    // The decoder validated the compact serialization. Keep only the comparison outcome for this segment.
    val signaturesDiffer = original.trimEnd().substringAfterLast('.') != modified.trimEnd().substringAfterLast('.')
    return JwtComparison(header, payload, signaturesDiffer, countChanges(header + payload, ClaimDiff::change))
}

private fun compareClaims(
    original: String,
    modified: String,
    originalDates: Map<JwtDateClaim, Instant?> = emptyMap(),
    modifiedDates: Map<JwtDateClaim, Instant?> = emptyMap(),
): List<ClaimDiff> {
    val before = Json.parseToJsonElement(original) as JsonObject
    val after = Json.parseToJsonElement(modified) as JsonObject
    return (before.keys + after.keys).sorted().map { name ->
        val dateClaim = JwtDateClaim.entries.firstOrNull { it.member == name }
        val left = before[name]
        val right = after[name]
        val change = when {
            left == right -> Change.Same
            left == null -> Change.Added
            right == null -> Change.Removed
            else -> Change.Changed
        }
        ClaimDiff(name, left?.let { ClaimValue(it.sortedKeys(), dateClaim?.let(originalDates::get)) },
            right?.let { ClaimValue(it.sortedKeys(), dateClaim?.let(modifiedDates::get)) }, change)
    }
}

private fun JsonElement.sortedKeys(): JsonElement = when (this) {
    is JsonObject -> JsonObject(toSortedMap().mapValues { (_, value) -> value.sortedKeys() })
    is JsonArray -> JsonArray(map { it.sortedKeys() })
    else -> this
}
