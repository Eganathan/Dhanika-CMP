package dev.eknath.dhanika.ui.analysis

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import dev.eknath.dhanika.ui.RingPart
import dev.eknath.dhanika.ui.PartsRing
import dev.eknath.dhanika.ui.shareOf
import dev.eknath.dhanika.ui.RowsSheet
import dev.eknath.components.SheetFor
import kotlinx.datetime.plus
import kotlinx.datetime.DateTimeUnit
import dev.eknath.dhanika.ui.kindTints
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.components.RollingNumber
import dev.eknath.components.Scene
import dev.eknath.components.SheetWhile
import dev.eknath.components.SlidePicker
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Bar
import dev.eknath.dhanika.designsystem.Bars
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.dhanika.ui.AccountFilterChip
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.EntryLine
import dev.eknath.dhanika.ui.SpentRow
import dev.eknath.dhanika.ui.dayName
import dev.eknath.dhanika.ui.icon
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.periodName
import dev.eknath.dhanika.ui.transactions.PeriodSheet
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.*
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.absoluteValue
import kotlin.math.sqrt

/** Where money went or came from in a month or year, and how that compares. A part with nothing to say isn't shown. */
@Composable
fun AnalysisScreen(start: String, onOpen: (Long) -> Unit, onBack: () -> Unit) {
    val model = koinViewModel<AnalysisViewModel> { parametersOf(start) }
    val state by model.state.collectAsStateWithLifecycle()
    var picksTime by rememberSaveable { mutableStateOf(false) }
    ContentHost(state) { data ->
        val period = data.period
        var looksAt by remember(period, data.kind) { mutableStateOf<Part?>(null) }
        Page(maxWidth = 640) {
            ScreenTitle(
                periodName(period), back = AppIcons.Back to stringResource(Res.string.back), onBack = onBack,
                menu = stringResource(Res.string.pick_period) to { picksTime = true },
                actions = {
                    IconButton({ model.show(period.earlier()) }) { Icon(AppIcons.Previous, stringResource(Res.string.earlier)) }
                    IconButton({ model.show(period.later()) }) { Icon(AppIcons.Next, stringResource(Res.string.later)) }
                },
            )
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.l)) {
                SlidePicker(
                    listOf(EntryKind.Expense to stringResource(Res.string.expenses), EntryKind.Income to stringResource(Res.string.income)), data.kind, model::show,
                    icons = listOf(EntryKind.Expense, EntryKind.Income).associateWith { it.icon }, tints = kindTints(),
                )
                AccountFilterChip()
                Total(data)
                if (data.minor == 0L) EmptyMessage(stringResource(Res.string.month_empty, periodName(period)), stringResource(Res.string.month_empty_text), scene = Scene.Receipt)
                if (data.parts.isNotEmpty()) Panel {
                    SectionTitle(stringResource(if (data.kind == EntryKind.Expense) Res.string.where_it_went else Res.string.where_it_came_from))
                    if (data.parts.size > 1) PartsRing(
                        data.parts.map { RingPart(it.name, it.minor, it.color, it.icon) }, data.minor, Modifier.size(248.dp).align(Alignment.CenterHorizontally), onOpen = { looksAt = data.parts[it] },
                    ) { Text(stringResource(Res.string.ring_hint), Modifier.widthIn(max = 140.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
                    data.parts.forEach { SpentRow(it.name, it.minor, it.color, data.minor, it.icon, percent = true) { looksAt = it } }
                }
                if (data.accounts.size > 1) Totals(stringResource(Res.string.by_account), data.accounts, data.minor) { looksAt = it }
                if (data.tags.isNotEmpty()) Totals(stringResource(Res.string.tags), data.tags, data.minor) { looksAt = it }
                if (period.month != null && data.minor > 0) Panel {
                    SectionTitle(stringResource(Res.string.day_by_day))
                    Days(data, onOpen)
                }
                if (data.byMonth.count { it > 0 } > 1) Panel {
                    val months = stringArrayResource(Res.array.months)
                    SectionTitle(stringResource(Res.string.all_months, "${period.year}"))
                    Bars(data.byMonth.mapIndexed { index, minor ->
                        val month = months.getOrElse(index) { "" }
                        Bar(minor.toFloat(), month.take(1), "$month ${money(minor)}") { model.show(period.copy(month = index + 1)) }
                    })
                }
                if (data.notes.isNotEmpty()) Panel {
                    SectionTitle(stringResource(Res.string.often))
                    data.notes.forEach { ListRow(it.name, stringResource(Res.string.times, it.rows.size), onClick = { looksAt = it }) { MoneyText(money(it.minor)) } }
                }
            }
        }
        SheetFor(looksAt) { part -> RowsSheet(part.name, part.rows, onOpen = { looksAt = null; onOpen(it) }, onClose = { looksAt = null }) }
        SheetWhile(picksTime) { PeriodSheet(period, onPick = { picksTime = false; model.show(it) }, onClose = { picksTime = false }) }
    }
}

@Composable
private fun Totals(title: String, parts: List<Part>, allMinor: Long, onOpen: (Part) -> Unit) = Panel {
    SectionTitle(title)
    parts.forEach { ListRow(it.name, shareOf(it.minor, allMinor), onClick = { onOpen(it) }) { MoneyText(money(it.minor)) } }
}

@Composable
private fun Total(data: Analysis) = Column {
    val colors = MaterialTheme.colorScheme
    val expense = data.kind == EntryKind.Expense
    RollingNumber(money(data.minor), MaterialTheme.typography.displayMedium.forMoney().copy(color = colors.onBackground))
    if (data.earlierMinor > 0 && data.minor > 0) {
        val more = data.minor - data.earlierMinor
        val before = periodName(data.period.earlier())
        val text = when {
            more == 0L -> stringResource(Res.string.same_as, before)
            more > 0 -> stringResource(if (data.untilToday) Res.string.more_by_now else Res.string.more_than, money(more), before)
            else -> stringResource(if (data.untilToday) Res.string.less_by_now else Res.string.less_than, money(more.absoluteValue), before)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, color = if (more == 0L) colors.onSurfaceVariant else if ((more > 0) == expense) colors.error else colors.tertiary)
    }
    if (data.keptMinor != 0L) Text(
        stringResource(if (data.keptMinor > 0) Res.string.kept_text else Res.string.short_text, money(data.keptMinor.absoluteValue)),
        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
    )
}

/** A month where a day is darker the more it has. Pressing one shows what it was. */
@Composable
private fun Days(data: Analysis, onOpen: (Long) -> Unit) {
    var chosen by remember(data.period, data.kind) { mutableStateOf<LocalDate?>(null) }
    val first = data.period.firstDay
    val before = first.dayOfWeek.isoDayNumber - 1
    val count = data.period.dayCount
    val totals = data.days.mapValues { (_, rows) -> rows.sumOf { it.entry.amountMinor } }
    val most = totals.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    val colors = MaterialTheme.colorScheme
    val now = today()
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(Modifier.clearAndSetSemantics {}) {
            stringArrayResource(Res.array.weekdays).forEach { Box(Modifier.weight(1f), Alignment.Center) { Text(it.take(1), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant) } }
        }
        (0 until (before + count + 6) / 7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                repeat(7) { place ->
                    val number = week * 7 + place - before + 1
                    if (number !in 1..count) { Box(Modifier.weight(1f).height(44.dp)); return@repeat }
                    val day = first.plus(number - 1, DateTimeUnit.DAY)
                    val minor = totals[day] ?: 0
                    val spoken = "${dayName(day)}, ${money(minor)}"
                    val shape = MaterialTheme.shapes.small
                    Box(
                        Modifier.weight(1f).height(44.dp).clip(shape)
                            .background(if (minor == 0L) colors.surfaceContainer else lerp(colors.surfaceContainer, colors.primary, 0.08f + 0.37f * sqrt(minor.toFloat() / most))) // the root, so that rent doesn't make every other day look alike
                            .then(if (day == chosen) Modifier.border(2.dp, colors.primary, shape) else if (day == now) Modifier.border(1.dp, colors.outline, shape) else Modifier)
                            .selectable(day == chosen, enabled = minor > 0, role = Role.Button) { chosen = day.takeIf { it != chosen } }
                            .semantics { contentDescription = spoken },
                        Alignment.Center,
                    ) { Text("${day.day}", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodyMedium, color = if (minor == 0L) colors.onSurfaceVariant else colors.onSurface) }
                }
            }
        }
    }
    chosen?.let { day ->
        SectionTitle(dayName(day)) { MoneyText(money(totals[day] ?: 0)) }
        Column(Modifier.fillMaxWidth()) { data.days[day].orEmpty().forEach { row -> EntryLine(row, showDay = false) { onOpen(row.entry.id) } } }
    }
}
