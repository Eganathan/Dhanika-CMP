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

data class DayGroup(val day: LocalDate, val rows: List<EntryRow>) {
    val spentMinor: Long = rows.total(EntryKind.Expense)
    val earnedMinor: Long = rows.total(EntryKind.Income)
}

/** [filtered] tells "nothing matches" from "nothing in this time". */
data class EntryList(val groups: List<DayGroup>, val filtered: Boolean)

/**
 * [account] is the one everything is about, or null for all. What can't do anything yet isn't shown: with [noneYet], because nothing was
 * ever recorded, neither filters nor times; with [emptyTime] nothing to search in that time.
 */
data class TransactionsData(val list: EntryList, val account: Long?, val noneYet: Boolean = false, val emptyTime: Boolean = false)

/** Entries from or to [account]. */
fun List<EntryRow>.of(account: Long?) = if (account == null) this else filter { it.entry.accountId == account || it.entry.toAccountId == account }

private fun List<EntryRow>.total(kind: EntryKind) = filter { it.entry.kind == kind }.sumOf { it.entry.amountMinor }

fun byDay(rows: List<EntryRow>): List<DayGroup> = rows.groupBy { it.entry.day }.map { (day, list) -> DayGroup(day, list) }

fun entryList(rows: List<EntryRow>, search: String, kind: EntryKind?, inAccount: Boolean = false): EntryList {
    val word = search.trim()
    val shown = rows.filter { row ->
        (kind == null || row.entry.kind == kind) && (word.isEmpty() ||
            (listOfNotNull(row.entry.note, row.categoryName, row.accountName, row.toAccountName) + row.entry.tags).any { it.contains(word, ignoreCase = true) })
    }
    return EntryList(byDay(shown), word.isNotEmpty() || kind != null || inAccount)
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
        combine(period.flatMapLatest(ledger::entries), search, kind, accounts.chosen, ledger.hasEntries) { all, search, kind, account, any ->
            val rows = all.of(account?.id)
            TransactionsData(entryList(rows, search, kind, account != null), account?.id, noneYet = !any, emptyTime = all.isEmpty())
        }
            .asContent().stateFor(viewModelScope)

    fun show(period: Period) { saved["period"] = period.toString() }
    fun search(text: String) { saved["search"] = text }
    fun show(kind: EntryKind?) { saved["kind"] = kind?.name.orEmpty() }
}
