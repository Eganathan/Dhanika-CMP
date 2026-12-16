package dev.eknath.dhanika

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.Design
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.WidgetStore
import dev.eknath.dhanika.data.open
import dev.eknath.dhanika.data.AccountType
import dev.eknath.state.Answer
import dev.eknath.state.ContentState
import dev.eknath.dhanika.ui.AccountFilter
import dev.eknath.dhanika.ui.EntryRoute
import dev.eknath.dhanika.ui.accounts.AccountField
import dev.eknath.dhanika.ui.accounts.AccountForm
import dev.eknath.dhanika.ui.categories.CategoryField
import dev.eknath.dhanika.ui.categories.CategoryForm
import dev.eknath.dhanika.ui.entry.EntryField
import dev.eknath.dhanika.ui.entry.EntryData
import dev.eknath.dhanika.ui.entry.EntryViewModel
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.flow.filterIsInstance
import dev.eknath.dhanika.util.Period
import dev.eknath.dhanika.widget.defaultWidgetLayout
import dev.eknath.widgetkit.WidgetLayout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DatabaseTest {
    private val file = File.createTempFile("dhanika", ".db").apply { delete() }
    private var open: AppDatabase? = null
    private val december = YearMonth(2026, 12)

    private fun ledger(): Ledger {
        open?.close()
        return Room.databaseBuilder<AppDatabase>(file.absolutePath).setDriver(BundledSQLiteDriver()).open().also { open = it }.let { Ledger(it.ledger()) }
    }

    @AfterTest fun clean() {
        open?.close()
        listOf("", "-wal", "-shm", ".lck").forEach { File(file.path + it).delete() }
    }

    private fun expense(amount: Long, day: Int, month: Int = 12, category: Long = 1) =
        Entry(kind = EntryKind.Expense, amountMinor = amount, categoryId = category, accountId = 1, day = LocalDate(2026, month, day))

    @Test fun aMonthAddsUpAndSurvivesARestart() = runBlocking {
        ledger().apply {
            save(expense(100_10, day = 1)); save(expense(50_20, day = 31)); save(expense(999_00, day = 30, month = 11))
            save(expense(500_00, day = 5).copy(kind = EntryKind.Income, categoryId = 6))
            change { it.copy(monthlyLimitMinor = 200_00) }
        }
        val again = ledger()
        val summary = again.summary(december).first()
        assertEquals(150_30, summary.spentMinor)
        assertEquals(500_00, summary.earnedMinor)
        assertEquals(49_70, summary.leftMinor)
        assertEquals(listOf(31, 5, 1), again.entries(Period(december)).first().map { it.entry.day.day })
        assertEquals(7, again.categories.first().size) // the first rows are added once
    }

    @Test fun aDatabaseTooOldToMigrateStartsAgainWithItsFirstRows() = runBlocking {
        BundledSQLiteDriver().open(file.absolutePath).apply {
            execSQL("CREATE TABLE categories (id INTEGER PRIMARY KEY)"); execSQL("PRAGMA user_version = 1"); close()
        }
        val ledger = ledger()
        assertEquals(7, ledger.categories.first().size)
        assertEquals("Cash", ledger.accounts.first().single().name)
    }

    @Test fun aDatabaseThatCannotBeUpgradedIsNeverDeleted() = runBlocking {
        ledger().save(expense(100_00, day = 1))
        open?.close()
        fun version(number: Int) = BundledSQLiteDriver().open(file.absolutePath).apply { execSQL("PRAGMA user_version = $number"); close() }
        version(99)
        assertTrue(runCatching { ledger().recent(1).first() }.isFailure)
        version(4)
        assertEquals(100_00, ledger().recent(1).first().single().entry.amountMinor)
    }

    @Test fun balancesFollowEntries() = runBlocking {
        val ledger = ledger()
        ledger.save(Account(1, "Cash", openingMinor = 1000_00))
        ledger.save(expense(300_00, day = 1))
        assertEquals(700_00, ledger.balances.first().single().balanceMinor)
        val row = ledger.recent(1).first().single().entry
        ledger.save(row.copy(amountMinor = 100_00))
        assertEquals(900_00, ledger.balances.first().single().balanceMinor)
        ledger.delete(row)
        assertEquals(1000_00, ledger.balances.first().single().balanceMinor)
    }

    @Test fun aTransferMovesMoneyAndIsNotSpending() = runBlocking {
        val ledger = ledger()
        ledger.save(Account(1, "Cash", openingMinor = 1000_00))
        ledger.save(Account(2, "Fund", AccountType.Investment))
        ledger.save(expense(400_00, day = 1).copy(kind = EntryKind.Transfer, categoryId = null, toAccountId = 2))
        ledger.correct(ledger.balances.first().last(), 450_00) // it grew
        assertEquals(listOf(600_00L, 450_00L), ledger.balances.first().map { it.balanceMinor })
        assertEquals(400_00, ledger.balances.first().last().paidInMinor)
        assertEquals(0, ledger.summary(december).first().spentMinor)
    }

    @Test fun oneAccountCountsOnlyItsOwn() = runBlocking {
        val ledger = ledger()
        ledger.save(Account(2, "Bank", AccountType.Bank))
        ledger.change { it.copy(monthlyLimitMinor = 900_00) }
        ledger.save(expense(100_00, day = 1)); ledger.save(expense(30_00, day = 2).copy(accountId = 2))
        ledger.save(expense(50_00, day = 3).copy(kind = EntryKind.Transfer, categoryId = null, toAccountId = 2))
        val bank = ledger.summary(december, account = 2).first()
        assertEquals(30_00L to null, bank.spentMinor to bank.limitMinor) // the limit is for all accounts
        assertEquals(130_00, ledger.summary(december).first().spentMinor)
        assertEquals(30_00, ledger.spending(december, account = 2).first().sumOf { it.spentMinor })
        assertEquals(listOf(50_00L, 30_00L), ledger.recent(9, account = 2).first().map { it.entry.amountMinor })
    }

    @Test fun aNewTransactionStartsInTheAccountAskedFor() = runBlocking {
        val ledger = ledger()
        ledger.save(Account(2, "Bank", AccountType.Bank)); ledger.save(Account(3, "Card", AccountType.Card))
        val filter = AccountFilter(ledger)
        suspend fun startsIn(route: EntryRoute) = EntryViewModel(route, ledger, filter, SavedStateHandle()).state
            .filterIsInstance<ContentState.Content<EntryData>>().first().data.form.state.value[EntryField.Account]
        assertEquals("1", startsIn(EntryRoute()))
        filter.choose(2)
        assertEquals("2", startsIn(EntryRoute()))
        assertEquals("3", startsIn(EntryRoute(account = 3)))
        assertEquals("1", startsIn(EntryRoute(to = 2))) // never from an account to itself
    }

    @Test fun anAccountAddedFromATransactionIsPickedInIt() = runBlocking {
        val ledger = ledger()
        val model = EntryViewModel(EntryRoute(), ledger, AccountFilter(ledger), SavedStateHandle())
        val form = model.state.filterIsInstance<ContentState.Content<EntryData>>().first().data.form
        model.addAccount(form, EntryField.Account, AccountForm().apply { change(AccountField.Name, "Wallet") })
        val picked = form.state.first { it[EntryField.Account] != "1" }[EntryField.Account].toLong()
        assertEquals("Wallet", ledger.accounts.first().single { it.id == picked }.name)
        model.state.filterIsInstance<ContentState.Content<EntryData>>().first { data -> data.data.accounts.any { it.account.id == picked } } // and it is offered
        model.addCategory(form, CategoryForm(null, EntryKind.Expense).apply { change(CategoryField.Name, "Pets") })
        val category = form.state.first { it[EntryField.Category].isNotEmpty() }[EntryField.Category].toLong()
        assertEquals("Pets", ledger.categories.first().single { it.id == category }.name)
    }

    @Test fun anArchivedCategoryStaysWhereItWasUsed() = runBlocking {
        val ledger = ledger()
        ledger.save(expense(10_00, day = 1))
        val food = ledger.categories.first().first { it.name == "Food" }
        ledger.save(food.copy(archived = true))
        assertTrue(ledger.spending(december).first().any { it.name == "Food" })
        assertTrue(ledger.spending(YearMonth(2027, 1)).first().none { it.name == "Food" })
    }

    @Test fun anUnknownCategoryIsRefused() = runBlocking<Unit> {
        assertIs<Answer.Failure>(ledger().save(expense(1, day = 1, category = 404)))
    }

    @Test fun startingAgainLeavesANewApp() = runBlocking {
        val ledger = ledger()
        ledger.save(expense(10_00, day = 1)); ledger.save(Category(name = "Pets", kind = EntryKind.Expense, color = 1))
        ledger.startAgain()
        assertEquals(0, ledger.entries(Period(december)).first().size)
        assertEquals(7, ledger.categories.first().size)
        assertEquals("Cash", ledger.accounts.first().single().name)
    }

    @Test fun eachPlacedWidgetKeepsItsOwnDesign() = runBlocking {
        ledger()
        val store = WidgetStore(open!!.widgets())
        assertEquals(defaultWidgetLayout, store.layoutOf(7).first())
        val worth = WidgetLayout(listOf(WidgetLayout.Placed("net_worth")))
        val food = WidgetLayout(listOf(WidgetLayout.Placed("category", mapOf("id" to "1"))))
        store.save(Design(0, worth)); store.save(Design(0, food))
        store.place(widgetId = 7, designId = 2)
        assertEquals(food, store.layoutOf(7).first())
        assertEquals(worth, store.layoutOf(8).first()) // added by hand: the first design
        store.delete(2)
        assertEquals(worth, store.layoutOf(7).first())
    }
}
