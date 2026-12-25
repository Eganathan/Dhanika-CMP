package dev.eknath.dhanika

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.datetime.LocalTime
import kotlinx.coroutines.flow.flowOf
import dev.eknath.dhanika.ui.repeats.dailyReminders
import dev.eknath.dhanika.data.worth
import dev.eknath.dhanika.data.WeekSummary
import dev.eknath.dhanika.data.Budget
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.data.demo
import dev.eknath.dhanika.util.regionMarks
import dev.eknath.components.NumberMarks
import java.util.Locale
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.ui.BalanceField
import dev.eknath.dhanika.ui.BalanceForm
import dev.eknath.dhanika.ui.LimitField
import dev.eknath.dhanika.ui.LimitForm
import dev.eknath.dhanika.ui.budget.BudgetField
import dev.eknath.dhanika.ui.budget.BudgetForm
import dev.eknath.dhanika.ui.repeats.RepeatField
import dev.eknath.dhanika.ui.repeats.RepeatForm
import dev.eknath.dhanika.util.parseMoney
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.Json
import dev.eknath.dhanika.data.CategoryIcon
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
import dev.eknath.dhanika.ui.repeats.remindersOf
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
import dev.eknath.dhanika.data.Backup
import dev.eknath.dhanika.data.Every
import dev.eknath.dhanika.data.Repeat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DatabaseTest {
    private val file = File.createTempFile("dhanika", ".db").apply { delete() }
    private var open: AppDatabase? = null
    private val december = Period(2026, 12)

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
        assertEquals(listOf(31, 5, 1), again.entries(december).first().map { it.entry.day.day })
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
        version(12)
        assertEquals(100_00, ledger().recent(1).first().single().entry.amountMinor)
    }

    /** The database as an earlier release left it. */
    private fun old(version: Int, vararg rows: String) {
        val schema = Json.parseToJsonElement(File("schemas/dev.eknath.dhanika.data.AppDatabase/$version.json").readText()).jsonObject.getValue("database").jsonObject
        BundledSQLiteDriver().open(file.absolutePath).apply {
            schema.getValue("entities").jsonArray.forEach { table ->
                val name = table.jsonObject.getValue("tableName").jsonPrimitive.content
                val indices = table.jsonObject["indices"]?.jsonArray.orEmpty()
                (listOf(table) + indices).forEach { execSQL(it.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name)) }
            }
            schema.getValue("setupQueries").jsonArray.forEach { execSQL(it.jsonPrimitive.content) }
            rows.forEach { execSQL(it) }
            execSQL("PRAGMA user_version = $version"); close()
        }
    }

    /** Every version people may have, so none of the steps is missing. */
    @Test fun anUpgradeFromAnyVersionKeepsTheMoney() = runBlocking {
        for (version in 2..12) {
            clean()
            old(
                version,
                "INSERT INTO categories (id, name, kind, color, archived) VALUES (1, 'Food', 'Expense', 1, 0)",
            )
            val ledger = ledger()
            assertEquals("Food", ledger.categories.first().first().name, "from $version")
            assertIs<Answer.Success<*>>(ledger.save(Account(1, "Cash")), "from $version")
            assertIs<Answer.Success<*>>(ledger.save(expense(100, day = 1).copy(tags = listOf("Trip"), time = LocalTime(9, 5))), "from $version")
            assertEquals(1, ledger.preferences.first().monthStart)
            assertEquals(null, ledger.thisWeek(flowOf(LocalDate(2026, 12, 16))).first())
        }
    }

    @Test fun anUpgradeKeepsCategoriesAndGivesTheFirstOnesTheirIcon() = runBlocking {
        old(5, "INSERT INTO categories (id, name, kind, color, archived) VALUES (1, 'Food', 'Expense', 1, 0), (2, 'Holidays', 'Expense', 2, 0), (8, 'Pets', 'Expense', 3, 0)")
        val categories = ledger().categories.first().associate { it.name to it.icon }
        assertEquals(CategoryIcon.Food, categories["Food"])
        assertTrue("Holidays" in categories && categories["Holidays"] == null) // renamed, so the first icon would be wrong
        assertTrue("Pets" in categories && categories["Pets"] == null)
    }

    @Test fun whatIsRecordedOftenIsOfferedAgain() = runBlocking {
        val ledger = ledger()
        listOf(1, 5, 9).forEach { ledger.save(expense(200_00, day = it).copy(note = "Petrol")) }
        listOf(2, 3).forEach { ledger.save(expense(80_00, day = it)) }
        val often = ledger.often(LocalDate(2026, 12, 1)).single()
        assertEquals("Petrol" to 9, often.entry.note to often.entry.day.day)
        assertTrue(ledger.often(LocalDate(2026, 12, 4)).isEmpty())
        val copy = EntryViewModel(EntryRoute(copy = often.entry.id), ledger, AccountFilter(ledger), SavedStateHandle()).state
            .filterIsInstance<ContentState.Content<EntryData>>().first().data
        assertEquals("200", copy.form.state.value[EntryField.Amount])
        assertEquals(null, copy.entry) // a new one, not an edit
    }

    @Test fun theDemoOnlyFillsAnEmptyAppAndIsAWholeBackup() = runBlocking {
        val day = LocalDate(2026, 12, 16)
        val demo = demo(Currency.INR, day)
        assertIs<Backup.Reading.Good>(Backup.read(demo.toJson()))
        assertTrue(demo.entries.all { it.day <= day } && demo.repeats.all { it.nextDay > day })
        val ledger = ledger()
        assertIs<Answer.Success<*>>(ledger.showDemo(Currency.USD))
        assertTrue(ledger.preferences.first().demo)
        ledger.startAgain()
        assertEquals(false, ledger.preferences.first().demo)
        ledger.save(expense(100_00, day = 1))
        assertIs<Answer.Failure>(ledger.showDemo(Currency.INR))
        assertEquals(100_00, ledger.recent(9).first().single().entry.amountMinor)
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
        assertTrue(ledger.spending(Period(2027, 1)).first().none { it.name == "Food" })
    }

    @Test fun anUnknownCategoryIsRefused() = runBlocking<Unit> {
        assertIs<Answer.Failure>(ledger().save(expense(1, day = 1, category = 404)))
    }

    @Test fun startingAgainLeavesANewApp() = runBlocking {
        val ledger = ledger()
        ledger.save(expense(10_00, day = 1)); ledger.save(Category(name = "Pets", kind = EntryKind.Expense, color = 1))
        ledger.startAgain()
        assertEquals(0, ledger.entries(december).first().size)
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

    private suspend fun Ledger.filled() = apply {
        save(Account(2, "Bank, main", AccountType.Bank, openingMinor = -5_00))
        save(expense(100_50, day = 1).copy(note = "Tea, \"good\"\nand cake")); save(expense(20_00, day = 2)); save(expense(20_00, day = 2))
        save(expense(400_00, day = 3).copy(kind = EntryKind.Transfer, categoryId = null, toAccountId = 2))
        save(Repeat(expense(900_00, day = 31).copy(note = "Rent"), Every.Month, addsItself = false))
        change { it.copy(monthlyLimitMinor = 700_00, welcomed = true) }
    }

    @Test fun aBackupBringsEverythingBack() = runBlocking {
        val ledger = ledger().filled()
        val text = ledger.backup()
        ledger.startAgain()
        assertEquals(0, ledger.recent(9).first().size)
        assertIs<Answer.Success<*>>(ledger.restore(assertIs<Backup.Reading.Good>(Backup.read(text)).backup))
        assertEquals(text, ledger.backup())
        assertEquals(700_00, ledger.preferences.first().monthlyLimitMinor)
        assertEquals("Rent", ledger.repeats.first().single().repeat.note)
    }

    @Test fun aWrongFileChangesNothing() = runBlocking {
        val ledger = ledger().filled()
        val text = ledger.backup()
        val broken = listOf("", "hello", "{}", "[]", text.dropLast(40), text.replace("\"accountId\": 1", "\"accountId\": 77"), text.replace("2026-12-01", "2026-13-01"), text.replace("10050", "-10050"))
        broken.forEach { assertEquals(Backup.Reading.NotABackup, Backup.read(it)) }
        assertEquals(Backup.Reading.TooNew, Backup.read(text.replace("\"format\": 1", "\"format\": 2")))
        val good = assertIs<Backup.Reading.Good>(Backup.read(text)).backup
        assertIs<Answer.Failure>(ledger.restore(good.copy(accounts = emptyList()))) // refused halfway
        assertEquals(text, ledger.backup())
    }

    @Test fun aTableIsReadBackWithoutDoubles() = runBlocking {
        val ledger = ledger().filled()
        val table = ledger.table()
        val before = ledger.recent(99).first().map { it.copy(entry = it.entry.copy(id = 0)) }
        ledger.look(table).let { assertEquals(listOf(0, 4, 0), listOf(it.count, it.known, it.unread.size)) } // all of it is here
        ledger.delete(ledger.recent(99).first().first { it.entry.amountMinor == 20_00L }.entry)
        ledger.look(table).let { assertEquals(listOf(1, 3), listOf(it.count, it.known)) }
        ledger.startAgain()
        assertIs<Answer.Success<*>>(ledger.add(ledger.look(table)))
        val after = ledger.recent(99).first().map { it.copy(entry = it.entry.copy(id = 0)) }
        assertEquals(before.map { listOf(it.entry.day, it.entry.amountMinor, it.entry.note, it.accountName, it.toAccountName, it.categoryName) }.toSet(), after.map { listOf(it.entry.day, it.entry.amountMinor, it.entry.note, it.accountName, it.toAccountName, it.categoryName) }.toSet())
        assertEquals(4, after.size)
    }

    @Test fun aTableFromElsewhereSaysWhichLinesItCannotRead() = runBlocking {
        val ledger = ledger()
        val import = ledger.look("\uFEFFamount,DATE,category\n12.5,2026-12-01,Pets\nmuch,2026-12-02,Pets\n\n3,01/12/2026,\n7,2026-12-03,\n")
        assertEquals(listOf(3, 5), import.unread)
        assertEquals(listOf("Pets"), import.newCategories.map { it.name })
        ledger.add(import)
        assertEquals(listOf("Other" to 7_00L, "Pets" to 12_50L), ledger.recent(9).first().map { it.categoryName to it.entry.amountMinor })
        assertEquals(false, ledger.look("a,b\n1,2").hasColumns)
    }

    @Test fun aTableThatCouldBeReadTwoWaysIsAddedOnlyAsChosen() = runBlocking {
        val ledger = ledger()
        val import = ledger.look("Date;Amount\n2026-12-01;1,250\n")
        ledger.add(import)
        assertEquals(0, ledger.recent(9).first().size) // nothing was chosen
        ledger.add(import.ways.first { it.amountMinor == 1_25L }.import)
        assertEquals(1_25, ledger.recent(9).first().single().entry.amountMinor)
    }

    @Test fun theMarksComeFromTheRegion() {
        fun marks(tag: String) = inRegion(tag) { regionMarks() }
        assertEquals(NumberMarks('.', ','), marks("en-US"))
        assertEquals(NumberMarks('.', ','), marks("en-IN"))
        assertEquals(NumberMarks(',', '.'), marks("de-DE"))
        assertEquals(NumberMarks(',', '\u00A0'), marks("fr-FR"))
        assertEquals(NumberMarks('.', '’'), marks("de-CH"))
    }

    @Test fun aTableKeepsItsAmountsWhereTheRegionWritesACommaToo() = runBlocking {
        val ledger = ledger().filled()
        inRegion("de-DE") {
            runBlocking {
                val table = ledger.table()
                assertTrue(",100.50," in table) // files keep "." and no grouping
                ledger.look(table).let { assertEquals(listOf(0, 4, 0), listOf(it.count, it.known, it.unread.size)) }
                val import = ledger.look("Date,Amount,Note\n2026-12-02,\"12,50\",a\n2026-12-02,\"1.250,50\",b\n2026-12-02,1.250,c\n2026-12-02,\"1,250\",d\n")
                assertEquals(listOf(5), import.unread) // three decimals here, so not guessed at
                ledger.add(import)
                val added = ledger.recent(9).first().filter { it.entry.note.length == 1 }.associate { it.entry.note to it.entry.amountMinor }
                assertEquals(mapOf("a" to 12_50L, "b" to 1_250_50L, "c" to 1_250_00L), added)
            }
        }
    }

    /** The amount field shows the region's marks itself, so a form holds the plain number and reads it back the same. */
    @Test fun aFieldIsFilledWithThePlainNumberAndSavesItAgain() = inRegion("de-DE") {
        val filled = listOf(
            LimitForm(250_50).state.value[LimitField.Amount],
            CategoryForm(Category(name = "Food", kind = EntryKind.Expense, color = 0, limitMinor = 250_50)).state.value[CategoryField.Limit],
            BudgetForm(Budget(name = "Trip", limitMinor = 250_50), "Trip", emptyList()).state.value[BudgetField.Limit],
            RepeatForm(Repeat(expense(250_50, day = 1), Every.Month, addsItself = true)).state.value[RepeatField.Amount],
            BalanceForm(AccountBalance(Account(name = "Bank", adjustMinor = 250_50), paidInMinor = 0)).state.value[BalanceField.Amount],
            AccountForm(Account(name = "Bank", openingMinor = 250_50)).state.value[AccountField.Amount],
            AccountForm(Account(name = "Rd", type = AccountType.RecurringDeposit, monthlyMinor = 250_50)).state.value[AccountField.Monthly],
            AccountForm(Account(name = "Loan", type = AccountType.Loan, rateBasis = 250_50)).state.value[AccountField.Rate],
        )
        assertEquals(List(8) { "250.50" }, filled)
        assertEquals(List(8) { 250_50L }, filled.map { parseMoney(it) })
    }

    private fun <T> inRegion(tag: String, run: () -> T): T {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag(tag))
        try { return run() } finally { Locale.setDefault(before) }
    }

    @Test fun rentOnThe31stFollowsTheLengthOfTheMonth() {
        var rent = Repeat(expense(1, day = 31), Every.Month, addsItself = true)
        val days = List(3) { rent.nextDay.also { rent = rent.movedOn() } }
        assertEquals(listOf("2027-01-31", "2027-02-28", "2027-03-31"), days.map { it.toString() })
        assertEquals("2027-01-07", Repeat(expense(1, day = 31), Every.Week, addsItself = true).nextDay.toString())
    }

    @Test fun whatWasMissedIsAddedOnce() = runBlocking {
        val ledger = ledger()
        val first = expense(50_00, day = 1, month = 9)
        ledger.save(first, Repeat(first, Every.Month, addsItself = true))
        ledger.save(expense(70_00, day = 1, month = 9), Repeat(first.copy(note = "Ask"), Every.Month, addsItself = false))
        repeat(2) { ledger.addDue(LocalDate(2026, 12, 16)) }
        assertEquals(listOf("2026-12-01", "2026-11-01", "2026-10-01"), ledger.recent(3).first().map { it.entry.day.toString() })
        assertEquals(5, ledger.recent(99).first().size)
        val asks = ledger.repeats.first().single { it.repeat.note == "Ask" }.repeat
        repeat(2) { ledger.settle(asks, adds = true) } // a double press
        assertEquals(6, ledger.recent(99).first().size)
        ledger.settle(ledger.repeats.first().single { it.repeat.note == "Ask" }.repeat, adds = false)
        assertEquals(6, ledger.recent(99).first().size)
        assertEquals("2026-12-01", ledger.repeats.first().single { it.repeat.note == "Ask" }.repeat.nextDay.toString())
    }

    @Test fun remindersNameWhatIsComingButNotTheAmount() = runBlocking {
        val ledger = ledger()
        ledger.save(Account(2, "Deposit", AccountType.FixedDeposit, endDay = LocalDate(2027, 1, 5)))
        ledger.save(Repeat(expense(900_00, day = 31).copy(note = "Rent"), Every.Month, addsItself = false))
        ledger.save(Repeat(expense(900_00, day = 1).copy(note = "Salary", kind = EntryKind.Income, categoryId = 6), Every.Month, addsItself = true))
        val found = remindersOf(ledger.repeats.first(), ledger.accounts.first(), LocalDate(2026, 12, 16))
        assertEquals(listOf("Rent is due tomorrow" to "2027-01-30", "Deposit ends today" to "2027-01-05"), found.map { it.title to it.day.toString() })
        assertTrue(found.none { "900" in it.title + it.text })
        assertEquals(1, remindersOf(ledger.repeats.first(), ledger.accounts.first(), LocalDate(2027, 1, 6)).size) // the deposit is over
    }

    @Test fun aMonthThatStartsOnAPaydayAddsUp() = runBlocking {
        val ledger = ledger()
        ledger.change { it.copy(monthStart = 25) }
        ledger.save(expense(10_00, day = 24, month = 11)); ledger.save(expense(20_00, day = 25, month = 11)); ledger.save(expense(40_00, day = 24)); ledger.save(expense(80_00, day = 25))
        val month = ledger.currentMonth(flowOf(LocalDate(2026, 12, 16))).first()
        assertEquals(Period(2026, 12, 25), month)
        assertEquals(60_00, ledger.summary(month).first().spentMinor)
        assertEquals(2, ledger.entries(month).first().size)
    }

    @Test fun aWeekHasItsPartOfTheMonthlyLimit() = runBlocking {
        val ledger = ledger()
        val now = flowOf(LocalDate(2026, 12, 16))
        assertEquals(null, ledger.thisWeek(now).first())
        ledger.change { it.copy(monthlyLimitMinor = 3100_00) } // 100 a day
        listOf(13 to 999_00L, 14 to 100_00L, 20 to 50_00L, 21 to 999_00L).forEach { (day, amount) -> ledger.save(expense(amount, day)) }
        assertEquals(WeekSummary(december, 3, 550_00), ledger.thisWeek(now).first())
        ledger.save(expense(600_00, day = 15))
        assertEquals(-50_00, ledger.thisWeek(now).first()?.leftMinor)
        assertEquals(600_00, ledger.thisWeek(flowOf(LocalDate(2026, 12, 1))).first()?.leftMinor) // the first week has six days
    }

    @Test fun theNewestOfADayComesFirst() = runBlocking {
        val ledger = ledger()
        listOf(LocalTime(9, 0) to 1L, null to 2L, LocalTime(18, 30) to 3L, LocalTime(9, 0) to 4L).forEach { (time, amount) -> ledger.save(expense(amount, day = 1).copy(time = time)) }
        assertEquals(listOf(3L, 4L, 1L, 2L), ledger.recent(9).first().map { it.entry.amountMinor })
    }

    @Test fun categoriesKeepTheOrderSomeoneGaveThem() = runBlocking {
        val ledger = ledger()
        val turned = ledger.categories.first().reversed()
        ledger.arrange(turned)
        ledger.save(Category(name = "Pets", kind = EntryKind.Expense, color = 1))
        assertEquals(turned.map { it.name } + "Pets", ledger().categories.first().map { it.name })
    }

    @Test fun moneyOfOthersStaysOutOfTheNetWorth() = runBlocking {
        val ledger = ledger()
        ledger.save(Account(1, "Cash", openingMinor = 100_00)); ledger.save(Account(2, "Family", openingMinor = 900_00, inNetWorth = false)); ledger.save(Account(3, "Their loan", AccountType.Loan, openingMinor = -500_00, inNetWorth = false))
        val worth = worth(ledger.balances.first(), null)
        assertEquals(100_00L to 0L, worth.ownedMinor to worth.owedMinor)
        ledger.save(expense(30_00, day = 1).copy(accountId = 2))
        assertEquals(30_00, ledger.summary(december).first().spentMinor) // spending from it still counts
    }

    @Test fun aTagIsRenamedJoinedAndTakenOff() = runBlocking {
        val ledger = ledger()
        listOf(listOf("Trip", "Gift"), listOf("Trip"), listOf("Trips"), emptyList()).forEachIndexed { index, tags -> ledger.save(expense(100, day = index + 1).copy(tags = tags)) }
        assertEquals(mapOf("Trips" to 1, "Trip" to 2, "Gift" to 1), ledger.tagCounts.first())
        ledger.renameTag("Trip", "Gift") // onto one that the first has already
        assertEquals(mapOf("Trips" to 1, "Gift" to 2), ledger.tagCounts.first())
        assertEquals(2, ledger.tagged("Gift").first().size)
        ledger.deleteTag("Gift")
        assertEquals(listOf("Trips"), ledger.tags.first())
        assertEquals(4, ledger.recent(9).first().size)
    }

    @Test fun aCategoryInUseIsOnlyDeletedByMovingWhatUsesIt() = runBlocking<Unit> {
        val ledger = ledger()
        ledger.save(expense(100, day = 1)); ledger.save(Repeat(expense(900, day = 5), Every.Month, addsItself = false))
        assertEquals(mapOf(1L to 2), ledger.categoryUses.first())
        assertIs<Answer.Failure>(ledger.deleteCategory(1, null))
        assertIs<Answer.Success<*>>(ledger.deleteCategory(1, 4))
        val again = ledger()
        assertTrue(again.categories.first().none { it.name == "Food" }) // and the first rows don't come back
        assertEquals(4L to 4L, again.recent(1).first().single().entry.categoryId to again.repeats.first().single().repeat.categoryId)
        assertIs<Answer.Success<*>>(again.deleteCategory(5, null)) // not used
    }

    @Test fun switchingBudgetsKeepsTheLimitsOfEach() = runBlocking {
        val ledger = ledger()
        suspend fun named(name: String) = ledger.budgets.first().single { it.name == name }
        suspend fun inUse() = ledger.preferences.first().monthlyLimitMinor to ledger.categories.first().first { it.id == 1L }.limitMinor
        assertEquals("" to true, ledger.budgets.first().single().let { it.name to it.inUse })
        ledger.setLimit(named(""), null, 500_00); ledger.setLimit(named(""), 1, 100_00)
        ledger.save(Budget(name = "Vacation", limitMinor = 900_00))
        ledger.setLimit(named("Vacation"), 1, 400_00); ledger.setLimit(named("Vacation"), 2, 50_00); ledger.setLimit(named("Vacation"), 2, null)
        assertEquals(500_00L to 100_00L, inUse()) // not the one in use yet
        ledger.use(named("Vacation"))
        assertEquals(900_00L to 400_00L, inUse())
        assertEquals(listOf("Vacation"), ledger.budgets.first().filter { it.inUse }.map { it.name })
        ledger.setLimit(named("Vacation"), null, 800_00)
        val text = ledger.backup()
        ledger.use(named(""))
        assertEquals(500_00L to 100_00L, inUse())
        assertEquals(800_00L to mapOf(1L to 400_00L), named("Vacation").let { it.limitMinor to it.limits })
        ledger.delete(named("Vacation"))
        assertEquals(1, ledger.budgets.first().size)
        ledger.restore(assertIs<Backup.Reading.Good>(Backup.read(text)).backup)
        assertEquals(800_00L to 400_00L, inUse())
        assertEquals(2, ledger.budgets.first().size)
    }

    @Test fun aBackupDoesNotChangeTheLockOfThisDevice() = runBlocking {
        val ledger = ledger().filled()
        val open = assertIs<Backup.Reading.Good>(Backup.read(ledger.backup())).backup
        ledger.change { it.copy(locked = true) }
        ledger.restore(open)
        assertEquals(true, ledger.preferences.first().locked)
        val locked = assertIs<Backup.Reading.Good>(Backup.read(ledger.backup())).backup
        ledger.change { it.copy(locked = false) }
        ledger.restore(locked)
        assertEquals(false, ledger.preferences.first().locked)
    }

    /** One from before times, tags, budgets, paydays and the order of categories. */
    @Test fun anOldBackupCanStillBeRestored() = runBlocking {
        val ledger = ledger().filled()
        val since = setOf("budgets", "time", "tags", "monthStart", "hours24", "locked", "remindsDaily", "demo", "inNetWorth", "place")
        fun without(json: JsonElement): JsonElement = when (json) {
            is JsonObject -> JsonObject(json.filterKeys { it !in since }.mapValues { without(it.value) })
            is JsonArray -> JsonArray(json.map(::without))
            else -> json
        }
        val old = without(Json.parseToJsonElement(ledger.backup())).toString()
        since.forEach { assertTrue("\"$it\"" !in old) }
        ledger.startAgain()
        assertIs<Answer.Success<*>>(ledger.restore(assertIs<Backup.Reading.Good>(Backup.read(old)).backup))
        assertEquals(4, ledger.recent(99).first().size)
        assertEquals(700_00L to 1, ledger.preferences.first().let { it.monthlyLimitMinor to it.monthStart })
        assertTrue(ledger.accounts.first().all { it.inNetWorth })
    }

    @Test fun aTableKeepsTimesAndTags() = runBlocking {
        val ledger = ledger()
        ledger.save(expense(5_00, day = 1).copy(time = LocalTime(9, 5), tags = listOf("Goa, 2026", "Gift")))
        val table = ledger.table()
        ledger.startAgain()
        ledger.add(ledger.look(table))
        assertEquals(LocalTime(9, 5) to listOf("Goa, 2026", "Gift"), ledger.recent(1).first().single().entry.let { it.time to it.tags })
        assertEquals(1, ledger.look("Date,Amount\n2026-12-01,5\n").let { it.count + it.known }) // and works without them
    }

    @Test fun theDailyReminderWaitsForADayWithoutTransactions() = runBlocking {
        val now = LocalDate(2026, 12, 16)
        assertEquals("2026-12-16", dailyReminders(now, isRecorded = false).first().day.toString())
        assertEquals("2026-12-17", dailyReminders(now, isRecorded = true).first().day.toString())
        assertEquals(14, dailyReminders(now, isRecorded = true).map { it.id }.distinct().size)
    }

    private suspend fun marks() = open!!.sync().marks().associateBy { it.tab to it.row }

    @Test fun everyRowHasANameOfItsOwnThatLastsAndATimeThatOnlyARealChangeMoves() = runBlocking<Unit> {
        var ledger = ledger()
        ledger.save(expense(100_00, day = 1)); ledger.save(expense(100_00, day = 1))
        val first = marks()
        assertEquals(7 + 1 + 2, first.size)
        assertEquals(first.size, first.values.map { it.uid }.toSet().size)
        assertTrue(first.getValue("entry" to 1L).changedAt > 1_700_000_000_000)

        ledger.save(ledger.entry(1)!!) // the same again
        assertEquals(first, marks())
        ledger.save(expense(200_00, day = 1).copy(id = 1)) // a form makes a new Entry with the old number
        val second = marks()
        assertEquals(first.getValue("entry" to 1L).uid, second.getValue("entry" to 1L).uid)
        assertTrue(second.getValue("entry" to 1L).changedAt > first.getValue("entry" to 1L).changedAt)
        assertEquals(first - ("entry" to 1L), second - ("entry" to 1L))

        ledger = ledger() // a restart
        assertEquals(second, marks())
        ledger.delete(ledger.entry(2)!!)
        assertEquals(second - ("entry" to 2L), marks())
        assertEquals(listOf(second.getValue("entry" to 2L).uid), open!!.sync().waiting().filter { it.deleted }.map { it.uid })
    }

    @Test fun whatWasThereBeforeNamesGetsThem() = runBlocking {
        old(12, "INSERT INTO categories (id, name, kind, color, archived, place) VALUES (1, 'Food', 'Expense', 1, 0, 0)", "INSERT INTO accounts (id, name, type, purpose, openingMinor, adjustMinor, inSafetyNet, archived, inNetWorth) VALUES (1, 'Cash', 'Cash', '', 0, 0, 0, 0, 1)",
            "INSERT INTO entries (kind, amountMinor, categoryId, accountId, day, note, tags) VALUES ('Expense', 5, 1, 1, 20000, '', '')")
        ledger().categories.first()
        assertEquals(setOf("category" to 1L, "account" to 1L, "entry" to 1L), marks().keys)
        assertTrue(marks().values.all { it.changedAt == 0L && it.waiting })
    }

    @Test fun aBackupKeepsTheNamesAndAnOldOneWithoutThemStillWorks() = runBlocking {
        val ledger = ledger().filled()
        val before = marks().mapValues { it.value.uid }
        val text = ledger.backup()
        ledger.save(expense(1, day = 3))
        assertIs<Answer.Success<*>>(ledger.restore(assertIs<Backup.Reading.Good>(Backup.read(text)).backup))
        assertEquals(before, marks().mapValues { it.value.uid })
        val older = Json.parseToJsonElement(text).jsonObject - "names"
        assertIs<Answer.Success<*>>(ledger.restore(assertIs<Backup.Reading.Good>(Backup.read(JsonObject(older).toString())).backup))
        assertEquals(before.keys, marks().keys)
    }

    @Test fun everyColumnThatSyncsCountsAsAChange() {
        val version = File("schemas/dev.eknath.dhanika.data.AppDatabase").listFiles()!!.maxOf { it.nameWithoutExtension.toInt() }
        val tables = Json.parseToJsonElement(File("schemas/dev.eknath.dhanika.data.AppDatabase/$version.json").readText()).jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray
            .associate { table -> table.jsonObject.getValue("tableName").jsonPrimitive.content to table.jsonObject.getValue("fields").jsonArray.map { it.jsonObject.getValue("columnName").jsonPrimitive.content } }
        dev.eknath.dhanika.data.markedTables.values.forEach { (table, columns) -> assertEquals(tables.getValue(table).toSet() - "id", columns.toSet(), table) }
    }
}
