package com.devuloopers.knet.engine.formatter.jwt

import com.fasterxml.jackson.core.JsonFactory
import com.fasterxml.jackson.core.StreamReadConstraints
import com.fasterxml.jackson.core.StreamReadFeature
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.IOException
import java.math.BigDecimal
import kotlin.io.encoding.Base64
import kotlin.time.Instant

/** Registered NumericDate claims displayed alongside their original JSON values. */
enum class JwtDateClaim(/** JSON member name. */ val member: String) {
    /** Token expiration. */ Expiration("exp"),
    /** Issuance time. */ IssuedAt("iat"),
    /** Earliest permitted use. */ NotBefore("nbf"),
}

/** Result of local structural inspection. No issuer or signature is authenticated. */
sealed interface JwtInspection {
    /** Readable compact JWS carrying JSON claims. The signature itself is never retained. */
    class Signed internal constructor(
        headerText: () -> String,
        payloadText: () -> String,
        /** Algorithm declared by the protected header. */ val algorithm: String,
        /** Present timestamps. A null value indicates a malformed NumericDate. */
        val dates: Map<JwtDateClaim, Instant?>,
    ) : JwtInspection {
        /** Formatted header, materialized when the preview opens. */
        val header: String by lazy(headerText)
        /** Formatted claims preserving their numeric values. */
        val payload: String by lazy(payloadText)
    }
    /** Compact JWE with an identifiable encryption header. */ data object Encrypted : JwtInspection
    /** Unsecured JWT with an empty signature. */ data object Unsigned : JwtInspection
    /** Unrecognized, malformed, or incomplete input. */ data object Unrecognized : JwtInspection
    /** Input exceeds the local preview budget. */ data object TooLarge : JwtInspection
}

/** Inspects a complete raw value or HTTP Bearer credential without I/O, keys, caching or logging. */
object JwtDecoder {
    /** Maximum characters accepted for a single compact token, before decoding or JSON allocation. */
    const val MAX_TOKEN_LENGTH = 65_536
    private val json = ObjectMapper(JsonFactory.builder()
        .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(64).build())
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
    private val minimumEpoch = BigDecimal.valueOf(Instant.fromEpochSeconds(Long.MIN_VALUE).epochSeconds)
    private val maximumEpoch = BigDecimal.valueOf(Instant.fromEpochSeconds(Long.MAX_VALUE).epochSeconds)
    private val nanosecond = BigDecimal.ONE.movePointLeft(9)
    private val pretty = json.writerWithDefaultPrettyPrinter()
    private val alphabet = Regex("[A-Za-z0-9_-]*")
    private val decoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)

    /** Returns a structural result for [input]. Malformed captured values are normal input. */
    fun inspect(input: String): JwtInspection {
        if (input.length > MAX_TOKEN_LENGTH + 16) return JwtInspection.TooLarge
        val trimmed = input.trim()
        val token = if (trimmed.startsWith("Bearer ", ignoreCase = true)) trimmed.substring(7).trimStart() else trimmed
        if (token.length > MAX_TOKEN_LENGTH) return JwtInspection.TooLarge
        if ('.' !in token) return JwtInspection.Unrecognized
        val parts = token.split('.', limit = 6)
        if (parts.size != 3 && parts.size != 5) return JwtInspection.Unrecognized
        if (parts.any { it.length % 4 == 1 || !alphabet.matches(it) }) return JwtInspection.Unrecognized
        return try {
            val header = readObject(parts.first()) ?: return JwtInspection.Unrecognized
            val alg = header["alg"]?.textValue()
            if (alg.isNullOrBlank()) return JwtInspection.Unrecognized
            if (parts.size == 5) {
                if (!header["enc"]?.textValue().isNullOrBlank() && parts.last().isNotEmpty()) JwtInspection.Encrypted
                else JwtInspection.Unrecognized
            } else {
                if (header["b64"]?.let { !it.isBoolean || !it.booleanValue() } == true) return JwtInspection.Unrecognized
                val claims = readObject(parts[1]) ?: return JwtInspection.Unrecognized
                when {
                    alg == "none" && parts[2].isEmpty() -> JwtInspection.Unsigned
                    alg == "none" || parts[2].isEmpty() -> JwtInspection.Unrecognized
                    else -> JwtInspection.Signed(
                        { pretty.writeValueAsString(header) },
                        { pretty.writeValueAsString(claims) },
                        alg,
                        JwtDateClaim.entries.filter { claims.has(it.member) }.associateWith { numericDate(claims[it.member]) },
                    )
                }
            }
        } catch (_: IOException) {
            JwtInspection.Unrecognized
        } catch (_: IllegalArgumentException) {
            JwtInspection.Unrecognized
        }
    }

    private fun readObject(segment: String): JsonNode? {
        val text = decoder.decode(segment).decodeToString(throwOnInvalidSequence = true)
        return json.readTree(text)?.takeIf(JsonNode::isObject)
    }

    private fun numericDate(value: JsonNode): Instant? {
        if (!value.isNumber) return null
        val number = value.decimalValue()
        if (number < minimumEpoch || number > maximumEpoch) return null
        if (number.abs() < nanosecond) return Instant.fromEpochSeconds(0)
        val seconds = number.toLong()
        val nanos = number.remainder(BigDecimal.ONE).movePointRight(9).toLong()
        return Instant.fromEpochSeconds(seconds, nanos)
    }
}
