package com.devuloopers.knet.products.desktop.updates

import java.io.IOException
import java.net.http.HttpClient
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest

/** Exercises package selection, verified transfer and the separate confirmation boundary. */
class DesktopUpdateInstallerTest {
    private val version = assertNotNull(DesktopVersion.parse("0.2.7"))
    private val content = "Example MSI bytes".toByteArray()
    private val digest = MessageDigest.getInstance("SHA-256").digest(content).toHexString()
    private val asset = DesktopWindowsAsset(version, content.size.toLong(), digest)

    @Test
    fun `only the uploaded MSI for the exact stable release is accepted`() {
        val release = """{
            "draft":false,"prerelease":false,"tag_name":"desktop-v0.2.7",
            "assets":[{"name":"${asset.name}","state":"uploaded","size":${asset.size},
                "digest":"sha256:$digest","browser_download_url":"${asset.uri}"}]
        }""".trimIndent()
        assertEquals(asset, GitHubDesktopReleases.parseInstaller(release, version))
        assertNull(GitHubDesktopReleases.parseInstaller(release.replace("desktop-v0.2.7", "desktop-v0.2.8"), version))
        assertNull(GitHubDesktopReleases.parseInstaller(release.replace("github.com", "example.invalid"), version))
        assertNull(GitHubDesktopReleases.parseInstaller(release.replace("x64.msi", "x64.zip"), version))
        assertNull(GitHubDesktopReleases.parseInstaller(release.replace(digest, "missing"), version))
    }

    @Test
    fun `versioned updates select the attested Windows app image and reject MSI metadata`() {
        val image = asset.copy(kind = WindowsUpdatePackage.APP_IMAGE)
        val release = """{
            "draft":false,"prerelease":false,"tag_name":"desktop-v0.2.7",
            "assets":[{"name":"${image.name}","state":"uploaded","size":${image.size},
                "digest":"sha256:$digest","browser_download_url":"${image.uri}"}]
        }""".trimIndent()
        assertEquals(image, GitHubDesktopReleases.parseInstaller(release, version, WindowsUpdatePackage.APP_IMAGE))
        assertNull(GitHubDesktopReleases.parseInstaller(release, version))
        assertNull(GitHubDesktopReleases.parseInstaller(
            release.replace("desktop-v0.2.7", "desktop-v0.2.8"),
            version, WindowsUpdatePackage.APP_IMAGE,
        ))
    }

    @Test
    fun `transfer parses full matching content and rejects corrupted or partial bytes`() {
        val directory = Files.createTempDirectory("knet-update-test-")
        val file = DownloadedDesktopPackage(asset, directory.resolve(asset.name))
        try {
            val progress = mutableListOf<Float>()
            copyVerifiedDesktopPackage(content.inputStream(), file, progress::add)
            assertEquals(1f, progress.last())
            assertTrue(content.contentEquals(Files.readAllBytes(file.path)))
            assertFailsWith<IOException> { copyVerifiedDesktopPackage(content.copyOf(content.size - 1).inputStream(), file) {} }
            assertFailsWith<IOException> { copyVerifiedDesktopPackage(ByteArray(content.size).inputStream(), file) {} }
            assertFailsWith<IOException> { copyVerifiedDesktopPackage(content.copyOf(content.size + 1).inputStream(), file) {} }
        } finally {
            file.discard()
        }
        assertFalse(Files.exists(directory))
    }

    @Test
    fun `only explicit confirmation for the ready release starts the installer`() = runTest {
        val directory = Files.createTempDirectory("knet-update-test-")
        val staged = DownloadedDesktopPackage(asset, Files.createDirectory(directory.resolve("download")).resolve(asset.name))
        try {
            var handoff: DownloadedDesktopPackage? = null
            val updates = DesktopUpdateInstaller(directory, { _, progress -> progress(1f); staged }) { file, _ -> handoff = file }
            assertFalse(updates.prepareInstall(version))
            updates.download(version)
            assertEquals(DesktopInstallState.Ready(version), updates.state.value)
            assertNull(handoff)
            assertFalse(updates.prepareInstall(assertNotNull(DesktopVersion.parse("0.2.8"))))
            assertTrue(updates.prepareInstall(version))
            assertEquals(staged, handoff)
            assertEquals(DesktopInstallState.Starting(version), updates.state.value)
            assertFalse(updates.prepareInstall(version))
        } finally {
            staged.discard()
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun `download can be cancelled`() = runTest {
        val directory = Files.createTempDirectory("knet-update-test-")
        try {
            val started = CompletableDeferred<Unit>()
            val updates = DesktopUpdateInstaller(directory, { _, _ -> started.complete(Unit); awaitCancellation() }) { _, _ -> }
            val download = launch { updates.download(version) }
            started.await()
            assertIs<DesktopInstallState.Downloading>(updates.state.value)
            updates.cancelDownload()
            download.join()
            assertEquals(DesktopInstallState.Idle, updates.state.value)
        } finally {
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun `closing the app after handoff leaves the verified MSI for the updater`() = runTest {
        val directory = Files.createTempDirectory("knet-update-test-")
        val staged = DownloadedDesktopPackage(asset, Files.createDirectory(directory.resolve("download")).resolve(asset.name))
        var handoff: DownloadedDesktopPackage? = null
        val portable = DesktopUpdateInstaller(directory, { _, progress ->
            copyVerifiedDesktopPackage(content.inputStream(), staged, progress)
            staged
        }) { file, _ -> handoff = file }
        try {
            assertTrue(portable.canInstall)
            assertFalse(portable.prepareInstall(version))
            portable.download(version)
            assertEquals(DesktopInstallState.Ready(version), portable.state.value)
            assertTrue(Files.exists(staged.path))
            assertNull(handoff)
            assertTrue(portable.prepareInstall(version))
            assertEquals(staged, handoff)
            portable.close()
            assertTrue(Files.exists(staged.path))
        } finally {
            staged.discard()
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun `published MSI downloads and verifies with its public release attestation`() = runBlocking {
        val tag = System.getenv("KNET_TEST_DESKTOP_UPDATE_RELEASE") ?: return@runBlocking
        val release = assertNotNull(DesktopVersion.parse(tag))
        val directory = Files.createTempDirectory("knet-update-smoke-")
        try {
            HttpClient.newBuilder().connectTimeout(15.seconds.toJavaDuration()).followRedirects(HttpClient.Redirect.NORMAL).build().use { client ->
                val published = GitHubDesktopReleases(client)
                val downloader = GitHubDesktopDownloader(published, directory)
                val staged = downloader.download(release) {}
                try {
                    assertEquals(staged.asset.size, Files.size(staged.path))
                    assertEquals(release, staged.asset.version)
                } finally {
                    staged.discard()
                }
            }
        } finally {
            Files.deleteIfExists(directory)
        }
    }
}
