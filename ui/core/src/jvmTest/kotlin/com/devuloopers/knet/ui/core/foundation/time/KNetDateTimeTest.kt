package com.devuloopers.knet.ui.core.foundation.time

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/** Verifies portable date/time formatting on the fast JVM test host. */
class KNetDateTimeTest {

    @Test
    fun `formats epoch with Kotlin UTC calendar values`() {
        assertEquals("1970-01-01", KNetDateTime.dateKey(epochMillis = 0L, timeZone = TimeZone.UTC))
        assertEquals(
            "00:00:00.000",
            KNetDateTime.time(epochMillis = 0L, includeMilliseconds = true, timeZone = TimeZone.UTC),
        )
        assertEquals("00:00:00 - 01/01", KNetDateTime.timeAndDayMonth(0L, TimeZone.UTC))
        assertEquals("1 Jan 1970", KNetDateTime.humanDate(0L, TimeZone.UTC))
        assertEquals("1 Jan 1970 · 00:00:00 UTC", KNetDateTime.utcTimestamp(Instant.fromEpochSeconds(0)))
    }

    @Test
    fun `preserves exactly three millisecond digits`() {
        assertEquals(
            "00:00:00.007",
            KNetDateTime.time(epochMillis = 7L, includeMilliseconds = true, timeZone = TimeZone.UTC),
        )
    }

    @Test
    fun `local timestamps carry the date and fractional-hour offset at the instant`() {
        val instant = Instant.parse("2026-11-20T20:15:00Z")
        val india = KNetDateTime.displayTimestamps(instant, TimeZone.of("Asia/Kolkata"))
        assertEquals("20 Nov 2026 · 20:15:00", india.utc)
        assertEquals("21 Nov 2026 · 01:45:00 (UTC+05:30)", india.local)
        assertEquals(DisplayTimestamps(india.utc, null), KNetDateTime.displayTimestamps(instant, TimeZone.UTC))
    }

    @Test
    fun `daylight saving overlap shows the correct offset for each occurrence`() {
        val zone = TimeZone.of("America/New_York")
        assertEquals("1 Nov 2026 · 01:30:00 (UTC-04:00)",
            KNetDateTime.displayTimestamps(Instant.parse("2026-11-01T05:30:00Z"), zone).local)
        assertEquals("1 Nov 2026 · 01:30:00 (UTC-05:00)",
            KNetDateTime.displayTimestamps(Instant.parse("2026-11-01T06:30:00Z"), zone).local)
    }

    @Test
    fun `extreme numeric dates preserve the UTC instant when a calendar conversion is unavailable`() {
        val instant = Instant.fromEpochSeconds(Long.MAX_VALUE)
        assertEquals(instant.toString(), KNetDateTime.displayTimestamps(instant, TimeZone.of("America/New_York")).utc)
    }
}
