package dev.eknath.dhanika.ui

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import dev.eknath.dhanika.designsystem.highlightPast
import kotlinx.datetime.LocalTime
import kotlinx.datetime.yearMonth
import dev.eknath.dhanika.designsystem.IconDisc
import dev.eknath.dhanika.data.CategoryIcon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavBackStackEntry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import dev.eknath.state.Answer
import org.koin.compose.koinInject
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.Entry
import dev.eknath.components.SwipeAway
import dev.eknath.components.InkSwitch
import dev.eknath.components.CalendarWords
import dev.eknath.components.Calendar
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import dev.eknath.components.SheetWhile
import dev.eknath.components.Sheet
import dev.eknath.components.PressButton
import dev.eknath.components.InkChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.util.Period
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.input.KeyboardType
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.Meter
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.components.PickField
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.state.ContentState
import dev.eknath.dhanika.util.formatMoney
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.*
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** Draws what a [ContentState] says. [empty] is for screens that can have nothing to show. */
@Composable
fun <T> ContentHost(state: ContentState<T>, empty: @Composable () -> Unit = {}, content: @Composable (T) -> Unit) {
    AnimatedContent(state, contentKey = { it::class }, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }) { shown ->
        when (shown) {
            ContentState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            ContentState.Empty -> empty()
            is ContentState.Error -> LoadFailed()
            is ContentState.Content -> content(shown.data)
        }
    }
}

@Composable
fun LoadFailed() = EmptyMessage(stringResource(Res.string.load_failed), stringResource(Res.string.load_failed_text))

@Composable
fun money(minor: Long): String = formatMoney(minor, LocalCurrency.current)

/** Shows "that didn't work" from anywhere. */
@Composable
fun rememberFail(): () -> Unit {
    val messages = LocalMessages.current
    val text = stringResource(Res.string.retry_later)
    return { messages.show(text) }
}

fun dotColor(value: Long) = Color(value or 0xFF000000)

@Composable
fun monthName(month: YearMonth, now: YearMonth? = null): String {
    val names = stringArrayResource(Res.array.months)
    val name = names.getOrElse(month.month.number - 1) { "" }
    return if (month.year == now?.year) name else "$name ${month.year}"
}

@Composable
fun periodName(period: Period, now: YearMonth = today().yearMonth): String =
    if (period.month == null) "${period.year}" else monthName(YearMonth(period.year, period.month), now)

@Composable
fun dayName(day: LocalDate): String {
    val now = today()
    val weekdays = stringArrayResource(Res.array.weekdays)
    val months = stringArrayResource(Res.array.months)
    return when (day) {
        now -> stringResource(Res.string.today)
        now.minus(1, DateTimeUnit.DAY) -> stringResource(Res.string.yesterday)
        else -> {
            val weekday = weekdays.getOrElse(day.dayOfWeek.isoDayNumber - 1) { "" }
            val month = months.getOrElse(day.month.number - 1) { "" }
            "$weekday, ${day.day} $month" + if (day.year == now.year) "" else " ${day.year}"
        }
    }
}

/** "10 January 2028", for days far away, where the weekday says little. */
/** "1:30 pm", or "13:30" with [hours24]. */
@Composable
fun timeName(time: LocalTime, hours24: Boolean = LocalHours24.current): String {
    val minute = "${time.minute}".padStart(2, '0')
    if (hours24) return "${"${time.hour}".padStart(2, '0')}:$minute"
    return stringResource(if (time.hour < 12) Res.string.time_am else Res.string.time_pm, "${(time.hour + 11) % 12 + 1}:$minute")
}

/** "25 November" */
@Composable
fun dayAndMonth(day: LocalDate): String = "${day.day} ${stringArrayResource(Res.array.months).getOrElse(day.month.number - 1) { "" }}"

@Composable
fun dateName(day: LocalDate): String =
    "${day.day} ${stringArrayResource(Res.array.months).getOrElse(day.month.number - 1) { "" }} ${day.year}"

