package dev.eknath.dhanika.data.sheet

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.Budget
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Preferences
import dev.eknath.dhanika.data.Repeat
import dev.eknath.dhanika.data.SyncMark
import kotlinx.coroutines.flow.Flow

/** The sheet this device is connected to, and how far it got. One row or none. Not in a backup: [key] opens the sheet. */
@Entity(tableName = "sheet_link")
data class SheetLink(
    val address: String,
    val key: String,
    /** How this device is called in the sheet. */
    val device: String,
    /** The last change of the sheet that is here. */
    val since: Long = 0,
    /** Changes when the sheet went back to an older version. */
    val epoch: String? = null,
    /** What the sheet looked like when both were the same. Null when they aren't, or nobody knows. */
    val stamp: String? = null,
    /** Milliseconds since 1970 of the last full sync. */
    val syncedAt: Long = 0,
    /** Syncs by itself, and not only when asked. */
    val auto: Boolean = true,
    @PrimaryKey val id: Int = 1,
)

/** How much waits to be sent, and the time of the newest change, so that each change is noticed. */
data class Waiting(val count: Int, val newest: Long?)

data class KindTotal(val kind: EntryKind, val count: Int, val amount: Long)

/** The database as the sync sees it. Everything that belongs together is one transaction, so a sync can stop anywhere. */
@Dao
interface SyncDao {
    @Query("SELECT * FROM sheet_link") fun linkFlow(): Flow<SheetLink?>
    @Query("SELECT * FROM sheet_link") suspend fun link(): SheetLink?
    @Upsert suspend fun save(link: SheetLink)
    @Query("DELETE FROM sheet_link") suspend fun deleteLink()
    @Query("UPDATE sheet_link SET auto = :on") suspend fun setAuto(on: Boolean)

    @Query("SELECT COUNT(*) AS count, MAX(changedAt) AS newest FROM sync_marks WHERE waiting = 1") fun waitingFlow(): Flow<Waiting>
    @Query("SELECT * FROM sync_marks WHERE waiting = 1 ORDER BY changedAt, uid") suspend fun waiting(): List<SyncMark>
    @Query("SELECT * FROM sync_marks WHERE deleted = 0") suspend fun marks(): List<SyncMark>
    @Query("SELECT * FROM sync_marks") suspend fun allMarks(): List<SyncMark>
    @Query("UPDATE sync_marks SET waiting = 1") suspend fun everythingWaits()
    @Query("DELETE FROM sync_marks WHERE deleted = 1") suspend fun forgetDeleted()
    @Query("UPDATE sync_marks SET waiting = 0 WHERE uid = :uid AND changedAt = :changedAt") suspend fun sent(uid: String, changedAt: Long)
    @Query("UPDATE sync_marks SET waiting = 1, changedAt = MAX(:now, changedAt + 1) WHERE uid = :uid") suspend fun sendAgain(uid: String, now: Long)
    @Query("DELETE FROM sync_marks WHERE tab = :tab AND row = :row AND deleted = 0 AND uid != :uid") suspend fun forgetOther(tab: String, row: Long, uid: String)
    @Upsert suspend fun save(marks: List<SyncMark>)

    @Query("SELECT * FROM categories") suspend fun categories(): List<Category>
    @Query("SELECT * FROM accounts") suspend fun accounts(): List<Account>
    @Query("SELECT * FROM entries WHERE id IN (:ids)") suspend fun entries(ids: List<Long>): List<Entry>
    @Query("SELECT COUNT(*) FROM entries") suspend fun entryCount(): Int
    @Query("SELECT kind, COUNT(*) AS count, SUM(amountMinor) AS amount FROM entries GROUP BY kind") suspend fun totals(): List<KindTotal>
    @Upsert suspend fun save(category: Category): Long
    @Upsert suspend fun save(account: Account): Long
    @Upsert suspend fun save(entry: Entry): Long
    @Query("DELETE FROM categories WHERE id = :id") suspend fun deleteCategory(id: Long)
    @Query("DELETE FROM accounts WHERE id = :id") suspend fun deleteAccount(id: Long)
    @Query("DELETE FROM entries WHERE id = :id") suspend fun deleteEntry(id: Long)

