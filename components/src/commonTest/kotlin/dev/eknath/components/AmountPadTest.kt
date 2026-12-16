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

    @Test fun keysThatWouldBreakItAreIgnored() {
        assertEquals("1.25", typed("1..259"))
        assertEquals("123456789", typed("1234567890"))
        assertEquals("", typed("<"))
        assertEquals("1", typed("1.<"))
    }
}
