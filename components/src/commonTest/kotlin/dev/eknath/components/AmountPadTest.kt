package dev.eknath.components

import kotlin.test.Test
import kotlin.test.assertEquals

class AmountPadTest {
    private fun typed(keys: String) = keys.fold("") { value, key -> typeAmount(value, key) }

    @Test fun keysMakeAnAmount() {
        assertEquals("1250.50", typed("1250.50"))
        assertEquals("0.5", typed(".5"))
        assertEquals("7", typed("007"))
    }

    @Test fun aCurrencyWithoutDecimalsTakesNone() {
        fun yen(value: String, keys: String) = keys.fold(value) { now, key -> typeAmount(now, key, decimals = 0) }
        assertEquals("125", yen("", ".12.5"))
        assertEquals("12.50", yen("12.50", ".7")) // cents stored before stay as they are
        assertEquals("12", yen("12.50", "<<<"))
    }

    @Test fun keysThatWouldBreakItAreIgnored() {
        assertEquals("1.25", typed("1..259"))
        assertEquals("123456789", typed("1234567890"))
        assertEquals("", typed("<"))
        assertEquals("1", typed("1.<"))
    }
}
