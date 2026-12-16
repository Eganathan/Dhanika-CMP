package dev.eknath.dhanika.ui.transactions

import dev.eknath.state.ContentState
import dev.eknath.components.Scene
import dev.eknath.dhanika.ui.EntryItem
import dev.eknath.components.InkField
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import dev.eknath.components.LocalCalm
import dev.eknath.dhanika.designsystem.bottomRoom
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.fillMaxSize
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.components.RollingNumber
import dev.eknath.components.SlidePicker
import dev.eknath.components.InkChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Bar
import dev.eknath.dhanika.designsystem.Bars
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.ui.Figure
import dev.eknath.dhanika.ui.SpentRow
import dev.eknath.dhanika.util.Period
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.stringArrayResource
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.dayName
import dev.eknath.dhanika.ui.EntryRoute
import dev.eknath.dhanika.ui.entry.EntryScreen
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.periodName
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.*
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** A list. On a wide window the form opens beside it, otherwise [onOpen] shows it as its own screen. */
@Composable
fun TransactionsScreen(onAdd: () -> Unit, onOpen: (Long) -> Unit) {
    if (LocalWindowWidth.current != WindowWidth.Expanded) {
        PeriodPane(selected = 0, onAdd, onOpen)
        return
    }
    var selected by rememberSaveable { mutableLongStateOf(0) }
    var opened by rememberSaveable { mutableIntStateOf(0) } // a new form each time, also for the same transaction
    Row {
        Box(Modifier.weight(1f)) { PeriodPane(selected, onAdd) { selected = it; opened++ } }
        VerticalDivider()
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (selected == 0L) {
                EmptyMessage(stringResource(Res.string.pick_one), stringResource(Res.string.pick_one_text), scene = Scene.Press)
            } else {
                key(opened) { EntryScreen(EntryRoute(selected), onClose = { selected = 0 }, modelKey = "pane-$opened", beside = true) }
            }
        }
    }
}

@Composable
private fun PeriodPane(selected: Long, onAdd: () -> Unit, onOpen: (Long) -> Unit) {
    val model = koinViewModel<TransactionsViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    val now = today().yearMonth
    val period by model.period.collectAsStateWithLifecycle(Period(now))
    val search by model.search.collectAsStateWithLifecycle()
    val kind by model.kind.collectAsStateWithLifecycle(null)
    var showsTotals by rememberSaveable { mutableStateOf(false) }
    val name = periodName(period, now)

    val shown = (state as? ContentState.Content<TransactionsData>)?.data
    Page {
        if (shown?.noneYet == true) {
            ScreenTitle(stringResource(Res.string.transactions))
            EmptyMessage(stringResource(Res.string.home_empty), stringResource(Res.string.home_empty_text), scene = Scene.Receipt, action = stringResource(Res.string.add_first), onAction = onAdd)
            return@Page
        }
        ScreenTitle(name, actions = {
            IconButton({ model.show(period.earlier()) }) { Icon(AppIcons.Previous, stringResource(Res.string.earlier)) }
            IconButton({ model.show(period.later()) }) { Icon(AppIcons.Next, stringResource(Res.string.later)) }
        })
        PeriodChips(period, now, model::show)
        SlidePicker(listOf(false to stringResource(Res.string.list), true to stringResource(Res.string.summary)), showsTotals, { showsTotals = it }, Modifier.padding(vertical = Space.s))
        ContentHost(state) { data ->
            val calm = LocalCalm.current
            AnimatedContent(showsTotals, Modifier.fillMaxSize(), transitionSpec = {
                if (calm) return@AnimatedContent EnterTransition.None togetherWith ExitTransition.None
                val way = if (targetState) 1 else -1
                (slideInHorizontally { it / 4 * way } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 * way } + fadeOut())
            }) { totals -> if (totals) {
                TotalsPane(data.totals, period, now, name, model::show)
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = bottomRoom)) {
                    if (!data.emptyTime) item(key = "filters") { Filters(search, model::search, kind, model::show) }
                    if (data.list.groups.isEmpty()) item(key = "empty") {
                        if (data.list.filtered && !data.emptyTime) EmptyMessage(stringResource(Res.string.no_match), stringResource(Res.string.no_match_text), scene = Scene.Search)
                        else EmptyMessage(stringResource(Res.string.month_empty, name), stringResource(Res.string.month_empty_text), scene = Scene.Receipt)
                    }
                    data.list.groups.forEach { group ->
                        item(key = "day-${group.day}", contentType = "day") {
                            SectionTitle(dayName(group.day), Modifier.animateItem().padding(top = Space.m)) {
                                if (group.spentMinor > 0) {
                                    MoneyText(money(group.spentMinor), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        items(group.rows, key = { it.entry.id }, contentType = { "entry" }) { row ->
                            EntryItem(row, showDay = false, Modifier.animateItem(), selected = row.entry.id == selected, inAccount = data.account) { onOpen(row.entry.id) }
                        }
                    }
                }
            } }
        }
    }
}

@Composable
private fun Filters(search: String, onSearch: (String) -> Unit, kind: EntryKind?, onKind: (EntryKind?) -> Unit) {
    Column {
        InkField(
            stringResource(Res.string.search), search, onSearch, leading = AppIcons.Search,
            trailing = { if (search.isNotEmpty()) IconButton({ onSearch("") }) { Icon(AppIcons.Close, stringResource(Res.string.clear_search)) } },
        )
        Row(Modifier.padding(top = Space.s).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            listOf(null to Res.string.all, EntryKind.Expense to Res.string.expenses, EntryKind.Income to Res.string.income, EntryKind.Transfer to Res.string.transfers).forEach { (value, label) ->
                InkChip(kind == value, stringResource(label), { onKind(value) })
            }
        }
    }
}

@Composable
private fun TotalsPane(totals: Totals, period: Period, now: YearMonth, name: String, onPick: (Period) -> Unit) {
    if (totals.spentMinor == 0L && totals.receivedMinor == 0L) {
        EmptyMessage(stringResource(Res.string.month_empty, name), stringResource(Res.string.month_empty_text), scene = Scene.Receipt)
        return
    }
    val months = stringArrayResource(Res.array.months)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(top = Space.s, bottom = bottomRoom), verticalArrangement = Arrangement.spacedBy(Space.xl)) {
        Column {
            Text(stringResource(Res.string.spent), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            RollingNumber(money(totals.spentMinor), MaterialTheme.typography.displayMedium.forMoney().copy(color = MaterialTheme.colorScheme.onBackground))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
            Figure(stringResource(Res.string.received), money(totals.receivedMinor), MaterialTheme.colorScheme.tertiary)
            val kept = totals.receivedMinor - totals.spentMinor
            Figure(stringResource(Res.string.difference), money(kept), if (kept < 0) MaterialTheme.colorScheme.error else Color.Unspecified)
        }
        if (period.month == null && totals.spentMinor > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                SectionTitle(stringResource(Res.string.month_by_month))
                Bars(totals.byMonth.mapIndexed { index, minor ->
                    val month = months.getOrElse(index) { "" }
                    Bar(minor.toFloat(), month.take(1), "$month ${money(minor)}") { onPick(Period(period.year, index + 1)) }
                })
            }
        }
        if (totals.byCategory.isNotEmpty()) Panel {
            SectionTitle(stringResource(Res.string.where_it_went))
            totals.byCategory.forEach { SpentRow(it.name, it.minor, it.color, totals.spentMinor) }
        }
    }
}
