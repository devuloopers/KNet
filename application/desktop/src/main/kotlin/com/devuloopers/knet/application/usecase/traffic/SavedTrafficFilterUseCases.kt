package com.devuloopers.knet.application.usecase.traffic

import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChange
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChangeResult
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterId
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterProblem
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterStore
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Reads the product profile's shared Traffic filter catalog. */
public class LoadSavedTrafficFiltersUseCase(private val store: SavedTrafficFilterStore) {
    /** Returns the persisted presets in catalog order. */
    public suspend fun execute(): List<SavedTrafficFilter> = store.load()
}

/** Validates edits against the catalog within the same transaction that writes them. */
public class ChangeSavedTrafficFiltersUseCase(private val store: SavedTrafficFilterStore) {
    /** Commits [change] and returns the updated catalog or a validation problem. */
    @OptIn(ExperimentalUuidApi::class)
    public suspend fun execute(change: SavedTrafficFilterChange): SavedTrafficFilterChangeResult = try {
        val presets = store.update { current ->
            when (change) {
                is SavedTrafficFilterChange.Create -> current + SavedTrafficFilter(
                    id = SavedTrafficFilterId(Uuid.random().toString()),
                    name = current.validatedName(change.name),
                    criteria = change.criteria,
                )
                is SavedTrafficFilterChange.Rename -> current.edit(change.id) { preset ->
                    preset.copy(name = current.validatedName(change.name, preset.id))
                }
                is SavedTrafficFilterChange.Update -> current.edit(change.id) { preset ->
                    preset.copy(criteria = change.criteria)
                }
                is SavedTrafficFilterChange.Delete -> current.edit(change.id) { null }
            }
        }
        SavedTrafficFilterChangeResult.Saved(presets)
    } catch (rejected: RejectedChange) {
        SavedTrafficFilterChangeResult.Rejected(rejected.problem)
    }

    private fun List<SavedTrafficFilter>.validatedName(name: String, existingId: SavedTrafficFilterId? = null): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw RejectedChange(SavedTrafficFilterProblem.EMPTY_NAME)
        if (any { it.id != existingId && it.name.equals(trimmed, ignoreCase = true) }) {
            throw RejectedChange(SavedTrafficFilterProblem.DUPLICATE_NAME)
        }
        return trimmed
    }

    private fun List<SavedTrafficFilter>.edit(
        id: SavedTrafficFilterId,
        transform: (SavedTrafficFilter) -> SavedTrafficFilter?,
    ): List<SavedTrafficFilter> {
        val index = indexOfFirst { it.id == id }
        if (index < 0) throw RejectedChange(SavedTrafficFilterProblem.MISSING_PRESET)
        val replacement = transform(this[index])
        return toMutableList().apply {
            if (replacement == null) removeAt(index) else set(index, replacement)
        }
    }

    private class RejectedChange(val problem: SavedTrafficFilterProblem) : Exception()
}
