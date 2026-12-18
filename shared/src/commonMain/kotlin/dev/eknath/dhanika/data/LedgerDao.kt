package dev.eknath.dhanika.data

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

private const val ROWS = """
    SELECT e.*, c.name AS categoryName, c.color AS categoryColor, c.icon AS categoryIcon, a.name AS accountName, t.name AS toAccountName
    FROM entries e JOIN accounts a ON a.id = e.accountId
    LEFT JOIN categories c ON c.id = e.categoryId LEFT JOIN accounts t ON t.id = e.toAccountId
"""

private const val REPEATS = """
    SELECT r.*, c.name AS categoryName, c.color AS categoryColor, c.icon AS categoryIcon, a.name AS accountName, t.name AS toAccountName
    FROM repeats r JOIN accounts a ON a.id = r.accountId
    LEFT JOIN categories c ON c.id = r.categoryId LEFT JOIN accounts t ON t.id = r.toAccountId ORDER BY r.nextDay, r.id
"""

@Dao
interface LedgerDao {
    @Query("$ROWS WHERE e.day BETWEEN :from AND :to ORDER BY e.day DESC, e.time DESC, e.id DESC")
    fun entries(from: LocalDate, to: LocalDate): Flow<List<EntryRow>>

    @Query("$ROWS WHERE :account IS NULL OR e.accountId = :account OR e.toAccountId = :account ORDER BY e.day DESC, e.time DESC, e.id DESC LIMIT :limit")
    fun recent(limit: Int, account: Long?): Flow<List<EntryRow>>

    @Query("$ROWS WHERE e.accountId = :id OR e.toAccountId = :id ORDER BY e.day DESC, e.time DESC, e.id DESC")
    fun entriesOf(id: Long): Flow<List<EntryRow>>

    @Query("SELECT MIN(day) FROM entries WHERE kind = 'Expense'")
    fun firstExpense(): Flow<LocalDate?>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM entries WHERE kind = :kind AND day BETWEEN :from AND :to AND (:account IS NULL OR accountId = :account)")
    fun total(kind: EntryKind, from: LocalDate, to: LocalDate, account: Long?): Flow<Long>

