package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.desktopruntime.RuntimeCaptureState
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeCaptureAction
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeReply
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeRequest
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeState
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeTrafficFilters
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeTrafficSource
import com.devuloopers.knet.application.contract.traffic.HttpVersionFilter
import com.devuloopers.knet.application.contract.traffic.MethodFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterId
import com.devuloopers.knet.application.contract.traffic.SchemeFilter
import com.devuloopers.knet.application.contract.traffic.StatusFilter
import com.devuloopers.knet.application.contract.traffic.TrafficFilterCriteria
import com.devuloopers.knet.application.contract.traffic.TrafficRecordFilter
import com.devuloopers.knet.application.contract.traffic.TrafficTypeFilter
import com.devuloopers.knet.ui.desktop.traffic.model.TrafficTabFilters
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Exercises the source-specific feed state used by the docked IDE workspace. */
class LiveTrafficSavedFilterTest {
    @Test
    fun `device preset and reset only alter the query of their own feed`() {
        var completion: Result<Unit>? = null
        suspend { verifyScopedFilters() }.startCoroutine(Continuation(EmptyCoroutineContext) { completion = it })
        assertNotNull(completion).getOrThrow()
    }

    @Test
    fun `clear reports the runtime outcome after refreshing the same feed`() {
        var completion: Result<Unit>? = null
        suspend {
            val source = RuntimeTrafficSource("phone")
            val stopped = RuntimeReply.State(RuntimeState(RuntimeCaptureState.STOPPED))
            var acceptClear = false
            var count = 3L
            lateinit var feed: LiveTrafficFeed
            feed = LiveTrafficFeed(source, KNetRuntimeClient { command ->
                when (command) {
                    is RuntimeRequest.Status -> stopped
                    is RuntimeRequest.Page -> {
                        assertEquals(source, command.source)
                        if (acceptClear) assertTrue(feed.mutating)
                        RuntimeReply.Traffic(emptyList(), count)
                    }
                    is RuntimeRequest.Capture -> {
                        assertEquals(source, command.source)
                        assertEquals(RuntimeCaptureAction.CLEAR, command.action)
                        if (acceptClear) {
                            count = 0L
                            stopped
                        } else RuntimeReply.Error("clear-failed")
                    }
                    else -> error("Unexpected runtime command")
                }
            })
            feed.refresh()
            assertFalse(feed.capture(RuntimeCaptureAction.CLEAR))
            assertEquals(3L, feed.count)
            assertNotNull(feed.error)
            acceptClear = true
            assertTrue(feed.capture(RuntimeCaptureAction.CLEAR))
            assertEquals(0L, feed.count)
            assertFalse(feed.mutating)
        }.startCoroutine(Continuation(EmptyCoroutineContext) { completion = it })
        assertNotNull(completion).getOrThrow()
    }

    private suspend fun verifyScopedFilters() {
        val pages = mutableListOf<RuntimeRequest.Page>()
        val runtime = KNetRuntimeClient { command ->
            when (command) {
                is RuntimeRequest.Page -> {
                    pages += command
                    RuntimeReply.Traffic(emptyList(), 0)
                }
                is RuntimeRequest.Status -> RuntimeReply.State(RuntimeState(RuntimeCaptureState.STOPPED))
                else -> error("Unexpected test request")
            }
        }
        val phone = LiveTrafficFeed(RuntimeTrafficSource("phone"), runtime)
        val tablet = LiveTrafficFeed(RuntimeTrafficSource("tablet"), runtime)
        val other = LiveTrafficFeed(RuntimeTrafficSource(), runtime)
        tablet.editTabFilters { it.copy(search = "/tablet") }
        tablet.applyFilters(tablet.tabFilters.criteria.toRuntimeFilters())
        val preset = TrafficTabFilters(
            TrafficFilterCriteria("/checkout", TrafficTypeFilter.DECRYPTED, SchemeFilter.HTTPS,
                HttpVersionFilter.HTTP_2, MethodFilter.POST, StatusFilter.STATUS_5XX),
            SavedTrafficFilterId("checkout"),
        )
        phone.replaceTabFilters(preset)
        phone.applyFilters(phone.tabFilters.criteria.toRuntimeFilters())
        other.refresh()
        tablet.refresh()
        phone.refresh()
        assertEquals(preset, phone.tabFilters)
        assertEquals(TrafficFilterCriteria(), other.tabFilters.criteria)
        assertEquals(RuntimeTrafficFilters(
            search = "/checkout", method = "POST", statuses = (500..599).toSet(),
            scheme = "https", protocol = "HTTP/2", record = TrafficRecordFilter.DECRYPTED,
        ), pages.last { it.source == phone.source }.filters)
        assertEquals("/tablet", pages.last { it.source == tablet.source }.filters.search)
        assertEquals(RuntimeTrafficFilters(), pages.last { it.source == other.source }.filters)

        pages.clear()
        phone.replaceTabFilters(TrafficTabFilters())
        phone.applyFilters(phone.tabFilters.criteria.toRuntimeFilters())
        assertEquals(phone.source, pages.single().source)
        assertEquals(RuntimeTrafficFilters(), pages.single().filters)
        assertEquals("/tablet", tablet.tabFilters.criteria.search)
    }
}
