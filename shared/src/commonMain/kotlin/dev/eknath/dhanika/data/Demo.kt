package dev.eknath.dhanika.data

import dev.eknath.dhanika.util.timeNow
import kotlinx.datetime.LocalTime
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.util.today
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.onDay
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.random.Random

private const val CASH = 1L
private const val BANK = 2L
private const val CARD = 3L
private const val DEPOSIT = 4L
private const val FUND = 5L
private const val LOAN = 6L

private const val FOOD = 1L
private const val TRAVEL = 2L
private const val BILLS = 3L
private const val SHOPPING = 4L
private const val SALARY = 6L
private const val EXTRA = 7L
private const val HOME = 8L
private const val GROCERIES = 9L
private const val HEALTH = 10L
private const val FUN = 11L

/** A made-up year of someone's money up to [day], to look around in. Every run gives the same, apart from the days. */
fun demo(currency: Currency, day: LocalDate = today(), now: LocalTime = timeNow()): Backup {
    val luck = Random(7)
    // Amounts are thought of in rupees, and brought to a usual size elsewhere.
    val size = when (currency) { Currency.INR -> 1.0; Currency.AED -> 0.06; else -> 0.02 }
    fun minor(amount: Int) = (amount * size * 2).toLong().coerceAtLeast(1) * 50
    fun some(from: Int, to: Int) = luck.nextInt(from / 10, to / 10) * 10

    val moments = Random(11)
    fun timeOf(on: LocalDate, note: String): LocalTime {
        val hours = when (note) { "Lunch" -> 12..13; "Dinner with friends", "Holiday dinners" -> 19..21; "Cinema" -> 17..20; "Salary", "Rent", "Phone", "Electricity" -> 7..9; else -> 9..20 }
        return LocalTime(hours.random(moments), moments.nextInt(60)).let { if (on == day) minOf(it, now) else it }
    }

    val entries = mutableListOf<Entry>()
    fun add(on: LocalDate, kind: EntryKind, amount: Long, category: Long?, account: Long, note: String = "", to: Long? = null, tags: List<String> = emptyList()) {
        if (on <= day) entries += Entry(kind = kind, amountMinor = amount, categoryId = category, accountId = account, toAccountId = to, day = on, note = note, time = timeOf(on, note), tags = tags)
    }
    fun spend(on: LocalDate, amount: Int, category: Long, account: Long, note: String, tags: List<String> = emptyList()) = add(on, EntryKind.Expense, minor(amount), category, account, note, tags = tags)
    fun move(on: LocalDate, amount: Long, from: Long, to: Long, note: String) = add(on, EntryKind.Transfer, amount, null, from, note, to)

    // Some days are long, to see how the list does with them.
    val busy = mapOf(day.minus(1, DateTimeUnit.DAY) to 14, day.minus(4, DateTimeUnit.DAY) to 28, day.minus(33, DateTimeUnit.DAY) to 25)
    val small = listOf(
        Triple("Tea", FOOD, 60), Triple("Snacks", FOOD, 150), Triple("Juice", FOOD, 120), Triple("Bus", TRAVEL, 60), Triple("Parking", TRAVEL, 80),
        Triple("Fruit", GROCERIES, 200), Triple("Milk and bread", GROCERIES, 140), Triple("Stationery", SHOPPING, 180), Triple("Gift wrap", SHOPPING, 110), Triple("Game", FUN, 160),
    )

    val first = day.yearMonth.minus(12, DateTimeUnit.MONTH)
    var cardBill = 0L
    (0..12).map { first.plus(it, DateTimeUnit.MONTH) }.forEach { month ->
        add(month.onDay(1), EntryKind.Income, minor(65_000), SALARY, BANK, "Salary")
        move(month.onDay(2), minor(4_000), BANK, CASH, "Cash from the bank")
        spend(month.onDay(3), 18_000, HOME, BANK, "Rent")
        move(month.onDay(5), minor(10_000), BANK, FUND, "Monthly saving")
        if (cardBill > 0) move(month.onDay(6), cardBill, BANK, CARD, "Card bill")
        move(month.onDay(7), minor(5_200), BANK, LOAN, "Loan payment")
        spend(month.onDay(8), 299, BILLS, BANK, "Phone")
        spend(month.onDay(10), 990, HEALTH, CARD, "Gym")
        spend(month.onDay(12), some(900, 2_200), BILLS, BANK, "Electricity")
        spend(month.onDay(20), 199, FUN, CARD, "Music")
        if (luck.nextInt(3) == 0) add(month.onDay(18), EntryKind.Income, minor(some(4_000, 12_000)), EXTRA, BANK, "Side project")
        if (month.month.number == 5) { spend(month.onDay(14), 9_400, TRAVEL, CARD, "Train and hotel", listOf("Hills trip")); spend(month.onDay(16), 3_100, FOOD, CARD, "Holiday dinners", listOf("Hills trip")) }
        (1..month.numberOfDays).map { month.onDay(it) }.forEach { on ->
            when (on.dayOfWeek) {
                DayOfWeek.SATURDAY -> {
                    spend(on, some(700, 1_700), GROCERIES, CARD, "Groceries")
                    if (luck.nextInt(2) == 0) spend(on, some(400, 1_400), FOOD, CARD, "Dinner with friends")
                }
                DayOfWeek.SUNDAY -> if (luck.nextInt(3) == 0) spend(on, some(250, 600), FUN, CARD, "Cinema")
                else -> if (luck.nextInt(5) > 0) spend(on, 120, FOOD, CASH, "Lunch")
            }
            if (on.day % 11 == 4) spend(on, 500, TRAVEL, CARD, "Petrol")
            if (luck.nextInt(16) == 0) spend(on, some(500, 3_200), SHOPPING, CARD, listOf("Clothes", "Books", "Something for the kitchen", "Present").random(luck))
            repeat(busy[on] ?: if (on.day == 21) 12 else 0) { small.random(luck).let { (note, category, most) -> spend(on, some(20, most), category, CARD, note, if (category == FOOD && on == day.minus(4, DateTimeUnit.DAY)) listOf("Picnic") else emptyList()) } }
            if (luck.nextInt(40) == 0) spend(on, some(300, 900), HEALTH, CASH, "Pharmacy")
        }
        cardBill = entries.filter { it.accountId == CARD && it.day.yearMonth == month }.sumOf { it.amountMinor }
    }

    val next = day.yearMonth.plus(1, DateTimeUnit.MONTH)
    fun repeat(id: Long, kind: EntryKind, amount: Int, category: Long, account: Long, note: String, monthDay: Int): Repeat {
        val due = day.yearMonth.onDay(monthDay).let { if (it > day) it else next.onDay(monthDay) }
        return Repeat(id, kind, minor(amount), category, account, note = note, every = Every.Month, nextDay = due, monthDay = monthDay)
    }
    fun limit(amount: Int) = minor(amount)
    return Backup(
        categories = defaultCategories.map { when (it.id) { FOOD -> it.copy(limitMinor = limit(7_000)); SHOPPING -> it.copy(limitMinor = limit(4_000)); else -> it } } + listOf(
            Category(HOME, "Home", EntryKind.Expense, 0xFF2E8C8C, icon = CategoryIcon.Home),
            Category(GROCERIES, "Groceries", EntryKind.Expense, 0xFF6FA287, limitMinor = limit(6_000), icon = CategoryIcon.Groceries),
            Category(HEALTH, "Health", EntryKind.Expense, 0xFFB5482F, icon = CategoryIcon.Health),
            Category(FUN, "Fun", EntryKind.Expense, 0xFFC9A227, icon = CategoryIcon.Fun),
        ),
        accounts = listOf(
            Account(CASH, "Cash", openingMinor = minor(3_000)),
            Account(BANK, "Everyday bank", AccountType.Bank, openingMinor = minor(42_000)),
            Account(CARD, "Credit card", AccountType.Card),
            Account(DEPOSIT, "Emergency money", AccountType.FixedDeposit, openingMinor = minor(1_50_000), inSafetyNet = true, rateBasis = 710, payout = Payout.AtEnd, startDay = first.onDay(1), endDay = first.plus(24, DateTimeUnit.MONTH).onDay(1)),
            Account(FUND, "Index fund", AccountType.Investment, openingMinor = minor(60_000), adjustMinor = minor(14_300)),
            Account(LOAN, "Bike loan", AccountType.Loan, openingMinor = -minor(1_10_000), rateBasis = 950, monthlyMinor = minor(5_200)),
        ),
        entries = entries.sortedWith(compareBy({ it.day }, { it.time })).mapIndexed { index, entry -> entry.copy(id = index + 1L) },
        repeats = listOf(
            repeat(1, EntryKind.Income, 65_000, SALARY, BANK, "Salary", 1), repeat(2, EntryKind.Expense, 18_000, HOME, BANK, "Rent", 3),
            repeat(3, EntryKind.Expense, 299, BILLS, BANK, "Phone", 8), repeat(4, EntryKind.Expense, 990, HEALTH, CARD, "Gym", 10),
        ),
        preferences = Preferences(currency = currency, monthlyLimitMinor = limit(45_000), welcomed = true, demo = true),
        budgets = listOf(Budget(1, "", inUse = true), Budget(2, "Vacation budget", limit(80_000), mapOf(FOOD to limit(15_000), TRAVEL to limit(30_000)))),
    )
}
