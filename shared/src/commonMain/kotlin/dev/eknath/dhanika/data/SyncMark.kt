package dev.eknath.dhanika.data

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.async.executeSQL
import kotlinx.serialization.Serializable

/**
 * What a sheet or another device needs to know about a row: the numbers in the tables count up on each device, so they can't name it there.
 * The database writes these itself, see [keepMarks], so nothing that saves has to think of it.
 */
@Entity(tableName = "sync_marks", indices = [Index("tab", "row")])
data class SyncMark(
    /** The same on every device, for ever. */
    @PrimaryKey val uid: String,
    /** "category", "account" or "entry", as the sheet's script calls them. */
    val tab: String,
    val row: Long,
    /** Milliseconds since 1970. 0 for what was there before marks were. */
    val changedAt: Long,
    /** Not sent since it changed. */
    val waiting: Boolean = true,
    /** The row is gone, and others have to hear of it. */
    val deleted: Boolean = false,
)

/** The name of a row on every device, as a backup keeps it. */
@Serializable
data class RowName(val tab: String, val row: Long, val uid: String)

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_marks WHERE deleted = 0") suspend fun marks(): List<SyncMark>
    @Query("SELECT * FROM sync_marks WHERE waiting = 1 ORDER BY changedAt, uid") suspend fun waiting(): List<SyncMark>
}

/** The tables that sync, and the columns that count as a change. A test compares them with the tables. */
internal val markedTables = mapOf(
    "category" to ("categories" to listOf("name", "kind", "color", "limitMinor", "archived", "icon", "place")),
    "account" to ("accounts" to listOf("name", "type", "purpose", "openingMinor", "adjustMinor", "inSafetyNet", "rateBasis", "payout", "startDay", "endDay", "monthlyMinor", "archived", "inNetWorth")),
    "entry" to ("entries" to listOf("kind", "amountMinor", "categoryId", "accountId", "toAccountId", "day", "note", "time", "tags")),
)

private const val NOW = "CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER)"
private const val NEW_UID = "lower(hex(randomblob(16)))"

/**
 * Made again on every open, as an upgrade that rebuilds a table drops its triggers.
 * A change is always later than the one before it, also when the clock was set back.
 */
internal suspend fun keepMarks(connection: SQLiteConnection) = markedTables.forEach { (tab, about) ->
    val (table, columns) = about
    listOf("insert", "update", "delete").forEach { connection.executeSQL("DROP TRIGGER IF EXISTS mark_${tab}_$it") }
    connection.executeSQL("INSERT INTO sync_marks (uid, tab, row, changedAt, waiting, deleted) SELECT $NEW_UID, '$tab', id, 0, 1, 0 FROM $table WHERE id NOT IN (SELECT row FROM sync_marks WHERE tab = '$tab' AND deleted = 0)")
    connection.executeSQL("CREATE TRIGGER mark_${tab}_insert AFTER INSERT ON $table BEGIN INSERT INTO sync_marks (uid, tab, row, changedAt, waiting, deleted) VALUES ($NEW_UID, '$tab', NEW.id, $NOW, 1, 0); END")
    connection.executeSQL(
        "CREATE TRIGGER mark_${tab}_update AFTER UPDATE ON $table WHEN ${columns.joinToString(" OR ") { "NEW.$it IS NOT OLD.$it" }} " +
            "BEGIN UPDATE sync_marks SET changedAt = MAX($NOW, changedAt + 1), waiting = 1 WHERE tab = '$tab' AND row = NEW.id AND deleted = 0; END",
    )
    connection.executeSQL(
        "CREATE TRIGGER mark_${tab}_delete AFTER DELETE ON $table " +
            "BEGIN UPDATE sync_marks SET changedAt = MAX($NOW, changedAt + 1), waiting = 1, deleted = 1 WHERE tab = '$tab' AND row = OLD.id AND deleted = 0; END",
    )
}
