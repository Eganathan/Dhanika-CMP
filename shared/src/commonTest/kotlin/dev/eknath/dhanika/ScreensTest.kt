package dev.eknath.dhanika

import androidx.compose.ui.unit.dp
import dev.eknath.dhanika.ui.welcome.LandingParts
import dev.eknath.dhanika.ui.welcome.LandingRows
import dev.eknath.dhanika.ui.welcome.landingParts
import kotlinx.datetime.LocalTime
import kotlinx.coroutines.test.runTest
import dev.eknath.state.Answer
import dev.eknath.dhanika.util.today
import dev.eknath.dhanika.ui.transactions.parts
import dev.eknath.dhanika.ui.transactions.matching
import dev.eknath.dhanika.ui.transactions.byDay
import dev.eknath.dhanika.ui.transactions.ListFilter
import dev.eknath.dhanika.ui.entry.EntryForm
import dev.eknath.dhanika.ui.budget.BudgetForm
import dev.eknath.dhanika.ui.budget.BudgetField
import dev.eknath.dhanika.ui.accounts.monthFlows
import dev.eknath.dhanika.ui.TagForm
import dev.eknath.dhanika.ui.TagField
import dev.eknath.dhanika.data.WeekSummary
import dev.eknath.dhanika.data.Budget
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
import dev.eknath.dhanika.ui.transactions.of
import dev.eknath.dhanika.util.Currency
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScreensTest {
    private fun row(id: Long, day: Int, note: String, kind: EntryKind = EntryKind.Expense, amount: Long = 100) =
        EntryRow(Entry(id, kind, amount, 1, 1, null, LocalDate(2026, 12, day), note), "Food", 0, "Cash", null)

    private fun home(limit: Long?, spent: Long, day: Int) =
        HomeData(LocalDate(2026, 12, day), MonthSummary(Period(2026, 12), Currency.INR, limit, spent, 0), emptyList(), emptyList())

    @Test fun aDayTotalKeepsSpendingAndIncomeApart() {
        val days = byDay(listOf(row(1, 2, "a"), row(2, 2, "b", EntryKind.Income, 900), row(3, 1, "c")))
        assertEquals(listOf(100L to 900L, 100L to 0L), days.map { it.spentMinor to it.earnedMinor })
    }

    @Test fun searchLooksAtNoteCategoryAccountAndTags() {
        val rows = listOf(row(1, 1, "Lunch"), row(2, 1, "Tea").let { it.copy(entry = it.entry.copy(tags = listOf("Goa trip"))) })
        fun found(search: String, kind: EntryKind? = null) = rows.matching(ListFilter(search, kind)).map { it.entry.id }
        assertEquals(listOf(1L), found("lun"))
        assertEquals(listOf(1L, 2L), found(" cash "))
        assertEquals(listOf(2L), found("goa"))
        assertEquals(emptyList(), found("", EntryKind.Income))
    }

    @Test fun aMonthIsDividedIntoWeeksAndAYearIntoMonths() {
        val december = Period(2026, 12) // the 1st is a Tuesday
        val days = byDay(listOf(row(1, 16, "a"), row(2, 14, "b", EntryKind.Income), row(3, 13, "c"), row(4, 6, "d"), row(5, 1, "e")))
        val weeks = parts(days, december, 1, WeekSummary(december, 3, leftMinor = -50))
        assertEquals(listOf(3, 2, 1), weeks.map { it.week })
        assertEquals(listOf(-50L, null, null), weeks.map { it.leftMinor })
        assertEquals(100L to 100L, weeks.first().let { it.spentMinor to it.earnedMinor })
        assertEquals(listOf(null), parts(days, december, 1, WeekSummary(Period(2026, 11), 3, 10)).map { it.leftMinor }.distinct()) // the week of another month
        val late = days + byDay(listOf(row(6, 28, "f")))
        assertEquals(listOf(Period(2026, 12, 25), Period(2027, 1, 25)), parts(late, Period(2026, startsOn = 25), 25).map { it.month })
    }

    @Test fun eachMonthOfAnAccountCountsMoneyMovedInAndOut() {
        val move = row(2, 2, "Move", EntryKind.Transfer, 500).let { it.copy(entry = it.entry.copy(accountId = 2, toAccountId = 1)) }
        val flows = monthFlows(1, listOf(row(1, 1, "Lunch"), move, row(3, 3, "Pay", EntryKind.Income, 900)), Period(2026, 12))
        assertEquals(6, flows.size)
        assertEquals(1400L to 100L, flows.last().let { it.inMinor to it.outMinor })
        assertEquals(0L to 0L, flows.first().let { it.inMinor to it.outMinor })
    }

    @Test fun theTimeFollowsTheDayUntilSomeonePicksOne() {
        val form = EntryForm(null, account = 1, to = null, kind = EntryKind.Expense, now = LocalTime(13, 30))
        val otherDay = LocalDate(2020, 1, 1)
        assertEquals("13:30", form.state.value[EntryField.Time])
        form.changeDay(otherDay)
        assertEquals("", form.state.value[EntryField.Time]) // nobody knows it
        form.changeDay(today())
        assertEquals("13:30", form.state.value[EntryField.Time])
        form.change(EntryField.Time, "09:05")
        form.changeDay(otherDay)
        assertEquals("09:05", form.state.value[EntryField.Time])
    }

    @Test fun tagsAreKeptOnceWhateverTheirCapitals() {
        val form = EntryForm(null, account = 1, to = null, kind = EntryKind.Expense)
        fun tags() = form.state.value[EntryField.Tags].split("\n").filter { it.isNotEmpty() }
        form.addTag("goa trip", known = listOf("Goa trip")); form.addTag("GOA TRIP", known = emptyList()); form.addTag("Gift", known = emptyList())
        assertEquals(listOf("Goa trip", "Gift"), tags())
        form.toggleTag("Gift")
        assertEquals(listOf("Goa trip"), tags())
    }

    @Test fun aNameThatIsTakenIsRefused() = runTest {
        suspend fun tag(name: String): String? {
            var saved: String? = null
            TagForm("Gift", others = listOf("Trip")).apply { change(TagField.Name, name) }.submit { saved = it; Answer.Success(Unit) }
            return saved
        }
        suspend fun budget(name: String, limit: String): Budget? {
            var saved: Budget? = null
            BudgetForm(null, name, names = listOf("Vacation")).apply { change(BudgetField.Limit, limit) }.submit { saved = it; Answer.Success(Unit) }
            return saved
        }
        assertEquals(listOf(null, null, "Present"), listOf(tag(""), tag(" trip "), tag(" Present ")))
        assertEquals(listOf(null, null), listOf(budget("vacation", "500"), budget("Wedding", "much")))
        assertEquals(500_00, budget(" Wedding ", "500")?.limitMinor)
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

    @Test fun withoutALimitHomeAsksForOneAndShowsNoAmountBeforeAnythingIsAdded() {
        val new = home(limit = null, spent = 0, day = 5)
        assertEquals(false to true, new.started to new.asksForLimit)
        val used = new.copy(recent = listOf(row(1, 1, "Tea")))
        assertEquals(true to true, used.started to used.asksForLimit)
        val oneAccount = new.copy(account = 1) // a limit covers all accounts
        assertEquals(true to false, oneAccount.started to oneAccount.asksForLimit)
        assertEquals(false, home(limit = 1000, spent = 0, day = 5).asksForLimit)
    }

    @Test fun theLandingScreenLeavesOutWhatDoesNotFit() {
        fun on(width: Int, height: Int, fontScale: Float = 1f) = landingParts(width.dp, height.dp, fontScale)
        val small = LandingParts(sideBySide = false, ring = 232.dp, rows = LandingRows.None)
        val tall = small.copy(rows = LandingRows.Full)
        assertEquals(listOf(small, small, tall, tall), listOf(on(360, 640), on(375, 667), on(393, 852), on(820, 1180)))
        assertEquals(small.copy(sideBySide = true), on(640, 360))
        assertEquals(tall.copy(sideBySide = true), on(1180, 800))
        assertEquals(small.copy(ring = 212.dp, rows = LandingRows.Titles), on(393, 740))
        val bare = small.copy(ring = null) // the title and the actions
        assertEquals(listOf(bare, bare), listOf(on(360, 480), on(360, 640, fontScale = 2f)))
    }

    @Test fun aMonthIsComparedWithTheSameDaysBefore() {
        fun on(month: Int, day: Int, amount: Long, note: String = "") = row(0, 1, note, amount = amount).let { it.copy(entry = it.entry.copy(day = LocalDate(2026, month, day))) }
        val december = Period(2026, 12)
        val rows = listOf(on(12, 1, 300, "Tea"), on(12, 2, 100, "tea "), on(12, 2, 50, "Bus"))
        val earlier = listOf(on(11, 2, 200), on(11, 20, 900))
        val running = analyse(december, EntryKind.Expense, rows, earlier, rows + earlier, LocalDate(2026, 12, 2))
        assertEquals(listOf(450L, 200L), listOf(running.minor, running.earlierMinor))
        assertEquals(1100, analyse(december, EntryKind.Expense, rows, earlier, rows, LocalDate(2027, 1, 5)).earlierMinor)
        assertEquals(listOf("Tea" to 2), running.notes.map { it.name to it.rows.size })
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
