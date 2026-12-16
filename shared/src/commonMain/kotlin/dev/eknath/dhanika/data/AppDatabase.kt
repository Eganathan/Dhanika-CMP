package dev.eknath.dhanika.data

import androidx.room3.AutoMigration
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.datetime.LocalDate

@Database(
    entities = [Category::class, Account::class, Entry::class, Preferences::class, SavedDesign::class, WidgetPlace::class],
    version = 4,
    autoMigrations = [AutoMigration(2, 3), AutoMigration(3, 4)], // these only add tables and columns
)
@ColumnTypeConverters(DayConverter::class)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun ledger(): LedgerDao
    abstract fun widgets(): WidgetDao
}

@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** A day is stored as a number, so it sorts and never moves with the time zone. */
class DayConverter {
    @ColumnTypeConverter fun toNumber(day: LocalDate): Long = day.toEpochDays()
    @ColumnTypeConverter fun toDay(number: Long): LocalDate = LocalDate.fromEpochDays(number)
}

internal const val DATABASE_FILE = "ledger.db"

internal fun RoomDatabase.Builder<AppDatabase>.open(): AppDatabase = this
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(Dispatchers.IO)
    // No one has data to keep yet. Before the first release this line goes and real migrations start.
    .fallbackToDestructiveMigration(dropAllTables = true)
    .addCallback(FirstRows)
    .build()

/** An entry needs a category and an account, so a new database has some. */
internal val defaultCategories = listOf(
    Category(1, "Food", EntryKind.Expense, 0xFFD9772B),
    Category(2, "Travel", EntryKind.Expense, 0xFF3C7EBB),
    Category(3, "Bills", EntryKind.Expense, 0xFF8A63B8),
    Category(4, "Shopping", EntryKind.Expense, 0xFFC24E77),
    Category(5, "Other", EntryKind.Expense, 0xFF8C8577),
    Category(6, "Salary", EntryKind.Income, 0xFF3B8A55),
    Category(7, "Other income", EntryKind.Income, 0xFF6FA287),
)
internal val defaultAccount = Account(1, "Cash")

private object FirstRows : RoomDatabase.Callback() {
    override suspend fun onDestructiveMigration(connection: SQLiteConnection) = onCreate(connection)

    override suspend fun onCreate(connection: SQLiteConnection) {
        defaultCategories.forEach {
            connection.execSQL("INSERT INTO categories (id, name, kind, color, archived) VALUES (${it.id}, '${it.name}', '${it.kind}', ${it.color}, 0)")
        }
        connection.execSQL("INSERT INTO accounts (id, name, type, purpose, openingMinor, adjustMinor, inSafetyNet, archived) VALUES (1, '${defaultAccount.name}', 'Cash', '', 0, 0, 0, 0)")
    }
}
