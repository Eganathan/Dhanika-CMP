package dev.eknath.dhanika.data

import kotlinx.datetime.LocalTime
import androidx.room3.AutoMigration
import dev.eknath.dhanika.data.sheet.SheetLink
import dev.eknath.dhanika.data.sheet.SyncDao
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.async.executeSQL
import kotlinx.datetime.LocalDate

@Database(
    entities = [Category::class, Account::class, Entry::class, Repeat::class, Preferences::class, Budget::class, SavedDesign::class, WidgetPlace::class, SyncMark::class, SheetLink::class],
    version = 13,
    autoMigrations = [AutoMigration(2, 3), AutoMigration(3, 4), AutoMigration(4, 5), AutoMigration(5, 6), AutoMigration(6, 7), AutoMigration(7, 8), AutoMigration(8, 9), AutoMigration(9, 10), AutoMigration(10, 11), AutoMigration(11, 12), AutoMigration(12, 13)], // these only add tables and columns
)
@ColumnTypeConverters(DayConverter::class)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun ledger(): LedgerDao
    abstract fun widgets(): WidgetDao
    abstract fun sync(): SyncDao
}

@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** A day is stored as a number, and a time as the minutes since midnight, so they sort and never move with the time zone. */
class DayConverter {
    @ColumnTypeConverter fun toNumber(day: LocalDate): Long = day.toEpochDays()
    @ColumnTypeConverter fun toDay(number: Long): LocalDate = LocalDate.fromEpochDays(number)
    @ColumnTypeConverter fun toMinutes(time: LocalTime): Int = time.toSecondOfDay() / 60
    @ColumnTypeConverter fun toTime(minutes: Int): LocalTime = LocalTime.fromSecondOfDay(minutes * 60)
    @ColumnTypeConverter fun toText(tags: List<String>): String = tags.joinToString("\n") // a tag is one line
    @ColumnTypeConverter fun toTags(text: String): List<String> = text.split("\n").filter { it.isNotEmpty() }
    @ColumnTypeConverter fun limitsToText(limits: Map<Long, Long>): String = limits.entries.joinToString(" ") { "${it.key}:${it.value}" }
    @ColumnTypeConverter fun toLimits(text: String): Map<Long, Long> = text.split(" ").filter { it.isNotEmpty() }.associate { it.substringBefore(':').toLong() to it.substringAfter(':').toLong() }
}

internal const val DATABASE_FILE = "ledger.db"

/** The driver comes from the platform, see platformModule. */
internal fun RoomDatabase.Builder<AppDatabase>.open(): AppDatabase = this
    // Only the first version, which nobody but the developer had, starts again. From 2 on a missing migration is an error, and never deletes anything.
    .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1)
    .addCallback(FirstRows)
    .build()

/** An entry needs a category and an account, so a new database has some. */
internal val defaultCategories = listOf(
    Category(1, "Food", EntryKind.Expense, 0xFFD9772B, icon = CategoryIcon.Food),
    Category(2, "Travel", EntryKind.Expense, 0xFF3C7EBB, icon = CategoryIcon.Travel),
    Category(3, "Bills", EntryKind.Expense, 0xFF8A63B8, icon = CategoryIcon.Bills),
    Category(4, "Shopping", EntryKind.Expense, 0xFFC24E77, icon = CategoryIcon.Shopping),
    Category(5, "Other", EntryKind.Expense, 0xFF8C8577, icon = CategoryIcon.Tag),
    Category(6, "Salary", EntryKind.Income, 0xFF3B8A55, icon = CategoryIcon.Pay),
    Category(7, "Other income", EntryKind.Income, 0xFF6FA287, icon = CategoryIcon.Star),
)
internal val defaultAccount = Account(1, "Cash")

/** On every open, not on create: after old tables are dropped Room makes new ones, but has no callback for it. Rows that are there stay as they are. */
private object FirstRows : RoomDatabase.Callback() {
    override suspend fun onOpen(connection: SQLiteConnection) {
        val rows = defaultCategories.joinToString { "(${it.id}, '${it.name}', '${it.kind}', ${it.color}, 0, '${it.icon}')" }
        connection.executeSQL("INSERT INTO categories (id, name, kind, color, archived, icon) SELECT * FROM (VALUES $rows) WHERE NOT EXISTS (SELECT 1 FROM categories)") // a deleted one stays away
        defaultCategories.forEach {
            connection.executeSQL("UPDATE categories SET icon = '${it.icon}' WHERE id = ${it.id} AND name = '${it.name}' AND icon IS NULL") // from before there were icons
        }
        connection.executeSQL("INSERT OR IGNORE INTO accounts (id, name, type, purpose, openingMinor, adjustMinor, inSafetyNet, archived) VALUES (1, '${defaultAccount.name}', 'Cash', '', 0, 0, 0, 0)")
        keepMarks(connection)
    }
}
