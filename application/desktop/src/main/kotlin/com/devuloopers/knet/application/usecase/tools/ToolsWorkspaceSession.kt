package com.devuloopers.knet.application.usecase.tools

import com.devuloopers.knet.application.contract.tools.TextDiffDraft
import com.devuloopers.knet.application.contract.tools.TextDiffDraftEdit
import com.devuloopers.knet.application.contract.tools.TextDiffMode
import com.devuloopers.knet.application.contract.tools.ToolsStorageStatus
import com.devuloopers.knet.application.contract.tools.ToolsView
import com.devuloopers.knet.application.contract.tools.ToolsWorkspaceSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.Duration

/**
 * Profile-owned Tools state and ordered local persistence. Its lifetime spans individual
 * screen compositions. Accepted edits are published immediately and written by one worker.
 *
 * @param load Restores the initial state before edits are accepted.
 * @param save Commits the latest snapshot and any pending draft operation.
 * @param workerDispatcher Dispatcher for storage and key protection calls.
 */
public class ToolsWorkspaceSession(
    private val load: LoadToolsWorkspaceUseCase,
    private val save: SaveToolsWorkspaceUseCase,
    workerDispatcher: CoroutineDispatcher,
) : AutoCloseable {
    private val lock = Any()
    private val writes = Channel<Unit>(Channel.CONFLATED)
    private val initialAndEdits = MutableStateFlow<ToolsWorkspaceSnapshot?>(null)
    private val drained = CountDownLatch(1)
    private var revision = 0L
    private var draftRevision = 0L
    private var closed = false

    /** Null until the initial load completes. */
    public val state: StateFlow<ToolsWorkspaceSnapshot?> = initialAndEdits.asStateFlow()

    private val worker = CoroutineScope(workerDispatcher).launch {
        val restored = guarded(ToolsWorkspaceSnapshot(status = ToolsStorageStatus.DraftUnavailable)) { load() }
        initialAndEdits.value = restored
        var lastDraftStatus = restored.status
        var savedDraftRevision = 0L
        for (signal in writes) {
            // Each signal is a wakeup, not a snapshot. Conflation cannot drop a later clear or replay a stale draft.
            val pending = synchronized(lock) { PendingWrite(revision, draftRevision, checkNotNull(initialAndEdits.value)) }
            val edit = if (pending.draftRevision != savedDraftRevision) TextDiffDraftEdit.Replace(pending.snapshot.draft)
                else TextDiffDraftEdit.Keep
            val status = guarded(ToolsStorageStatus.SaveFailed) { save(pending.snapshot.preferences, edit) }
            if (edit is TextDiffDraftEdit.Replace) {
                lastDraftStatus = status
                if (status == ToolsStorageStatus.Saved) savedDraftRevision = pending.draftRevision
            }
            synchronized(lock) {
                if (revision == pending.revision) initialAndEdits.value = pending.snapshot.copy(
                    status = if (status == ToolsStorageStatus.Saved) lastDraftStatus else status,
                )
            }
        }
    }.apply { invokeOnCompletion { drained.countDown() } }

    /** Remembers [view] without modifying the current draft. */
    public fun selectView(view: ToolsView): Unit = update { it.copy(preferences = it.preferences.copy(view = view)) }

    /** Saves both comparison inputs as one draft. */
    public fun setDraft(draft: TextDiffDraft): Unit = update { it.copy(draft = draft) }

    /** Edits the original input without replacing the modified input. */
    public fun setOriginal(value: String): Unit = update { it.copy(draft = it.draft.copy(original = value)) }

    /** Edits the modified input without replacing the original input. */
    public fun setModified(value: String): Unit = update { it.copy(draft = it.draft.copy(modified = value)) }

    /** Exchanges the two inputs in one write. */
    public fun swapDraft(): Unit = update { it.copy(draft = TextDiffDraft(it.draft.modified, it.draft.original)) }

    /** Resets the comparison and erases the saved draft, even when it could not be decrypted. */
    public fun clearDraft(): Unit = update(forceDraftWrite = true) {
        it.copy(draft = TextDiffDraft(), preferences = it.preferences.copy(mode = TextDiffMode.Text))
    }

    /** Remembers the selected comparison [mode]. */
    public fun selectMode(mode: TextDiffMode): Unit = update { it.copy(preferences = it.preferences.copy(mode = mode)) }

    /** Remembers whether only differences are visible. */
    public fun setChangesOnly(enabled: Boolean): Unit = update {
        it.copy(preferences = it.preferences.copy(changesOnly = enabled))
    }

    /** Stops accepting edits and lets the worker commit the last accepted state. */
    override fun close(): Unit = synchronized(lock) {
        closed = true
        writes.close()
    }

    /** Waits for an orderly close from a coroutine without blocking the UI thread. */
    public suspend fun closeAndJoin() {
        close()
        worker.join()
    }

    /** Gives a product's JVM shutdown worker a bounded opportunity to drain accepted edits. */
    public fun drainOnShutdown(timeout: Duration): Boolean {
        close()
        return drained.await(timeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)
    }

    private inline fun update(forceDraftWrite: Boolean = false, transform: (ToolsWorkspaceSnapshot) -> ToolsWorkspaceSnapshot) {
        synchronized(lock) {
            val before = initialAndEdits.value ?: return
            if (closed) return
            val after = transform(before)
            if (after == before && !forceDraftWrite) return
            revision++
            if (after.draft != before.draft || forceDraftWrite) draftRevision++
            initialAndEdits.value = after.copy(status = ToolsStorageStatus.Saving)
            writes.trySend(Unit)
        }
    }

    private data class PendingWrite(val revision: Long, val draftRevision: Long, val snapshot: ToolsWorkspaceSnapshot)

    private suspend fun <T> guarded(fallback: T, operation: suspend () -> T): T = try {
        operation()
    } catch (failure: CancellationException) {
        throw failure
    } catch (_: Exception) {
        fallback
    }
}
