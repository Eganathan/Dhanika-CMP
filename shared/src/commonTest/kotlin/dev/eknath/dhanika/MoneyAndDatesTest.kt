package dev.eknath.dhanika

import kotlin.test.assertTrue
import kotlinx.datetime.plus
import kotlinx.datetime.DateTimeUnit
import dev.eknath.components.NumberMarks
import dev.eknath.dhanika.util.Week
import dev.eknath.dhanika.util.Period
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.util.currentDay
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.formatMoney
import dev.eknath.dhanika.util.parseBalance
import dev.eknath.dhanika.util.parseMoney
import dev.eknath.dhanika.util.typedMoney
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class MoneyAndDatesTest {
    private val dot = NumberMarks('.', ',') // named, so that these don't depend on the region of the computer

    @Test fun anAmountIsReadableWhileTyping() {
        assertEquals(listOf("₹0", "₹12,34,567", "₹1,250.", "₹0.5"), listOf("", "1234567", "1250.", "0.5").map { typedMoney(it, Currency.INR, dot) })
        assertEquals(1250_00, parseMoney("1250.", dot))
    }

    @Test fun readsAmounts() {
        assertEquals(125050, parseMoney("1,250.5", dot))
        assertEquals(5, parseMoney("0.05", dot))
        assertEquals(4200_00, parseMoney(" 4200 ", dot))
    }

    @Test fun aCommaBeforeTwoDigitsIsADecimalMark() {
        assertEquals(12_50, parseMoney("12,50", dot))
        assertEquals(7_50, parseMoney("7,5", dot))
    }

    @Test fun rejectsWhatIsNotAnAmount() =
        listOf("", "abc", "-5", "1.234", ".", "99999999999999").forEach { assertNull(parseMoney(it, dot), it) }

    @Test fun showsAmounts() {
        assertEquals("₹0", formatMoney(0, Currency.INR, dot))
        assertEquals("₹12,34,567", formatMoney(1234567_00, Currency.INR, dot))
        assertEquals("$1,234,567.05", formatMoney(1234567_05, Currency.USD, dot))
        assertEquals("-₹1,000.50", formatMoney(-100050, Currency.INR, dot))
    }

    @Test fun anAmountSurvivesEditing() =
        listOf(1L, 50L, 100L, 125050L).forEach { assertEquals(it, parseMoney(editableMoney(it))) }

    @Test fun aBalanceCanBeBelowZero() = listOf(-50L, -1250_05L, 0L, 10L).forEach { assertEquals(it, parseBalance(editableMoney(it))) }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun aNewDayIsNoticedWhileRunning() = runTest {
        // Late on 31 December in Kolkata, still the afternoon in UTC.
        val clock = object : Clock {
            override fun now() = Instant.parse("2026-12-31T16:00:00Z") + testScheduler.currentTime.milliseconds
        }
        // As an offset: a browser has no list of zone names, and India has no daylight saving.
        val days = currentDay(clock) { TimeZone.of("+05:30") }.take(2).toList()
        assertEquals(listOf(LocalDate(2026, 12, 31), LocalDate(2027, 1, 1)), days)
    }

    @Test fun aMonthCanStartOnAPayday() {
        assertEquals("2026-11-25" to "2026-12-24", Period(2026, 12, 25).let { it.firstDay.toString() to it.lastDay.toString() })
        assertEquals("2026-12-05" to "2027-01-04", Period(2026, 12, 5).let { it.firstDay.toString() to it.lastDay.toString() })
        for (start in Period.Starts) {
            var day = LocalDate(2027, 12, 1) // across a year and the 29th of February
            repeat(120) {
                val month = Period.of(day, start)
                assertTrue(day in month.firstDay..month.lastDay, "$day, $start")
                assertEquals(month, month.earlier().later())
                assertEquals(month.lastDay.plus(1, DateTimeUnit.DAY), month.later().firstDay)
                day = day.plus(1, DateTimeUnit.DAY)
            }
        }
        assertEquals(Period(2026, 12, 25), Period.parse(Period(2026, 12, 25).toString(), 25))
    }

    @Test fun theWeeksOfAMonthCoverEachOfItsDaysOnce() {
        assertEquals(Week(3, LocalDate(2026, 12, 14), LocalDate(2026, 12, 20)), Period(2026, 12).week(LocalDate(2026, 12, 16)))
        assertEquals(6, Period(2026, 12).week(LocalDate(2026, 12, 1)).dayCount) // starts on a Tuesday
        for (start in Period.Starts) (1..12).forEach { number ->
            val month = Period(2028, number, start)
            val weeks = List(month.dayCount) { month.week(month.firstDay.plus(it, DateTimeUnit.DAY)) }.distinct()
            assertEquals(month.dayCount, weeks.sumOf { it.dayCount })
            assertEquals(weeks.indices.map { it + 1 }, weeks.map { it.number })
            assertEquals(month.firstDay to month.lastDay, weeks.first().firstDay to weeks.last().lastDay)
        }
    }
}