/** [inAccount] is the account whose list this is in, so a transfer can show which way it went. */
@Composable
fun EntryLine(row: EntryRow, showDay: Boolean, selected: Boolean = false, inAccount: Long? = null, onClick: () -> Unit) {
    val entry = row.entry
    val transfer = entry.kind == EntryKind.Transfer
    val what = if (transfer) stringResource(Res.string.transfer) else row.categoryName.orEmpty()
    val route = if (transfer) stringResource(Res.string.from_to, row.accountName, row.toAccountName.orEmpty()) else row.accountName
    val place = if (showDay && transfer) "$route, ${dayName(entry.day)}" else if (showDay) dayName(entry.day) else route
    val arrives = entry.kind == EntryKind.Income || transfer && entry.toAccountId == inAccount
    ListRow(
        title = entry.note.ifEmpty { what },
        subtitle = (if (entry.note.isEmpty() || transfer) place else "$what, $place") + if (entry.tags.isEmpty()) "" else " • " + entry.tags.joinToString(),
        dot = row.categoryColor?.let(::dotColor) ?: MaterialTheme.colorScheme.outline,
        icon = iconOf(entry.kind, row.categoryIcon),
        selected = selected,
        onClick = onClick,
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                MoneyText(
                    (if (arrives) "+" else "") + money(entry.amountMinor),
                    color = if (transfer && arrives) MaterialTheme.colorScheme.tertiary else entry.kind.color ?: MaterialTheme.colorScheme.onSurfaceVariant,
                )
                entry.time?.let { Text(timeName(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
            }
        },
    )
}

val moneyKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)

@Composable
fun SheetTitle(text: String) = Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, dismiss: String, onConfirm: () -> Unit, onClose: () -> Unit) = Sheet(onClose, actions = {
    TextButton(onConfirm, Modifier.weight(1f)) { Text(confirm, color = MaterialTheme.colorScheme.error) }
    PressButton(dismiss, onClose, Modifier.weight(1f))
}) {
    SheetTitle(title)
    Text(text, style = MaterialTheme.typography.bodyLarge)
}

@Composable
fun ArchiveSwitch(archived: Boolean, onChange: (Boolean) -> Unit) =
    SwitchRow(stringResource(Res.string.archived), stringResource(Res.string.archive_help), archived, onChange)

@Composable
fun SwitchRow(title: String, text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
        InkSwitch(on)
    }
}

/** A few options as chips, with the problem below them. With [onAdd] the last one makes a new option, which a screen reader calls [addLabel]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choices(
    title: String, options: List<Pair<T, String>>, chosen: T?, message: String? = null, color: (T) -> Color? = { null },
    modifier: Modifier = Modifier, addLabel: String = "", onAdd: (() -> Unit)? = null, icon: (T) -> ImageVector? = { null }, onChoose: (T) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        if (title.isNotEmpty()) Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            options.forEach { (value, name) ->
                InkChip(chosen == value, name, { onChoose(value) }, color = color(value), icon = icon(value))
            }
            if (onAdd != null) InkChip(false, stringResource(Res.string.add_new), onAdd, Modifier.semantics { contentDescription = addLabel }, trailing = AppIcons.Add, role = Role.Button)
        }
        if (message != null) Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/** A field with the chosen day that opens a calendar. Picking a day closes it. */
@Composable
fun DayField(title: String, day: LocalDate?, message: String? = null, modifier: Modifier = Modifier, onOpen: () -> Unit = {}, onPick: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickField(title, day?.let { dayName(it) }.orEmpty(), AppIcons.Date, stringResource(Res.string.pick_day), { onOpen(); open = true }, modifier, message)
    SheetWhile(open) {
        Sheet({ open = false }) {
            SheetTitle(title)
            val months = stringArrayResource(Res.array.months)
            val weekdays = stringArrayResource(Res.array.weekdays)
            if (months.isNotEmpty() && weekdays.isNotEmpty()) Calendar(
                day, today(),
                CalendarWords(
                    months, weekdays, { "${weekdays[it.dayOfWeek.isoDayNumber - 1]}, ${it.day} ${months[it.month.number - 1]} ${it.year}" },
                    stringResource(Res.string.earlier), stringResource(Res.string.later), stringResource(Res.string.pick_month), AppIcons.Previous, AppIcons.Next,
                ),
                { onPick(it); open = false },
            )
        }
    }
}

