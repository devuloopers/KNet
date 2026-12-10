package com.devuloopers.knet.data.desktop.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.devuloopers.knet.application.contract.traffic.HttpVersionFilter
import com.devuloopers.knet.application.contract.traffic.MethodFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChange
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChangeResult
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterProblem
import com.devuloopers.knet.application.contract.traffic.SchemeFilter
import com.devuloopers.knet.application.contract.traffic.StatusFilter
import com.devuloopers.knet.application.contract.traffic.TrafficFilterCriteria
import com.devuloopers.knet.application.contract.traffic.TrafficTypeFilter
import com.devuloopers.knet.application.usecase.traffic.ChangeSavedTrafficFiltersUseCase
import com.devuloopers.knet.application.usecase.traffic.LoadSavedTrafficFiltersUseCase
import com.devuloopers.knet.data.desktop.workspace.repository.DataStoreSavedTrafficFilterStore
import com.devuloopers.knet.data.desktop.workspace.repository.WidgetPreferencesRepositoryImpl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toPath
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Exercises Desktop's real preferences file across fresh DataStore lifetimes. */
class SavedTrafficFilterStoreTest {
    @Test
    fun `catalog stores all fields and keeps rename update and delete durable after restart`() = runBlocking {
        val directory = createTempDirectory("knet-saved-filters")
        val path = directory.resolve("workspace.preferences_pb").toString().toPath()
        suspend fun withProfile(block: suspend (DataStoreSavedTrafficFilterStore, WidgetPreferencesRepositoryImpl) -> Unit) {
            val job = SupervisorJob()
            val preferences = PreferenceDataStoreFactory.createWithPath(
                scope = CoroutineScope(job + Dispatchers.IO),
                produceFile = { path },
            )
            try {
                block(DataStoreSavedTrafficFilterStore(preferences), WidgetPreferencesRepositoryImpl(preferences))
            } finally {
                job.cancelAndJoin()
            }
        }
        val filters = TrafficFilterCriteria(
            search = " /checkout ",
            type = TrafficTypeFilter.DECRYPTED,
            scheme = SchemeFilter.HTTPS,
            version = HttpVersionFilter.HTTP_2,
            method = MethodFilter.POST,
            status = StatusFilter.STATUS_5XX,
        )
        try {
            withProfile { store, layout ->
                assertTrue(store.load().isEmpty())
                val edit = ChangeSavedTrafficFiltersUseCase(store)
                val saved = assertIs<SavedTrafficFilterChangeResult.Saved>(
                    edit.execute(SavedTrafficFilterChange.Create(" Checkout errors ", filters)),
                ).presets.single()
                assertEquals("Checkout errors", saved.name)
                assertEquals(SavedTrafficFilterChangeResult.Rejected(SavedTrafficFilterProblem.DUPLICATE_NAME),
                    edit.execute(SavedTrafficFilterChange.Create("checkout errors", TrafficFilterCriteria())))
                layout.updateSettings { it.copy(trafficFeedWidthDp = 750f) }
            }
            val resetValues = TrafficFilterCriteria(search = "/auth")
            withProfile { store, layout ->
                assertEquals(750f, layout.settingsFlow.first().trafficFeedWidthDp)
                val saved = LoadSavedTrafficFiltersUseCase(store).execute().single()
                assertEquals(filters, saved.criteria)
                val edit = ChangeSavedTrafficFiltersUseCase(store)
                edit.execute(SavedTrafficFilterChange.Rename(saved.id, "Auth failures"))
                edit.execute(SavedTrafficFilterChange.Update(saved.id, resetValues))
            }
            withProfile { store, _ ->
                val saved = store.load().single()
                assertEquals("Auth failures", saved.name)
                assertEquals(resetValues, saved.criteria)
                ChangeSavedTrafficFiltersUseCase(store).execute(SavedTrafficFilterChange.Delete(saved.id))
            }
            withProfile { store, _ -> assertTrue(store.load().isEmpty()) }
        } finally {
            assertTrue(directory.toFile().deleteRecursively())
        }
    }
}