    @Query("SELECT * FROM entries WHERE categoryId = :id") suspend fun entriesOfCategory(id: Long): List<Entry>
    @Query("SELECT * FROM entries WHERE accountId = :id OR toAccountId = :id") suspend fun entriesOfAccount(id: Long): List<Entry>
    @Query("SELECT * FROM repeats") suspend fun repeats(): List<Repeat>
    @Upsert suspend fun save(repeat: Repeat): Long
    @Query("SELECT * FROM budgets") suspend fun budgets(): List<Budget>
    @Upsert suspend fun save(budget: Budget)
    @Query("SELECT * FROM preferences WHERE id = 1") suspend fun preferences(): Preferences?
    @Upsert suspend fun save(preferences: Preferences)

    /** Connects to a sheet this device knows nothing about yet, so all that is here waits to be sent. */
    @Transaction
    suspend fun connect(link: SheetLink) {
        check(preferences()?.demo != true) { "What is here is made up" }
        everythingWaits()
        save(link)
    }

    /** Both keep what they have. */
    @Transaction
    suspend fun disconnect() { deleteLink(); forgetDeleted() }

    /** The next part to send. A category or account is only deleted after everything else, as its transactions may be in a later part. */
    @Transaction
    suspend fun changes(refused: Set<String>, most: Int): List<SheetChange> {
        val (last, first) = waiting().filter { it.uid !in refused }.partition { it.deleted && it.tab != ENTRY }
        val part = first.sortedBy { ORDER.indexOf(it.tab) }.ifEmpty { last }.take(most)
        if (part.isEmpty()) return emptyList()
        val names = marks().associate { (it.tab to it.row) to it.uid }
        fun rows(tab: String) = part.filter { it.tab == tab && !it.deleted }.map { it.row }
        val data = buildMap {
            if (rows(CATEGORY).isNotEmpty()) categories().forEach { put(CATEGORY to it.id, it.toSheet()) }
            if (rows(ACCOUNT).isNotEmpty()) accounts().forEach { put(ACCOUNT to it.id, it.toSheet()) }
            entries(rows(ENTRY)).forEach { put(ENTRY to it.id, it.toSheet { tab, row -> names.getValue(tab to row) }) }
        }
        return part.map { SheetChange(it.tab, it.uid, it.changedAt, it.deleted, if (it.deleted) null else data.getValue(it.tab to it.row)) }
    }

    /** Takes an answer of the sheet, all of it or none of it. */
    @Transaction
    suspend fun take(answer: SheetAnswer, sent: List<SheetChange>, now: Long) {
        val refused = answer.refused.map { it.id }.toSet()
        if (answer.again) everythingWaits() else sent.forEach { if (it.id !in refused) sent(it.id, it.changed) }

        val marks = allMarks().associateBy { it.uid }.toMutableMap()
        fun live(uid: String?) = marks[uid]?.takeIf { !it.deleted }
        suspend fun put(mark: SyncMark) { forgetOther(mark.tab, mark.row, mark.uid); save(listOf(mark)); marks[mark.uid] = mark }

        // Two devices each made "Food" and it is one now. If the other one isn't here yet, ours simply takes its name, and everything that points to it stays right.
        val joined = answer.records.filter { it.into != null && live(it.id) != null }
        joined.filter { live(it.into) == null }.forEach {
            if (live(it.into) != null) return@forEach // another one became it in this loop
            val mine = marks.getValue(it.id)
            marks.remove(it.id)
            put(SyncMark(it.into!!, mine.tab, mine.row, changedAt = 0, waiting = false))
        }

        for (record in answer.records.filter { !it.deleted }.sortedBy { ORDER.indexOf(it.tab) }) {
            val mine = marks[record.id]
            if (mine != null && mine.waiting && mine.changedAt > record.changed) continue // changed here since, so that goes out next
            val row = live(record.id)?.row ?: 0
            val data = requireNotNull(record.data)
            val saved = when (record.tab) {
                CATEGORY -> save(data.toCategory(row))
                ACCOUNT -> save(data.toAccount(row))
                ENTRY -> save(data.toEntry(row) { uid -> requireNotNull(live(uid)) { "The sheet names something it didn't send" }.row })
                else -> continue // from a newer script
            }
            put(SyncMark(record.id, record.tab, if (row == 0L) saved else row, record.changed, waiting = false))
        }

        for (record in answer.records.filter { it.deleted }.sortedByDescending { ORDER.indexOf(it.tab) }) { // transactions before what they use
            val mine = live(record.id) ?: continue
            if (record.into != null) {
                join(mine, live(record.into) ?: continue)
                forgetOther(mine.tab, mine.row, record.into)
            } else {
                if (mine.waiting && mine.changedAt > record.changed) continue
                if (isUsed(mine)) { sendAgain(mine.uid, maxOf(now, record.changed + 1)); continue } // used here since, so it stays and goes back
                delete(mine)
                save(listOf(mine.copy(changedAt = record.changed, waiting = false, deleted = true)))
            }
            marks.remove(record.id)
        }
        link()?.let { save(it.copy(since = if (answer.again) 0 else answer.rev, epoch = answer.epoch, stamp = null)) }
    }

