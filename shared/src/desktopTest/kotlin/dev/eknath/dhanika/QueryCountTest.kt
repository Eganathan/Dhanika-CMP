package dev.eknath.dhanika

import androidx.lifecycle.SavedStateHandle
import androidx.room3.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.open
import dev.eknath.dhanika.ui.AccountFilter
import dev.eknath.dhanika.ui.AppViewModel
import dev.eknath.dhanika.ui.home.HomeViewModel
import dev.eknath.dhanika.ui.transactions.TransactionsViewModel
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.util.today
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * How many queries the database runs for what a person does (Kepty DP12). In a browser each one is a round trip to the
 * database worker, on the thread that also draws, so this number is what a person feels as jank.
 */
class QueryCountTest {
    private val file = File.createTempFile("dhanika-count", ".db").apply { delete() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val queries = java.util.Collections.synchronizedList(mutableListOf<String>())
    private val last = AtomicLong(System.currentTimeMillis())

    /** Counts every statement Room prepares that reads. */
    private inner class Counting(private val driver: SQLiteDriver) : SQLiteDriver {
        override fun open(fileName: String): SQLiteConnection = driver.open(fileName).let { connection ->
            object : SQLiteConnection by connection {
                override fun prepare(sql: String) = connection.prepare(sql).also {
                    if (sql.trimStart().startsWith("SELECT", ignoreCase = true) && "sqlite_master" !in sql && "room_table_modification_log" !in sql && "changes()" !in sql && "last_insert_rowid" !in sql && "room_master_table" !in sql) {
                        queries += sql.replace(Regex("\\s+"), " ").take(90); last.set(System.currentTimeMillis())
                    }
                }
            }
        }
    }

    /** Waits until no query has run for a while, then hands over what ran and starts counting again. */
    private suspend fun settled(): List<String> {
        delay(600)
        while (System.currentTimeMillis() - last.get() < 600) delay(100)
        return synchronized(queries) { queries.toList().also { queries.clear() } }
    }

    @AfterTest fun clean() {
        scope.cancel()
        listOf("", "-wal", "-shm", ".lck").forEach { File(file.path + it).delete() }
    }

    @Test fun savingATransactionWhileHomeIsOpen() = runBlocking {
        val db = Room.databaseBuilder<AppDatabase>(file.absolutePath).setDriver(Counting(BundledSQLiteDriver())).open()
        val ledger = Ledger(db.ledger())
        ledger.showDemo(Currency.INR)
        settled() // filling in the demo is not part of it
        val filter = AccountFilter(ledger)
        val app = AppViewModel(ledger)
        val home = HomeViewModel(ledger, filter)
        val list = TransactionsViewModel(ledger, filter, SavedStateHandle())
        listOf(app.state, app.balances, app.payable, home.state, list.state).forEach { flow -> scope.launch { flow.collect {} } }
        val opening = settled()
        ledger.save(Entry(kind = EntryKind.Expense, amountMinor = 250_00, categoryId = 1, accountId = 1, day = today(), note = "tea", time = LocalTime(9, 0)))
        val saving = settled()
        report("opening the app", opening)
        report("saving one transaction", saving)
        db.close()
    }

    private fun report(what: String, sql: List<String>) {
        println("== $what: ${sql.size} queries")
        sql.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.forEach { (query, times) -> println("  ${times}x $query") }
    }
}
