package com.devuloopers.knet.products.desktop.updates

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Qualifies Desktop release filtering and asynchronous update preferences across profile restarts. */
class DesktopUpdatesTest {
    @Test
    fun `only official stable desktop tags are actionable and versions compare numerically`() {
        val payload = """{"tag_name":"desktop-v0.2.10","draft":false,"prerelease":false,"html_url":"https://elsewhere.example"}"""
        val release = assertIs<DesktopReleaseResult.Published>(GitHubDesktopReleases.parseRelease(payload))
        assertTrue(release.version > assertNotNull(DesktopVersion.parse("0.2.9")))
        assertTrue(release.version > assertNotNull(DesktopVersion.parse("0.2.10-rc.1")))
        assertEquals(0, release.version.compareTo(assertNotNull(DesktopVersion.parse("0.2.10+build"))))
        assertEquals("https://github.com/devuloopers/KNet/releases/tag/desktop-v0.2.10", GitHubDesktopReleases.releasePage(release.version).toString())

        listOf(
            payload.replace("desktop-v", "companion-v"),
            payload.replace("0.2.10", "0.2.10-beta.1"),
            payload.replace("0.2.10", "0.2.010"),
            payload.replace("0.2.10", "latest"),
            payload.replace("\"draft\":false", "\"draft\":true"),
            payload.replace("\"prerelease\":false", "\"prerelease\":true"),
            "{}",
            "<html>Missing release</html>",
        ).forEach { rejected ->
            assertEquals(DesktopReleaseResult.Failure.INVALID_RELEASE, GitHubDesktopReleases.parseRelease(rejected))
        }
    }

    @Test
    fun `startup throttles across restarts and the manual check works when disabled`() = runBlocking {
        val now = TestClock()
        var fetched = 0
        var latest = published("0.2.7")
        withProfile { storage ->
            runWithStore(storage) { store, scope ->
                val updates = DesktopUpdates(store, scope, "0.2.6", now) { fetched++; latest }
                updates.checkAtStartup()
                assertEquals(latest.version, updates.await { it.lastChecked != null }.availableVersion)
            }
            runWithStore(storage) { store, scope ->
                val updates = DesktopUpdates(store, scope, "0.2.6", now) { fetched++; latest }
                val restored = updates.await { it.lastChecked != null }
                assertEquals("0.2.7", restored.availableVersion?.label)
                updates.checkAtStartup()
                assertEquals(1, fetched)
                now.advanceDay()
                updates.checkAtStartup()
                assertEquals(2, fetched)
                updates.setAutomaticChecks(false)
            }
            runWithStore(storage) { store, scope ->
                val updates = DesktopUpdates(store, scope, "0.2.6", now) { fetched++; latest }
                assertFalse(updates.await { !it.automaticChecks }.automaticChecks)
                now.advanceDay()
                updates.checkAtStartup()
                assertEquals(2, fetched)
                latest = published("0.2.10")
                updates.checkNow()
                val manual = updates.await { it.availableVersion?.label == "0.2.10" }
                assertEquals(3, fetched)
                assertEquals(now.now(), manual.lastChecked)
            }
        }
    }

    @Test
    fun `a previously dismissed update is available after restart until installed`() = runBlocking {
        val now = TestClock()
        val latest = published("0.2.6")
        withProfile { storage ->
            runWithStore(storage) { store, scope ->
                val updates = DesktopUpdates(store, scope, "0.2.5", now) { latest }
                updates.checkNow()
                updates.await { it.lastChecked != null }
                store.edit { it[stringPreferencesKey("desktop_updates_dismissed_version")] = latest.version.label }
            }
            runWithStore(storage) { store, scope ->
                val updates = DesktopUpdates(store, scope, "0.2.5", now) { latest }
                assertEquals(latest.version, updates.await { it.lastChecked != null }.availableVersion)
            }
            runWithStore(storage) { store, scope ->
                val updates = DesktopUpdates(store, scope, latest.version.label, now) { latest }
                assertNull(updates.await { it.lastChecked != null }.availableVersion)
            }
        }
    }

    @Test
    fun `overlapping checks share the in flight request and older releases are not offered`() = runBlocking {
        val now = TestClock()
        val entered = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        var fetched = 0
        var latest = published("0.2.6")
        withProfile { storage ->
            runWithStore(storage) { store, scope ->
                val updates = DesktopUpdates(store, scope, "0.2.6", now) {
                    fetched++
                    entered.complete(Unit)
                    finish.await()
                    latest
                }
                val startup = launch { updates.checkAtStartup() }
                withTimeout(5.seconds) { entered.await() }
                updates.await { it.checking }
                updates.checkNow()
                assertEquals(1, fetched)
                finish.complete(Unit)
                startup.join()
                assertNull(updates.await { it.lastChecked != null }.availableVersion)
                latest = published("0.2.5")
                now.advanceDay()
                updates.checkNow()
                assertNull(updates.await { it.lastChecked == now.now() }.availableVersion)
            }
        }
    }

    @Test
    fun `background failure is quiet and manual rate limits preserve the last successful check`() = runBlocking {
        val now = TestClock()
        var result: DesktopReleaseResult = DesktopReleaseResult.Failure.UNAVAILABLE
        withProfile { storage ->
            runWithStore(storage) { store, scope ->
                val updates = DesktopUpdates(store, scope, "0.2.6", now) { result }
                updates.checkAtStartup()
                assertNull(updates.state.value.failure)
                assertNull(updates.state.value.lastChecked)
                result = published("0.2.7")
                updates.checkNow()
                val success = updates.await { it.lastChecked != null }
                now.advanceDay()
                result = DesktopReleaseResult.Failure.RATE_LIMITED
                updates.checkNow()
                val failure = updates.await { it.failure == DesktopReleaseResult.Failure.RATE_LIMITED }
                assertEquals(success.lastChecked, failure.lastChecked)
                assertEquals(success.availableVersion, failure.availableVersion)
            }
        }
    }

    private fun published(version: String) = DesktopReleaseResult.Published(assertNotNull(DesktopVersion.parse(version)))

    private suspend fun DesktopUpdates.await(predicate: (DesktopUpdateState) -> Boolean): DesktopUpdateState =
        withTimeout(5.seconds) { state.first(predicate) }

    private class TestClock : Clock {
        private var instant = Instant.parse("2026-12-12T04:00:00Z")
        override fun now(): Instant = instant
        fun advanceDay() { instant += 1.days }
    }

    private suspend fun withProfile(test: suspend (Path) -> Unit) {
        val directory = Files.createTempDirectory("knet-update-profile")
        try {
            test(directory.resolve("updates.preferences_pb"))
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private suspend fun runWithStore(file: Path, test: suspend (DataStore<Preferences>, CoroutineScope) -> Unit) {
        val job = SupervisorJob()
        val scope = CoroutineScope(job + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.createWithPath(scope = scope) { file.toString().toPath() }
            test(store, scope)
        } finally {
            job.cancelAndJoin()
        }
    }
}
