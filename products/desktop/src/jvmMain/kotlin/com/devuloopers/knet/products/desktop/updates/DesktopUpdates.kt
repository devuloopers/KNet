package com.devuloopers.knet.products.desktop.updates

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

internal data class DesktopUpdateState(
    val automaticChecks: Boolean = true,
    val lastChecked: Instant? = null,
    val availableVersion: DesktopVersion? = null,
    val checking: Boolean = false,
    val failure: DesktopReleaseResult.Failure? = null,
    val releaseNotes: String? = null,
)

/** Coordinates the standalone Desktop update checks and persists state in the local profile. */
internal class DesktopUpdates(
    private val preferences: DataStore<Preferences>,
    scope: CoroutineScope,
    val installedVersion: String,
    private val clock: Clock,
    private val latestRelease: suspend () -> DesktopReleaseResult,
) {
    private val installed = DesktopVersion.parse(installedVersion)
    private val lock = Mutex()
    private val checking = MutableStateFlow(false)
    private val failure = MutableStateFlow<DesktopReleaseResult.Failure?>(null)

    /** Current preference, confirmed release, and interactive check state. */
    val state = combine(
        preferences.data.catch { cause -> if (cause is IOException) emit(emptyPreferences()) else throw cause },
        checking,
        failure,
    ) { stored, inProgress, checkFailure ->
        val available = stored[latestVersionKey]?.let(DesktopVersion::parse)
            ?.takeIf { latest -> installed != null && latest > installed }
        DesktopUpdateState(
            automaticChecks = stored[automaticChecksKey] ?: true,
            lastChecked = stored[lastCheckedKey]?.let(Instant::fromEpochMilliseconds),
            availableVersion = available,
            checking = inProgress,
            failure = checkFailure,
            releaseNotes = stored[releaseNotesKey].takeIf { available != null },
        )
    }.stateIn(scope, SharingStarted.Eagerly, DesktopUpdateState())

    /** Checks at startup if enabled and the previous request was at least a day ago. */
    suspend fun checkAtStartup() = check(manual = false)

    /** Checks on demand regardless of the automatic preference and daily interval. */
    suspend fun checkNow() = check(manual = true)

    /** Saves whether startup checks are enabled for this profile. */
    suspend fun setAutomaticChecks(enabled: Boolean) = save { it[automaticChecksKey] = enabled }

    private suspend fun check(manual: Boolean) {
        // A manual click while a startup check is in flight reuses that check's result.
        if (!lock.tryLock()) return
        try {
            val now = clock.now()
            if (!reserveCheck(now, manual)) return
            checking.value = true
            failure.value = null
            val result = if (installed == null) DesktopReleaseResult.Failure.UNKNOWN_INSTALLED_VERSION else latestRelease()
            when (result) {
                is DesktopReleaseResult.Published -> preferences.edit {
                    it[lastCheckedKey] = clock.now().toEpochMilliseconds()
                    it[latestVersionKey] = result.version.label
                    if (result.releaseNotes != null) it[releaseNotesKey] = result.releaseNotes
                    else it.remove(releaseNotesKey)
                }
                is DesktopReleaseResult.Failure -> if (manual) failure.value = result
            }
        } catch (_: IOException) {
            if (manual) failure.value = DesktopReleaseResult.Failure.UNAVAILABLE
        } finally {
            checking.value = false
            lock.unlock()
        }
    }

    private suspend fun reserveCheck(now: Instant, manual: Boolean): Boolean {
        var reserved = false
        preferences.edit { stored ->
            val lastAttempt = stored[lastAttemptKey]?.let(Instant::fromEpochMilliseconds)
            val due = lastAttempt == null || lastAttempt > now || now - lastAttempt >= 1.days
            if (manual || ((stored[automaticChecksKey] ?: true) && due)) {
                stored[lastAttemptKey] = now.toEpochMilliseconds()
                reserved = true
            }
        }
        return reserved
    }

    private suspend fun save(update: (MutablePreferences) -> Unit) {
        try {
            preferences.edit { update(it) }
        } catch (_: IOException) {
            failure.value = DesktopReleaseResult.Failure.UNAVAILABLE
        }
    }

    private companion object {
        val automaticChecksKey = booleanPreferencesKey("desktop_updates_automatic")
        val lastAttemptKey = longPreferencesKey("desktop_updates_last_attempt")
        val lastCheckedKey = longPreferencesKey("desktop_updates_last_checked")
        val latestVersionKey = stringPreferencesKey("desktop_updates_latest_version")
        val releaseNotesKey = stringPreferencesKey("desktop_updates_release_notes")
    }
}
