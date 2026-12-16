package dev.eknath.dhanika.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

private const val ROWS = """
    SELECT e.*, c.name AS categoryName, c.color AS categoryColor, a.name AS accountName
    FROM entries e JOIN categories c ON c.id = e.categoryId JOIN accounts a ON a.id = e.accountId
"""

@Dao
interface LedgerDao {
    @Query("$ROWS WHERE e.day BETWEEN :from AND :to ORDER BY e.day DESC, e.id DESC")
    fun entries(from: LocalDate, to: LocalDate): Flow<List<EntryRow>>

    @Query("$ROWS ORDER BY e.day DESC, e.id DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<EntryRow>>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM entries WHERE kind = :kind AND day BETWEEN :from AND :to")
    fun total(kind: EntryKind, from: LocalDate, to: LocalDate): Flow<Long>

    /** Every active expense category, and archived ones that were used. */
    @Query(
        """
        SELECT c.id, c.name, c.color, c.limitMinor, COALESCE(SUM(e.amountMinor), 0) AS spentMinor
        FROM categories c LEFT JOIN entries e ON e.categoryId = c.id AND e.day BETWEEN :from AND :to
        WHERE c.kind = 'Expense' GROUP BY c.id HAVING c.archived = 0 OR spentMinor > 0
        ORDER BY spentMinor DESC, c.name
        """
    )
    fun spending(from: LocalDate, to: LocalDate): Flow<List<CategorySpend>>

    @Query(
        """
        SELECT a.*, a.openingMinor + COALESCE(SUM(CASE e.kind WHEN 'Income' THEN e.amountMinor ELSE -e.amountMinor END), 0) AS balanceMinor
        FROM accounts a LEFT JOIN entries e ON e.accountId = a.id GROUP BY a.id ORDER BY a.archived, a.id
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
    @Upsert suspend fun save(category: Category)
    @Upsert suspend fun save(account: Account)
    @Upsert suspend fun save(preferences: Preferences)
    @Delete suspend fun delete(entry: Entry)

    @Query("UPDATE categories SET limitMinor = :limitMinor WHERE id = :id")
    suspend fun setCategoryLimit(id: Long, limitMinor: Long?)

    @Query("DELETE FROM entries") suspend fun clearEntries()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM accounts") suspend fun clearAccounts()
    @Query("DELETE FROM preferences") suspend fun clearPreferences()

    /** Back to a new app, in one step. */
    @Transaction
    suspend fun startAgain() {
        clearEntries(); clearCategories(); clearAccounts(); clearPreferences()
        defaultCategories.forEach { save(it) }
        save(defaultAccount)
    }
}
