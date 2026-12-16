package dev.eknath.dhanika.util

import kotlinx.datetime.plus
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.minusMonth
import kotlinx.datetime.number
import kotlinx.datetime.onDay
import kotlinx.datetime.plusMonth
import kotlinx.datetime.yearMonth

/**
 * A month, or a whole year when [month] is null. A month can start on another day than the first, for people who are paid on the 25th.
 * It has the name of the month that most of its days are in: with [startsOn] 25, December is from 25 November to 24 December.
 */
data class Period(val year: Int, val month: Int? = null, val startsOn: Int = 1) {
    constructor(month: YearMonth, startsOn: Int = 1) : this(month.year, month.month.number, startsOn)

    /** The month, or the first one of a year. */
    val yearMonth: YearMonth get() = YearMonth(year, month ?: 1)
    val firstDay: LocalDate get() = yearMonth.let { if (startsOn > 15) it.minusMonth() else it }.onDay(startsOn)
    val lastDay: LocalDate get() = later().firstDay.minus(1, DateTimeUnit.DAY)
    val dayCount: Int get() = firstDay.daysUntil(lastDay) + 1

    fun earlier(): Period = if (month == null) copy(year = year - 1) else Period(yearMonth.minusMonth(), startsOn)
    fun later(): Period = if (month == null) copy(year = year + 1) else Period(yearMonth.plusMonth(), startsOn)

    /** The week of this month that [day] is in. Weeks start on Monday, and the first and last one end with the month. */
    fun week(day: LocalDate): Week {
        val before = firstDay.dayOfWeek.isoDayNumber - 1 // days of the first week that are in the month before
        val index = (before + firstDay.daysUntil(day)) / 7
        val monday = firstDay.plus(index * 7 - before, DateTimeUnit.DAY)
        return Week(index + 1, maxOf(monday, firstDay), minOf(monday.plus(6, DateTimeUnit.DAY), lastDay))
    }

    /** "2026" or "2026-12", to keep in saved state. The day it starts on is a setting and stays out. */
    override fun toString(): String = if (month == null) "$year" else "$year-$month"

    companion object {
        /** A month can't start on a day that some months don't have. */
        val Starts: IntRange = 1..28

        fun parse(text: String, startsOn: Int = 1): Period = text.split("-").let { Period(it[0].toInt(), it.getOrNull(1)?.toInt(), startsOn) }

        /** The month that [day] is in. */
        fun of(day: LocalDate, startsOn: Int = 1): Period {
            val named = Period(day.yearMonth, startsOn)
            return if (day < named.firstDay) named.earlier() else if (day > named.lastDay) named.later() else named
        }
    }
}

/** A week of a month, the first one being 1. */
data class Week(val number: Int, val firstDay: LocalDate, val lastDay: LocalDate) {
    val dayCount: Int get() = firstDay.daysUntil(lastDay) + 1
}
