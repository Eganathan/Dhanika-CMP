package dev.eknath.dhanika

import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.Backup
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Import
import dev.eknath.dhanika.data.readTable
import dev.eknath.dhanika.data.toTable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

private val Empty = Backup(emptyList(), listOf(Account(1, "Cash")), emptyList())

/** One line for each amount, so the first is line 2 of the file. A comma is quoted where it is also between the columns. */
private fun file(vararg amounts: String, between: Char = ','): String =
    "Date${between}Amount\n" + amounts.joinToString("") { "2026-12-01$between${if (between in it) "\"$it\"" else it}\n" }

private fun read(vararg amounts: String, between: Char = ',') = readTable(file(*amounts, between = between), Empty)

private val Import.amounts get() = lines.map { it.amountMinor }

class CsvImportTest {
    private fun assertReads(expected: List<Long>, vararg amounts: String) {
        for (between in listOf(',', ';')) {
            val import = read(*amounts, between = between)
            assertEquals(emptyList(), import.ways, "asks with $between")
            assertEquals(expected, import.amounts, "with $between")
            assertEquals(emptyList(), import.unread, "with $between")
        }
    }

    @Test fun readsAFileWithADecimalPoint() =
        assertReads(listOf(12_50, 1_250_50, 1_250_00, 300_00, 1_25_000_00), "12.50", "1,250.50", "1,250", "300", "1,25,000")

    @Test fun readsAFileWithADecimalComma() =
        assertReads(listOf(12_50, 1_250_50, 1_250_00, 300_00, 1_250_000_00), "12,50", "1.250,50", "1.250", "300", "1.250.000")

    @Test fun semicolonsSeparateWhenTheHeaderLineSaysSo() {
        val import = readTable("\uFEFF\"Date\";\"Amount\";Note;Tags\r\n2026-12-01;12,50;Tea, hot;\"Goa; Gift\"\r\n2026-12-02;3;;\r\n", Empty)
        assertEquals(listOf(12_50L, 3_00L), import.amounts)
        assertEquals("Tea, hot" to listOf("Goa", "Gift"), import.lines.first().let { it.note to it.tags })
    }

    @Test fun aSemicolonInACommaFileDoesNotSeparate() {
        val import = readTable("Date,Amount,Note,Tags\n2026-12-01,5,a;b,Goa; Gift\n", Empty)
        assertEquals("a;b" to listOf("Goa", "Gift"), import.lines.single().let { it.note to it.tags })
    }

    @Test fun linesThatDoNotFitTheFilesMarkAreNotRead() {
        read("12,50", "1,250", "7,25").let { // in a file with a decimal comma, "1,250" has three decimals
            assertEquals(listOf(12_50L, 7_25L), it.amounts)
            assertEquals(listOf(3), it.unread)
            assertEquals(emptyList(), it.ways)
        }
        read("12.50", "1.250", "7.25", "1.250,50").let {
            assertEquals(listOf(12_50L, 7_25L), it.amounts)
            assertEquals(listOf(3, 5), it.unread)
            assertEquals(emptyList(), it.ways)
        }
    }

    @Test fun anAmountThatOnlyOneReadingAllowsDecidesForTheRest() {
        assertReads(listOf(1_234_00, 1_250_00), "1,234", "1,250") // 1.234 is no amount, so the comma groups
        assertReads(listOf(1_250_00, 2_345_00), "1.250", "2.345")
    }

    @Test fun aFileThatCouldBeReadTwoWaysAddsNothingAndGivesBoth() {
        val import = read("300", "1,250", "1,500")
        assertEquals(0, import.count)
        assertEquals(listOf("1,250" to 1_250_00L, "1,250" to 1_25L), import.ways.map { it.written to it.amountMinor })
        assertEquals(listOf(listOf(300_00L, 1_250_00L, 1_500_00L), listOf(300_00L, 1_25L, 1_50L)), import.ways.map { it.import.amounts })

        val points = read("1.250", between = ';')
        assertEquals(listOf("1.250" to 1_25L, "1.250" to 1_250_00L), points.ways.map { it.written to it.amountMinor })
    }

    @Test fun asManyLinesForEachMarkIsAQuestionToo() {
        val import = read("12,50", "12.50")
        assertEquals(0, import.count)
        assertEquals(listOf("12.50" to 12_50L, "12,50" to 12_50L), import.ways.map { it.written to it.amountMinor })
        assertEquals(listOf(listOf(2), listOf(3)), import.ways.map { it.import.unread })
    }

    @Test fun thereIsNoQuestionWhereBothReadingsAreTheSame() {
        assertReads(listOf(300_00, 45_00), "300", "45")
        val onlyInABadLine = readTable("Date,Amount\nsoon,\"1,250\"\n2026-12-01,5\n", Empty)
        assertEquals(emptyList(), onlyInABadLine.ways)
        assertEquals(listOf(2), onlyInABadLine.unread)
    }

    @Test fun theAppsOwnExportComesBackWithoutAQuestion() {
        val accounts = listOf(Account(1, "Cash"), Account(2, "Bank"))
        val entries = listOf(
            Entry(kind = EntryKind.Expense, amountMinor = 1_250_00, categoryId = 1, accountId = 1, day = LocalDate(2026, 12, 1), note = "Rent; May", time = LocalTime(9, 5), tags = listOf("Goa", "Gift")),
            Entry(kind = EntryKind.Expense, amountMinor = 5, categoryId = 1, accountId = 1, day = LocalDate(2026, 12, 2), tags = listOf("Goa, 2026")),
            Entry(kind = EntryKind.Transfer, amountMinor = 1_234_567_50, categoryId = null, accountId = 1, toAccountId = 2, day = LocalDate(2026, 12, 3)),
        )
        val now = Backup(listOf(Category(1, "Food", EntryKind.Expense, 0)), accounts, entries)
        val table = now.toTable()
        assertEquals(
            "Date,Time,Type,Amount,Category,Account,To account,Note,Tags\r\n" +
                "2026-12-01,09:05,Expense,1250,Food,Cash,,Rent; May,Goa; Gift\r\n" +
                "2026-12-02,,Expense,0.05,Food,Cash,,,\"Goa, 2026\"\r\n" +
                "2026-12-03,,Transfer,1234567.50,,Cash,Bank,,\r\n",
            table,
        )
        readTable(table, now).let { assertEquals(listOf(0, 3, 0, 0), listOf(it.count, it.known, it.unread.size, it.ways.size)) }
        val again = readTable(table, Empty)
        assertEquals(emptyList(), again.ways)
        assertEquals(listOf(1_250_00L, 5L, 1_234_567_50L), again.amounts)
        assertEquals(listOf(listOf("Goa", "Gift"), listOf("Goa, 2026"), emptyList()), again.lines.map { it.tags })
    }
}
