package dev.eknath.dhanika.data

import dev.eknath.dhanika.state.Answer
import dev.eknath.dhanika.state.answerOf
import dev.eknath.dhanika.util.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.YearMonth

data class MonthSummary(
    val month: YearMonth,
    val currency: Currency,
    val limitMinor: Long?,
    val spentMinor: Long,
    val earnedMinor: Long,
) {
    /** Null without a limit, negative when over it. */
    val leftMinor: Long? get() = limitMinor?.let { it - spentMinor }
}

/** The one owner of the money data. Reads are flows; writes say whether they worked. */
class Ledger(private val dao: LedgerDao) {
    val preferences: Flow<Preferences> = dao.preferences().map { it ?: Preferences() }
    val categories: Flow<List<Category>> = dao.categories()
    val accounts: Flow<List<Account>> = dao.accounts()
    val balances: Flow<List<AccountBalance>> = dao.balances()

    fun entries(month: YearMonth) = dao.entries(month.firstDay, month.lastDay)
    fun recent(limit: Int) = dao.recent(limit)
    fun spending(month: YearMonth) = dao.spending(month.firstDay, month.lastDay)

    fun summary(month: YearMonth): Flow<MonthSummary> = combine(
        preferences,
        dao.total(EntryKind.Expense, month.firstDay, month.lastDay),
        dao.total(EntryKind.Income, month.firstDay, month.lastDay),
    ) { chosen, spent, earned -> MonthSummary(month, chosen.currency, chosen.monthlyLimitMinor, spent, earned) }

    suspend fun entry(id: Long): Entry? = dao.entry(id)

    suspend fun save(entry: Entry): Answer<*> = answerOf { dao.save(entry) }
    suspend fun delete(entry: Entry): Answer<*> = answerOf { dao.delete(entry) }
    suspend fun save(category: Category): Answer<*> = answerOf { dao.save(category) }
    suspend fun save(account: Account): Answer<*> = answerOf { dao.save(account) }
    suspend fun setCategoryLimit(id: Long, limitMinor: Long?): Answer<*> = answerOf { dao.setCategoryLimit(id, limitMinor) }
    suspend fun change(change: (Preferences) -> Preferences): Answer<*> = answerOf { dao.save(change(preferences.first())) }
    suspend fun startAgain(): Answer<*> = answerOf { dao.startAgain() }
}
