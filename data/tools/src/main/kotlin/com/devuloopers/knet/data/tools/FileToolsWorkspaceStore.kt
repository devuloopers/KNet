package com.devuloopers.knet.data.tools

import com.devuloopers.knet.application.contract.tools.TextDiffDraft
import com.devuloopers.knet.application.contract.tools.TextDiffDraftEdit
import com.devuloopers.knet.application.contract.tools.TextDiffMode
import com.devuloopers.knet.application.contract.tools.ToolsStorageStatus
import com.devuloopers.knet.application.contract.tools.ToolsView
import com.devuloopers.knet.application.contract.tools.ToolsWorkspacePreferences
import com.devuloopers.knet.application.contract.tools.ToolsWorkspaceSnapshot
import com.devuloopers.knet.application.contract.tools.ToolsWorkspaceStore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/**
 * Stores one Tools snapshot in a host-owned directory. The envelope includes only
 * navigation settings and ciphertext. A replacement is committed only after it is complete.
 */
class FileToolsWorkspaceStore internal constructor(
    private val file: Path,
    private val protector: DraftProtector,
) : ToolsWorkspaceStore {
    /** Uses the current platform's protected storage for the draft in [directory]. */
    constructor(directory: Path) : this(directory.toAbsolutePath().normalize().resolve("workspace.v1"),
        platformDraftProtector(directory.toAbsolutePath().normalize()))

    /** Loads preferences even when the optional encrypted draft cannot be opened. */
    override suspend fun load(): ToolsWorkspaceSnapshot {
        val stored = read()
        val ciphertext = stored.ciphertext ?: return ToolsWorkspaceSnapshot(stored.preferences)
        val draft = protectOrNull {
            val plaintext = protector.decrypt(ciphertext)
            try { decodeDraft(plaintext) } finally { plaintext.fill(0) }
        }
        return if (draft != null) ToolsWorkspaceSnapshot(stored.preferences, draft)
            else ToolsWorkspaceSnapshot(stored.preferences, status = ToolsStorageStatus.DraftUnavailable)
    }

    /** Atomically updates the preferences and draft, preserving earlier ciphertext on a protection failure. */
    override suspend fun save(
        preferences: ToolsWorkspacePreferences,
        draftEdit: TextDiffDraftEdit,
    ): ToolsStorageStatus {
        val (ciphertext, status) = when (draftEdit) {
            TextDiffDraftEdit.Keep -> read().ciphertext to ToolsStorageStatus.Saved
            is TextDiffDraftEdit.Replace -> {
                val draft = draftEdit.draft
                when {
                    draft.isEmpty -> null to ToolsStorageStatus.Saved
                    draft.original.length > MAX_DRAFT_CHARS || draft.modified.length > MAX_DRAFT_CHARS ->
                        read().ciphertext to ToolsStorageStatus.DraftTooLarge
                    else -> {
                        val encrypted = protectOrNull {
                            val plaintext = encodeDraft(draft)
                            try { protector.encrypt(plaintext) } finally { plaintext.fill(0) }
                        }
                        if (encrypted != null) encrypted to ToolsStorageStatus.Saved
                        else read().ciphertext to ToolsStorageStatus.DraftUnavailable
                    }
                }
            }
        }
        write(StoredWorkspace(preferences, ciphertext))
        return status
    }

    private fun read(): StoredWorkspace = try {
        DataInputStream(Files.newInputStream(file)).use { input ->
            if (input.readInt() != FILE_MAGIC) throw IOException("Unrecognized Tools workspace format")
            val view = input.readUTF().toView()
            val mode = input.readUTF().toMode()
            val changesOnly = input.readBoolean()
            val size = input.readInt()
            if (size !in 0..MAX_CIPHERTEXT_BYTES) throw IOException("Invalid Tools draft size")
            val bytes = if (size == 0) null else ByteArray(size).also(input::readFully)
            if (input.read() != -1) throw IOException("Unexpected Tools workspace data")
            StoredWorkspace(ToolsWorkspacePreferences(view, mode, changesOnly), bytes)
        }
    } catch (_: NoSuchFileException) {
        StoredWorkspace(ToolsWorkspacePreferences(), null)
    }

    private fun write(workspace: StoredWorkspace) {
        val bytes = ByteArrayOutputStream().let { stream ->
            DataOutputStream(stream).use { output ->
                output.writeInt(FILE_MAGIC)
                output.writeUTF(workspace.preferences.view.name)
                output.writeUTF(workspace.preferences.mode.name)
                output.writeBoolean(workspace.preferences.changesOnly)
                output.writeInt(workspace.ciphertext?.size ?: 0)
                workspace.ciphertext?.let(output::write)
            }
            stream.toByteArray()
        }
        val directory = Files.createDirectories(file.parent)
        val temporary = Files.createTempFile(directory, "tools-", ".tmp")
        try {
            FileChannel.open(temporary, StandardOpenOption.WRITE).use { channel ->
                val buffer = ByteBuffer.wrap(bytes)
                while (buffer.hasRemaining()) channel.write(buffer)
                channel.force(true)
            }
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun String.toView(): ToolsView = ToolsView.entries.firstOrNull { it.name == this } ?: ToolsView.Catalog

    private fun String.toMode(): TextDiffMode = TextDiffMode.entries.firstOrNull { it.name == this } ?: TextDiffMode.Text

    private data class StoredWorkspace(val preferences: ToolsWorkspacePreferences, val ciphertext: ByteArray?)
}

// Fixed-width UTF-16 preserves exact pasted text, including line endings and lone surrogate code units.
private fun encodeDraft(draft: TextDiffDraft): ByteArray =
    ByteBuffer.allocate(2 * (draft.original.length + draft.modified.length) + 2 * Int.SIZE_BYTES).apply {
        for (value in listOf(draft.original, draft.modified)) {
            putInt(value.length)
            for (character in value) putChar(character)
        }
    }.array()

private fun decodeDraft(bytes: ByteArray): TextDiffDraft = DataInputStream(ByteArrayInputStream(bytes)).use { input ->
    val original = input.readDraftText()
    val modified = input.readDraftText()
    if (input.read() != -1) throw IOException("Unexpected draft content")
    TextDiffDraft(original, modified)
}

private fun DataInputStream.readDraftText(): String {
    val size = readInt()
    if (size !in 0..MAX_DRAFT_CHARS || size > available() / 2) throw IOException("Invalid draft text size")
    return String(CharArray(size) { readChar() })
}

private inline fun <T> protectOrNull(operation: () -> T): T? = try {
    operation()
} catch (_: java.security.GeneralSecurityException) {
    null
} catch (_: IOException) {
    null
} catch (_: RuntimeException) {
    null
} catch (_: LinkageError) {
    null
}

private const val FILE_MAGIC = 0x4B4E5401
private const val MAX_DRAFT_CHARS = 1_048_576
private const val MAX_CIPHERTEXT_BYTES = 2 * 2 * MAX_DRAFT_CHARS + 4096
