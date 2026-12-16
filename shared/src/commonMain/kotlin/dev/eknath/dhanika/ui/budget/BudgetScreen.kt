package dev.eknath.dhanika.ui.budget

import dev.eknath.dhanika.designsystem.bottomRoom
import dev.eknath.components.SheetFor
import dev.eknath.components.PressButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.CategorySpend
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.MonthSummary
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Ring
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Slice
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.dhanika.state.asContent
import dev.eknath.dhanika.state.stateFor
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.LimitDialog
import dev.eknath.dhanika.ui.dotColor
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.monthName
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.util.currentDay
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

data class BudgetData(val day: LocalDate, val month: MonthSummary, val categories: List<CategorySpend>) {
    /** True when a bigger part of the limit is used than of the month. */
    val tooFast: Boolean = month.limitMinor?.let { month.spentMinor.toDouble() / it > day.day.toDouble() / day.yearMonth.numberOfDays } ?: false
}

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetViewModel(private val ledger: Ledger) : ViewModel() {
    val state = currentDay().flatMapLatest { day ->
        combine(ledger.summary(day.yearMonth), ledger.spending(day.yearMonth)) { month, categories -> BudgetData(day, month, categories) }
    }.asContent().stateFor(viewModelScope)

    fun setTotal(limitMinor: Long?, onFail: () -> Unit) = write(onFail) { ledger.change { it.copy(monthlyLimitMinor = limitMinor) } }
    fun setCategory(id: Long, limitMinor: Long?, onFail: () -> Unit) = write(onFail) { ledger.setCategoryLimit(id, limitMinor) }
}

private const val TOTAL = 0L

@Composable
fun BudgetScreen() {
    val model = koinViewModel<BudgetViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<Long?>(null) } // a category, or TOTAL
    val fail = rememberFail()
    val wide = LocalWindowWidth.current == WindowWidth.Expanded
    Page(maxWidth = if (wide) 1080 else 640) {
        ScreenTitle(stringResource(Res.string.budget))
        ContentHost(state) { data ->
            val (limited, free) = data.categories.partition { it.limitMinor != null }
            val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xxl)) {
                if (wide) Box(Modifier.weight(1f).padding(top = Space.xl)) { MonthRing(data) { editing = TOTAL } }
                LazyVerticalGrid(
                    GridCells.Adaptive(150.dp), Modifier.weight(1.2f), contentPadding = PaddingValues(bottom = bottomRoom),
                    verticalArrangement = Arrangement.spacedBy(Space.m), horizontalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    if (!wide) item(span = full) { MonthRing(data) { editing = TOTAL } }
                    if (limited.isNotEmpty()) {
                        item(span = full) { SectionTitle(stringResource(Res.string.category_limits), Modifier.padding(top = Space.m)) }
                        items(limited, key = { it.id }) { LimitCard(it) { editing = it.id } }
                    }
                    if (free.isNotEmpty()) {
                        item(span = full) { SectionTitle(stringResource(Res.string.without_limit), Modifier.padding(top = Space.m)) }
                        items(free, key = { it.id }, span = { full() }) {
                            ListRow(it.name, money(it.spentMinor), dot = dotColor(it.color), onClick = { editing = it.id }) {
                                Text(stringResource(Res.string.set_a_limit), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            SheetFor(editing) { id ->
                val category = data.categories.find { it.id == id }
                LimitDialog(
                    title = category?.name ?: stringResource(Res.string.monthly_limit),
                    current = if (id == TOTAL) data.month.limitMinor else category?.limitMinor,
                    onSave = { if (id == TOTAL) model.setTotal(it, fail) else model.setCategory(id, it, fail) },
                    onClose = { editing = null },
                )
            }
        }
    }
}

/** The month as one ring: each category takes its part of the limit, and the empty part is what is left. */
@Composable
private fun MonthRing(data: BudgetData, onChange: () -> Unit) {
    val month = data.month
    val left = month.leftMinor
    val over = left != null && left < 0
    val whole = (month.limitMinor ?: month.spentMinor).coerceAtLeast(1).toFloat()
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Ring(data.categories.filter { it.spentMinor > 0 }.map { Slice(it.spentMinor / whole, dotColor(it.color)) }, Modifier.size(264.dp), width = 22.dp) {
            Column(Modifier.widthIn(max = 190.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(monthName(month.month, data.day.yearMonth), style = MaterialTheme.typography.bodyMedium, color = quiet)
                BasicText(
                    money(if (left == null) month.spentMinor else if (over) -left else left),
                    style = MaterialTheme.typography.displaySmall.forMoney()
                        .copy(color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 34.sp),
                )
                Text(stringResource(if (left == null) Res.string.budget_no_limit else if (over) Res.string.budget_over else Res.string.budget_left), style = MaterialTheme.typography.bodyMedium, color = quiet)
            }
        }
        val limit = month.limitMinor
        if (limit == null) {
            Text(stringResource(Res.string.limit_hint), style = MaterialTheme.typography.bodyMedium, color = quiet, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 320.dp))
            PressButton(stringResource(Res.string.set_limit), onChange)
        } else {
            Text(stringResource(Res.string.spent_of, money(month.spentMinor), money(limit)), style = MaterialTheme.typography.titleMedium)
            val days = month.daysLeft(data.day)
            month.perDayMinor(data.day)?.let {
                val count = if (days == 1) stringResource(Res.string.one_day) else stringResource(Res.string.day_count, days)
                Text(stringResource(Res.string.days_left, count, money(it / 100 * 100)), style = MaterialTheme.typography.bodyMedium, color = quiet)
            }
            if (!over) Text(
                stringResource(if (data.tooFast) Res.string.pace_fast else Res.string.pace_ok),
                style = MaterialTheme.typography.labelLarge,
                color = if (data.tooFast) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
            )
            TextButton(onChange) { Text(stringResource(Res.string.change)) }
        }
    }
}

@Composable
private fun LimitCard(item: CategorySpend, onClick: () -> Unit) {
    val limit = item.limitMinor ?: return
    val used = item.spentMinor.toFloat() / limit
    val over = item.spentMinor > limit
    val color = if (over) MaterialTheme.colorScheme.error else dotColor(item.color)
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.clickable(onClick = onClick).padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                Ring(listOf(Slice(used.coerceAtMost(1f), color)), Modifier.size(52.dp), width = 6.dp) {
                    Text("${(used * 100).toInt().coerceAtMost(999)}%", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            MoneyText(
                if (over) stringResource(Res.string.over_by, money(item.spentMinor - limit)) else stringResource(Res.string.left, money(limit - item.spentMinor)),
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(stringResource(Res.string.spent_of, money(item.spentMinor), money(limit)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
