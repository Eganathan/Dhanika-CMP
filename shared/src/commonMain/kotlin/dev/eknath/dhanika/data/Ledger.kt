package dev.eknath.dhanika.data

import kotlinx.datetime.daysUntil
import dev.eknath.dhanika.util.currentDay
import kotlinx.coroutines.flow.distinctUntilChanged
import dev.eknath.state.Answer
import dev.eknath.state.answerOf
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.util.Period
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.yearMonth

data class MonthSummary(
    val month: Period,
    val currency: Currency,
    val limitMinor: Long?,
    val spentMinor: Long,
    val earnedMinor: Long,
) {
    /** Null without a limit, negative when over it. */
    val leftMinor: Long? get() = limitMinor?.let { it - spentMinor }

    /** How much of the month is over when [day] ends, up to 1. */
    fun passed(day: LocalDate): Float = (month.firstDay.daysUntil(day) + 1).toFloat() / month.dayCount

    /** Days until the month ends, with [day] itself. */
    fun daysLeft(day: LocalDate): Int = day.daysUntil(month.lastDay) + 1

    /** What can be spent each day from [day] on. Null without a limit or over it. */
    fun perDayMinor(day: LocalDate): Long? = leftMinor?.takeIf { it > 0 }?.let { it / daysLeft(day) }
}

/** The week that is now: its part of the monthly limit, by its days, less what was spent in it. Below zero when over. */
data class WeekSummary(val month: Period, val number: Int, val leftMinor: Long)

/**
 * The memory tier (Kepty P-70, P-71): the last value Room gave, kept for the whole app, so that a screen can start with it
 * in its first frame, and follow it without a query of its own. Room says when it changes; the memory never decides.
 * It may be a moment behind a write, so a read that the next step depends on (first(), read then write) goes to Room.
 */
class Kept<T : Any>(source: Flow<T>, private val scope: CoroutineScope) {
    // Lazily: nothing runs until the app asks (see Ledger.warm), so a Ledger in a test holds no query open.
    private val state = source.map<T, T?> { it }.stateIn(scope, SharingStarted.Lazily, null)
    val flow: Flow<T> = state.filterNotNull()
    fun warm() { scope.launch { state.first { it != null } } }
    /** Null until Room has answered once, just after the app starts. */
    val now: T? get() = state.value
}

