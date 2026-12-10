package com.devuloopers.knet.application.usecase.tools

import com.devuloopers.knet.application.contract.tools.TextDiffDraftEdit
import com.devuloopers.knet.application.contract.tools.ToolsStorageStatus
import com.devuloopers.knet.application.contract.tools.ToolsWorkspacePreferences
import com.devuloopers.knet.application.contract.tools.ToolsWorkspaceSnapshot
import com.devuloopers.knet.application.contract.tools.ToolsWorkspaceStore

/** Restores the Tools state owned by a product profile. */
public class LoadToolsWorkspaceUseCase(private val store: ToolsWorkspaceStore) {
    /** Reads the persisted Tools state or its default when this profile has no saved workspace. */
    public suspend operator fun invoke(): ToolsWorkspaceSnapshot = store.load()
}

/** Persists local Tools changes without depending on any UI or product framework. */
public class SaveToolsWorkspaceUseCase(private val store: ToolsWorkspaceStore) {
    /** Stores the new [preferences] and the requested [draftEdit]. */
    public suspend operator fun invoke(preferences: ToolsWorkspacePreferences, draftEdit: TextDiffDraftEdit): ToolsStorageStatus =
        store.save(preferences, draftEdit)
}
