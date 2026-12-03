package com.devuloopers.knet.ui.core.foundation.time

import kotlinx.datetime.DateTimeArithmeticException
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.number
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/** Two presentations of the same instant, ready for UTC and local labels in a timestamp inspector. */
data class DisplayTimestamps(
    /** UTC wall time to the second, or the ISO instant for dates outside the supported calendar. */
    val utc: String,
    /** Local wall time with its numeric UTC offset, or null when both clocks agree. */
    val local: String?,
)

/**
 * Kotlin Multiplatform date and time formatting used by presentation modules.
 *
 * Epoch acquisition and instant arithmetic use `kotlin.time`. Calendar conversion uses
 * `kotlinx-datetime` because the Kotlin standard library deliberately does not model time zones or
 * local calendar values.
 */
object KNetDateTime {

    private val displayTimeZone: TimeZone = TimeZone.currentSystemDefault()

    /** Returns the current local date as an ISO-8601 key. */
    fun currentDateKey(): String = Clock.System.now().toLocalDateTime(displayTimeZone).date.toString()

    /** Returns the local ISO-8601 date key for [epochMillis]. */
    fun dateKey(epochMillis: Long): String = dateKey(epochMillis, displayTimeZone)

    /** Returns local `HH:mm:ss` time, optionally including three millisecond digits. */
    fun time(epochMillis: Long, includeMilliseconds: Boolean = false): String =
        time(epochMillis, includeMilliseconds, displayTimeZone)

    /** Returns local `HH:mm:ss - dd/MM` time and compact date. */
    fun timeAndDayMonth(epochMillis: Long): String = timeAndDayMonth(epochMillis, displayTimeZone)

    /** Returns a human-readable local date such as `8 Aug 2036`. */
    fun humanDate(epochMillis: Long): String = humanDate(epochMillis, displayTimeZone)

    /** Formats [instant] as a UTC date and time to the second, falling back to ISO for extreme dates. */
    fun utcTimestamp(instant: Instant): String =
        calendarTimestamp(instant, TimeZone.UTC)?.let { "$it UTC" } ?: instant.toString()

    /** Formats [instant] in UTC and [timeZone], using the offset in effect at that instant. */
    fun displayTimestamps(instant: Instant, timeZone: TimeZone = TimeZone.currentSystemDefault()): DisplayTimestamps {
        val utc = calendarTimestamp(instant, TimeZone.UTC) ?: instant.toString()
        val offset = timeZone.offsetAt(instant)
        val local = if (offset == UtcOffset.ZERO) null else {
            calendarTimestamp(instant, timeZone)?.let { "$it (UTC$offset)" } ?: "Outside supported date range"
        }
        return DisplayTimestamps(utc, local)
    }

    private fun calendarTimestamp(instant: Instant, timeZone: TimeZone): String? {
        val dateTime = try {
            instant.toLocalDateTime(timeZone)
        } catch (_: DateTimeArithmeticException) {
            return null
        }
        return buildString {
            append(humanDate(dateTime))
            append(" · ")
            appendTime(dateTime)
        }
    }

    internal fun dateKey(epochMillis: Long, timeZone: TimeZone): String =
        localDateTime(epochMillis, timeZone).date.toString()

    internal fun time(epochMillis: Long, includeMilliseconds: Boolean, timeZone: TimeZone): String {
        val dateTime = localDateTime(epochMillis, timeZone)
        return buildString(capacity = if (includeMilliseconds) 12 else 8) {
            appendTime(dateTime)
            if (includeMilliseconds) {
                append('.')
                append((dateTime.nanosecond / NANOS_PER_MILLISECOND).fixedWidth(3))
            }
        }
    }

    internal fun timeAndDayMonth(epochMillis: Long, timeZone: TimeZone): String {
        val dateTime = localDateTime(epochMillis, timeZone)
        return buildString(capacity = 16) {
            appendTime(dateTime)
            append(" - ")
            append(dateTime.day.fixedWidth(2))
            append('/')
            append(dateTime.month.number.fixedWidth(2))
        }
    }

    internal fun humanDate(epochMillis: Long, timeZone: TimeZone): String =
        humanDate(localDateTime(epochMillis, timeZone))

    private fun humanDate(date: LocalDateTime): String =
        "${date.day} ${MONTH_ABBREVIATIONS[date.month.number - 1]} ${date.year}"

    private fun localDateTime(epochMillis: Long, timeZone: TimeZone): LocalDateTime = Instant
        .fromEpochMilliseconds(epochMillis)
        .toLocalDateTime(timeZone)

    private fun StringBuilder.appendTime(dateTime: LocalDateTime) {
        append(dateTime.hour.fixedWidth(2))
        append(':')
        append(dateTime.minute.fixedWidth(2))
        append(':')
        append(dateTime.second.fixedWidth(2))
    }

    private fun Int.fixedWidth(width: Int): String = toString().padStart(width, '0')

    private const val NANOS_PER_MILLISECOND: Int = 1_000_000

    private val MONTH_ABBREVIATIONS: List<String> = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )
}
