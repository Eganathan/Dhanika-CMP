package dev.eknath.dhanika

import androidx.room.Room
import dev.eknath.dhanika.room.AppDatabase
import dev.eknath.dhanika.room.EXPENSE_CATEGORY
import dev.eknath.dhanika.room.getRoomDatabase
import dev.eknath.dhanika.room.models.transactions.LocalExpense
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class DatabaseTest {
    private val file = File.createTempFile("dhanika", ".db").apply { delete(); deleteOnExit() }
    private fun open() = getRoomDatabase(Room.databaseBuilder<AppDatabase>(file.absolutePath))

    private fun expense(id: Long, amount: Long, date: Long, category: Long) =
        LocalExpense(id, "Lunch", amount, date, date, date, category)

    @Test fun expensesSurviveARestartAndAddUp() = runBlocking {
        val first = open()
        val food = first.categoryDao().getCategoriesByType(EXPENSE_CATEGORY).first().first().categoryId
        first.expenseDao().upsertExpense(expense(1, 100_10, date = 10, food))
        first.expenseDao().upsertExpense(expense(2, 50_20, date = 19, food))
        first.expenseDao().upsertExpense(expense(3, 999_00, date = 20, food)) // the end is not included
        first.close()

        val second = open()
        assertEquals(150_30, second.expenseDao().observeTotal(10, 20).first())
        assertEquals(listOf(3L, 2L), second.expenseDao().observeRecent(2).first().map { it.id })
        assertEquals(7, second.categoryDao().getAllCategories().first().size) // defaults added once
        second.close()
    }

    @Test fun anUnknownCategoryIsRefused() = runBlocking {
        val db = open()
        assertFails { db.expenseDao().upsertExpense(expense(1, 1, 1, category = 404)) }
        db.close()
    }
}
