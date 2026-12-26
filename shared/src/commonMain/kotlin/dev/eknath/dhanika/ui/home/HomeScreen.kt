package dev.eknath.dhanika.ui.home

import dev.eknath.dhanika.designsystem.highlightPast
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import dev.eknath.dhanika.ui.SpentSheet
import dev.eknath.components.SheetFor
import kotlin.math.absoluteValue
import dev.eknath.dhanika.data.WeekSummary
import dev.eknath.dhanika.ui.periodName
import dev.eknath.dhanika.util.Period
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import dev.eknath.dhanika.ui.ConfirmDialog
import dev.eknath.components.SheetWhile
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.state.ContentState
import dev.eknath.components.Scene
import dev.eknath.dhanika.designsystem.bottomRoom
import dev.eknath.components.RollingNumber
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.CategorySpend
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.MonthSummary
import dev.eknath.dhanika.data.Repeat
import dev.eknath.dhanika.data.RepeatRow
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.components.Meter
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.components.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.state.asContent
import dev.eknath.state.stateFor
import dev.eknath.dhanika.ui.AccountFilter
import dev.eknath.dhanika.ui.sheet.SyncButton
import dev.eknath.dhanika.ui.AccountFilterChip
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.EntryLine
import dev.eknath.dhanika.ui.SpentRow
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.ui.repeats.Due
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.util.currentDay
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

data class HomeData(val day: LocalDate, val month: MonthSummary, val spending: List<CategorySpend>, val recent: List<EntryRow>, val account: Long? = null, val due: List<RepeatRow> = emptyList(), val week: WeekSummary? = null) {
    val perDayMinor: Long? = month.perDayMinor(day)

    /** Something was added, or one account is looked at. Before that there is nothing to filter and no amount worth showing. */
    val started: Boolean = recent.isNotEmpty() || account != null

    /** A limit covers all accounts, so one is only asked for when they are all shown. */
    val asksForLimit: Boolean = month.limitMinor == null && account == null
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val ledger: Ledger, accounts: AccountFilter) : ViewModel() {
    val state = combine(currentDay(), ledger.monthStart, accounts.chosen) { day, start, account -> Triple(day, Period.of(day, start), account?.id) }.flatMapLatest { (day, now, account) ->
        combine(ledger.summary(now, account), ledger.spending(now, account), ledger.recent(6, account), ledger.repeats, ledger.thisWeek()) { month, spending, recent, repeats, week ->
            val due = repeats.filter { (repeat) -> !repeat.addsItself && repeat.nextDay <= day && (account == null || repeat.accountId == account || repeat.toAccountId == account) }
            HomeData(day, month, spending.filter { it.spentMinor > 0 }, recent, account, due, week.takeIf { account == null })
        }
    }.asContent().stateFor(viewModelScope)

    fun settle(repeat: Repeat, adds: Boolean, onFail: () -> Unit) = write(onFail) { ledger.settle(repeat, adds) }
}

@Composable
fun HomeScreen(onAdd: () -> Unit, onOpen: (Long) -> Unit, onSeeAll: () -> Unit, onBudget: () -> Unit, onSettings: (() -> Unit)?, onSheet: () -> Unit, onEndDemo: (() -> Unit)? = null) {
    val model = koinViewModel<HomeViewModel>()
    val fail = rememberFail()
    val state by model.state.collectAsStateWithLifecycle()
    val wide = LocalWindowWidth.current == WindowWidth.Expanded
    Page(maxWidth = if (wide) 1080 else 640) {
        ScreenTitle(stringResource(Res.string.home), actions = {
            SyncButton(onSheet)
            if (onSettings != null) IconButton(onSettings) { Icon(AppIcons.Settings, stringResource(Res.string.settings)) }
        })
        val shown = (state as? ContentState.Content<HomeData>)?.data
        if (shown?.started == true) AccountFilterChip(Modifier.padding(bottom = Space.m))
        ContentHost(state) { data ->
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = bottomRoom), verticalArrangement = Arrangement.spacedBy(Space.xl)) {
                if (onEndDemo != null) DemoCard(onEndDemo)
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xxl)) {
                        Column(Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(Space.xl)) { MonthFigure(data, onBudget); Due(data.due) { it, adds -> model.settle(it, adds, fail) }; Spending(data, onOpen) }
                        Column(Modifier.weight(1f)) { Recent(data, onAdd, onOpen, onSeeAll) }
                    }
                } else {
                    MonthFigure(data, onBudget)
                    Due(data.due) { it, adds -> model.settle(it, adds, fail) }
                    Spending(data, onOpen)
                    Column { Recent(data, onAdd, onOpen, onSeeAll) }
                }
            }
        }
    }
}

