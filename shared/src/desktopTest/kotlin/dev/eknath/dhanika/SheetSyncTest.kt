package dev.eknath.dhanika

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.Budget
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Every
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.Repeat
import dev.eknath.dhanika.data.open
import dev.eknath.dhanika.data.sheet.SheetCode
import dev.eknath.dhanika.data.sheet.SheetProblem
import dev.eknath.dhanika.data.sheet.SheetSync
import dev.eknath.dhanika.data.sheet.FRESH
import dev.eknath.dhanika.util.Period
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The app's own sync against the real script of the sheet, which runs in Node with a stand-in for Google. */
class SheetSyncTest {
    private val script = ProcessBuilder("node", "../sheet/tests/serve.mjs").redirectError(ProcessBuilder.Redirect.INHERIT).start()
    private val toScript = script.outputStream.bufferedWriter()
    private val fromScript = script.inputStream.bufferedReader()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val phones = mutableListOf<Phone>()
    private val december = Period(2026, 12)

    private fun say(line: String): String { toScript.write(line + "\n"); toScript.flush(); return requireNotNull(fromScript.readLine()) { "The script stopped" } }
    private fun order(name: String, vararg values: Pair<String, JsonElement>) = Json.parseToJsonElement(say(JsonObject(mapOf("order" to JsonPrimitive(name)) + values).toString()))
    private fun text(value: String) = JsonPrimitive(value)
    private fun rows(tab: String) = order("rows", "tab" to text(tab)).jsonArray.map { it.jsonObject }
    private fun JsonObject.cell(title: String) = getValue(title).jsonPrimitive.content

    private inner class Phone(name: String) {
        val file: File = File.createTempFile("dhanika", ".db").apply { delete() }
        val db = Room.databaseBuilder<AppDatabase>(file.absolutePath).setDriver(BundledSQLiteDriver()).open()
        val ledger = Ledger(db.ledger())
        var offline = false
        var losesAnswers = false
        var questions = 0
        /** Moves this phone's clock, as if time passed while the app was away. */
        var later = 0L
        fun awhile() { later += FRESH.inWholeMilliseconds + 1 }
        val sync = SheetSync(db.sync(), scope, name, now = { System.currentTimeMillis() + later }) { _, body ->
            if (offline) throw IOException("offline")
            questions++
            say(body).also { if (losesAnswers) throw IOException("lost") }
        }.also { phones += this }
        val code = SheetCode("https://script.google.com/macros/s/x/exec", order("key").jsonPrimitive.content)

        suspend fun connect() { sync.connect(code); sync.sync(); inStep() }
        suspend fun status() = sync.status.first()
        // The status joins three sources that settle one after another, so it waits for all of it; after 5 seconds it judges what it has.
        suspend fun inStep() = (withTimeoutOrNull(5_000) { sync.status.first { !it.running && it.problem == null && it.inStep } } ?: status()).let { assertNull(it.problem); assertTrue(it.inStep, "$it") }
        suspend fun add(amount: Long, note: String, category: Long = 1, account: Long = 1) =
            ledger.save(Entry(kind = EntryKind.Expense, amountMinor = amount, categoryId = category, accountId = account, day = LocalDate(2026, 12, 5), note = note, time = LocalTime(13, 30), tags = listOf("trip")))
        suspend fun list() = ledger.entries(december).first().map { listOf(it.entry.day, it.entry.time, it.entry.amountMinor, it.categoryName, it.accountName, it.toAccountName, it.entry.note, it.entry.tags) }.sortedBy { "$it" }
        suspend fun named(note: String) = ledger.entries(december).first().single { it.entry.note == note }.entry
    }

    @AfterTest fun clean() {
        scope.cancel()
        script.destroy()
        phones.forEach { phone -> phone.db.close(); listOf("", "-wal", "-shm", ".lck").forEach { File(phone.file.path + it).delete() } }
    }

    @Test fun twoDevicesAndTheSheetEndUpTheSame() = runBlocking {
        val a = Phone("A"); val b = Phone("B")
        a.add(100_50, "tea"); a.connect()
        assertEquals("100.5", rows("Transactions").single().cell("Amount"))
        b.add(20_00, "bus", category = 2); b.connect()
        assertEquals(7, b.ledger.categories.first().size, "the first categories of both are the same ones")
        a.sync.sync(); a.inStep()
        assertEquals(a.list(), b.list()); assertEquals(2, a.list().size)

        a.ledger.save(a.named("bus").copy(amountMinor = 25_00)); a.ledger.delete(a.named("tea"))
        assertEquals(2, a.status().waiting)
        a.sync.sync(); b.sync.sync(); b.inStep()
        assertEquals(a.list(), b.list()); assertEquals(25_00, b.named("bus").amountMinor)
    }

    @Test fun yearsWithoutASheetAreSentWhenSomebodyConnects() = runBlocking {
        val a = Phone("A"); val b = Phone("B")
        repeat(1300) { a.add(it + 1L, "n$it", category = it % 5 + 1L) }
        a.ledger.save(Account(name = "Bank", type = AccountType.Bank, openingMinor = 5_00)); a.ledger.save(Category(name = "Pets", kind = EntryKind.Expense, color = 0xFF112233))
        a.ledger.save(Entry(kind = EntryKind.Transfer, amountMinor = 9_00, categoryId = null, accountId = 1, toAccountId = 2, day = LocalDate(2026, 12, 6)))
        a.connect()
        assertEquals(1301, b.sync.peek(b.code))
        b.connect()
        assertEquals(a.list(), b.list())
        assertEquals(a.ledger.balances.first().map { it.account.name to it.balanceMinor }, b.ledger.balances.first().map { it.account.name to it.balanceMinor })
        assertEquals(0xFF112233, b.ledger.categories.first().single { it.name == "Pets" }.color)
    }

