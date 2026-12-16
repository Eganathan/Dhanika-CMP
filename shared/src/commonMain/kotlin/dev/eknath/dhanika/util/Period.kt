package dev.eknath.dhanika.util

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minusMonth
import kotlinx.datetime.number
import kotlinx.datetime.plusMonth

/** A month, or a whole year when [month] is null. */
data class Period(val year: Int, val month: Int? = null) {
    constructor(month: YearMonth) : this(month.year, month.month.number)

    val firstDay: LocalDate get() = YearMonth(year, month ?: 1).firstDay
    val lastDay: LocalDate get() = YearMonth(year, month ?: 12).lastDay

    fun earlier(): Period = if (month == null) Period(year - 1) else Period(YearMonth(year, month).minusMonth())
    fun later(): Period = if (month == null) Period(year + 1) else Period(YearMonth(year, month).plusMonth())

    /** "2026" or "2026-12", to keep in saved state. */
    override fun toString(): String = if (month == null) "$year" else "$year-$month"

    companion object {
        fun parse(text: String): Period = text.split("-").let { Period(it[0].toInt(), it.getOrNull(1)?.toInt()) }
    }
}
