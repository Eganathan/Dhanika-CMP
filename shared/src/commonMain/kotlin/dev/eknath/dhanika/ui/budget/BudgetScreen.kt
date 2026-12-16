package dev.eknath.dhanika.ui.budget

import dev.eknath.dhanika.ui.SpentSheet
import dev.eknath.dhanika.ui.RingPart
import dev.eknath.dhanika.ui.PartsRing
import kotlinx.coroutines.flow.filterNotNull
import org.koin.core.parameter.parametersOf
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.state.ContentState
import dev.eknath.state.Answer
import dev.eknath.dhanika.data.Budget
import kotlinx.coroutines.flow.map
import dev.eknath.dhanika.ui.categories.CategorySheet
import dev.eknath.dhanika.ui.categories.CategoryForm
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.components.SheetWhile
import dev.eknath.dhanika.ui.periodName
import dev.eknath.dhanika.util.Period
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.Icon
import dev.eknath.dhanika.ui.vector
import dev.eknath.state.compose.submit
import dev.eknath.dhanika.ui.LimitForm
import dev.eknath.dhanika.ui.LimitSheet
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
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Ring
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Slice
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.state.asContent
import dev.eknath.state.stateFor
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.dotColor
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.util.currentDay
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

data class BudgetData(val day: LocalDate, val month: MonthSummary, val categories: List<CategorySpend>, val budget: Budget, val budgets: List<Budget>) {
    /** True when a bigger part of the limit is used than of the month. */
    val tooFast: Boolean = month.limitMinor?.let { month.spentMinor.toDouble() / it > month.passed(day) } ?: false
}

@OptIn(ExperimentalCoroutinesApi::class)
/** This month against the limits of one budget, the one with [id], or the current one without it. */
class BudgetViewModel(private val id: Long?, private val ledger: Ledger) : ViewModel() {
    // The only budget has no row, so no id, until someone names it.
    val state = combine(currentDay(), ledger.monthStart) { day, start -> day to Period.of(day, start) }.flatMapLatest { (day, now) ->
        combine(ledger.summary(now), ledger.spending(now), ledger.budgets) { month, categories, budgets ->
            budgets.find { if (id == null || id == 0L) it.inUse else it.id == id }?.let { budget ->
                BudgetData(day, month.copy(limitMinor = budget.limitMinor), categories.map { it.copy(limitMinor = budget.limits[it.id]) }, budget, budgets)
            }
        }.filterNotNull() // gone for a moment while its page closes after it was deleted
    }.asContent().stateFor(viewModelScope)

    /** A category belongs to every budget, but its limit only to this one. */
    fun add(form: CategoryForm, budget: Budget) = submit(form) { category ->
        val added = ledger.save(category.copy(limitMinor = null))
        if (added is Answer.Success && category.limitMinor != null) ledger.setLimit(budget, added.data, category.limitMinor) else added
    }

    /** The limit of a category, or of everything for [TOTAL]. */
    fun save(form: LimitForm, budget: Budget, id: Long) = submit(form) { ledger.setLimit(budget, id.takeIf { it != TOTAL }, it) }
    fun save(form: BudgetForm) = submit(form) { ledger.save(it) }
    fun delete(budget: Budget, onFail: () -> Unit) = write(onFail) { ledger.delete(budget) }
}

private const val TOTAL = 0L

