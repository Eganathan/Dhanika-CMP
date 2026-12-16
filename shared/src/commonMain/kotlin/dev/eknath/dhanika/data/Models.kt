package dev.eknath.dhanika.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.eknath.dhanika.util.Currency
import kotlinx.datetime.LocalDate

// Names are stored as they are written here. Renaming a case needs a migration.
enum class EntryKind { Expense, Income }
enum class ThemeChoice { System, Light, Dark }

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: EntryKind,
    val color: Long,
    val limitMinor: Long? = null,
    val archived: Boolean = false,
)

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val openingMinor: Long = 0,
    val archived: Boolean = false,
)

/** One expense or income. [amountMinor] is never negative; [kind] says which way it goes. */
@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"]),
        ForeignKey(Account::class, ["id"], ["accountId"]),
    ],
    indices = [Index("day"), Index("categoryId"), Index("accountId")],
)
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: EntryKind,
    val amountMinor: Long,
    val categoryId: Long,
    val accountId: Long,
    val day: LocalDate,
    val note: String = "",
)

/** The single row of choices. */
@Entity(tableName = "preferences")
data class Preferences(
    @PrimaryKey val id: Int = 1,
    val currency: Currency = Currency.INR,
    val monthlyLimitMinor: Long? = null,
    val theme: ThemeChoice = ThemeChoice.System,
    val welcomed: Boolean = false,
)

/** An entry with the names a list shows. */
data class EntryRow(
    @Embedded val entry: Entry,
    val categoryName: String,
    val categoryColor: Long,
    val accountName: String,
)

data class CategorySpend(val id: Long, val name: String, val color: Long, val limitMinor: Long?, val spentMinor: Long)

/** The balance is worked out from the entries, so it can't disagree with them. */
data class AccountBalance(@Embedded val account: Account, val balanceMinor: Long)
