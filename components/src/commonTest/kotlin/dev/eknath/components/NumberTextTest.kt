package dev.eknath.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val Dot = NumberMarks('.', ',')
private val Comma = NumberMarks(',', '.')
private val Spaced = NumberMarks(',', '\u00A0')
private val Swiss = NumberMarks('.', '’')
private val All = listOf(Dot, Comma, Spaced, Swiss, NumberMarks('.', '\u00A0'), NumberMarks(',', '\''))

class NumberTextTest {
    private fun grouped(plain: String, marks: NumberMarks = Dot, lakhs: Boolean = false) = groupNumber(plain, marks, lakhs).text

    @Test fun groupsInThreesOrInLakhs() {
        val plain = listOf("", "0", "999", "1000", "100000", "1234567", "123456789012", "-1250.50", "-125", "0.05", "1250.", ".5")
        assertEquals(
            listOf("", "0", "999", "1,000", "100,000", "1,234,567", "123,456,789,012", "-1,250.50", "-125", "0.05", "1,250.", ".5"),
            plain.map { grouped(it) },
        )
        assertEquals(
            listOf("", "0", "999", "1,000", "1,00,000", "12,34,567", "1,23,45,67,89,012", "-1,250.50", "-125", "0.05", "1,250.", ".5"),
            plain.map { grouped(it, lakhs = true) },
        )
        assertEquals("1,25,000", grouped("125000", lakhs = true))
    }

    @Test fun groupsWithTheMarksOfARegion() = assertEquals(
        listOf("125.000,5", "125\u00A0000,5", "125’000.5", "125\u00A0000.5", "125'000,5"),
        listOf(Comma, Spaced, Swiss, All[4], All[5]).map { grouped("125000.5", it) },
    )

    @Test fun makesPlatformMarksSafeToUse() {
        assertEquals(Dot, NumberMarks.of('.', ','))
        assertEquals(Comma, NumberMarks.of(',', '.'))
        assertEquals(Spaced, NumberMarks.of(',', '\u202F')) // French: a narrow space some fonts lack
        assertEquals(Spaced, NumberMarks.of(',', ' '))
        assertEquals(Swiss, NumberMarks.of('.', '’'))
        assertEquals(Dot, NumberMarks.of('٫', '٬')) // Arabic marks, with our digits
        assertEquals(Comma, NumberMarks.of(',', ',')) // never the same mark twice
        assertEquals(Dot, NumberMarks.of(null, null))
    }

    @Test fun theCursorMovesBetweenThePlainAndTheGroupedText() {
        val number = groupNumber("-1234567.5", Dot) // -1,234,567.5
        assertEquals(listOf(0, 1, 2, 4, 5, 6, 8, 9, 10, 11, 12), (0..10).map(number::toGrouped))
        assertEquals(listOf(0, 1, 2, 2, 3, 4, 5, 5, 6, 7, 8, 9, 10), (0..number.text.length).map(number::toPlain))
    }

    @Test fun everyCursorPlaceStaysInsideTheTextAndComesBack() {
        for (marks in All) for (lakhs in listOf(true, false)) for (plain in listOf("", "-", "5", "1000", "-100000.25", "123456789012.99", "1250.")) {
            val number = groupNumber(plain, marks, lakhs)
            (0..plain.length).forEach { assertEquals(it, number.toPlain(number.toGrouped(it)), "$plain $it") }
            (0..number.text.length).forEach { assertEquals(true, number.toPlain(it) in 0..plain.length, "$plain $it") }
        }
    }

    // Reading a whole text

    private fun read(text: String, marks: NumberMarks, decimals: Int = 2) = readNumber(text, marks, decimals)

    @Test fun readsBothStylesInEveryRegion() {
        for (marks in All) {
            listOf("1,250.50", "1.250,50", "1 250,50", "1\u00A0250.50", "1\u202F250,50", "1'250.50", "1’250,50", "1250.50", "1250,50", " 1250.50 ")
                .forEach { assertEquals("1250.50", read(it, marks), "$it $marks") }
            assertEquals("12.50", read("12,50", marks))
            assertEquals("12.50", read("12.50", marks))
            assertEquals("7.5", read("7,5", marks))
            assertEquals("0.05", read("0,05", marks))
            assertEquals("0.5", read(",5", marks))
            assertEquals("1250", read("1250.", marks))
            assertEquals("1250", read("1250,", marks))
        }
    }

    @Test fun readsSeveralGroups() {
        for (marks in All) {
            assertEquals("1250000", read("1,250,000", marks))
            assertEquals("1250000", read("1.250.000", marks))
            assertEquals("1250000", read("12,50,000", marks))
            assertEquals("125000", read("1,25,000", marks))
            assertEquals("123456789.05", read("12,34,56,789.05", marks))
            assertEquals("123456789.05", read("123.456.789,05", marks))
            assertEquals("999999999999.99", read("999,999,999,999.99", marks))
        }
    }

