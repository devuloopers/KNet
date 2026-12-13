package com.devuloopers.knet.products.desktop.updates

import com.devuloopers.knet.core.logger.KNetLogger
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Download and installer handoff state for the current Desktop session. */
internal sealed interface DesktopInstallState {
    data object Idle : DesktopInstallState
    data class Downloading(val version: DesktopVersion, val progress: Float = 0f) : DesktopInstallState
    data class Installing(val version: DesktopVersion, val progress: Float? = null) : DesktopInstallState
    data class Ready(val version: DesktopVersion) : DesktopInstallState
    data class Starting(val version: DesktopVersion) : DesktopInstallState
    data class Failed(val message: String) : DesktopInstallState
}

/** Serializes user-initiated download and upgrade actions independently of release checks. */
internal class DesktopUpdateInstaller(
    directory: Path,
    private val downloadPackage: (suspend (DesktopVersion, (Float) -> Unit) -> DownloadedDesktopPackage)?,
    private val versioned: WindowsVersionedInstallation? = null,
    private val startUpgrade: ((DownloadedDesktopPackage, Path) -> Unit)?,
) {
    private val receipt = directory.resolve("install-result.txt")
    private val operation = Mutex()
    private val mutableState = MutableStateFlow<DesktopInstallState>(
        versioned?.pendingVersion()?.let { DesktopInstallState.Ready(it) } ?: readInstallResult(),
    )
    private var legacyPackage: DownloadedDesktopPackage? = null
    @Volatile private var downloadJob: Job? = null
    @Volatile private var closed = false

    val canInstall: Boolean get() = startUpgrade != null || versioned != null

    /** Versioned updates install in the background and can restart once capture is idle. */
    val installsWhileRunning: Boolean get() = versioned != null

    /** Exposed progress, verified package or recoverable error. */
    val state = mutableState.asStateFlow()

    /** Downloads an update without interrupting Desktop capture or navigation. */
    suspend fun download(version: DesktopVersion) {
        val download = downloadPackage ?: return
        if (closed || !operation.tryLock()) return
        try {
            downloadJob = currentCoroutineContext().job
            if (closed) return
            if ((mutableState.value as? DesktopInstallState.Ready)?.version == version) return
            withContext(Dispatchers.IO) { legacyPackage?.discard(); legacyPackage = null }
            mutableState.value = DesktopInstallState.Downloading(version)
            val staged = download(version) { progress ->
                mutableState.value = DesktopInstallState.Downloading(version, progress)
            }
            if (versioned == null) legacyPackage = staged
            else try {
                mutableState.value = DesktopInstallState.Installing(version)
                versioned.stage(staged) { progress -> mutableState.value = DesktopInstallState.Installing(version, progress) }
                withContext(Dispatchers.IO) { versioned.rememberStaged(version) }
            } finally {
                withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) { staged.discard() }
            }
            mutableState.value = DesktopInstallState.Ready(version)
        } catch (_: TimeoutCancellationException) {
            mutableState.value = DesktopInstallState.Failed("The download timed out. Try again.")
        } catch (cancelled: CancellationException) {
            mutableState.value = DesktopInstallState.Idle
            throw cancelled
        } catch (problem: Exception) {
            KNetLogger.warn("DesktopUpdates") { "Installer download or verification failed (${problem::class.simpleName})." }
            mutableState.value = DesktopInstallState.Failed(
                if (mutableState.value is DesktopInstallState.Installing) "Couldn’t prepare the Windows update. Try again."
                else "Couldn’t download or verify the Windows update. Try again.",
            )
        } finally {
            downloadJob = null
            operation.unlock()
        }
    }

    /** Cancels the current transfer without closing KNet. */
    fun cancelDownload() { downloadJob?.cancel() }

    /** Cleans up a download when KNet closes without handing it to the installer. */
    suspend fun close() {
        closed = true
        withContext(Dispatchers.IO) {
            downloadJob?.let { job ->
                job.cancel()
                job.join()
            }
            operation.withLock { legacyPackage?.discard(); legacyPackage = null }
        }
    }

    /** Arms the native installer after confirmation. The caller then closes KNet normally. */
    suspend fun prepareInstall(version: DesktopVersion): Boolean {
        if (!canInstall) return false
        if (closed || !operation.tryLock()) return false
        try {
            if ((mutableState.value as? DesktopInstallState.Ready)?.version != version) return false
            mutableState.value = DesktopInstallState.Starting(version)
            return withContext(Dispatchers.IO) {
                try {
                    if (versioned != null) versioned.startActivation(version)
                    else {
                        requireNotNull(startUpgrade)(requireNotNull(legacyPackage), receipt)
                        legacyPackage = null
                    }
                    true
                } catch (problem: IOException) {
                    KNetLogger.warn("DesktopUpdates") { "Windows Installer could not start (${problem::class.simpleName})." }
                    mutableState.value = DesktopInstallState.Failed("Couldn’t restart KNet for the update. Try again.")
                    false
                }
            }
        } finally {
            operation.unlock()
        }
    }

    private fun readInstallResult(): DesktopInstallState {
        val exitCode = runCatching {
            if (!Files.exists(receipt)) return DesktopInstallState.Idle
            Files.readString(receipt).trim().toIntOrNull().also { Files.deleteIfExists(receipt) }
        }.getOrNull()
        return when (exitCode) {
            null, 0 -> DesktopInstallState.Idle
            3010, 1641 -> DesktopInstallState.Failed("Restart Windows to finish installing the update.")
            1602, 1223 -> DesktopInstallState.Failed("Installation was cancelled. You can try again.")
            else -> DesktopInstallState.Failed("Windows Installer couldn’t finish the update. You can try again.")
        }
    }
}
