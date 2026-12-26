package dev.eknath.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals

private val Dot = NumberMarks('.', ',')

/** What people's keyboards and clipboards send that the ordinary cases don't. */
class AmountFieldEdgeTest {
    private fun at(text: String, cursor: Int = text.length) = TextFieldValue(text, TextRange(cursor))

    private fun edit(held: TextFieldValue, now: TextFieldValue, minus: Boolean = false, decimals: Int = 2) =
        editAmount(held, now, Dot, decimals, minus).let { it.text to it.selection.start }

    @Test fun theStepsToVerifyInTheMiddle() {
        var held = at("")
        "125000".forEach { held = editAmount(held, at(held.text + it), Dot, 2, false) }
        assertEquals("12,5,000".length, groupNumber(held.text, Dot, lakhs = true).text.length)
        assertEquals("1,25,000", groupNumber(held.text, Dot, lakhs = true).text)

        held = editAmount(held, at("1295000", 3), Dot, 2, false) // a press between 2 and 5, then "9"
        assertEquals("12,95,000", groupNumber(held.text, Dot, lakhs = true).text)
        held = editAmount(held, at("125000", 2), Dot, 2, false)
        held = editAmount(held, at("15000", 1), Dot, 2, false)
        assertEquals("15,000" to 1, groupNumber(held.text, Dot, lakhs = true).text to held.selection.start)
    }

    // A number pad in an Arabic, Persian, Hindi, Bengali or Japanese region can type the digits of that script.
    @Test fun digitsOfOtherScriptsAreTyped() {
        for (zero in listOf('\u0660', '\u06F0', '\u0966', '\u09E6', '\uFF10')) {
            val five = zero + 5
            assertEquals("5" to 1, edit(at(""), at("$five")), "U+${zero.code.toString(16)}")
            assertEquals("125" to 3, edit(at("12"), at("12$five")))
            assertEquals("152" to 2, edit(at("12", 1), at("1${five}2", 2)))
        }
    }

    @Test fun pasteInAnotherScript() {
        assertEquals("1250.50" to 7, edit(at(""), at("\u0661\u066C\u0662\u0665\u0660\u066B\u0665\u0660")))
        assertEquals("12." to 3, edit(at("12"), at("12\u066B"))) // the Arabic decimal key
    }

    @Test fun pasteOverAllOfAnAmountThatStartsTheSame() {
        val all = TextFieldValue("1250", TextRange(0, 4))
        assertEquals("12500.75" to 8, edit(all, at("12,500.75")))
        assertEquals("1" to 1, edit(all, at("1")))
    }

    @Test fun veryLongAndUnexpectedInputChangesNothing() {
        val held = at("12")
        for (pasted in listOf("9".repeat(13), "9".repeat(10_000), "1e9", "1-2", "2026-12-25", "12 34", "hello", "  ", "\n", "NaN", "∞", "½", "²")) {
            assertEquals("12" to 2, edit(held, at("12$pasted")), pasted.take(20))
        }
        assertEquals("999999999999" to 12, edit(at(""), at("9".repeat(12))))
        assertEquals("999999999999" to 12, edit(at("999999999999"), at("9999999999999")))
    }

    @Test fun aPasteWithALineEndOrSpacesAroundIt() {
        assertEquals("1250.50" to 7, edit(at(""), at(" 1,250.50\r\n")))
    }

    @Test fun aNegativePasteNeedsAMinusToBeAllowed() {
        assertEquals("-20.50" to 6, edit(at(""), at("-20.50"), minus = true))
        assertEquals("-20.50" to 6, edit(at(""), at("−20.50"), minus = true))
        assertEquals("" to 0, edit(at(""), at("-20.50")))
        assertEquals("12" to 2, edit(at("12"), at("12-20"), minus = true))
    }

    @Test fun deletingTheLeadingDigitsKeepsTheRestToTypeOver() {
        assertEquals("000" to 0, edit(at("125000", 3), at("000", 0)))
        assertEquals("9000" to 1, edit(at("000", 0), at("9000", 1)))
    }
}
