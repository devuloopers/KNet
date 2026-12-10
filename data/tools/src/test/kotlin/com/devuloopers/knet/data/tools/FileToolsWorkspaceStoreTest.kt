package com.devuloopers.knet.data.tools

import com.devuloopers.knet.application.contract.tools.TextDiffDraft
import com.devuloopers.knet.application.contract.tools.TextDiffDraftEdit
import com.devuloopers.knet.application.contract.tools.TextDiffMode
import com.devuloopers.knet.application.contract.tools.ToolsStorageStatus
import com.devuloopers.knet.application.contract.tools.ToolsView
import com.devuloopers.knet.application.contract.tools.ToolsWorkspacePreferences
import com.devuloopers.knet.application.usecase.tools.LoadToolsWorkspaceUseCase
import com.devuloopers.knet.application.usecase.tools.SaveToolsWorkspaceUseCase
import com.devuloopers.knet.application.usecase.tools.ToolsWorkspaceSession
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

@OptIn(ExperimentalPathApi::class)
class FileToolsWorkspaceStoreTest {
    private val preferences = ToolsWorkspacePreferences(ToolsView.TextDiff, TextDiffMode.DecodedJwt, changesOnly = true)
    private val draft = TextDiffDraft("fixture token original\r\n\u0000\uD800", "fixture token edited\n")

    @Test
    fun `a fresh store restores exact text and navigation from protected data`() = inTemporaryDirectory { directory ->
        val file = directory.resolve("workspace")
        val keys = TestKeyring()
        val first = FileToolsWorkspaceStore(file, AesDraftProtector(keys))
        assertEquals(ToolsView.Catalog, first.load().preferences.view)
        assertEquals(ToolsStorageStatus.Saved, first.save(preferences, TextDiffDraftEdit.Replace(draft)))
        assertFalse(Files.readAllBytes(file).toString(Charsets.UTF_16BE).contains("fixture token"))
        assertFalse(Files.readAllBytes(file).toString(Charsets.UTF_8).contains("fixture token"))

        val second = FileToolsWorkspaceStore(file, AesDraftProtector(keys))
        assertEquals(draft, second.load().draft)
        assertEquals(preferences, second.load().preferences)
        assertEquals(1, keys.created)

        val catalog = preferences.copy(view = ToolsView.Catalog)
        assertEquals(ToolsStorageStatus.Saved, second.save(catalog, TextDiffDraftEdit.Keep))
        val returned = FileToolsWorkspaceStore(file, AesDraftProtector(keys)).load()
        assertEquals(ToolsView.Catalog, returned.preferences.view)
        assertEquals(draft, returned.draft)
    }

    @Test
    fun `locked keyring preserves ciphertext when navigating and can still clear it`() = inTemporaryDirectory { directory ->
        val file = directory.resolve("workspace")
        val keys = TestKeyring()
        FileToolsWorkspaceStore(file, AesDraftProtector(keys)).save(preferences, TextDiffDraftEdit.Replace(draft))
        keys.available = false
        val unavailable = FileToolsWorkspaceStore(file, AesDraftProtector(keys))
        assertEquals(ToolsStorageStatus.DraftUnavailable, unavailable.load().status)
        assertEquals(preferences, unavailable.load().preferences)

        val catalog = preferences.copy(view = ToolsView.Catalog)
        unavailable.save(catalog, TextDiffDraftEdit.Keep)
        assertEquals(ToolsStorageStatus.DraftUnavailable,
            unavailable.save(catalog, TextDiffDraftEdit.Replace(TextDiffDraft("new editor input"))))
        keys.available = true
        assertEquals(draft, FileToolsWorkspaceStore(file, AesDraftProtector(keys)).load().draft)
        keys.available = false
        assertEquals(ToolsStorageStatus.Saved, unavailable.save(preferences, TextDiffDraftEdit.Replace(TextDiffDraft())))
        assertTrue(FileToolsWorkspaceStore(file, AesDraftProtector(keys)).load().draft.isEmpty)
        assertEquals(ToolsStorageStatus.Saved, unavailable.load().status)
    }

    @Test
    fun `authentication failure keeps navigation available and hides corrupted text`() = inTemporaryDirectory { directory ->
        val file = directory.resolve("workspace")
        val keys = TestKeyring()
        val store = FileToolsWorkspaceStore(file, AesDraftProtector(keys))
        store.save(preferences, TextDiffDraftEdit.Replace(draft))
        val bytes = Files.readAllBytes(file)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        Files.write(file, bytes)
        val restored = FileToolsWorkspaceStore(file, AesDraftProtector(keys)).load()
        assertEquals(preferences, restored.preferences)
        assertEquals(ToolsStorageStatus.DraftUnavailable, restored.status)
        assertTrue(restored.draft.isEmpty)
    }

    @Test
    fun `Windows user protection restores the last view and draft in a new session`() = inTemporaryDirectory { directory ->
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return@inTemporaryDirectory
        fun freshSession(): ToolsWorkspaceSession {
            val store = FileToolsWorkspaceStore(directory)
            return ToolsWorkspaceSession(LoadToolsWorkspaceUseCase(store), SaveToolsWorkspaceUseCase(store), Dispatchers.IO)
        }
        val first = freshSession()
        withTimeout(5_000) { first.state.filterNotNull().first() }
        first.selectView(ToolsView.TextDiff)
        first.setDraft(draft)
        first.selectMode(TextDiffMode.DecodedJwt)
        first.setChangesOnly(true)
        first.closeAndJoin()
        assertEquals(ToolsStorageStatus.Saved, first.state.value?.status)

        val reopened = freshSession()
        val snapshot = withTimeout(5_000) { reopened.state.filterNotNull().first() }
        assertEquals(preferences, snapshot.preferences)
        assertEquals(draft, snapshot.draft)
        reopened.clearDraft()
        reopened.closeAndJoin()
        val cleared = FileToolsWorkspaceStore(directory).load()
        assertTrue(cleared.draft.isEmpty)
        assertEquals(ToolsView.TextDiff, cleared.preferences.view)
    }

    private fun inTemporaryDirectory(block: suspend (Path) -> Unit) = runBlocking {
        val directory = Files.createTempDirectory("knet-tools-test")
        try { block(directory) } finally { directory.deleteRecursively() }
    }

    private class TestKeyring : DraftKeyStore {
        var available = true
        var created = 0
        private var key: ByteArray? = null

        override fun read(): ByteArray? {
            if (!available) throw IOException("Keyring is locked")
            return key?.copyOf()
        }

        override fun create(key: ByteArray) {
            if (!available) throw IOException("Keyring is locked")
            this.key = key.copyOf()
            created++
        }
    }
}
