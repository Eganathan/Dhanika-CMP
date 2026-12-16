package dev.eknath.dhanika.util

import kotlinx.datetime.DateTimeUnit
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** The month around [now], as epoch milliseconds: [start] is included, [end] is not. */
data class MonthRange(val start: Long, val end: Long)

fun monthRange(now: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): MonthRange {
    val today = now.toLocalDateTime(zone).date
    val first = LocalDate(today.year, today.month.number, 1)
    return MonthRange(
        start = first.atStartOfDayIn(zone).toEpochMilliseconds(),
        end = first.plus(1, DateTimeUnit.MONTH).atStartOfDayIn(zone).toEpochMilliseconds(),
    )
}

fun formatDate(timestamp: Long): String {
    val date = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${date.day}/${date.month.number}/${date.year}"
}
