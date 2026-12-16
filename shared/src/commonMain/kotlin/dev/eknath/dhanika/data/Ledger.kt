package dev.eknath.dhanika.data

import dev.eknath.state.Answer
import dev.eknath.state.answerOf
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.util.Period
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.minusMonth
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.yearMonth

data class MonthSummary(
    val month: YearMonth,
    val currency: Currency,
    val limitMinor: Long?,
    val spentMinor: Long,
    val earnedMinor: Long,
) {
    /** Null without a limit, negative when over it. */
    val leftMinor: Long? get() = limitMinor?.let { it - spentMinor }

    /** Days until the month ends, with [day] itself. */
    fun daysLeft(day: LocalDate): Int = month.numberOfDays - day.day + 1

    /** What can be spent each day from [day] on. Null without a limit or over it. */
    fun perDayMinor(day: LocalDate): Long? = leftMinor?.takeIf { it > 0 }?.let { it / daysLeft(day) }
}

/** The one owner of the money data. Reads are flows; writes say whether they worked. */
@OptIn(ExperimentalCoroutinesApi::class)
class Ledger(private val dao: LedgerDao) {
    val preferences: Flow<Preferences> = dao.preferences().map { it ?: Preferences() }
    val categories: Flow<List<Category>> = dao.categories()
    val accounts: Flow<List<Account>> = dao.accounts()
    val balances: Flow<List<AccountBalance>> = dao.balances()

    fun entries(period: Period) = dao.entries(period.firstDay, period.lastDay)
    fun entriesOf(account: Long) = dao.entriesOf(account)

    // Without an account, these are about all of them.
    fun recent(limit: Int, account: Long? = null) = dao.recent(limit, account)
    fun spending(month: YearMonth, account: Long? = null) = dao.spending(month.firstDay, month.lastDay, account)

    /** The limit is for all accounts together, so the summary of one [account] has none. */
    fun summary(month: YearMonth, account: Long? = null): Flow<MonthSummary> = combine(
        preferences,
        dao.total(EntryKind.Expense, month.firstDay, month.lastDay, account),
        dao.total(EntryKind.Income, month.firstDay, month.lastDay, account),
    ) { chosen, spent, earned -> MonthSummary(month, chosen.currency, chosen.monthlyLimitMinor.takeIf { account == null }, spent, earned) }

    /** What a usual month costs: the average of up to three full months. Null before the first full month. */
    fun usualMonth(now: YearMonth): Flow<Long?> = dao.firstExpense().flatMapLatest { first ->
        val months = first?.let { minOf(3, it.yearMonth.monthsUntil(now)) } ?: 0
        if (months < 1) flowOf(null)
        else dao.total(EntryKind.Expense, now.minus(months, DateTimeUnit.MONTH).firstDay, now.minusMonth().lastDay, null).map { it / months }
    }

    suspend fun entry(id: Long): Entry? = dao.entry(id)

    suspend fun save(entry: Entry): Answer<*> = answerOf { dao.save(entry) }
    suspend fun delete(entry: Entry): Answer<*> = answerOf { dao.delete(entry) }

    // These two give the id of a new row, so a form can pick what was just added.
    suspend fun save(category: Category): Answer<Long> = answerOf { dao.save(category) }
    suspend fun save(account: Account): Answer<Long> = answerOf { dao.save(account) }

    /** Says what an account really holds, or owes when below zero. */
    suspend fun correct(account: AccountBalance, balanceMinor: Long): Answer<*> =
        answerOf { dao.setAdjustment(account.account.id, balanceMinor - account.paidInMinor) }

    suspend fun setCategoryLimit(id: Long, limitMinor: Long?): Answer<*> = answerOf { dao.setCategoryLimit(id, limitMinor) }
    suspend fun change(change: (Preferences) -> Preferences): Answer<*> = answerOf { dao.save(change(preferences.first())) }
    suspend fun startAgain(): Answer<*> = answerOf { dao.startAgain() }
}
