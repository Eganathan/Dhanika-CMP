package dev.eknath.dhanika.data

import kotlinx.datetime.LocalTime
import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import dev.eknath.dhanika.util.Currency
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.onDay
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlinx.serialization.Serializable

// Names are stored as they are written here. Renaming a case needs a migration.
enum class EntryKind { Expense, Income, Transfer }
/** The picture of a category. The names for a screen reader are in category_icons, in the same order. */
enum class CategoryIcon { Food, Groceries, Home, Car, Travel, Bills, Power, Shopping, Phone, Health, Fitness, Fun, Learning, Gift, Pets, Pay, Star, Tag }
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
@Serializable
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: EntryKind,
    val color: Long,
    val limitMinor: Long? = null,
    val archived: Boolean = false,
    val icon: CategoryIcon? = null,
    /** Where it is in lists, smallest first. Those with the same number are in the order they were added. */
    @ColumnInfo(defaultValue = "0") val place: Int = 0,
)

@Entity(tableName = "accounts")
@Serializable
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
    /** Whether its balance is part of the net worth. What is spent from it always counts. */
    @ColumnInfo(defaultValue = "1") val inNetWorth: Boolean = true,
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
@Serializable
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: EntryKind,
    val amountMinor: Long,
    val categoryId: Long?,
    val accountId: Long,
    val toAccountId: Long? = null,
    val day: LocalDate,
    val note: String = "",
    /** To the minute. Null when nobody knows it, as for what repeats or was recorded for another day. */
    val time: LocalTime? = null,
    /** What it belongs to besides its category, such as a trip. A tag lives as long as something has it. */
    @ColumnInfo(defaultValue = "") val tags: List<String> = emptyList(),
)

/** How often something repeats. [months] is 0 when it isn't counted in months. */
enum class Every(val months: Int) { Week(0), Month(1), Quarter(3), Year(12) }

/**
 * A transaction that comes back: rent, salary, a subscription. It never changes what was already recorded.
 * [monthDay] is the day it was set to, so a payment on the 31st is on 28 February and on 31 March again.
 */
@Entity(
    tableName = "repeats",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"]),
        ForeignKey(Account::class, ["id"], ["accountId"]),
        ForeignKey(Account::class, ["id"], ["toAccountId"]),
    ],
    indices = [Index("categoryId"), Index("accountId"), Index("toAccountId")],
)
@Serializable
data class Repeat(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: EntryKind,
    val amountMinor: Long,
    val categoryId: Long?,
    val accountId: Long,
    val toAccountId: Long? = null,
    val note: String = "",
    val every: Every,
    val nextDay: LocalDate,
    val monthDay: Int = nextDay.day,
    /** Added without asking when its day comes. Otherwise Home asks first. */
    val addsItself: Boolean = false,
) {
    constructor(entry: Entry, every: Every, addsItself: Boolean) : this(
        kind = entry.kind, amountMinor = entry.amountMinor, categoryId = entry.categoryId, accountId = entry.accountId, toAccountId = entry.toAccountId,
        note = entry.note, every = every, nextDay = dayAfter(entry.day, every, entry.day.day), monthDay = entry.day.day, addsItself = addsItself,
    )

    fun entry() = Entry(kind = kind, amountMinor = amountMinor, categoryId = categoryId, accountId = accountId, toAccountId = toAccountId, day = nextDay, note = note)
    fun movedOn() = copy(nextDay = dayAfter(nextDay, every, monthDay))
}

private fun dayAfter(day: LocalDate, every: Every, monthDay: Int): LocalDate {
    if (every == Every.Week) return day.plus(7, DateTimeUnit.DAY)
    val month = day.yearMonth.plus(every.months, DateTimeUnit.MONTH)
    return month.onDay(minOf(monthDay, month.numberOfDays))
}

/** The single row of choices. */
@Entity(tableName = "preferences")
@Serializable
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
    @ColumnInfo(defaultValue = "0") val reminds: Boolean = false,
    /** Asks in the evening of a day without transactions. */
    @ColumnInfo(defaultValue = "0") val remindsDaily: Boolean = false,
    /** What is in the app is made up, see [demo]. */
    @ColumnInfo(defaultValue = "0") val demo: Boolean = false,
    /** The day a month starts, see [dev.eknath.dhanika.util.Period]. */
    @ColumnInfo(defaultValue = "1") val monthStart: Int = 1,
    /** Shows 13:30 and not 1:30 pm. */
    @ColumnInfo(defaultValue = "0") val hours24: Boolean = false,
    /** Asks whose device it is before anything shows. Belongs to this device, so a backup doesn't change it. */
    @ColumnInfo(defaultValue = "0") val locked: Boolean = false,
)

/**
 * A set of limits to switch to, such as one for a vacation. Those of the one [inUse] are in [Preferences] and the categories,
 * where everything reads them, and come back here when another one takes its place. An app with one budget has no row at all.
 */
@Entity(tableName = "budgets")
@Serializable
data class Budget(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Empty for the first one, until someone names it. */
    val name: String,
    val limitMinor: Long? = null,
    /** The limit of each category that has one. */
    val limits: Map<Long, Long> = emptyMap(),
    val inUse: Boolean = false,
)

internal fun limitsOf(categories: List<Category>): Map<Long, Long> = categories.mapNotNull { category -> category.limitMinor?.let { category.id to it } }.toMap()

/** An entry with the names a list shows. */
data class EntryRow(
    @Embedded val entry: Entry,
    val categoryName: String?,
    val categoryColor: Long?,
    val accountName: String,
    val toAccountName: String?,
    val categoryIcon: CategoryIcon? = null,
)

/** A repeating transaction with the names a list shows. */
data class RepeatRow(@Embedded val repeat: Repeat, val categoryName: String?, val categoryColor: Long?, val accountName: String, val toAccountName: String?, val categoryIcon: CategoryIcon? = null)

data class CategorySpend(val id: Long, val name: String, val color: Long, val limitMinor: Long?, val spentMinor: Long, val icon: CategoryIcon? = null)

data class CategoryUse(val id: Long, val times: Int)

/** [paidInMinor] is worked out from the entries, so it can't disagree with them. */
data class AccountBalance(@Embedded val account: Account, val paidInMinor: Long) {
    val balanceMinor: Long get() = paidInMinor + account.adjustMinor
}
