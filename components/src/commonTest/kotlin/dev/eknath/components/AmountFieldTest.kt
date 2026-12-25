package dev.eknath.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals

private val Dot = NumberMarks('.', ',')
private val Comma = NumberMarks(',', '.')

/** What the field holds after each edit. The text is always the plain form, and the cursor is written as "|", a selection as "[" and "]". */
class AmountFieldTest {
    private fun value(marked: String): TextFieldValue {
        val start = marked.indexOfFirst { it == '|' || it == '[' }.let { if (it < 0) marked.length else it }
        val end = marked.indexOf(']').let { if (it < 0) start else it - 1 }
        return TextFieldValue(marked.filterNot { it in "|[]" }, TextRange(start, end))
    }

    private fun marked(value: TextFieldValue): String {
        val (text, selection) = value.text to value.selection
        return if (selection.collapsed) text.substring(0, selection.start) + "|" + text.substring(selection.start)
        else text.substring(0, selection.min) + "[" + text.substring(selection.min, selection.max) + "]" + text.substring(selection.max)
    }

    private fun edit(held: String, now: String, marks: NumberMarks = Dot, decimals: Int = 2, minus: Boolean = false) =
        marked(editAmount(value(held), value(now), marks, decimals, minus))

    private fun minus(held: String, allowed: Boolean = true) = marked(pressMinus(value(held), Dot, 2, allowed))

    @Test fun typingInTheMiddleKeepsTheCursorByTheDigit() {
        assertEquals("19|250", edit("1|250", "19|250"))
        assertEquals("9|1250", edit("|1250", "9|1250"))
        assertEquals("1250|00", edit("125|00", "1250|00"))
        assertEquals("12.|50", edit("12|50", "12,|50"))
    }

    @Test fun deletingInTheMiddleAndBesideASeparator() {
        assertEquals("1|50", edit("12|50", "1|50")) // shown as 1,250: the digit before the separator goes
        assertEquals("12|0", edit("12|50", "12|0")) // and the one after it
        assertEquals("1250|50", edit("1250.|50", "1250|50"))
        assertEquals("|", edit("5|", "|"))
    }

    @Test fun replacingASelection() {
        assertEquals("19|0", edit("1[25]0", "19|0"))
        assertEquals("7|", edit("[1250.50]", "7|"))
    }

    @Test fun pasteInBothStyles() {
        for (marks in listOf(Dot, Comma)) {
            assertEquals("1250.50|", edit("", "1,250.50|", marks))
            assertEquals("1250.50|", edit("", "1.250,50|", marks))
            assertEquals("1250.50|", edit("[99]", "₹ 1.250,50|", marks))
        }
    }

    @Test fun aRefusedPasteChangesNothing() {
        assertEquals("12|", edit("12|", "12abc|"))
        assertEquals("|", edit("", "1,250|", Comma)) // three decimals there
        assertEquals("12.5|", edit("12.5|", "12.5.|"))
    }

    @Test fun oneMoreDigitAfterTwoDecimalsChangesNothing() = assertEquals("250.50|", edit("250.50|", "250.500|"))

    @Test fun noDecimals() {
        assertEquals("125|", edit("125|", "125.|", decimals = 0))
        assertEquals("|", edit("", "12.50|", decimals = 0))
    }

    @Test fun onlyTheCursorOrTheSelectionMoves() {
        assertEquals("12|50", edit("1250|", "12|50"))
        assertEquals("1[25]0", edit("1250|", "1[25]0"))
        assertEquals("|12.50", edit("12.50|", "|12.50", decimals = 0)) // even where no more decimals are allowed
    }

    @Test fun theMinusKeyGoesOnAndOff() {
        assertEquals("-12|50", minus("12|50"))
        assertEquals("12|50", minus("-12|50"))
        assertEquals("-|", minus("|"))
        assertEquals("|", minus("-|"))
        assertEquals("-12|50", minus("[12]50")) // a selection is not thrown away
        assertEquals("|12", minus("|-12"))
    }

    @Test fun aTypedMinusDoesTheSameAsTheKey() {
        assertEquals("-12|50", edit("12|50", "12-|50", minus = true))
        assertEquals("12|50", edit("-12|50", "-12-|50", minus = true))
        assertEquals("12|50", edit("12|50", "12-|50"))
        assertEquals("12|50", minus("12|50", allowed = false))
    }
}
