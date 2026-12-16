package dev.eknath.dhanika

import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.data.MonthSummary
import dev.eknath.dhanika.ui.entry.EntryField
import dev.eknath.dhanika.ui.entry.checkEntry
import dev.eknath.dhanika.ui.entry.toEntry
import dev.eknath.dhanika.ui.home.HomeData
import dev.eknath.dhanika.ui.transactions.monthList
import dev.eknath.dhanika.util.Currency
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScreensTest {
    private fun row(id: Long, day: Int, note: String, kind: EntryKind = EntryKind.Expense, amount: Long = 100) =
        EntryRow(Entry(id, kind, amount, 1, 1, LocalDate(2026, 12, day), note), "Food", 0, "Cash")

    private fun home(limit: Long?, spent: Long, day: Int) =
        HomeData(LocalDate(2026, 12, day), MonthSummary(YearMonth(2026, 12), Currency.INR, limit, spent, 0), emptyList(), emptyList())

    @Test fun aDayTotalCountsExpensesOnly() {
        val list = monthList(listOf(row(1, 2, "a"), row(2, 2, "b", EntryKind.Income, 900), row(3, 1, "c")), "", null)
        assertEquals(listOf(100L, 100L), list.groups.map { it.spentMinor })
        assertEquals(false, list.filtered)
    }

    @Test fun searchLooksAtNoteCategoryAndAccount() {
        val rows = listOf(row(1, 1, "Lunch"), row(2, 1, "Tea"))
        assertEquals(1, monthList(rows, "lun", null).groups.single().rows.size)
        assertEquals(2, monthList(rows, " cash ", null).groups.single().rows.size)
        assertTrue(monthList(rows, "", EntryKind.Income).groups.isEmpty())
    }

    @Test fun whatIsLeftIsSharedOverTheRemainingDays() {
        assertEquals(100, home(limit = 1000, spent = 0, day = 22).perDayMinor) // today counts: 10 days
        assertEquals(1000, home(limit = 1000, spent = 0, day = 31).perDayMinor)
        assertNull(home(limit = 1000, spent = 1200, day = 5).perDayMinor)
        assertNull(home(limit = null, spent = 1200, day = 5).perDayMinor)
    }

    @Test fun aFormIsCheckedAndRead() {
        val empty = EntryField.entries.associateWith { "" }
        assertEquals(setOf(EntryField.Amount, EntryField.Category, EntryField.Account), checkEntry(empty).keys)
        val full = mapOf(
            EntryField.Kind to "Expense", EntryField.Amount to "1,250.5", EntryField.Category to "1",
            EntryField.Account to "2", EntryField.Day to "2026-12-16", EntryField.Note to " Lunch ",
        )
        assertTrue(checkEntry(full).isEmpty())
        assertEquals(Entry(7, EntryKind.Expense, 125050, 1, 2, LocalDate(2026, 12, 16), "Lunch"), full.toEntry(7))
        assertEquals(setOf(EntryField.Amount), checkEntry(full + (EntryField.Amount to "0")).keys)
    }
}
