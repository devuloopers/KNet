package com.devuloopers.knet.domain.rules.model

import kotlinx.serialization.Serializable

import com.devuloopers.knet.traffic.model.http.HttpMethod

/**
 * Canonical authored breakpoint rule shared by management, persistence, and interception.
 *
 * Transport matching is compiled by [BreakpointTransportMatcher]. Protocol-specific matching is
 * delegated through [protocolCriteria] to an application-registered extension.
 */
@Serializable
data class BreakpointRule(
    val id: String = "",
    val name: String = "",
    val urlPattern: String = "*",
    val portCriteria: BreakpointPortCriteria = BreakpointPortCriteria.Any,
    val method: HttpMethod? = null,
    val phase: BreakpointPhase = BreakpointPhase.BOTH,
    val enabled: Boolean = true,
    val priority: Int = 0,
    val protocolCriteria: ProtocolMatchCriteria = ProtocolMatchCriteria.HttpDefault,
) {
    init {
        require(id.isNotBlank()) { "Breakpoint rule ID must not be blank." }
        require(urlPattern.isNotBlank()) { "Breakpoint URL pattern must not be blank." }
        require(priority >= 0) { "Breakpoint rule priority must not be negative." }
    }
}

/**
 * Immutable compiled matcher for the HTTP transport portion of one [BreakpointRule].
 *
 * It deliberately knows nothing about GraphQL, gRPC, WebSocket, SSE, or other semantic
 * protocols. A coordinator can reuse this instance without recompiling the URL expression for
 * every intercepted exchange.
 */
class BreakpointTransportMatcher(private val rule: BreakpointRule, requiresExactEndpoint: Boolean = false) {
    private val methodToken = rule.method?.token
    private val endpoint = rule.urlPattern.trim().endpointKey().takeIf { requiresExactEndpoint }
    private val urlExpression = if (requiresExactEndpoint) null else compileUrlExpression(rule.urlPattern)

    /** Returns whether the rule includes the concrete interception [phase]. */
    fun includes(phase: BreakpointPhase): Boolean =
        rule.phase == BreakpointPhase.BOTH || rule.phase == phase

    /**
     * Evaluates only phase, HTTP method, and absolute URL.
     *
     * Protocol-specific criteria must be evaluated separately by the owning extension.
     */
    fun matches(target: BreakpointTransportTarget, method: String, phase: BreakpointPhase): Boolean =
        rule.enabled &&
            includes(phase) &&
            (methodToken == null || methodToken.equals(method, ignoreCase = true)) &&
            rule.portCriteria.matches(target.port) &&
            (matchesUrl(target.canonicalUrl) || matchesUrl(target.portlessUrl))

    /** Compatibility convenience for callers whose input has no independent port representation. */
    fun matches(url: String, method: String, phase: BreakpointPhase): Boolean =
        matches(BreakpointTransportTarget(url, url, null), method, phase)

    private fun matchesUrl(url: String): Boolean =
        urlExpression?.containsMatchIn(url) ?: (endpoint == url.endpointKey())

    private companion object {
        fun String.endpointKey(): String {
            val url = substringBefore('#').substringBefore('?')
            val separator = url.indexOf("://")
            if (separator < 0) return url
            val pathStart = url.indexOf('/', separator + 3)
            return if (pathStart == -1) "${url.lowercase()}/"
                else url.substring(0, pathStart).lowercase() + url.substring(pathStart)
        }

        fun compileUrlExpression(pattern: String): Regex {
            if (pattern == "*" || pattern == ".*") return Regex(".*", RegexOption.IGNORE_CASE)
            val expression = if ('*' in pattern && ".*" !in pattern) {
                pattern.split('*').joinToString(".*") { Regex.escape(it) }
            } else {
                pattern
            }
            return runCatching { Regex(expression, RegexOption.IGNORE_CASE) }
                .getOrElse { Regex(Regex.escape(pattern), RegexOption.IGNORE_CASE) }
        }
    }
}

private fun BreakpointPortCriteria.matches(port: Int?): Boolean = when (this) {
    BreakpointPortCriteria.Any -> true
    is BreakpointPortCriteria.Exact -> value == port
}
