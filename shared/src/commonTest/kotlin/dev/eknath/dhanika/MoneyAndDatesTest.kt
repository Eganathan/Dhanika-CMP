package dev.eknath.dhanika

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
    @Test fun anAmountIsReadableWhileTyping() {
        assertEquals(listOf("₹0", "₹12,34,567", "₹1,250.", "₹0.5"), listOf("", "1234567", "1250.", "0.5").map { typedMoney(it, Currency.INR) })
        assertEquals(1250_00, parseMoney("1250."))
    }

    @Test fun readsAmounts() {
        assertEquals(125050, parseMoney("1,250.5"))
        assertEquals(5, parseMoney("0.05"))
        assertEquals(4200_00, parseMoney(" 4200 "))
    }

    @Test fun rejectsWhatIsNotAnAmount() =
        listOf("", "abc", "-5", "1.234", ".", "99999999999999").forEach { assertNull(parseMoney(it), it) }

    @Test fun showsAmounts() {
        assertEquals("₹0", formatMoney(0, Currency.INR))
        assertEquals("₹12,34,567", formatMoney(1234567_00, Currency.INR))
        assertEquals("$1,234,567.05", formatMoney(1234567_05, Currency.USD))
        assertEquals("-₹1,000.50", formatMoney(-100050, Currency.INR))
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
        val days = currentDay(clock) { TimeZone.of("Asia/Kolkata") }.take(2).toList()
        assertEquals(listOf(LocalDate(2026, 12, 31), LocalDate(2027, 1, 1)), days)
    }
}
