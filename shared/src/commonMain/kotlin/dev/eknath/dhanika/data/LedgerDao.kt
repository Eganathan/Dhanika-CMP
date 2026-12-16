package dev.eknath.dhanika.data

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

private const val ROWS = """
    SELECT e.*, c.name AS categoryName, c.color AS categoryColor, a.name AS accountName, t.name AS toAccountName
    FROM entries e JOIN accounts a ON a.id = e.accountId
    LEFT JOIN categories c ON c.id = e.categoryId LEFT JOIN accounts t ON t.id = e.toAccountId
"""

@Dao
interface LedgerDao {
    @Query("$ROWS WHERE e.day BETWEEN :from AND :to ORDER BY e.day DESC, e.id DESC")
    fun entries(from: LocalDate, to: LocalDate): Flow<List<EntryRow>>

    @Query("$ROWS WHERE :account IS NULL OR e.accountId = :account OR e.toAccountId = :account ORDER BY e.day DESC, e.id DESC LIMIT :limit")
    fun recent(limit: Int, account: Long?): Flow<List<EntryRow>>

    @Query("$ROWS WHERE e.accountId = :id OR e.toAccountId = :id ORDER BY e.day DESC, e.id DESC")
    fun entriesOf(id: Long): Flow<List<EntryRow>>

    @Query("SELECT MIN(day) FROM entries WHERE kind = 'Expense'")
    fun firstExpense(): Flow<LocalDate?>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM entries WHERE kind = :kind AND day BETWEEN :from AND :to AND (:account IS NULL OR accountId = :account)")
    fun total(kind: EntryKind, from: LocalDate, to: LocalDate, account: Long?): Flow<Long>

    /** Every active expense category, and archived ones that were used. */
    @Query(
        """
        SELECT c.id, c.name, c.color, c.limitMinor, COALESCE(SUM(e.amountMinor), 0) AS spentMinor
        FROM categories c LEFT JOIN entries e ON e.categoryId = c.id AND e.day BETWEEN :from AND :to AND (:account IS NULL OR e.accountId = :account)
        WHERE c.kind = 'Expense' GROUP BY c.id HAVING c.archived = 0 OR spentMinor > 0
        ORDER BY spentMinor DESC, c.name
        """
    )
    fun spending(from: LocalDate, to: LocalDate, account: Long?): Flow<List<CategorySpend>>

    @Query(
        """
        SELECT a.*, a.openingMinor
            + COALESCE((SELECT SUM(CASE kind WHEN 'Income' THEN amountMinor ELSE -amountMinor END) FROM entries WHERE accountId = a.id), 0)
            + COALESCE((SELECT SUM(amountMinor) FROM entries WHERE toAccountId = a.id), 0) AS paidInMinor
        FROM accounts a ORDER BY a.archived, a.id
        """
    )
    fun balances(): Flow<List<AccountBalance>>

    @Query("SELECT * FROM categories ORDER BY archived, id")
    fun categories(): Flow<List<Category>>

    @Query("SELECT * FROM accounts ORDER BY archived, id")
    fun accounts(): Flow<List<Account>>

    @Query("SELECT * FROM preferences WHERE id = 1")
    fun preferences(): Flow<Preferences?>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun entry(id: Long): Entry?

    @Upsert suspend fun save(entry: Entry): Long
    @Upsert suspend fun save(category: Category): Long
    @Upsert suspend fun save(account: Account): Long
    @Upsert suspend fun save(preferences: Preferences)
    @Delete suspend fun delete(entry: Entry)

    @Query("UPDATE categories SET limitMinor = :limitMinor WHERE id = :id")
    suspend fun setCategoryLimit(id: Long, limitMinor: Long?)

    @Query("UPDATE accounts SET adjustMinor = :adjustMinor WHERE id = :id")
    suspend fun setAdjustment(id: Long, adjustMinor: Long)

    @Query("DELETE FROM entries") suspend fun clearEntries()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM accounts") suspend fun clearAccounts()
    @Query("DELETE FROM preferences") suspend fun clearPreferences()

    @Query("DELETE FROM widget_designs") suspend fun clearDesigns()

    /** Back to a new app, in one step. */
    @Transaction
    suspend fun startAgain() {
        clearEntries(); clearCategories(); clearAccounts(); clearPreferences(); clearDesigns()
        defaultCategories.forEach { save(it) }
        save(defaultAccount)
    }
}
