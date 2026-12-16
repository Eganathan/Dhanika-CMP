package dev.eknath.dhanika.data

import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import dev.eknath.dhanika.util.Currency
import kotlinx.datetime.LocalDate

// Names are stored as they are written here. Renaming a case needs a migration.
enum class EntryKind { Expense, Income, Transfer }
enum class AccountGroup { Everyday, Savings, Owed }
enum class AccountType(val group: AccountGroup) {
    Cash(AccountGroup.Everyday),
    Bank(AccountGroup.Everyday),
    FixedDeposit(AccountGroup.Savings),
    RecurringDeposit(AccountGroup.Savings),
    Investment(AccountGroup.Savings),
    Card(AccountGroup.Owed),
    Loan(AccountGroup.Owed),
}

/** When a deposit pays its interest. [months] is the time between payments, 0 when it isn't counted in months. */
enum class Payout(val months: Int) { AtEnd(0), Daily(0), Monthly(1), EveryTwoMonths(2), Quarterly(3), HalfYearly(6), Yearly(12) }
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
    val type: AccountType = AccountType.Cash,
    /** What it is for, such as "Household". */
    val purpose: String = "",
    /** Below zero for money that is owed. */
    val openingMinor: Long = 0,
    /** The difference between the real balance and what the entries add up to: a gain, a loss or loan interest. */
    val adjustMinor: Long = 0,
    val inSafetyNet: Boolean = false,
    /** Yearly interest in hundredths of a percent: 725 is 7.25%. */
    val rateBasis: Int? = null,
    val payout: Payout? = null,
    val startDay: LocalDate? = null,
    val endDay: LocalDate? = null,
    /** What is paid each month into a recurring deposit, or to a loan. */
    val monthlyMinor: Long? = null,
    val archived: Boolean = false,
)

/**
 * An expense, an income or a transfer. [amountMinor] is never negative; [kind] says which way it goes.
 * A transfer has [toAccountId] and no category, and never counts as spending.
 */
@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"]),
        ForeignKey(Account::class, ["id"], ["accountId"]),
        ForeignKey(Account::class, ["id"], ["toAccountId"]),
    ],
    indices = [Index("day"), Index("categoryId"), Index("accountId"), Index("toAccountId")],
)
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: EntryKind,
    val amountMinor: Long,
    val categoryId: Long?,
    val accountId: Long,
    val toAccountId: Long? = null,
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
    /** How many months of spending the safety net should cover. */
    val safetyMonths: Int = 6,
    /** The card or loan named in an app shortcut. None until someone picks one, because other people can see it. */
    val shortcutAccountId: Long? = null,
    val welcomed: Boolean = false,
)

/** An entry with the names a list shows. */
data class EntryRow(
    @Embedded val entry: Entry,
    val categoryName: String?,
    val categoryColor: Long?,
    val accountName: String,
    val toAccountName: String?,
)

data class CategorySpend(val id: Long, val name: String, val color: Long, val limitMinor: Long?, val spentMinor: Long)

/** [paidInMinor] is worked out from the entries, so it can't disagree with them. */
data class AccountBalance(@Embedded val account: Account, val paidInMinor: Long) {
    val balanceMinor: Long get() = paidInMinor + account.adjustMinor
}