    suspend fun isUsed(mark: SyncMark): Boolean = when (mark.tab) {
        CATEGORY -> entriesOfCategory(mark.row).isNotEmpty() || repeats().any { it.categoryId == mark.row }
        ACCOUNT -> entriesOfAccount(mark.row).isNotEmpty() || repeats().any { it.accountId == mark.row || it.toAccountId == mark.row }
        else -> false
    }

    suspend fun delete(mark: SyncMark) = when (mark.tab) { CATEGORY -> deleteCategory(mark.row); ACCOUNT -> deleteAccount(mark.row); else -> deleteEntry(mark.row) }

    /** What pointed to [from] points to [to], and [from] goes. The sheet did the same, so for it nothing changed. */
    suspend fun join(from: SyncMark, to: SyncMark) {
        val moved = if (from.tab == CATEGORY) entriesOfCategory(from.row) else entriesOfAccount(from.row)
        val rows = moved.map { it.id }.toSet()
        val before = marks().filter { it.tab == ENTRY && it.row in rows }
        fun other(id: Long?) = if (id == from.row) to.row else id
        if (from.tab == CATEGORY) {
            moved.forEach { save(it.copy(categoryId = to.row)) }
            repeats().filter { it.categoryId == from.row }.forEach { save(it.copy(categoryId = to.row)) }
            budgets().forEach { budget -> budget.limits[from.row]?.let { save(budget.copy(limits = budget.limits - from.row + (to.row to (budget.limits[to.row] ?: it)))) } }
        } else {
            moved.forEach { save(it.copy(accountId = other(it.accountId)!!, toAccountId = other(it.toAccountId))) }
            repeats().filter { it.accountId == from.row || it.toAccountId == from.row }.forEach { save(it.copy(accountId = other(it.accountId)!!, toAccountId = other(it.toAccountId))) }
            preferences()?.takeIf { it.shortcutAccountId == from.row }?.let { save(it.copy(shortcutAccountId = to.row)) }
        }
        save(before)
        delete(from)
        save(listOf(from.copy(waiting = false, deleted = true)))
    }

    /** What still waits besides [refused], and the numbers to compare with those of the sheet, at one moment. */
    @Transaction
    suspend fun state(refused: Set<String>): Pair<Int, SheetTotals> {
        val sums = totals().associateBy { it.kind }
        fun amount(kind: EntryKind) = sums[kind]?.amount ?: 0
        return waiting().count { it.uid !in refused } to
            SheetTotals(categories().size, accounts().size, sums.values.sumOf { it.count }, amount(EntryKind.Expense), amount(EntryKind.Income), amount(EntryKind.Transfer))
    }

    /** The answer to "these rows are gone from the sheet": they go here too, or back into the sheet. What is still used always goes back. */
    @Transaction
    suspend fun settle(missing: List<String>, deletes: Boolean, now: Long) = marks().filter { it.uid in missing }.sortedByDescending { ORDER.indexOf(it.tab) }
        .forEach { if (deletes && !isUsed(it)) delete(it) else sendAgain(it.uid, now) }
}
