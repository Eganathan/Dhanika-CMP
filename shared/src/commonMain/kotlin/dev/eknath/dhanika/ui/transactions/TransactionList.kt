package dev.eknath.dhanika.ui.transactions

import dev.eknath.dhanika.data.WeekSummary
import dev.eknath.dhanika.designsystem.ChipRow
import dev.eknath.dhanika.util.Period
import androidx.compose.foundation.lazy.LazyListScope
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.ui.color
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import dev.eknath.dhanika.ui.icon
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import dev.eknath.components.Scene
import dev.eknath.dhanika.ui.EntryItem
import dev.eknath.components.InkField
import dev.eknath.dhanika.designsystem.bottomRoom
import dev.eknath.components.InkChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.eknath.dhanika.data.EntryKind
import androidx.compose.foundation.layout.Column
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.Space
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * Every list of transactions: search, the types, a card per day and the day on top while scrolling. A screen gives the [rows] and what is its own:
 * the [time] they are from, or null for all of it, what goes [above], a [button] in the search field, and [chips] before the types. [narrowed] says that one of those already leaves something out,
 * so the chips stay when nothing is left. With [week], the bar of this week says what is left of it, unless a filter hides some of the spending.
 */
@Composable
fun TransactionList(
    rows: List<EntryRow>, filter: ListFilter, onFilter: (ListFilter) -> Unit, time: Period?, startsOn: Int, onOpen: (Long) -> Unit,
    emptyTitle: String, emptyText: String, selected: Long = 0, inAccount: Long? = null, narrowed: Boolean = false, week: WeekSummary? = null,
    button: @Composable () -> Unit = {}, chips: @Composable () -> Unit = {}, above: LazyListScope.() -> Unit = {},
) {
    val list = rememberLazyListState()
    val parts = remember(rows, filter, time, startsOn, week) { parts(byDay(rows.matching(filter)), time, startsOn, week.takeIf { filter == ListFilter() }) }
    val showsMonth = startsOn != 1 // then a month has days of two
    Box {
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = bottomRoom)) {
            above()
            if (rows.isNotEmpty() || narrowed) item(key = "filters") { Filters(filter, onFilter, canSearch = rows.isNotEmpty(), button, chips) }
            if (parts.isEmpty()) item(key = "empty") {
                if (rows.isEmpty()) EmptyMessage(emptyTitle, emptyText, scene = Scene.Receipt)
                else EmptyMessage(stringResource(Res.string.no_match), stringResource(Res.string.no_match_text), scene = Scene.Search)
            }
            days(parts, showsMonth) { row -> EntryItem(row, showDay = false, selected = row.entry.id == selected, inAccount = inAccount) { onOpen(row.entry.id) } }
        }
        PinnedDay(list, parts, showsMonth)
    }
}

@Composable
private fun Filters(filter: ListFilter, onFilter: (ListFilter) -> Unit, canSearch: Boolean, button: @Composable () -> Unit, chips: @Composable () -> Unit) {
    Column(Modifier.padding(bottom = Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        if (canSearch) InkField(
            stringResource(Res.string.search), filter.search, { onFilter(filter.copy(search = it)) }, leading = AppIcons.Search,
            trailing = {
                Row {
                    if (filter.search.isNotEmpty()) IconButton({ onFilter(filter.copy(search = "")) }) { Icon(AppIcons.Close, stringResource(Res.string.clear_search)) }
                    button()
                }
            },
        )
        ChipRow {
            chips()
            if (canSearch) listOf(null to Res.string.all, EntryKind.Expense to Res.string.expenses, EntryKind.Income to Res.string.income, EntryKind.Transfer to Res.string.transfers)
                .forEach { (value, label) -> InkChip(filter.kind == value, stringResource(label), { onFilter(filter.copy(kind = value)) }, color = value?.color, icon = value?.icon) }
        }
    }
}

/** Something the list is limited to. Pressing it takes the limit away. */
@Composable
fun FilterChip(name: String, onRemove: () -> Unit) {
    val label = stringResource(Res.string.remove_filter, name)
    InkChip(true, name, onRemove, Modifier.semantics { contentDescription = label }, trailing = AppIcons.Close, role = Role.Button)
}
