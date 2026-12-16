package dev.eknath.dhanika.ui.transactions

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
import kotlinx.datetime.number
import kotlinx.datetime.yearMonth

data class DayGroup(val day: LocalDate, val rows: List<EntryRow>) {
    val spentMinor: Long = rows.total(EntryKind.Expense)
}

/** [filtered] tells "nothing matches" from "nothing in this time". */
data class EntryList(val groups: List<DayGroup>, val filtered: Boolean)

data class Spent(val name: String, val color: Long, val minor: Long)

/** [byMonth] has twelve amounts, January first. */
data class Totals(val spentMinor: Long, val receivedMinor: Long, val byCategory: List<Spent>, val byMonth: List<Long>)

/**
 * [account] is the one everything is about, or null for all. What can't do anything yet isn't shown: with [noneYet], because nothing was
 * ever recorded, neither filters nor times; with [emptyTime] nothing to search in that time.
 */
data class TransactionsData(val list: EntryList, val totals: Totals, val account: Long?, val noneYet: Boolean = false, val emptyTime: Boolean = false)

/** Entries from or to [account]. */
fun List<EntryRow>.of(account: Long?) = if (account == null) this else filter { it.entry.accountId == account || it.entry.toAccountId == account }

private fun List<EntryRow>.total(kind: EntryKind) = filter { it.entry.kind == kind }.sumOf { it.entry.amountMinor }

fun entryList(rows: List<EntryRow>, search: String, kind: EntryKind?, inAccount: Boolean = false): EntryList {
    val word = search.trim()
    val shown = rows.filter { row ->
        (kind == null || row.entry.kind == kind) && (word.isEmpty() ||
            listOfNotNull(row.entry.note, row.categoryName, row.accountName, row.toAccountName).any { it.contains(word, ignoreCase = true) })
    }
    return EntryList(shown.groupBy { it.entry.day }.map { (day, list) -> DayGroup(day, list) }, word.isNotEmpty() || kind != null || inAccount)
}

fun totals(rows: List<EntryRow>): Totals {
    val expenses = rows.filter { it.entry.kind == EntryKind.Expense }
    val months = expenses.groupBy { it.entry.day.month.number }
    return Totals(
        spentMinor = rows.total(EntryKind.Expense),
        receivedMinor = rows.total(EntryKind.Income),
        byCategory = expenses.groupBy { it.entry.categoryId }.values
            .map { list -> Spent(list.first().categoryName.orEmpty(), list.first().categoryColor ?: 0, list.sumOf { it.entry.amountMinor }) }
            .sortedByDescending { it.minor },
        byMonth = (1..12).map { month -> months[month].orEmpty().sumOf { it.entry.amountMinor } },
    )
}

/** The time shown and the filters survive rotation and the app being closed by the system. */
@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModel(ledger: Ledger, accounts: AccountFilter, private val saved: SavedStateHandle) : ViewModel() {
    private val periodText: StateFlow<String> = saved.getStateFlow("period", Period(today().yearMonth).toString())
    val period = periodText.map(Period::parse)
    val search: StateFlow<String> = saved.getStateFlow("search", "")
    private val kindName: StateFlow<String> = saved.getStateFlow("kind", "")
    val kind = kindName.map { name -> EntryKind.entries.find { it.name == name } }

    val state: StateFlow<ContentState<TransactionsData>> =
        combine(period.flatMapLatest(ledger::entries), search, kind, accounts.chosen, ledger.hasEntries) { all, search, kind, account, any ->
            val rows = all.of(account?.id)
            TransactionsData(entryList(rows, search, kind, account != null), totals(rows), account?.id, noneYet = !any, emptyTime = all.isEmpty())
        }
            .asContent().stateFor(viewModelScope)

    fun show(period: Period) { saved["period"] = period.toString() }
    fun search(text: String) { saved["search"] = text }
    fun show(kind: EntryKind?) { saved["kind"] = kind?.name.orEmpty() }
}
