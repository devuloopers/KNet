package com.devuloopers.knet.data.desktop.workspace.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

/** Keeps the preset catalog in one dedicated key in the existing KNet profile preferences. */
class DataStoreSavedTrafficFilterStore(private val dataStore: DataStore<Preferences>) : SavedTrafficFilterStore {
    override suspend fun load(): List<SavedTrafficFilter> = dataStore.data.first().presets()

    override suspend fun update(transform: (List<SavedTrafficFilter>) -> List<SavedTrafficFilter>): List<SavedTrafficFilter> =
        dataStore.edit { current -> current[key] = json.encodeToString(transform(current.presets())) }.presets()

    private fun Preferences.presets(): List<SavedTrafficFilter> =
        get(key)?.let { json.decodeFromString<List<SavedTrafficFilter>>(it) }.orEmpty()

    private companion object {
        val key = stringPreferencesKey("traffic_saved_filters")
        val json = Json { ignoreUnknownKeys = true }
    }
}