/** Deletes at once and offers Undo, which is faster than asking first and as safe. */
@Composable
fun rememberDelete(): (Entry, onDone: () -> Unit) -> Unit {
    val ledger = koinInject<Ledger>()
    val messages = LocalMessages.current
    val fail = rememberFail()
    val deleted = stringResource(Res.string.deleted)
    val undo = stringResource(Res.string.undo)
    return { entry, onDone ->
        CoroutineScope(Dispatchers.Main).launch { // the screen is often gone by the time someone presses Undo, so its scope can't be used
            if (ledger.delete(entry) is Answer.Success<*>) {
                messages.show(deleted, undo) { CoroutineScope(Dispatchers.Main).launch { ledger.save(entry) } }
                onDone()
            } else fail()
        }
    }
}

/** An [EntryLine] in a list, that can be pushed away to delete it. Not while it is [selected], because it is open beside the list. */
@Composable
fun EntryItem(row: EntryRow, showDay: Boolean, modifier: Modifier = Modifier, selected: Boolean = false, inAccount: Long? = null, onClick: () -> Unit) {
    val delete = rememberDelete()
    SwipeAway({ delete(row.entry) {} }, stringResource(Res.string.delete), AppIcons.Delete, modifier, enabled = !selected) { EntryLine(row, showDay, selected, inAccount, onClick) }
}

/** Asks before a [changed] form is left, also when the menu is what leaves it. Gives the action for the form's own Back or Close button. */
@Composable
fun askBeforeLeaving(changed: Boolean, onLeave: () -> Unit): () -> Unit {
    var asks by rememberSaveable { mutableStateOf(false) }
    var next by remember { mutableStateOf<(() -> Unit)?>(null) } // where the menu wanted to go
    val leaving = LocalLeaving.current
    val screen = (LocalLifecycleOwner.current as? NavBackStackEntry)?.id
    DisposableEffect(leaving, screen, changed) {
        val gone = leaving.inFront(screen, changed) { then -> next = then; asks = true }
        onDispose { gone() }
    }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = changed) { asks = true }
    SheetWhile(asks) {
        ConfirmDialog(
            stringResource(Res.string.discard), stringResource(Res.string.discard_text), stringResource(Res.string.leave), stringResource(Res.string.stay),
            onConfirm = { asks = false; (next ?: onLeave)() }, onClose = { asks = false; next = null },
        )
    }
    return { if (changed) asks = true else onLeave() }
}

/** A small label over an amount. */
@Composable
fun Figure(label: String, text: String, color: Color = Color.Unspecified) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MoneyText(text, color = color)
    }
}

/** "27%", and "<1%" for something that would round to nothing. */
fun shareOf(minor: Long, allMinor: Long): String = if (allMinor <= 0) "" else (minor * 100 + allMinor / 2).div(allMinor).let { if (it == 0L) "<1%" else "$it%" }

/** A category and its share of everything spent. */
@Composable
fun SpentRow(name: String, minor: Long, color: Long, allMinor: Long, icon: CategoryIcon?, percent: Boolean = false, onClick: (() -> Unit)? = null) {
    val press = if (onClick == null) Modifier else Modifier.highlightPast().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(horizontal = Space.s)
    Column(press.padding(vertical = Space.xs), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            IconDisc(icon.vector, dotColor(color), size = 28.dp)
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            if (percent) Text(shareOf(minor, allMinor), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MoneyText(money(minor), style = MaterialTheme.typography.titleSmall)
        }
        Meter(minor.toFloat() / allMinor, color = dotColor(color))
    }
}