    @Test fun nothingIsLostWithoutAConnectionOrWhenTheAnswerIs() = runBlocking {
        val a = Phone("A"); a.connect()
        a.offline = true; a.add(1_00, "in the train"); a.sync.sync()
        assertEquals(SheetProblem.Offline, a.status().problem); assertEquals(1, a.status().waiting)
        a.offline = false; a.losesAnswers = true; a.sync.sync() // it arrived, but the phone doesn't know
        assertEquals(1, a.status().waiting)
        a.losesAnswers = false; a.sync.sync(); a.inStep()
        assertEquals(1, rows("Transactions").size)
    }

    @Test fun openingTheAppOnlyAsksWhetherAnythingChanged() = runBlocking {
        val a = Phone("A"); a.add(1_00, "tea"); a.connect()
        a.questions = 0; a.sync.look()
        assertEquals(0, a.questions, "just synced: nothing to ask")
        a.awhile(); a.sync.look()
        assertEquals(1, a.questions); a.inStep()
        order("add", "tab" to text("Transactions"), "values" to JsonObject(mapOf("Date" to text("2026-12-09"), "Amount" to JsonPrimitive(75), "Category" to text("food"), "Account" to text("Cash"), "Note" to text("by hand"))))
        a.awhile(); a.sync.look(); a.inStep()
        assertEquals(75_00, a.named("by hand").amountMinor)
    }

    @Test fun rowsThatDisappearFromTheSheetAreAskedAbout() = runBlocking {
        val a = Phone("A"); a.add(1_00, "tea"); a.add(2_00, "cake"); a.connect()
        fun at(note: String) = rows("Transactions").single { it.cell("Note") == note }.getValue("at").jsonPrimitive.int
        order("remove", "tab" to text("Transactions"), "at" to JsonPrimitive(at("tea")))
        a.awhile(); a.sync.look()
        assertEquals(1, a.status().missing.size); assertEquals(2, a.list().size)
        a.sync.settleMissing(deletes = false); a.inStep(); assertEquals(2, rows("Transactions").size)
        order("remove", "tab" to text("Transactions"), "at" to JsonPrimitive(at("tea")))
        a.awhile(); a.sync.look(); a.sync.settleMissing(deletes = true); a.inStep()
        assertEquals(listOf("cake"), a.ledger.entries(december).first().map { it.entry.note })
    }

    @Test fun whatUsesACategoryStaysRightWhenItIsJoinedOrDeletedElsewhere() = runBlocking {
        val a = Phone("A"); val b = Phone("B"); a.connect(); b.connect()
        a.ledger.save(Category(name = "Pets", kind = EntryKind.Expense, color = 1)); a.sync.sync()
        b.ledger.save(Category(name = "pets", kind = EntryKind.Expense, color = 2))
        val pets = b.ledger.categories.first().single { it.name == "pets" }.id
        b.add(3_00, "bone", category = pets)
        b.ledger.save(Repeat(b.named("bone"), Every.Month, addsItself = false)); b.ledger.save(Budget(name = "Trip", limits = mapOf(pets to 5_00)))
        b.sync.sync(); b.inStep()
        val joined = b.ledger.categories.first().single { it.name.equals("pets", ignoreCase = true) }.id
        assertEquals(joined, b.named("bone").categoryId); assertEquals(joined, b.ledger.repeats.first().single().repeat.categoryId)
        assertEquals(mapOf(joined to 5_00L), b.ledger.budgets.first().single { it.name == "Trip" }.limits)

        b.ledger.delete(b.named("bone")); b.sync.sync(); a.sync.sync()
        a.ledger.deleteCategory(a.ledger.categories.first().single { it.name == "Pets" }.id, null); a.sync.sync()
        b.sync.sync(); b.inStep() // what repeats on B still needs it
        a.sync.sync(); a.inStep()
        assertTrue(a.ledger.categories.first().any { it.name == "Pets" })
    }

    @Test fun clearingADeviceLeavesTheSheetAlone() = runBlocking {
        val a = Phone("A"); a.add(1_00, "tea"); a.connect()
        val backup = a.ledger.backup()
        assertTrue(a.code.key !in backup)
        a.ledger.startAgain()
        assertNull(a.status().link); assertEquals(1, rows("Transactions").size)
        a.connect()
        assertEquals(listOf("tea"), a.ledger.entries(december).first().map { it.entry.note })
    }

    @Test fun aWrongKeyOrPageIsSaidAndChangesNothing() = runBlocking {
        val a = Phone("A"); a.add(1_00, "tea")
        a.sync.connect(a.code.copy(key = "wrong")); a.sync.sync()
        assertEquals(SheetProblem.WrongKey, a.status().problem)
        assertNull(SheetCode.read("dhanika:https://example.com:abcdefghijklmnopqrstuv"))
        assertEquals("https://script.google.com/a/macros/example.com/s/abc/exec", SheetCode.read(" dhanika:a/macros/example.com/s/abc:\nabcdefghijklmnopqrstuv")?.address)
    }
}