    @Test fun theRegionDecidesWhatCouldMeanTwoThings() {
        assertEquals("1250", read("1,250", Dot))
        assertEquals("1250", read("1,250", Swiss))
        assertNull(read("1,250", Comma)) // three decimals
        assertNull(read("1,000", Comma)) // and never quietly 1
        assertNull(read("1,250", Spaced))
        assertEquals("1250", read("1.250", Comma))
        assertEquals("1250", read("1.250", Spaced))
        assertNull(read("1.250", Dot))
        assertNull(read("1.000", Dot))
        assertEquals("125000", read("125,000", Dot))
        assertEquals("125000", read("125.000", Comma))
    }

    @Test fun aNumberWithoutDecimalsCanOnlyBeGrouped() {
        for (marks in All) {
            assertEquals("1250", read("1,250", marks, decimals = 0))
            assertEquals("1250", read("1.250", marks, decimals = 0))
            assertEquals("1250", read("1,250.00", marks, decimals = 0))
            assertNull(read("12,50", marks, decimals = 0))
            assertNull(read("0.5", marks, decimals = 0))
        }
    }

    @Test fun readsZeroAndMinus() {
        for (marks in All) {
            assertEquals("0", read("0", marks))
            assertEquals("0", read("000", marks))
            assertEquals("7", read("007", marks))
            assertEquals("-1250.50", read("-1,250.50", marks))
            assertEquals("-0.50", read("−0,50", marks))
        }
    }

    @Test fun doesNotGuessAtWhatIsNotANumber() {
        for (marks in All) listOf("", " ", ".", ",", "-", "abc", "1a", "12 50", "1,2,3", "1,250,00", "1.250,000.5", "0,250,000", "1,250 000", "1.234,567", "--5", "5-", "1..5")
            .forEach { assertNull(read(it, marks), "$it $marks") }
    }

    @Test fun aVeryLongTextBreaksNothing() {
        assertNull(read("1" + ".00".repeat(100_000), Dot))
        assertEquals("1" + "000".repeat(100_000), read("1" + ",000".repeat(100_000), Dot)) // whoever asks sets their own limit on digits
        for (text in listOf("9".repeat(100_000), "1" + ",000".repeat(100_000), "x".repeat(100_000))) assertEquals("5|", edit("5|", "5$text|"))
    }

    // One edit of a field. The cursor is written as "|", and a selection as "[" and "]".

    private fun edit(before: String, after: String, marks: NumberMarks = Dot, decimals: Int = 2, maxDigits: Int = 12, minus: Boolean = false): String {
        val from = before.indexOfAny(charArrayOf('|', '[')).let { if (it < 0) before.length else it }
        val cursor = after.indexOf('|').let { if (it < 0) after.length else it }
        val result = editNumber(before.filterNot { it in "|[]" }, after.replace("|", ""), cursor, marks, from, decimals, maxDigits, minus)
        return result.text.substring(0, result.cursor) + "|" + result.text.substring(result.cursor)
    }

    private fun typed(keys: String, marks: NumberMarks = Dot, decimals: Int = 2, minus: Boolean = false): String =
        keys.fold(NumberEdit("", 0)) { now, key ->
            editNumber(now.text, now.text.substring(0, now.cursor) + key + now.text.substring(now.cursor), now.cursor + 1, marks, now.cursor, decimals, minus = minus)
        }.text

    @Test fun typingAtTheEnd() {
        for (marks in All) {
            assertEquals("125000", typed("125000", marks))
            assertEquals("12.50", typed("12,50", marks))
            assertEquals("12.50", typed("12.50", marks))
            assertEquals("12.50", typed("12.5,09", marks)) // one mark, two places
            assertEquals("0.5", typed(",5", marks))
            assertEquals("5", typed("05", marks))
            assertEquals("0", typed("000", marks))
            assertEquals("0.05", typed("0,05", marks))
            assertEquals("12", typed("1 a2'-", marks))
            assertEquals("999999999999", typed("9999999999999", marks))
            assertEquals("999999999999.99", typed("999999999999,999", marks))
        }
    }

    @Test fun typingWithoutDecimals() {
        assertEquals("1250", typed("12.5,0", decimals = 0))
        assertEquals("|1250", edit("|1250", ".|1250", decimals = 0))
    }

    @Test fun typingAMinus() {
        assertEquals("-125", typed("-125", minus = true))
        assertEquals("-125", typed("125-", minus = true))
        assertEquals("125", typed("-125-", minus = true))
        assertEquals("-0.5", typed("-.5", minus = true))
        assertEquals("125", typed("-125"))
        assertEquals("-12|5", edit("12|5", "12-|5", minus = true))
        assertEquals("12|5", edit("-12|5", "-12-|5", minus = true))
        assertEquals("|-125", edit("|-125", "3|-125", minus = true)) // nothing goes before the minus
        assertEquals("-|", edit("[125]", "-|", minus = true))
    }