/** The current budget as a main place, or with [id] any budget, opened from the list and closed with [onClose]. */
@Composable
fun BudgetScreen(onOpen: (Long) -> Unit, id: Long? = null, onClose: () -> Unit = {}) {
    var looksAt by rememberSaveable { mutableStateOf<Long?>(null) } // a category
    val model = koinViewModel<BudgetViewModel>(key = "budget-$id") { parametersOf(id) }
    val state by model.state.collectAsStateWithLifecycle()
    val fail = rememberFail()
    var editing by rememberSaveable { mutableStateOf<Long?>(null) } // a category, or TOTAL
    var adds by rememberSaveable { mutableStateOf(false) }
    var picks by rememberSaveable { mutableStateOf(false) }
    var edits by rememberSaveable { mutableStateOf(false) }
    var switching by rememberSaveable { mutableStateOf<Long?>(null) }
    val budget = (state as? ContentState.Content<BudgetData>)?.data?.budget
    val wide = LocalWindowWidth.current == WindowWidth.Expanded
    Page(maxWidth = if (wide) 1080 else 640) {
        if (id == null) ScreenTitle(nameOf(budget), menu = stringResource(Res.string.pick_budget) to { picks = true }, actions = { TextButton({ adds = true }) { Text(stringResource(Res.string.add_category)) } })
        else ScreenTitle(nameOf(budget), back = AppIcons.Back to stringResource(Res.string.back), onBack = onClose, actions = {
            TextButton({ edits = true }) { Text(stringResource(Res.string.edit)) }
        })
        SheetWhile(picks) { BudgetsSheet { picks = false } }
        SwitchSheet(switching, onClose = { switching = null })
        ContentHost(state) { data ->
            val onUse = { switching = data.budget.id }.takeIf { !data.budget.inUse }
            val (limited, free) = data.categories.partition { it.limitMinor != null }
            val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xxl)) {
                if (wide) Box(Modifier.weight(1f).padding(top = Space.xl)) { MonthRing(data, onUse, { looksAt = it }) { editing = TOTAL } }
                LazyVerticalGrid(
                    GridCells.Adaptive(150.dp), Modifier.weight(1.2f), contentPadding = PaddingValues(bottom = bottomRoom),
                    verticalArrangement = Arrangement.spacedBy(Space.m), horizontalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    if (!wide) item(span = full) { MonthRing(data, onUse, { looksAt = it }) { editing = TOTAL } }
                    if (limited.isNotEmpty()) {
                        item(span = full) { SectionTitle(stringResource(Res.string.category_limits), Modifier.padding(top = Space.m)) }
                        items(limited, key = { it.id }) { LimitCard(it) { editing = it.id } }
                    }
                    if (free.isNotEmpty()) {
                        item(span = full) { SectionTitle(stringResource(Res.string.without_limit), Modifier.padding(top = Space.m)) }
                        items(free, key = { it.id }, span = { full() }) {
                            ListRow(it.name, money(it.spentMinor), dot = dotColor(it.color), icon = it.icon.vector, onClick = { editing = it.id }) {
                                Text(stringResource(Res.string.set_a_limit), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (id != null) item(span = full) { Box { TextButton({ adds = true }) { Text(stringResource(Res.string.add_category)) } } } // the name needs the room at the top
                }
            }
            SheetWhile(adds) { CategorySheet(null, onSave = { model.add(it, data.budget) }, onClose = { adds = false }, onlyKind = EntryKind.Expense, limits = true) }
            SheetFor(looksAt?.let { look -> data.categories.find { it.id == look } }) { SpentSheet(it, data.month.month, null, onOpen = { row -> looksAt = null; onOpen(row) }, onClose = { looksAt = null }) }
            SheetWhile(edits) {
                BudgetSheet(data.budget, data.budgets, model::save, onClose = { edits = false }, onDelete = { edits = false; onClose(); model.delete(data.budget, fail) }.takeIf { !data.budget.inUse })
            }
            SheetFor(editing) { id ->
                val category = data.categories.find { it.id == id }
                LimitSheet(
                    title = category?.name ?: stringResource(Res.string.monthly_limit),
                    current = if (id == TOTAL) data.month.limitMinor else category?.limitMinor,
                    key = id,
                    onSave = { model.save(it, data.budget, id) },
                    onClose = { editing = null },
                )
            }
        }
    }
}

/** The month as one ring: each category takes its part of the limit, and the empty part is what is left. */
@Composable
private fun MonthRing(data: BudgetData, onUse: (() -> Unit)?, onLook: (Long) -> Unit, onChange: () -> Unit) {
    val month = data.month
    val left = month.leftMinor
    val over = left != null && left < 0
    val spent = data.categories.filter { it.spentMinor > 0 }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s)) {
        PartsRing(spent.map { RingPart(it.name, it.spentMinor, it.color, it.icon) }, month.limitMinor ?: month.spentMinor, Modifier.size(272.dp), onOpen = { onLook(spent[it].id) }) {
            Column(Modifier.widthIn(max = 190.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(periodName(month.month), style = MaterialTheme.typography.bodyMedium, color = quiet)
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
        if (onUse != null) PressButton(stringResource(Res.string.budget_use), onUse)
    }
}

/** Every text has one line, shrinking if it must, so all cards are the same size. */
@Composable
private fun LimitCard(item: CategorySpend, onClick: () -> Unit) {
    val limit = item.limitMinor ?: return
    val used = item.spentMinor.toFloat() / limit.coerceAtLeast(1)
    val over = item.spentMinor > limit
    val colors = MaterialTheme.colorScheme
    val color = if (over) colors.error else dotColor(item.color)
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = colors.surfaceContainer, contentColor = colors.onSurface) {
        Column(Modifier.clickable(onClick = onClick).padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Row(Modifier.fillMaxWidth().padding(bottom = Space.s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Ring(listOf(Slice(used.coerceAtMost(1f), color)), Modifier.size(52.dp), width = 6.dp) { Icon(item.icon.vector, null, Modifier.size(22.dp), tint = dotColor(item.color)) }
                Text("${(used * 100).toInt().coerceAtMost(999)}%", style = MaterialTheme.typography.titleMedium.forMoney(), color = if (over) colors.error else colors.onSurfaceVariant, maxLines = 1)
            }
            Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            OneLine(
                if (over) stringResource(Res.string.over_by, money(item.spentMinor - limit)) else stringResource(Res.string.left, money(limit - item.spentMinor)),
                MaterialTheme.typography.titleMedium.forMoney().copy(color = if (over) colors.error else colors.onSurface),
            )
            OneLine(stringResource(Res.string.spent_of, money(item.spentMinor), money(limit)), MaterialTheme.typography.bodySmall.copy(color = colors.onSurfaceVariant))
        }
    }
}

/** Keeps the height of [style], also when the text has to shrink to fit. */
@Composable
private fun OneLine(text: String, style: TextStyle) = BasicText(text, style = style, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize))