/**
 * The one owner of the money data. Reads are flows from Room, always exact; what a form starts from is also [Kept] in memory.
 *
 * NOTE (Architectural Trade-off): Ledger acts as a monolithic data facade and domain coordinator rather than
 * a traditional decomposed Repository pattern (e.g., separate Transaction, Account, and Budget repositories).
 * While this provides a single unified entry point for UI and ViewModels, it tightly couples data access
 * and business logic, which can make integrating multiple external service providers/channels or mocking
 * individual domain repositories more complex.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Ledger(private val dao: LedgerDao, scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)) {
    val preferences: Flow<Preferences> = dao.preferences().map { it ?: Preferences() }
    val categories: Flow<List<Category>> = dao.categories()
    val accounts: Flow<List<Account>> = dao.accounts()
    val balances: Flow<List<AccountBalance>> = dao.balances()
    val keptCategories = Kept(categories, scope)
    val keptBalances = Kept(balances, scope)

    val monthStart: Flow<Int> = preferences.map { it.monthStart }.distinctUntilChanged()

    /** The month that each of [days] is in, for someone whose month can start on any day. */
    fun currentMonth(days: Flow<LocalDate> = currentDay()): Flow<Period> = combine(days, monthStart, Period::of).distinctUntilChanged()

    val repeats: Flow<List<RepeatRow>> = dao.repeats()

    fun entries(period: Period) = dao.entries(period.firstDay, period.lastDay)
    fun row(id: Long): Flow<EntryRow?> = dao.row(id)
    val hasEntries: Flow<Boolean> = dao.hasEntries()
    /** How many transactions have each tag, the one used last first. */
    val tagCounts: Flow<Map<String, Int>> = dao.rowsWithTags().map { rows -> rows.flatMap { it.entry.tags }.groupingBy { it }.eachCount() }
    val keptTagCounts = Kept(tagCounts, scope)
    /** The account of the newest transaction, 0 without one: where a new one starts. */
    val keptLastAccount = Kept(dao.recent(1, null).map { it.firstOrNull()?.entry?.accountId ?: 0L }, scope)
    /** What was recorded at least three times in the last 90 days, to fill in at once. */
    val keptOften = Kept(currentDay().flatMapLatest { dao.watchOften(it.minus(90, DateTimeUnit.DAY)) }, scope)

    /** Fills the memory tier once the app starts, so the first form is already instant. From then on it follows Room. */
    fun warm() = listOf(keptCategories, keptBalances, keptTagCounts, keptLastAccount, keptOften).forEach { it.warm() }
    val tags: Flow<List<String>> = tagCounts.map { it.keys.toList() }
    val categoryUses: Flow<Map<Long, Int>> = dao.categoryUses().map { list -> list.associate { it.id to it.times } }
    suspend fun deleteCategory(id: Long, to: Long?): Answer<*> = answerOf { dao.deleteCategory(id, to) }
    suspend fun renameTag(from: String, to: String): Answer<*> = answerOf { dao.changeTag(from, to) }
    suspend fun deleteTag(tag: String): Answer<*> = answerOf { dao.changeTag(tag, null) }
    fun tagged(tag: String): Flow<List<EntryRow>> = dao.rowsWithTags().map { rows -> rows.filter { tag in it.entry.tags } }
    fun hasEntryOn(day: LocalDate): Flow<Boolean> = dao.entries(day, day).map { it.isNotEmpty() }
    fun entriesOf(account: Long) = dao.entriesOf(account)

    // Without an account, these are about all of them.
    fun recent(limit: Int, account: Long? = null) = dao.recent(limit, account)
    fun spending(month: Period, account: Long? = null) = dao.spending(month.firstDay, month.lastDay, account)

    /** The limit is for all accounts together, so the summary of one [account] has none. */
    fun summary(month: Period, account: Long? = null): Flow<MonthSummary> = combine(
        preferences,
        dao.total(EntryKind.Expense, month.firstDay, month.lastDay, account),
        dao.total(EntryKind.Income, month.firstDay, month.lastDay, account),
    ) { chosen, spent, earned -> MonthSummary(month, chosen.currency, chosen.monthlyLimitMinor.takeIf { account == null }, spent, earned) }

    /** Null without a monthly limit. */
    fun thisWeek(days: Flow<LocalDate> = currentDay()): Flow<WeekSummary?> = combine(days, monthStart) { day, start -> Period.of(day, start).let { it to it.week(day) } }
        .distinctUntilChanged().flatMapLatest { (month, week) ->
            combine(preferences, dao.total(EntryKind.Expense, week.firstDay, week.lastDay, null)) { chosen, spent ->
                chosen.monthlyLimitMinor?.let { WeekSummary(month, week.number, it * week.dayCount / month.dayCount - spent) }
            }
        }

    /** What a usual month costs: the average of up to three full months. Null before the first full month. */
    fun usualMonth(now: Period): Flow<Long?> = dao.firstExpense().flatMapLatest { first ->
        val months = first?.let { minOf(3, Period.of(it, now.startsOn).yearMonth.monthsUntil(now.yearMonth)) } ?: 0
        if (months < 1) flowOf(null)
        else dao.total(EntryKind.Expense, Period(now.yearMonth.minus(months, DateTimeUnit.MONTH), now.startsOn).firstDay, now.earlier().lastDay, null).map { it / months }
    }

    suspend fun often(since: LocalDate): List<EntryRow> = dao.often(since)
    suspend fun entry(id: Long): Entry? = dao.entry(id)

    suspend fun save(entry: Entry): Answer<*> = answerOf { dao.save(entry) }
    suspend fun delete(entry: Entry): Answer<*> = answerOf { dao.delete(entry) }

    suspend fun save(entry: Entry, repeat: Repeat): Answer<*> = answerOf { dao.save(entry, repeat) }
    suspend fun save(repeat: Repeat): Answer<*> = answerOf { dao.save(repeat) }
    suspend fun delete(repeat: Repeat): Answer<*> = answerOf { dao.delete(repeat) }

    /** Records this time of a repeating transaction, or skips it. */
    suspend fun settle(repeat: Repeat, adds: Boolean): Answer<*> = answerOf { dao.settle(repeat.id, repeat.nextDay, adds) }
    suspend fun addDue(day: LocalDate): Answer<*> = answerOf { dao.addDue(day) }

    suspend fun backup(): String = dao.all().toJson()

    /** Replaces everything but the lock of this device. [backup] was read and checked by [Backup.read]. */
    suspend fun restore(backup: Backup): Answer<*> =
        answerOf { dao.replaceWith(backup.copy(preferences = backup.preferences.copy(locked = preferences.first().locked))) }

    /** Fills an app that has no entries with a made-up year. */
    suspend fun showDemo(currency: Currency): Answer<*> = answerOf { dao.fillWith(demo(currency)) }

    suspend fun table(): String = dao.all().toTable()
    suspend fun look(table: String): Import = readTable(table, dao.all())
    suspend fun add(import: Import): Answer<*> = answerOf { dao.addAll(import.newCategories, import.newAccounts, import::entries) }

    // These two give the id of a new row, so a form can pick what was just added.
    /** A new one goes last. */
    suspend fun save(category: Category): Answer<Long> = answerOf { dao.save(if (category.id == 0L) category.copy(place = dao.lastPlace() + 1) else category) }
    suspend fun save(account: Account): Answer<Long> = answerOf { dao.save(account) }

    /** Says what an account really holds, or owes when below zero. */
    suspend fun correct(account: AccountBalance, balanceMinor: Long): Answer<*> =
        answerOf { dao.setAdjustment(account.account.id, balanceMinor - account.paidInMinor) }

    /** Puts these categories in this order. */
    suspend fun arrange(categories: List<Category>): Answer<*> = answerOf { dao.arrange(categories.map { it.id }) }

    /** Always at least one, and one of them is in use. */
    val budgets: Flow<List<Budget>> = combine(dao.budgets(), preferences, dao.categories()) { budgets, chosen, categories ->
        budgets.ifEmpty { listOf(Budget(name = "", inUse = true)) }.map { if (it.inUse) it.copy(limitMinor = chosen.monthlyLimitMinor, limits = limitsOf(categories)) else it }
    }
    suspend fun save(budget: Budget): Answer<*> = answerOf { dao.save(budget) }
    suspend fun use(budget: Budget): Answer<*> = answerOf { dao.use(budget.id) }
    /** Not for the one in use. */
    suspend fun delete(budget: Budget): Answer<*> = answerOf { dao.delete(budget) }

    /** The limit of a category in [budget], or of everything without one. */
    suspend fun setLimit(budget: Budget, category: Long?, limitMinor: Long?): Answer<*> = answerOf {
        when {
            budget.inUse && category == null -> dao.setMonthlyLimit(limitMinor)
            budget.inUse && category != null -> dao.setCategoryLimit(category, limitMinor)
            category == null -> dao.save(budget.copy(limitMinor = limitMinor))
            else -> dao.save(budget.copy(limits = if (limitMinor == null) budget.limits - category else budget.limits + (category to limitMinor)))
        }
    }

    suspend fun change(change: (Preferences) -> Preferences): Answer<*> = answerOf { dao.save(change(preferences.first())) }
    suspend fun startAgain(): Answer<*> = answerOf { dao.startAgain() }
}