    @Test fun typingInTheMiddle() {
        assertEquals("19|250", edit("1|250", "19|250"))
        assertEquals("9|1250", edit("|1250", "9|1250"))
        assertEquals("1|11", edit("|11", "1|11"))
        assertEquals("12.|50", edit("12|50", "12,|50"))
        assertEquals("1|250", edit("1|250", "1.|250")) // three places would follow
        assertEquals("12|.50", edit("12|.50", "12,|.50")) // there is a mark already
        assertEquals("12.5|0", edit("12.5|0", "12.59|0")) // no room for a third place
        assertEquals("19|2.50", edit("1|2.50", "19|2.50"))
        assertEquals("|125", edit("|125", "0|125"))
        assertEquals("999999|999999", edit("999999|999999", "9999999|999999"))
    }

    @Test fun deletingInTheMiddle() {
        assertEquals("1|50", edit("12|50", "1|50")) // backspace
        assertEquals("12|0", edit("12|50", "12|0")) // forward delete
        assertEquals("1250|50", edit("1250.|50", "1250|50"))
        assertEquals("|.5", edit("1|.5", "|.5"))
        assertEquals("|00", edit("1|00", "|00"))
        assertEquals("200|", edit("2|", "200|"))
        assertEquals("2|00", edit("|00", "2|00"))
        assertEquals("1|0", edit("1[25]0", "1|0"))
        assertEquals("|", edit("[1250]", "|"))
        assertEquals("|1", edit("-|1", "|1"))
        assertEquals("|", edit("5|", "|"))
    }

    @Test fun replacingASelection() {
        assertEquals("19|0", edit("1[25]0", "19|0"))
        assertEquals("12|0", edit("1[25]0", "12|0"))
        assertEquals("7|", edit("[1250.50]", "7|"))
        assertEquals("1250.50|", edit("[1250]", "1,250.50|")) // it starts like what it replaces
        assertEquals("1250.50|", edit("[1250]", "1.250,50|", Comma))
        assertEquals("1250|", edit("[1]", "1,250|"))
    }

    @Test fun pasting() {
        for (marks in All) {
            assertEquals("1250.50|", edit("", "1,250.50|", marks))
            assertEquals("1250.50|", edit("", "1.250,50|", marks))
            assertEquals("1250.50|", edit("", "₹ 1,250.50|", marks))
            assertEquals("1250.50|", edit("", "1.250,50 €\n|", marks))
            assertEquals("500|", edit("", "Rs. 500|", marks))
            assertEquals("12.50|", edit("12|", "12,50|", marks))
            assertEquals("1250|", edit("12|", "1250|", marks))
            assertEquals("105|", edit("1|", "105|", marks))
            assertEquals("-1000.50|", edit("", "-₹1,000.50|", marks, minus = true))
        }
        assertEquals("1250|", edit("", "1,250|", Dot))
        assertEquals("|", edit("", "1,250|", Comma))
        assertEquals("1250|", edit("", "1.250|", Comma))
        assertEquals("91250.5|", edit("9|", "91,250.5|"))
        assertEquals("121250|0", edit("12|0", "121,250|0"))
    }

    @Test fun aPasteThatIsNoAmountChangesNothing() {
        assertEquals("12|", edit("12|", "12abc|"))
        assertEquals("12.5|", edit("12.5|", "12.51,250.50|"))
        assertEquals("|", edit("", "hello|"))
        assertEquals("|", edit("", "1.2345|"))
        assertEquals("|", edit("", "-500|")) // no minus here
        assertEquals("|", edit("", "1234567890123|"))
        assertEquals("12|34", edit("12|34", "12-5|34", minus = true))
        assertEquals("|", edit("", "12.50|", decimals = 0))
        assertEquals("1250|", edit("", "1,250.00|", decimals = 0))
        assertEquals("1250|", edit("", "1,250|", Comma, decimals = 0))
    }

    @Test fun aNumberAlreadyThereWithMoreThanIsAllowedCanStillBeEdited() {
        assertEquals("3|12.50", edit("|12.50", "3|12.50", decimals = 0))
        assertEquals("12.5|", edit("12.50|", "12.5|", decimals = 0))
        assertEquals("12.50|", edit("12.50|", "12.509|", decimals = 0))
        assertEquals("5|", edit("[12.50]", "5|", decimals = 0))
        assertEquals("1234|", edit("12345|", "1234|", maxDigits = 2))
        assertEquals("12|", edit("12|", "123|", maxDigits = 2))
    }

    @Test fun whatIsShownCanAlwaysBeReadBack() {
        for (marks in All) for (lakhs in listOf(true, false)) for (plain in listOf("0", "0.05", "999", "1000", "1250.50", "125000", "12345678.9", "999999999999.99", "-1250.05")) {
            val shown = groupNumber(plain, marks, lakhs).text
            assertEquals(plain, readNumber(shown, marks), "$shown $marks")
            assertEquals("$plain|", edit("", "$shown|", marks, minus = true), "$shown $marks")
        }
    }
}
