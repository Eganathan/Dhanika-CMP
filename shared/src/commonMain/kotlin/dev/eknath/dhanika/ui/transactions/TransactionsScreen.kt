package dev.eknath.dhanika.ui.transactions

import dev.eknath.dhanika.designsystem.LocalCrumbs
import dev.eknath.components.PaneLayout
import androidx.compose.runtime.CompositionLocalProvider
import dev.eknath.dhanika.ui.entry.EntryDetail
import dev.eknath.dhanika.ui.LocalLeaving
import org.koin.compose.koinInject
import dev.eknath.dhanika.ui.SheetTitle
import dev.eknath.dhanika.ui.Choices
import dev.eknath.dhanika.ui.AccountFilter
import dev.eknath.dhanika.data.Account
import dev.eknath.components.SheetWhile
import dev.eknath.components.Sheet
import androidx.compose.material3.LocalContentColor
import dev.eknath.state.ContentState
import dev.eknath.components.Scene
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.util.Period
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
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
    if (LocalWindowWidth.current == WindowWidth.Compact) {
        PeriodPane(selected = 0, to, onOpen)
        return
    }
    var selected by rememberSaveable { mutableLongStateOf(0) }
    var edits by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableIntStateOf(0) } // a new form each time, also for the same transaction
    val leaving = LocalLeaving.current
    // Held as values, so a pane that is sliding away still shows what it did.
    val id = selected
    val form = opened
    PaneLayout(
        list = { PeriodPane(selected, to) { leaving.leave { selected = it; edits = false } } },
        detail = if (id == 0L) null else {
            {
                CompositionLocalProvider(LocalCrumbs provides null) {
                    key(id) { EntryDetail(id, onEdit = { opened++; edits = true }, onCopy = { to.onCopy(id) }, onOpen = { selected = it; edits = false }, onClose = { selected = 0; edits = false }, beside = true) }
                }
            }
        },
        extra = if (id == 0L || !edits) null else {
            {
                CompositionLocalProvider(LocalCrumbs provides null) {
                    key(form) { EntryScreen(EntryRoute(id), onClose = { edits = false }, modelKey = "pane-$form", beside = true) }
                }
            }
        },
        placeholder = { EmptyMessage(stringResource(Res.string.pick_one), stringResource(Res.string.pick_one_text), scene = Scene.Press) },
    )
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
            TransactionList(
                data.rows, ListFilter(search, kind), model::find, period, period.startsOn, onOpen, selected = selected, inAccount = data.account, narrowed = account != null, week = data.week,
                emptyTitle = stringResource(Res.string.month_empty, name), emptyText = stringResource(Res.string.month_empty_text),
                button = { AccountButton(accounts, account) }, chips = { account?.let { FilterChip(it.name) { accounts.choose(null) } } },
            )
        }
    }
    SheetWhile(picksTime) { PeriodSheet(period, onPick = { picksTime = false; model.show(it) }, onClose = { picksTime = false }) }
}

/** Limits the list to one account. Only there with more than one. */
@Composable
private fun AccountButton(accounts: AccountFilter, account: Account?) {
    var open by rememberSaveable { mutableStateOf(false) }
    val all by accounts.accounts.collectAsStateWithLifecycle(emptyList())
    if (all.size < 2) return
    IconButton({ open = true }) { Icon(AppIcons.Accounts, stringResource(Res.string.pick_account), tint = if (account == null) LocalContentColor.current else MaterialTheme.colorScheme.primary) }
    SheetWhile(open) {
        Sheet({ open = false }) {
            SheetTitle(stringResource(Res.string.pick_account))
            Choices("", listOf(null to stringResource(Res.string.all_accounts)) + all.map { it.id to it.name }, account?.id) { accounts.choose(it); open = false }
        }
    }
}
