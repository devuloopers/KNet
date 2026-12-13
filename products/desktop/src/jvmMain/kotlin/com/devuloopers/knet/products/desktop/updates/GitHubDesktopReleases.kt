package com.devuloopers.knet.products.desktop.updates

import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

@ConsistentCopyVisibility
internal data class DesktopVersion private constructor(
    val label: String,
    private val major: Int,
    private val minor: Int,
    private val patch: Int,
    val stable: Boolean,
) : Comparable<DesktopVersion> {
    override fun compareTo(other: DesktopVersion): Int =
        compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch }, { it.stable })

    companion object {
        private val pattern = Regex(
            "(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)" +
                "(?:-([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?(?:\\+[0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*)?",
        )

        /** Parses a release version for numeric comparison with a stable Desktop release. */
        fun parse(value: String): DesktopVersion? {
            val match = pattern.matchEntire(value) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: return null
            return DesktopVersion(value, major, minor, patch, stable = match.groups[4] == null)
        }
    }
}

internal sealed interface DesktopReleaseResult {
    data class Published(val version: DesktopVersion, val releaseNotes: String? = null) : DesktopReleaseResult

    enum class Failure(val message: String) : DesktopReleaseResult {
        UNAVAILABLE("Couldn’t check for updates. Try again in a moment."),
        RATE_LIMITED("GitHub is limiting requests. Try again later."),
        INVALID_RELEASE("GitHub did not return a stable KNet Desktop release."),
        UNKNOWN_INSTALLED_VERSION("Couldn’t compare the installed version with the latest release."),
    }
}

/** Windows artifacts published with a stable Desktop release. */
internal enum class WindowsUpdatePackage(val extension: String) { MSI("msi"), APP_IMAGE("zip") }

/** Metadata for an exact Windows x64 artifact in the Desktop release. */
internal data class DesktopWindowsAsset(
    val version: DesktopVersion,
    val size: Long,
    val sha256: String,
    val kind: WindowsUpdatePackage = WindowsUpdatePackage.MSI,
) {
    val name: String get() = "KNet-${version.label}-windows-x64.${kind.extension}"
    val uri: URI get() = GitHubDesktopReleases.releasePage(version).resolve(
        "/devuloopers/KNet/releases/download/desktop-v${version.label}/$name",
    )
}

/** Reads the published Desktop release independently of capture and the IDE plugin. */
internal class GitHubDesktopReleases(private val http: HttpClient) {
    /** Returns a validated version or a failure that the UI can display for a manual check. */
    suspend fun latest(): DesktopReleaseResult {
        val response = try {
            withTimeoutOrNull(10.seconds) {
                http.sendAsync(apiRequest("releases/latest"), HttpResponse.BodyHandlers.ofString()).await()
            } ?: return DesktopReleaseResult.Failure.UNAVAILABLE
        } catch (_: IOException) {
            return DesktopReleaseResult.Failure.UNAVAILABLE
        }
        return when (response.statusCode()) {
            200 -> parseRelease(response.body())
            403, 429 -> DesktopReleaseResult.Failure.RATE_LIMITED
            else -> DesktopReleaseResult.Failure.UNAVAILABLE
        }
    }

    /** Retrieves the exact release selected by the user and checks its artifact metadata. */
    suspend fun installer(version: DesktopVersion, kind: WindowsUpdatePackage = WindowsUpdatePackage.MSI): DesktopWindowsAsset? =
        parseInstaller(apiBody("releases/tags/desktop-v${version.label}"), version, kind)

    /** Retrieves public Sigstore bundles associated with the expected MSI digest. */
    suspend fun attestations(asset: DesktopWindowsAsset): List<JsonObject> {
        val response = jsonObject(apiBody("attestations/sha256:${asset.sha256}"))
        return (response?.get("attestations") as? JsonArray).orEmpty().take(10).mapNotNull { entry ->
            (entry as? JsonObject)?.get("bundle") as? JsonObject
        }
    }

    private suspend fun apiBody(resource: String): String {
        val response = http.sendAsync(apiRequest(resource), HttpResponse.BodyHandlers.ofString()).await()
        if (response.statusCode() != 200) throw IOException("GitHub release metadata request failed (${response.statusCode()}).")
        return response.body()
    }

    companion object {
        private val digestPattern = Regex("sha256:[0-9a-f]{64}")

        private fun apiRequest(resource: String) = HttpRequest.newBuilder(
            URI.create("https://api.github.com/repos/devuloopers/KNet/$resource"),
        )
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "KNet-Desktop")
            .timeout(10.seconds.toJavaDuration())
            .GET().build()

        /** Accepts a published stable Desktop tag and derives version information from that tag. */
        fun parseRelease(body: String): DesktopReleaseResult {
            val invalid = DesktopReleaseResult.Failure.INVALID_RELEASE
            val release = jsonObject(body) ?: return invalid
            return publishedRelease(release) ?: invalid
        }

        /** Accepts one uploaded Windows artifact with the exact version, URL, digest and expected size. */
        fun parseInstaller(body: String, version: DesktopVersion, kind: WindowsUpdatePackage = WindowsUpdatePackage.MSI): DesktopWindowsAsset? {
            val release = jsonObject(body) ?: return null
            if (publishedRelease(release)?.version != version) return null
            val expectedName = "KNet-${version.label}-windows-x64.${kind.extension}"
            val entry = (release["assets"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
                .singleOrNull { it.string("name") == expectedName } ?: return null
            if (entry.string("state") != "uploaded") return null
            val size = (entry["size"] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
                ?.takeIf { it in 1..1_073_741_824L } ?: return null
            val digest = entry.string("digest")?.takeIf(digestPattern::matches) ?: return null
            val asset = DesktopWindowsAsset(version, size, digest.removePrefix("sha256:"), kind)
            return asset.takeIf { entry.string("browser_download_url") == it.uri.toString() }
        }

        private fun publishedRelease(release: JsonObject): DesktopReleaseResult.Published? {
            if (release.boolean("draft") != false || release.boolean("prerelease") != false) return null
            val tag = release.string("tag_name") ?: return null
            if (!tag.startsWith("desktop-v")) return null
            val version = DesktopVersion.parse(tag.removePrefix("desktop-v"))?.takeIf { it.stable } ?: return null
            val notes = release.string("body")?.lineSequence()
                ?.dropWhile { it.trim() != "### Changes in ${version.label}" }
                ?.drop(1)?.joinToString("\n")?.trim()?.take(4_000)?.takeIf(String::isNotBlank)
            return DesktopReleaseResult.Published(version, notes)
        }

        /** Selects the official release page for the validated Desktop version. */
        fun releasePage(version: DesktopVersion): URI =
            URI.create("https://github.com/devuloopers/KNet/releases/tag/desktop-v${version.label}")

        private fun jsonObject(body: String): JsonObject? = try {
            Json.parseToJsonElement(body) as? JsonObject
        } catch (_: SerializationException) {
            null
        }

        private fun JsonObject.string(key: String): String? =
            (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

        private fun JsonObject.boolean(key: String): Boolean? =
            (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
    }
}
