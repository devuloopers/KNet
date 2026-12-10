package com.devuloopers.knet.application.contract.tools

/** Last destination visited inside the Tools workspace. */
public enum class ToolsView { Catalog, TextDiff }

/** View selected for the current comparison. */
public enum class TextDiffMode { Text, DecodedJwt }

/** Navigation and display options that contain no pasted content. */
public data class ToolsWorkspacePreferences(
    /** Last view visited within Tools. */ val view: ToolsView = ToolsView.Catalog,
    /** Last selected comparison mode. */ val mode: TextDiffMode = TextDiffMode.Text,
    /** Whether matching lines or claims are hidden. */ val changesOnly: Boolean = false,
)

/** User-entered values. Its diagnostic representation intentionally omits both inputs. */
public data class TextDiffDraft(
    /** Left-hand comparison input. */ val original: String = "",
    /** Right-hand comparison input. */ val modified: String = "",
) {
    /** Whether this draft has any text to preserve. */
    public val isEmpty: Boolean get() = original.isEmpty() && modified.isEmpty()

    override fun toString(): String = "TextDiffDraft(redacted)"
}

/** Visible result of reading or updating the local Tools snapshot. */
public enum class ToolsStorageStatus { Saved, Saving, DraftUnavailable, DraftTooLarge, SaveFailed }

/** Latest workspace state emitted by the session, after its initial restore completes. */
public data class ToolsWorkspaceSnapshot(
    /** Restored or active navigation and comparison controls. */ val preferences: ToolsWorkspacePreferences = ToolsWorkspacePreferences(),
    /** Restored or active inputs. */ val draft: TextDiffDraft = TextDiffDraft(),
    /** Storage outcome for the current inputs and preferences. */ val status: ToolsStorageStatus = ToolsStorageStatus.Saved,
)

/** Allows navigation changes to preserve ciphertext even if the draft could not be restored. */
public sealed interface TextDiffDraftEdit {
    /** Keep any existing encrypted draft. */
    public data object Keep : TextDiffDraftEdit

    /** Replace the saved draft, or erase it when [draft] is empty. */
    public data class Replace(public val draft: TextDiffDraft) : TextDiffDraftEdit
}

/** Local profile storage port. Controllers call it from a worker dispatcher. */
public interface ToolsWorkspaceStore {
    /** Restores preferences and the optional draft, reporting unavailable drafts without discarding them. */
    public suspend fun load(): ToolsWorkspaceSnapshot

    /** Saves [preferences] and applies [draftEdit] as one update, returning its storage outcome. */
    public suspend fun save(preferences: ToolsWorkspacePreferences, draftEdit: TextDiffDraftEdit): ToolsStorageStatus
}
