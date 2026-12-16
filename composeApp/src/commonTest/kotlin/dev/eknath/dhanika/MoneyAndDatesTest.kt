package dev.eknath.dhanika

import dev.eknath.dhanika.util.formatMoney
import dev.eknath.dhanika.util.monthRange
import dev.eknath.dhanika.util.parseMoney
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MoneyAndDatesTest {
    @Test fun readsAmounts() {
        assertEquals(125050, parseMoney("1,250.5"))
        assertEquals(5, parseMoney("0.05"))
        assertEquals(4200_00, parseMoney(" 4200 "))
    }

    @Test fun rejectsWhatIsNotAnAmount() =
        listOf("", "abc", "-5", "1.234", "1.", ".", "99999999999999").forEach { assertNull(parseMoney(it), it) }

    @Test fun showsAmounts() {
        assertEquals("₹0", formatMoney(0))
        assertEquals("₹999.05", formatMoney(99905))
        assertEquals("₹12,34,567", formatMoney(1234567_00))
        assertEquals("-₹1,000.50", formatMoney(-100050))
    }

    @Test fun monthFollowsTheLocalCalendar() {
        val kolkata = TimeZone.of("Asia/Kolkata")
        // Still 31 December in UTC, already January in Kolkata.
        val month = monthRange(Instant.parse("2026-12-31T20:00:00Z"), kolkata)
        assertEquals(Instant.parse("2026-12-31T18:30:00Z").toEpochMilliseconds(), month.start)
        assertEquals(Instant.parse("2027-01-31T18:30:00Z").toEpochMilliseconds(), month.end)
    }
}
