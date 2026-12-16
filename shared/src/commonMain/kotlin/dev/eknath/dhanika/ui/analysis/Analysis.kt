package dev.eknath.dhanika.ui.analysis

import dev.eknath.dhanika.data.withoutTags
import dev.eknath.dhanika.data.tagsOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.CategoryIcon
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.ui.AccountFilter
import dev.eknath.dhanika.ui.transactions.of
import dev.eknath.dhanika.util.Period
import dev.eknath.dhanika.util.today
import dev.eknath.state.ContentState
import dev.eknath.state.asContent
import dev.eknath.state.stateFor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/** Transactions that belong together: those of a category, an account, a tag or with the same note. */
data class Part(val name: String, val rows: List<EntryRow>, val color: Long = 0, val icon: CategoryIcon? = null) {
    val minor: Long = rows.sumOf { it.entry.amountMinor }
}

/**
 * What one [kind] of money did in a time. [earlierMinor] is the time before, and only as much of it as has passed of this one when
 * [untilToday], or the first days of a month would always look good. [byMonth] has the twelve months of the year, January first.
 */
data class Analysis(
    val period: Period, val kind: EntryKind, val minor: Long, val keptMinor: Long, val earlierMinor: Long, val untilToday: Boolean,
    val parts: List<Part>, val notes: List<Part>, val tags: List<Part>, val accounts: List<Part>, val byMonth: List<Long>, val days: Map<LocalDate, List<EntryRow>>,
)

fun analyse(period: Period, kind: EntryKind, rows: List<EntryRow>, earlier: List<EntryRow>, year: List<EntryRow>, now: LocalDate): Analysis {
    fun List<EntryRow>.only(wanted: EntryKind) = filter { it.entry.kind == wanted }
    fun List<EntryRow>.sum() = sumOf { it.entry.amountMinor }
    val mine = rows.only(kind)
    val untilToday = now in period.firstDay..<period.lastDay
    val sameDay = period.earlier().firstDay.plus(period.firstDay.daysUntil(now).coerceAtLeast(0), DateTimeUnit.DAY)
    val months = year.only(kind).groupBy { Period.of(it.entry.day, period.startsOn).month }
    return Analysis(
        period, kind, mine.sum(), rows.only(EntryKind.Income).sum() - rows.only(EntryKind.Expense).sum(),
        earlier.only(kind).filter { !untilToday || it.entry.day <= sameDay }.sum(), untilToday,
        parts = mine.groupBy { it.entry.categoryId }.values
            .map { list -> list.first().let { Part(it.categoryName.orEmpty(), list, it.categoryColor ?: 0, it.categoryIcon) } }.sortedByDescending { it.minor },
        notes = mine.groupBy { withoutTags(it.entry.note).lowercase() }.filterKeys { it.isNotEmpty() }.values.filter { it.size > 1 } // once isn't a habit
            .map { Part(withoutTags(it.first().entry.note), it) }.sortedByDescending { it.minor }.take(8),
        tags = mine.flatMap { row -> tagsOf(row.entry.note).map { it to row } }.groupBy({ it.first }, { it.second }).map { (tag, list) -> Part("#$tag", list) }.sortedByDescending { it.minor },
        accounts = mine.groupBy { it.entry.accountId }.values.map { Part(it.first().accountName, it) }.sortedByDescending { it.minor },
        byMonth = (1..12).map { months[it].orEmpty().sum() },
        days = mine.groupBy { it.entry.day },
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisViewModel(start: String, ledger: Ledger, accounts: AccountFilter, private val saved: SavedStateHandle) : ViewModel() {
    private val period = combine(saved.getStateFlow("period", start), ledger.monthStart, Period::parse)
    private val kind = saved.getStateFlow("kind", EntryKind.Expense.name).map(EntryKind::valueOf)

    val state: StateFlow<ContentState<Analysis>> = combine(
        period.flatMapLatest { shown ->
            combine(ledger.entries(shown), ledger.entries(shown.earlier()), ledger.entries(shown.copy(month = null))) { rows, earlier, year -> shown to listOf(rows, earlier, year) }
        }, kind, accounts.chosen,
    ) { (shown, lists), kind, account ->
        val (rows, earlier, year) = lists.map { it.of(account?.id) }
        analyse(shown, kind, rows, earlier, year, today())
    }.asContent().stateFor(viewModelScope)

    fun show(period: Period) { saved["period"] = period.toString() }
    fun show(kind: EntryKind) { saved["kind"] = kind.name }
}
