package dev.eknath.dhanika

import dev.eknath.dhanika.util.Period
import dev.eknath.dhanika.ui.shareOf
import dev.eknath.dhanika.ui.analysis.analyse
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.data.MonthSummary
import dev.eknath.dhanika.ui.entry.EntryField
import dev.eknath.dhanika.ui.entry.checkEntry
import dev.eknath.dhanika.ui.entry.toEntry
import dev.eknath.dhanika.ui.home.HomeData
import dev.eknath.dhanika.ui.transactions.entryList
import dev.eknath.dhanika.ui.transactions.of
import dev.eknath.dhanika.util.Currency
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScreensTest {
    private fun row(id: Long, day: Int, note: String, kind: EntryKind = EntryKind.Expense, amount: Long = 100) =
        EntryRow(Entry(id, kind, amount, 1, 1, null, LocalDate(2026, 12, day), note), "Food", 0, "Cash", null)

    private fun home(limit: Long?, spent: Long, day: Int) =
        HomeData(LocalDate(2026, 12, day), MonthSummary(YearMonth(2026, 12), Currency.INR, limit, spent, 0), emptyList(), emptyList())

    @Test fun aDayTotalCountsExpensesOnly() {
        val list = entryList(listOf(row(1, 2, "a"), row(2, 2, "b", EntryKind.Income, 900), row(3, 1, "c")), "", null)
        assertEquals(listOf(100L, 100L), list.groups.map { it.spentMinor })
        assertEquals(false, list.filtered)
    }

    @Test fun searchLooksAtNoteCategoryAndAccount() {
        val rows = listOf(row(1, 1, "Lunch"), row(2, 1, "Tea"))
        assertEquals(1, entryList(rows, "lun", null).groups.single().rows.size)
        assertEquals(2, entryList(rows, " cash ", null).groups.single().rows.size)
        assertTrue(entryList(rows, "", EntryKind.Income).groups.isEmpty())
    }

    @Test fun anAccountShowsWhatLeftItAndWhatCameIn() {
        val move = row(2, 1, "Move", EntryKind.Transfer).let { it.copy(entry = it.entry.copy(accountId = 2, toAccountId = 1)) }
        val other = row(3, 1, "Other").let { it.copy(entry = it.entry.copy(accountId = 3)) }
        val rows = listOf(row(1, 1, "Lunch"), move, other)
        assertEquals(listOf(1L, 2L), rows.of(1).map { it.entry.id })
        assertEquals(3, rows.of(null).size)
    }

    @Test fun whatIsLeftIsSharedOverTheRemainingDays() {
        assertEquals(100, home(limit = 1000, spent = 0, day = 22).perDayMinor) // today counts: 10 days
        assertEquals(1000, home(limit = 1000, spent = 0, day = 31).perDayMinor)
        assertNull(home(limit = 1000, spent = 1200, day = 5).perDayMinor)
        assertNull(home(limit = null, spent = 1200, day = 5).perDayMinor)
    }

    @Test fun aMonthIsComparedWithTheSameDaysBefore() {
        fun on(month: Int, day: Int, amount: Long, note: String = "") = row(0, 1, note, amount = amount).let { it.copy(entry = it.entry.copy(day = LocalDate(2026, month, day))) }
        val december = Period(2026, 12)
        val rows = listOf(on(12, 1, 300, "Tea"), on(12, 2, 100, "tea "), on(12, 2, 50, "Bus"))
        val earlier = listOf(on(11, 2, 200), on(11, 20, 900))
        val running = analyse(december, EntryKind.Expense, rows, earlier, rows + earlier, LocalDate(2026, 12, 2))
        assertEquals(listOf(450L, 200L), listOf(running.minor, running.earlierMinor))
        assertEquals(1100, analyse(december, EntryKind.Expense, rows, earlier, rows, LocalDate(2027, 1, 5)).earlierMinor)
        assertEquals(listOf("Tea" to 2), running.notes.map { it.note to it.times })
        assertEquals(listOf(1100L, 450L), running.byMonth.takeLast(2))
        assertEquals("<1%", shareOf(1, 1000))
    }

    @Test fun aFormIsCheckedAndRead() {
        val empty = EntryField.entries.associateWith { "" } + (EntryField.Kind to "Expense")
        assertEquals(setOf(EntryField.Amount, EntryField.Category, EntryField.Account), checkEntry(empty).keys)
        val full = mapOf(
            EntryField.Kind to "Expense", EntryField.Amount to "1,250.5", EntryField.Category to "1",
            EntryField.Account to "2", EntryField.Day to "2026-12-16", EntryField.Note to " Lunch ", EntryField.ToAccount to "2",
        )
        assertTrue(checkEntry(full).isEmpty())
        assertEquals(Entry(7, EntryKind.Expense, 125050, 1, 2, null, LocalDate(2026, 12, 16), "Lunch"), full.toEntry(7))
        val transfer = full + (EntryField.Kind to "Transfer")
        assertEquals(setOf(EntryField.ToAccount), checkEntry(transfer).keys) // to the same account
        assertEquals(3L to null, (transfer + (EntryField.ToAccount to "3")).toEntry(0).let { it.toAccountId to it.categoryId })
        assertEquals(setOf(EntryField.Amount), checkEntry(full + (EntryField.Amount to "0")).keys)
    }
}
