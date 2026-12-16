package dev.eknath.dhanika.ui.transactions

import dev.eknath.dhanika.ui.color
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import dev.eknath.dhanika.ui.icon
import dev.eknath.dhanika.ui.entry.EntryDetail
import dev.eknath.dhanika.ui.LocalLeaving
import org.koin.compose.koinInject
import dev.eknath.dhanika.ui.SheetTitle
import dev.eknath.dhanika.ui.Choices
import dev.eknath.dhanika.ui.AccountFilter
import dev.eknath.dhanika.data.Account
import dev.eknath.components.SheetWhile
import dev.eknath.components.Sheet
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.LocalContentColor
import dev.eknath.state.ContentState
import dev.eknath.components.Scene
import dev.eknath.dhanika.ui.EntryItem
import dev.eknath.components.InkField
import dev.eknath.dhanika.designsystem.bottomRoom
import dev.eknath.components.InkChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.dhanika.data.EntryKind
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateOf
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.util.Period
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.EntryRoute
import dev.eknath.dhanika.ui.entry.EntryScreen
import dev.eknath.dhanika.ui.periodName
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Where the list leads to. */
class TransactionsActions(val onAdd: () -> Unit, val onCopy: (id: Long) -> Unit, val onAnalyse: (Period) -> Unit)

/** A list. On a wide window the details open beside it, and the form in their place. Otherwise [onOpen] shows it as its own screen. */
@Composable
fun TransactionsScreen(to: TransactionsActions, onOpen: (Long) -> Unit) {
    if (LocalWindowWidth.current != WindowWidth.Expanded) {
        PeriodPane(selected = 0, to, onOpen)
        return
    }
    var selected by rememberSaveable { mutableLongStateOf(0) }
    var edits by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableIntStateOf(0) } // a new form each time, also for the same transaction
    val leaving = LocalLeaving.current
    Row {
        Box(Modifier.weight(1f)) { PeriodPane(selected, to) { leaving.leave { selected = it; edits = false } } }
        VerticalDivider()
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (selected == 0L) {
                EmptyMessage(stringResource(Res.string.pick_one), stringResource(Res.string.pick_one_text), scene = Scene.Press)
            } else if (edits) {
                key(opened) { EntryScreen(EntryRoute(selected), onClose = { edits = false }, modelKey = "pane-$opened", beside = true) }
            } else {
                key(selected) { EntryDetail(selected, onEdit = { opened++; edits = true }, onCopy = { to.onCopy(selected) }, onOpen = { selected = it }, onClose = { selected = 0 }, beside = true) }
            }
        }
    }
}

@Composable
private fun PeriodPane(selected: Long, to: TransactionsActions, onOpen: (Long) -> Unit) {
    val model = koinViewModel<TransactionsViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    val period by model.period.collectAsStateWithLifecycle(remember { Period.of(today()) })
    val search by model.search.collectAsStateWithLifecycle()
    val kind by model.kind.collectAsStateWithLifecycle(null)
    var picksTime by rememberSaveable { mutableStateOf(false) }
    val accounts = koinInject<AccountFilter>()
    val account by accounts.chosen.collectAsStateWithLifecycle(null)
    val showsMonth = period.month == null || period.startsOn != 1
    val name = periodName(period)

    val shown = (state as? ContentState.Content<TransactionsData>)?.data
    Page {
        if (shown?.noneYet == true) {
            ScreenTitle(stringResource(Res.string.transactions))
            EmptyMessage(stringResource(Res.string.home_empty), stringResource(Res.string.home_empty_text), scene = Scene.Receipt, action = stringResource(Res.string.add_first), onAction = to.onAdd)
            return@Page
        }
        ScreenTitle(name, menu = stringResource(Res.string.pick_period) to { picksTime = true }, actions = {
            IconButton({ model.show(period.earlier()) }) { Icon(AppIcons.Previous, stringResource(Res.string.earlier)) }
            IconButton({ model.show(period.later()) }) { Icon(AppIcons.Next, stringResource(Res.string.later)) }
            IconButton({ to.onAnalyse(period) }) { Icon(AppIcons.Chart, stringResource(Res.string.analysis)) }
        })
        ContentHost(state) { data ->
            val list = rememberLazyListState()
            Box {
                LazyColumn(state = list, contentPadding = PaddingValues(bottom = bottomRoom)) {
                    if (!data.emptyTime || account != null) item(key = "filters") { Filters(search, model::search, kind, model::show, accounts, account, canSearch = !data.emptyTime) }
                    if (data.list.groups.isEmpty()) item(key = "empty") {
                        if (data.list.filtered && !data.emptyTime) EmptyMessage(stringResource(Res.string.no_match), stringResource(Res.string.no_match_text), scene = Scene.Search)
                        else EmptyMessage(stringResource(Res.string.month_empty, name), stringResource(Res.string.month_empty_text), scene = Scene.Receipt)
                    }
                    days(data.list.groups, showsMonth) { row -> EntryItem(row, showDay = false, selected = row.entry.id == selected, inAccount = data.account) { onOpen(row.entry.id) } }
                }
                PinnedDay(list, data.list.groups, showsMonth)
            }
        }
    }
    SheetWhile(picksTime) { PeriodSheet(period, onPick = { picksTime = false; model.show(it) }, onClose = { picksTime = false }) }
}

/** Search, and the types below it. With more than one account a button picks one, which then shows as a chip that removes it. */
@Composable
private fun Filters(
    search: String, onSearch: (String) -> Unit, kind: EntryKind?, onKind: (EntryKind?) -> Unit, accounts: AccountFilter, account: Account?, canSearch: Boolean,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val all by accounts.accounts.collectAsStateWithLifecycle(emptyList())
    Column(Modifier.padding(bottom = Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        if (canSearch) InkField(
            stringResource(Res.string.search), search, onSearch, leading = AppIcons.Search,
            trailing = {
                Row {
                    if (search.isNotEmpty()) IconButton({ onSearch("") }) { Icon(AppIcons.Close, stringResource(Res.string.clear_search)) }
                    if (all.size > 1) IconButton({ open = true }) {
                        Icon(AppIcons.Accounts, stringResource(Res.string.pick_account), tint = if (account == null) LocalContentColor.current else MaterialTheme.colorScheme.primary)
                    }
                }
            },
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            if (account != null) {
                val label = stringResource(Res.string.remove_filter, account.name)
                InkChip(true, account.name, { accounts.choose(null) }, Modifier.semantics { contentDescription = label }, trailing = AppIcons.Close, role = Role.Button)
            }
            if (canSearch) listOf(null to Res.string.all, EntryKind.Expense to Res.string.expenses, EntryKind.Income to Res.string.income, EntryKind.Transfer to Res.string.transfers)
                .forEach { (value, label) -> InkChip(kind == value, stringResource(label), { onKind(value) }, color = value?.color, icon = value?.icon) }
        }
    }
    SheetWhile(open) {
        Sheet({ open = false }) {
            SheetTitle(stringResource(Res.string.pick_account))
            Choices("", listOf(null to stringResource(Res.string.all_accounts)) + all.map { it.id to it.name }, account?.id) { accounts.choose(it); open = false }
        }
    }
}
