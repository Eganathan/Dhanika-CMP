package dev.eknath.dhanika.ui.transactions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.state.ContentState
import dev.eknath.dhanika.state.asContent
import dev.eknath.dhanika.state.stateFor
import dev.eknath.dhanika.util.today
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minusMonth
import kotlinx.datetime.plusMonth
import kotlinx.datetime.yearMonth

data class DayGroup(val day: LocalDate, val rows: List<EntryRow>) {
    val spentMinor: Long = rows.filter { it.entry.kind == EntryKind.Expense }.sumOf { it.entry.amountMinor }
}

/** [filtered] tells "nothing matches" from "nothing in this month". */
data class MonthList(val groups: List<DayGroup>, val filtered: Boolean)

fun monthList(rows: List<EntryRow>, search: String, kind: EntryKind?): MonthList {
    val word = search.trim()
    val shown = rows.filter { row ->
        (kind == null || row.entry.kind == kind) &&
            (word.isEmpty() || listOf(row.entry.note, row.categoryName, row.accountName).any { it.contains(word, ignoreCase = true) })
    }
    return MonthList(shown.groupBy { it.entry.day }.map { (day, list) -> DayGroup(day, list) }, word.isNotEmpty() || kind != null)
}

/** The month and the filters survive rotation and the app being closed by the system. */
@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModel(private val ledger: Ledger, private val saved: SavedStateHandle) : ViewModel() {
    private val monthText: StateFlow<String> = saved.getStateFlow("month", today().yearMonth.toString())
    val month = monthText.map(YearMonth::parse)
    val search: StateFlow<String> = saved.getStateFlow("search", "")
    private val kindName: StateFlow<String> = saved.getStateFlow("kind", "")
    val kind = kindName.map { name -> EntryKind.entries.find { it.name == name } }

    val state: StateFlow<ContentState<MonthList>> =
        combine(month.flatMapLatest(ledger::entries), search, kind, ::monthList).asContent().stateFor(viewModelScope)

    fun earlier() = move { it.minusMonth() }
    fun later() = move { it.plusMonth() }
    fun search(text: String) { saved["search"] = text }
    fun show(kind: EntryKind?) { saved["kind"] = kind?.name.orEmpty() }

    private fun move(change: (YearMonth) -> YearMonth) { saved["month"] = change(YearMonth.parse(monthText.value)).toString() }
}