/** Says that nothing here is real, and starts with one's own money. */
@Composable
private fun DemoCard(onEnd: () -> Unit) {
    var asks by rememberSaveable { mutableStateOf(false) }
    Panel {
        SectionTitle(stringResource(Res.string.demo))
        Text(stringResource(Res.string.demo_text), style = MaterialTheme.typography.bodyMedium)
        PressButton(stringResource(Res.string.demo_end), { asks = true }, look = PressLook.Soft)
    }
    SheetWhile(asks) {
        ConfirmDialog(
            stringResource(Res.string.demo_end_title), stringResource(Res.string.demo_end_text), stringResource(Res.string.demo_end), stringResource(Res.string.cancel),
            onConfirm = { asks = false; onEnd() }, onClose = { asks = false },
        )
    }
}

@Composable
private fun MonthFigure(data: HomeData, onBudget: () -> Unit) {
    val month = data.month
    val name = periodName(month.month)
    val left = month.leftMinor
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        val over = left != null && left < 0
        val limit = month.limitMinor
        if (data.started || limit != null) { // a large zero says nothing to someone who has not begun
            Text(
                stringResource(if (left == null) Res.string.spent_in else if (over) Res.string.over_limit else Res.string.left_to_spend, name),
                style = MaterialTheme.typography.bodyLarge, color = quiet,
            )
            RollingNumber(
                money(if (left == null) month.spentMinor else if (over) -left else left),
                style = MaterialTheme.typography.displayLarge.forMoney()
                    .copy(color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground),
            )
        }
        if (data.asksForLimit) {
            Panel {
                SectionTitle(stringResource(Res.string.welcome_limit))
                Text(stringResource(Res.string.welcome_limit_text), style = MaterialTheme.typography.bodyMedium)
                PressButton(stringResource(Res.string.set_limit), onBudget, look = PressLook.Soft) // adding stays the main action
            }
        }
        if (limit != null) {
            Column(
                Modifier.highlightPast().clip(MaterialTheme.shapes.small).clickable(onClickLabel = stringResource(Res.string.open_budget), role = Role.Button, onClick = onBudget).padding(horizontal = Space.s, vertical = Space.xs),
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                Meter(if (limit == 0L) 2f else month.spentMinor.toFloat() / limit, mark = month.passed(data.day), markLabel = stringResource(Res.string.today))
                Text(stringResource(Res.string.spent_of, money(month.spentMinor), money(limit)), style = MaterialTheme.typography.bodyMedium)
            }
            data.week?.leftMinor?.let { week ->
                Text(
                    stringResource(if (week < 0) Res.string.week_over else Res.string.week_left, money(week.absoluteValue / 100 * 100)),
                    style = MaterialTheme.typography.titleSmall, color = if (week < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
                )
            }
            data.perDayMinor?.let { Text(stringResource(Res.string.per_day, money(it / 100 * 100)), style = MaterialTheme.typography.bodyMedium, color = quiet) }
        }
        if (month.earnedMinor > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                Text(stringResource(Res.string.received), style = MaterialTheme.typography.bodyMedium, color = quiet)
                MoneyText(money(month.earnedMinor), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@Composable
private fun Spending(data: HomeData, onOpen: (Long) -> Unit) {
    var looksAt by rememberSaveable { mutableStateOf<Long?>(null) }
    if (data.spending.isEmpty()) return
    Panel {
        SectionTitle(stringResource(Res.string.where_it_went))
        data.spending.take(5).forEach { SpentRow(it.name, it.spentMinor, it.color, data.month.spentMinor, it.icon) { looksAt = it.id } }
    }
    SheetFor(looksAt?.let { id -> data.spending.find { it.id == id } }) { SpentSheet(it, data.month.month, data.account, onOpen = { row -> looksAt = null; onOpen(row) }, onClose = { looksAt = null }) }
}

@Composable
private fun Recent(data: HomeData, onAdd: () -> Unit, onOpen: (Long) -> Unit, onSeeAll: () -> Unit) {
    if (data.recent.isEmpty() && data.account != null) {
        EmptyMessage(stringResource(Res.string.account_empty), "", scene = Scene.Receipt)
        return
    }
    if (data.recent.isEmpty()) {
        EmptyMessage(stringResource(Res.string.home_empty), stringResource(Res.string.home_empty_text), scene = Scene.Receipt, action = stringResource(Res.string.add_first), onAction = onAdd)
        return
    }
    SectionTitle(stringResource(Res.string.recent)) { TextButton(onSeeAll) { Text(stringResource(Res.string.see_all)) } }
    data.recent.forEach { row -> EntryLine(row, showDay = true, inAccount = data.account) { onOpen(row.entry.id) } }
}
