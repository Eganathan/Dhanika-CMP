package dev.eknath.dhanika.room

import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import dev.eknath.dhanika.room.models.LocalCategory

const val INCOME_CATEGORY = 1
const val EXPENSE_CATEGORY = 2

/** Every transaction needs a category, so a new database starts with these. */
internal val defaultCategories = listOf(
    LocalCategory(1, "Food", EXPENSE_CATEGORY, 0xFFFFC1A1),
    LocalCategory(2, "Travel", EXPENSE_CATEGORY, 0xFFA8D8FF),
    LocalCategory(3, "Bills", EXPENSE_CATEGORY, 0xFFDAC5FF),
    LocalCategory(4, "Shopping", EXPENSE_CATEGORY, 0xFFFFE29F),
    LocalCategory(5, "Other", EXPENSE_CATEGORY, 0xFFD9D9D9),
    LocalCategory(6, "Salary", INCOME_CATEGORY, 0xFF9FDCA8),
    LocalCategory(7, "Other income", INCOME_CATEGORY, 0xFFC6E5B1),
)

internal object AddDefaultCategories : RoomDatabase.Callback() {
    override fun onCreate(connection: SQLiteConnection) {
        defaultCategories.forEach {
            connection.execSQL(
                "INSERT INTO CATEGORY (categoryId, name, accountType, color) " +
                    "VALUES (${it.categoryId}, '${it.name}', ${it.accountType}, ${it.color})"
            )
        }
    }
}
