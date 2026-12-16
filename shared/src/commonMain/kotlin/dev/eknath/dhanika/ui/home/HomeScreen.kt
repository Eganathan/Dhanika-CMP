package dev.eknath.dhanika.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.CategorySpend
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.MonthSummary
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.dhanika.designsystem.Meter
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.dhanika.state.asContent
import dev.eknath.dhanika.state.stateFor
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.EntryLine
import dev.eknath.dhanika.ui.dotColor
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.monthName
import dev.eknath.dhanika.util.currentDay
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

data class HomeData(val day: LocalDate, val month: MonthSummary, val spending: List<CategorySpend>, val recent: List<EntryRow>) {
    /** What can be spent each day from today to the end of the month. Null without a limit or over it. */
    val perDayMinor: Long? = month.leftMinor?.takeIf { it > 0 }?.let { it / (day.yearMonth.numberOfDays - day.day + 1) }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(ledger: Ledger) : ViewModel() {
    val state = currentDay().flatMapLatest { day ->
        combine(ledger.summary(day.yearMonth), ledger.spending(day.yearMonth), ledger.recent(6)) { month, spending, recent ->
            HomeData(day, month, spending.filter { it.spentMinor > 0 }, recent)
        }
    }.asContent().stateFor(viewModelScope)
}

@Composable
fun HomeScreen(onAdd: () -> Unit, onOpen: (Long) -> Unit, onSeeAll: () -> Unit, onBudget: () -> Unit, onSettings: () -> Unit) {
    val state by koinViewModel<HomeViewModel>().state.collectAsStateWithLifecycle()
    val wide = LocalWindowWidth.current == WindowWidth.Expanded
    Page(maxWidth = if (wide) 1080 else 640) {
        ScreenTitle(stringResource(Res.string.home), actions = {
            IconButton(onSettings) { Icon(AppIcons.Settings, stringResource(Res.string.settings)) }
        })
        ContentHost(state) { data ->
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(Space.xl)) {
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xxl)) {
                        Column(Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(Space.xl)) { MonthFigure(data, onBudget); Spending(data) }
                        Column(Modifier.weight(1f)) { Recent(data, onAdd, onOpen, onSeeAll) }
                    }
                } else {
                    MonthFigure(data, onBudget)
                    Spending(data)
                    Column { Recent(data, onAdd, onOpen, onSeeAll) }
                }
            }
        }
    }
}

@Composable
private fun MonthFigure(data: HomeData, onBudget: () -> Unit) {
    val month = data.month
    val name = monthName(month.month, data.day.yearMonth)
    val left = month.leftMinor
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        val over = left != null && left < 0
        Text(
            stringResource(if (left == null) Res.string.spent_in else if (over) Res.string.over_limit else Res.string.left_to_spend, name),
            style = MaterialTheme.typography.bodyLarge, color = quiet,
        )
        BasicText(
            money(if (left == null) month.spentMinor else if (over) -left else left),
            style = MaterialTheme.typography.displayLarge.forMoney()
                .copy(color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 56.sp),
        )
        val limit = month.limitMinor
        if (limit == null) {
            TextButton(onBudget) { Text(stringResource(Res.string.set_limit)) }
        } else {
            Meter(if (limit == 0L) 2f else month.spentMinor.toFloat() / limit)
            Text(stringResource(Res.string.spent_of, money(month.spentMinor), money(limit)), style = MaterialTheme.typography.bodyMedium)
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
private fun Spending(data: HomeData) {
    if (data.spending.isEmpty()) return
    Panel {
        SectionTitle(stringResource(Res.string.where_it_went))
        data.spending.take(5).forEach { item ->
            Column(Modifier.padding(vertical = Space.xs), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    MoneyText(money(item.spentMinor), style = MaterialTheme.typography.titleSmall)
                }
                Meter(item.spentMinor.toFloat() / data.month.spentMinor, color = dotColor(item.color))
            }
        }
    }
}

@Composable
private fun Recent(data: HomeData, onAdd: () -> Unit, onOpen: (Long) -> Unit, onSeeAll: () -> Unit) {
    if (data.recent.isEmpty()) {
        EmptyMessage(stringResource(Res.string.home_empty), stringResource(Res.string.home_empty_text), action = stringResource(Res.string.add_first), onAction = onAdd)
        return
    }
    SectionTitle(stringResource(Res.string.recent)) { TextButton(onSeeAll) { Text(stringResource(Res.string.see_all)) } }
    data.recent.forEach { row -> EntryLine(row, showDay = true) { onOpen(row.entry.id) } }
}
