package dev.eknath.dhanika.ui.transactions

import dev.eknath.dhanika.data.WeekSummary
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.data.Ledger
import dev.eknath.state.ContentState
import dev.eknath.state.asContent
import dev.eknath.state.stateFor
import dev.eknath.dhanika.ui.AccountFilter
import dev.eknath.dhanika.util.Period
import dev.eknath.dhanika.util.today
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

data class DayGroup(val day: LocalDate, val rows: List<EntryRow>) {
    val spentMinor: Long = rows.total(EntryKind.Expense)
    val earnedMinor: Long = rows.total(EntryKind.Income)
}

/** What someone looks for in a list. */
data class ListFilter(val search: String = "", val kind: EntryKind? = null)

/** [account] is the one everything is about, or null for all. With [noneYet], because nothing was ever recorded, there are no filters and no times. */
data class TransactionsData(val rows: List<EntryRow>, val account: Long?, val noneYet: Boolean = false, val week: WeekSummary? = null)

/** Entries from or to [account]. */
fun List<EntryRow>.of(account: Long?) = if (account == null) this else filter { it.entry.accountId == account || it.entry.toAccountId == account }

private fun List<EntryRow>.total(kind: EntryKind) = filter { it.entry.kind == kind }.sumOf { it.entry.amountMinor }

fun byDay(rows: List<EntryRow>): List<DayGroup> = rows.groupBy { it.entry.day }.map { (day, list) -> DayGroup(day, list) }

fun List<EntryRow>.matching(filter: ListFilter): List<EntryRow> {
    val word = filter.search.trim()
    return filter { row ->
        (filter.kind == null || row.entry.kind == filter.kind) && (word.isEmpty() ||
            (listOfNotNull(row.entry.note, row.categoryName, row.accountName, row.toAccountName) + row.entry.tags).any { it.contains(word, ignoreCase = true) })
    }
}

/** The time shown and the filters survive rotation and the app being closed by the system. */
@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModel(ledger: Ledger, accounts: AccountFilter, private val saved: SavedStateHandle) : ViewModel() {
    private val periodText: StateFlow<String> = saved.getStateFlow("period", "") // empty until another time than this month is asked for
    val period = combine(periodText, ledger.monthStart) { text, start -> if (text.isEmpty()) Period.of(today(), start) else Period.parse(text, start) }
    val search: StateFlow<String> = saved.getStateFlow("search", "")
    private val kindName: StateFlow<String> = saved.getStateFlow("kind", "")
    val kind = kindName.map { name -> EntryKind.entries.find { it.name == name } }

    val state: StateFlow<ContentState<TransactionsData>> =
        combine(period.flatMapLatest(ledger::entries), accounts.chosen, ledger.hasEntries, ledger.thisWeek()) { all, account, any, week ->
            TransactionsData(all.of(account?.id), account?.id, noneYet = !any, week = week.takeIf { account == null })
        }
            .asContent().stateFor(viewModelScope)

    fun show(period: Period) { saved["period"] = period.toString() }
    fun find(filter: ListFilter) { saved["search"] = filter.search; saved["kind"] = filter.kind?.name.orEmpty() }
}
