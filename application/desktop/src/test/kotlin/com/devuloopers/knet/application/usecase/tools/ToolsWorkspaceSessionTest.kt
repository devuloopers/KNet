package com.devuloopers.knet.application.usecase.tools

import com.devuloopers.knet.application.contract.tools.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ToolsWorkspaceSessionTest {
    @Test
    fun `restart restores the last inner route and comparison options`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = WorkspaceStore()
        val first = ToolsWorkspaceSession(LoadToolsWorkspaceUseCase(store), SaveToolsWorkspaceUseCase(store), dispatcher)
        assertNull(first.state.value)
        testScheduler.runCurrent()
        assertEquals(ToolsView.Catalog, first.state.value?.preferences?.view)
        first.selectView(ToolsView.TextDiff)
        first.setOriginal("old")
        first.setModified("new")
        first.selectMode(TextDiffMode.DecodedJwt)
        first.setChangesOnly(true)
        first.closeAndJoin()

        val next = ToolsWorkspaceSession(LoadToolsWorkspaceUseCase(store), SaveToolsWorkspaceUseCase(store), dispatcher)
        testScheduler.runCurrent()
        val restored = checkNotNull(next.state.value)
        assertEquals(ToolsWorkspacePreferences(ToolsView.TextDiff, TextDiffMode.DecodedJwt, true), restored.preferences)
        assertEquals(TextDiffDraft("old", "new"), restored.draft)
        next.selectView(ToolsView.Catalog)
        next.closeAndJoin()

        val catalog = ToolsWorkspaceSession(LoadToolsWorkspaceUseCase(store), SaveToolsWorkspaceUseCase(store), dispatcher)
        testScheduler.runCurrent()
        assertEquals(ToolsView.Catalog, catalog.state.value?.preferences?.view)
        assertEquals(restored.draft, catalog.state.value?.draft)
        catalog.closeAndJoin()
    }

    @Test
    fun `close drains clear and navigation queued behind an older write`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = WorkspaceStore()
        val pendingWrite = CompletableDeferred<Unit>()
        store.firstWrite = pendingWrite
        val session = ToolsWorkspaceSession(LoadToolsWorkspaceUseCase(store), SaveToolsWorkspaceUseCase(store), dispatcher)
        testScheduler.runCurrent()
        session.setDraft(TextDiffDraft("older", "comparison"))
        testScheduler.runCurrent()
        assertTrue(store.firstWriteStarted)
        session.setOriginal("newest")
        session.clearDraft()
        session.selectView(ToolsView.TextDiff)
        session.close()
        pendingWrite.complete(Unit)
        session.closeAndJoin()

        assertTrue(store.snapshot.draft.isEmpty)
        assertEquals(ToolsView.TextDiff, store.snapshot.preferences.view)
        assertEquals(TextDiffMode.Text, store.snapshot.preferences.mode)
    }

    private class WorkspaceStore : ToolsWorkspaceStore {
        var snapshot = ToolsWorkspaceSnapshot()
        var firstWrite: CompletableDeferred<Unit>? = null
        var firstWriteStarted = false

        override suspend fun load() = snapshot

        override suspend fun save(preferences: ToolsWorkspacePreferences, draftEdit: TextDiffDraftEdit): ToolsStorageStatus {
            firstWrite?.let {
                firstWriteStarted = true
                it.await()
                firstWrite = null
            }
            val draft = (draftEdit as? TextDiffDraftEdit.Replace)?.draft ?: snapshot.draft
            snapshot = ToolsWorkspaceSnapshot(preferences, draft)
            return ToolsStorageStatus.Saved
        }
    }
}