    /** Every active expense category, and archived ones that were used. */
    @Query(
        """
        SELECT c.id, c.name, c.color, c.icon, c.limitMinor, COALESCE(SUM(e.amountMinor), 0) AS spentMinor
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

    @Query("SELECT * FROM categories ORDER BY archived, place, id")
    fun categories(): Flow<List<Category>>

    @Query("SELECT * FROM accounts ORDER BY archived, id")
    fun accounts(): Flow<List<Account>>

    @Query("SELECT * FROM preferences WHERE id = 1")
    fun preferences(): Flow<Preferences?>

    @Query("$ROWS WHERE e.id = :id") fun row(id: Long): Flow<EntryRow?>

    /** The newest of each transaction that was recorded at least three times since [since], the most frequent first. */
    @Query(OFTEN) suspend fun often(since: LocalDate): List<EntryRow>
    @Query(OFTEN) fun watchOften(since: LocalDate): Flow<List<EntryRow>>

    @Query("$ROWS WHERE e.tags != '' ORDER BY e.day DESC, e.time DESC, e.id DESC") fun rowsWithTags(): Flow<List<EntryRow>>

    /** False only while nothing was ever recorded. */
    @Query("SELECT EXISTS(SELECT 1 FROM entries)") fun hasEntries(): Flow<Boolean>

    @Query(REPEATS) fun repeats(): Flow<List<RepeatRow>>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun entry(id: Long): Entry?

    @Upsert suspend fun save(entry: Entry): Long
    @Upsert suspend fun save(category: Category): Long
    @Upsert suspend fun save(account: Account): Long
    @Upsert suspend fun save(preferences: Preferences)
    @Upsert suspend fun save(repeat: Repeat): Long
    @Delete suspend fun delete(entry: Entry)
    @Delete suspend fun delete(repeat: Repeat)

    @Query("SELECT * FROM repeats WHERE id = :id") suspend fun repeat(id: Long): Repeat?
    @Query("SELECT * FROM repeats WHERE addsItself = 1 AND nextDay <= :day") suspend fun dueByThemselves(day: LocalDate): List<Repeat>

    @Transaction
    suspend fun save(entry: Entry, repeat: Repeat) { save(entry); save(repeat) }

    /** Records one time of a repeating transaction, or only moves past it. Asking twice for the same [day] does it once. */
    @Transaction
    suspend fun settle(id: Long, day: LocalDate, adds: Boolean) {
        val repeat = repeat(id)?.takeIf { it.nextDay == day } ?: return
        if (adds) save(repeat.entry())
        save(repeat.movedOn())
    }

    /** Records everything that adds itself, up to [day], also what was missed while the app was closed. */
    @Transaction
    suspend fun addDue(day: LocalDate) = dueByThemselves(day).forEach { due ->
        var repeat = due
        while (repeat.nextDay <= day) { save(repeat.entry()); repeat = repeat.movedOn() }
        save(repeat)
    }

    @Query("UPDATE categories SET limitMinor = :limitMinor WHERE id = :id")
    suspend fun setCategoryLimit(id: Long, limitMinor: Long?)

    @Query("SELECT * FROM budgets ORDER BY id") fun budgets(): Flow<List<Budget>>
    @Query("SELECT * FROM budgets ORDER BY id") suspend fun allBudgets(): List<Budget>
    @Upsert suspend fun upsert(budget: Budget)
    @Upsert suspend fun saveBudgets(budgets: List<Budget>)
    @Delete suspend fun delete(budget: Budget)

    suspend fun setMonthlyLimit(limitMinor: Long?) = save((nowPreferences() ?: Preferences()).copy(monthlyLimitMinor = limitMinor))

    suspend fun setLimits(from: Budget) {
        setMonthlyLimit(from.limitMinor)
        saveCategories(allCategories().map { it.copy(limitMinor = from.limits[it.id]) })
    }

    /** The first budget gets its row when there is a second one. */
    @Transaction
    suspend fun save(budget: Budget) {
        if (!budget.inUse && allBudgets().isEmpty()) upsert(Budget(name = "", inUse = true))
        if (budget.inUse) setLimits(budget)
        upsert(if (budget.inUse) budget.copy(limitMinor = null, limits = emptyMap()) else budget)
    }

    /** Puts the limits in use away and takes out those of another budget. */
    @Transaction
    suspend fun use(id: Long) {
        val budgets = allBudgets()
        val next = budgets.find { it.id == id && !it.inUse } ?: return
        val limits = limitsOf(allCategories())
        budgets.filter { it.inUse }.forEach { upsert(it.copy(inUse = false, limitMinor = nowPreferences()?.monthlyLimitMinor, limits = limits)) }
        setLimits(next)
        upsert(next.copy(inUse = true, limitMinor = null, limits = emptyMap()))
    }

    @Query("UPDATE accounts SET adjustMinor = :adjustMinor WHERE id = :id")
    suspend fun setAdjustment(id: Long, adjustMinor: Long)

    @Query("SELECT COALESCE(MAX(place), 0) FROM categories") suspend fun lastPlace(): Int
    @Query("UPDATE categories SET place = :place WHERE id = :id") suspend fun setPlace(id: Long, place: Int)

    /** Puts categories in the order of [ids]. */
    @Transaction
    suspend fun arrange(ids: List<Long>) = ids.forEachIndexed { index, id -> setPlace(id, index + 1) }

    /** How often each category is used, in transactions and in those that repeat. */
    @Query(
        "SELECT categoryId AS id, COUNT(*) AS times FROM (SELECT categoryId FROM entries UNION ALL SELECT categoryId FROM repeats) WHERE categoryId IS NOT NULL GROUP BY categoryId"
    )
    fun categoryUses(): Flow<List<CategoryUse>>

    @Query("UPDATE entries SET categoryId = :to WHERE categoryId = :from") suspend fun moveEntries(from: Long, to: Long)
    @Query("UPDATE repeats SET categoryId = :to WHERE categoryId = :from") suspend fun moveRepeats(from: Long, to: Long)
    @Query("DELETE FROM categories WHERE id = :id") suspend fun deleteCategory(id: Long)

    /** What uses the category moves [to] another one first. Without that, the database refuses to delete one that is used. */
    @Transaction
    suspend fun deleteCategory(id: Long, to: Long?) {
        if (to != null) { moveEntries(id, to); moveRepeats(id, to) }
        deleteCategory(id)
    }

    @Query("SELECT * FROM entries WHERE tags != ''") suspend fun tagged(): List<Entry>

    /** Gives a tag another name on everything that has it, or takes it off when [to] is null. */
    @Transaction
    suspend fun changeTag(from: String, to: String?) =
        saveEntries(tagged().filter { from in it.tags }.map { entry -> entry.copy(tags = entry.tags.mapNotNull { if (it == from) to else it }.distinct()) })

    @Query("SELECT * FROM entries ORDER BY day, id") suspend fun allEntries(): List<Entry>
    @Query("SELECT * FROM categories") suspend fun allCategories(): List<Category>
    @Query("SELECT * FROM accounts") suspend fun allAccounts(): List<Account>
    @Query("SELECT * FROM repeats") suspend fun allRepeats(): List<Repeat>
    @Query("SELECT * FROM preferences WHERE id = 1") suspend fun nowPreferences(): Preferences?
    @Query("SELECT * FROM widget_designs") suspend fun allDesigns(): List<SavedDesign>

    @Query("SELECT * FROM sync_marks WHERE deleted = 0 ORDER BY tab, row") suspend fun allMarks(): List<SyncMark>
    @Query("DELETE FROM sync_marks WHERE uid = :uid") suspend fun forget(uid: String)
    @Upsert suspend fun saveMark(mark: SyncMark)

    @Upsert suspend fun saveEntries(entries: List<Entry>)
    @Upsert suspend fun saveCategories(categories: List<Category>)
    @Upsert suspend fun saveAccounts(accounts: List<Account>)
    @Upsert suspend fun saveRepeats(repeats: List<Repeat>)
    @Upsert suspend fun saveDesigns(designs: List<SavedDesign>)

    /** Everything at one moment. */
    @Transaction
    suspend fun all(): Backup = Backup(allCategories(), allAccounts(), allEntries(), allRepeats(), nowPreferences() ?: Preferences(), allDesigns(), allBudgets(), allMarks().map { RowName(it.tab, it.row, it.uid) })

    /** All of it or none of it: when one row doesn't fit, what was there stays. */
    @Transaction
    suspend fun replaceWith(backup: Backup) {
        clear()
        saveCategories(backup.categories); saveAccounts(backup.accounts); saveEntries(backup.entries); saveRepeats(backup.repeats)
        save(backup.preferences); saveDesigns(backup.designs); saveBudgets(backup.budgets)
        val fresh = allMarks().associateBy { it.tab to it.row }
        backup.names.forEach { known -> // the rows got new names when they were saved, and take back those they had
            val mark = fresh[known.tab to known.row] ?: return@forEach
            forget(mark.uid)
            saveMark(mark.copy(uid = known.uid, changedAt = 0)) // a sheet may know a newer version
        }
    }

    /** Only into an empty app, so that made-up money never takes the place of real money. */
    @Transaction
    suspend fun fillWith(demo: Backup) {
        check(allEntries().isEmpty()) { "There are entries already" }
        replaceWith(demo)
    }

    /** Adds what a table of transactions holds. [make] gets the ids of the names, and what is new is added first. */
    @Transaction
    suspend fun addAll(newCategories: List<Category>, newAccounts: List<Account>, make: (List<Category>, List<Account>) -> List<Entry>) {
        val place = lastPlace()
        saveCategories(newCategories.map { it.copy(place = place + 1) }); saveAccounts(newAccounts)
        saveEntries(make(allCategories(), allAccounts()))
    }

    @Query("DELETE FROM repeats") suspend fun clearRepeats()
    @Query("DELETE FROM entries") suspend fun clearEntries()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM accounts") suspend fun clearAccounts()
    @Query("DELETE FROM preferences") suspend fun clearPreferences()

    @Query("DELETE FROM widget_designs") suspend fun clearDesigns()

    @Query("DELETE FROM budgets") suspend fun clearBudgets()
    @Query("DELETE FROM sync_marks") suspend fun clearMarks()
    @Query("DELETE FROM sheet_link") suspend fun clearLink()

    /** Only inside a transaction. Rows that point to others go first. A connected sheet is let go and keeps what it has, or clearing one device would clear them all. */
    suspend fun clear() { clearRepeats(); clearEntries(); clearCategories(); clearAccounts(); clearPreferences(); clearDesigns(); clearBudgets(); clearMarks(); clearLink() }

    /** Back to a new app, in one step. */
    @Transaction
    suspend fun startAgain() {
        clear()
        defaultCategories.forEach { save(it) }
        save(defaultAccount)
    }
}

private const val OFTEN = """
    $ROWS JOIN (SELECT MAX(id) AS newest, COUNT(*) AS times FROM entries WHERE kind != 'Transfer' AND day >= :since
    GROUP BY kind, amountMinor, categoryId, accountId, note HAVING COUNT(*) >= 3) o ON o.newest = e.id ORDER BY o.times DESC, e.id DESC LIMIT 5
"""
