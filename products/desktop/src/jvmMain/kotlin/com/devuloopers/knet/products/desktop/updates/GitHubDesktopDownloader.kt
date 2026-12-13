package com.devuloopers.knet.products.desktop.updates

import dev.sigstore.KeylessVerifier
import dev.sigstore.VerificationOptions
import dev.sigstore.VerificationOptions.CertificateMatcher
import dev.sigstore.bundle.Bundle
import dev.sigstore.strings.StringMatcher
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** A local package whose digest and signed build provenance have both been verified. */
internal data class DownloadedDesktopPackage(val asset: DesktopWindowsAsset, val path: Path) {
    /** Removes the download and its dedicated staging directory. */
    fun discard() {
        runCatching { Files.deleteIfExists(path) }
        runCatching { Files.deleteIfExists(path.parent) }
    }
}

/** Downloads and verifies a single matching Windows release artifact. */
internal class GitHubDesktopDownloader(
    private val releases: GitHubDesktopReleases,
    private val directory: Path,
    private val kind: WindowsUpdatePackage = WindowsUpdatePackage.MSI,
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(5.seconds.toJavaDuration())
        .readTimeout(30.seconds.toJavaDuration())
        .followSslRedirects(false)
        .build()

    /** Stages [version] and reports completed bytes as a fraction. */
    suspend fun download(version: DesktopVersion, onProgress: (Float) -> Unit): DownloadedDesktopPackage {
        var staged: DownloadedDesktopPackage? = null
        var delivered = false
        try {
            val verified = withTimeout(10.minutes) {
                val asset = releases.installer(version, kind) ?: throw IOException("The Windows update is unavailable for this release.")
                val attestations = releases.attestations(asset)
                if (attestations.isEmpty()) throw IOException("The Windows installer has no release attestation.")
                val packageFile = runInterruptible(Dispatchers.IO) {
                    Files.createDirectories(directory)
                    val path = Files.createTempDirectory(directory, "download-").resolve(asset.name)
                    DownloadedDesktopPackage(asset, path).also { staged = it }
                }
                streamPackage(packageFile, onProgress)
                runInterruptible(Dispatchers.IO) { verifyDesktopPackageProvenance(asset, attestations) }
                packageFile
            }
            delivered = true
            return verified
        } finally {
            if (!delivered) staged?.discard()
        }
    }

    /** Copies and verifies a release archive inside the writer's own installation boundary. */
    suspend fun verifyCopy(version: DesktopVersion, source: Path, destination: Path) {
        withTimeout(10.minutes) {
            val asset = releases.installer(version, kind) ?: throw IOException("No matching Windows release artifact.")
            val attestations = releases.attestations(asset)
            runInterruptible(Dispatchers.IO) {
                val copy = DownloadedDesktopPackage(asset, destination)
                Files.newInputStream(source).use { copyVerifiedDesktopPackage(it, copy) {} }
                verifyDesktopPackageProvenance(asset, attestations)
            }
        }
    }

    private suspend fun streamPackage(staged: DownloadedDesktopPackage, onProgress: (Float) -> Unit) = coroutineScope {
        // GitHub's asset CDN advertises several addresses. OkHttp retries alternate routes when one is unreachable.
        val call = http.newCall(Request.Builder().url(staged.asset.uri.toString()).build())
        val cancellation = launch(start = CoroutineStart.UNDISPATCHED) {
            try { awaitCancellation() } finally { call.cancel() }
        }
        try {
            runInterruptible(Dispatchers.IO) {
                call.execute().use { response ->
                    if (response.code != 200 || !isReleaseDownload(response.request.url)) {
                        throw IOException("GitHub could not serve the Windows installer.")
                    }
                    copyVerifiedDesktopPackage(response.body.byteStream(), staged, onProgress)
                }
            }
        } finally {
            cancellation.cancel()
        }
    }

    private fun isReleaseDownload(url: HttpUrl): Boolean = url.isHttps &&
        url.host in setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")
}

/** Copies a bounded stream and rejects truncated, oversized or corrupted installers. */
internal fun copyVerifiedDesktopPackage(input: InputStream, staged: DownloadedDesktopPackage, onProgress: (Float) -> Unit) {
    val digest = MessageDigest.getInstance("SHA-256")
    val asset = staged.asset
    var written = 0L
    var lastPercent = -1
    Files.newOutputStream(staged.path).use { output ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            written += count
            if (written > asset.size) throw IOException("The Windows installer exceeded its published size.")
            digest.update(buffer, 0, count)
            output.write(buffer, 0, count)
            val percent = (written * 100 / asset.size).toInt()
            if (percent != lastPercent) {
                lastPercent = percent
                onProgress(percent / 100f)
            }
        }
    }
    if (written != asset.size || digest.digest().toHexString() != asset.sha256) {
        throw IOException("The Windows installer failed its integrity check.")
    }
}

/** Validates the signed artifact digest and the exact KNet release workflow and tag. */
internal fun verifyDesktopPackageProvenance(asset: DesktopWindowsAsset, attestations: List<JsonObject>) {
    val signer = "https://github.com/devuloopers/KNet/.github/workflows/release-desktop.yml@refs/tags/desktop-v${asset.version.label}"
    val policy = VerificationOptions.builder().addCertificateMatchers(
        CertificateMatcher.fulcio()
            .issuer(StringMatcher.string("https://token.actions.githubusercontent.com"))
            .subjectAlternativeName(StringMatcher.string(signer))
            .build(),
    ).build()
    val verifier = KeylessVerifier.builder().sigstorePublicDefaults().build()
    val hash = asset.sha256.hexToByteArray()
    var failure: Exception? = null
    for (attestation in attestations) {
        try {
            val bundle = Bundle.from(attestation.toString().reader())
            if (bundle.dsseEnvelope.isEmpty) continue
            verifier.verify(hash, bundle, policy)
            return
        } catch (problem: Exception) {
            if (problem is InterruptedException) throw problem
            failure = problem
        }
    }
    throw IOException("The Windows installer failed release provenance verification.", failure)
}
