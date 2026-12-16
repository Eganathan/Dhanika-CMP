package dev.eknath.dhanika.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import dev.eknath.components.SheetWhile
import dev.eknath.components.Sheet
import dev.eknath.components.PressLook
import dev.eknath.components.PressButton
import dev.eknath.components.InkChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.state.FormHandler
import dev.eknath.dhanika.state.Submit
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
import dev.eknath.dhanika.designsystem.FormField
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.Meter
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.PickField
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.state.ContentState
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.formatMoney
import dev.eknath.dhanika.util.parseMoney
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
fun periodName(period: Period, now: YearMonth): String =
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
        subtitle = if (entry.note.isEmpty() || transfer) place else "$what, $place",
        dot = row.categoryColor?.let(::dotColor) ?: MaterialTheme.colorScheme.outline,
        selected = selected,
        onClick = onClick,
        trailing = {
            MoneyText(
                (if (arrives) "+" else "") + money(entry.amountMinor),
                color = if (arrives) MaterialTheme.colorScheme.tertiary else if (transfer) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
            )
        },
    )
}

val moneyKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)

/** A sheet with Save and Cancel under [fields]. Like the others here, it goes inside a SheetWhile or SheetFor. */
@Composable
fun EditDialog(title: String, onSave: () -> Unit, onClose: () -> Unit, fields: @Composable () -> Unit) = Sheet(onClose, actions = {
    PressButton(stringResource(Res.string.cancel), onClose, Modifier.weight(1f), look = PressLook.Soft)
    PressButton(stringResource(Res.string.save), onSave, Modifier.weight(1f))
}) {
    SheetTitle(title)
    fields()
}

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

/** Asks for a limit. Empty or zero means no limit. */
@Composable
fun LimitDialog(title: String, current: Long?, onSave: (Long?) -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current?.let(::editableMoney).orEmpty()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val ready = text.isBlank() || parseMoney(text) != null
    EditDialog(title, onClose = onClose, onSave = {
        tried = true
        if (ready) { onSave(parseMoney(text)?.takeIf { it > 0 }); onClose() }
    }) {
        FormField(
            label = stringResource(Res.string.amount),
            value = text,
            message = stringResource(Res.string.need_amount).takeIf { tried && !ready },
            onChange = { text = it },
            onLeave = { tried = true },
            prefix = LocalCurrency.current.symbol,
            keyboard = moneyKeyboard,
        )
        Text(stringResource(Res.string.limit_help), style = MaterialTheme.typography.bodySmall)
    }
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
        Switch(on, onCheckedChange = null)
    }
}

/** A few options as chips, with the problem below them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choices(title: String, options: List<Pair<T, String>>, chosen: T?, message: String? = null, color: (T) -> Color? = { null }, onChoose: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            options.forEach { (value, name) ->
                InkChip(chosen == value, name, { onChoose(value) }, color = color(value))
            }
        }
        if (message != null) Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/** A field with the chosen day that opens a calendar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayField(title: String, day: LocalDate?, message: String? = null, onOpen: () -> Unit = {}, onPick: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickField(title, day?.let { dayName(it) }.orEmpty(), message, AppIcons.Date, stringResource(Res.string.pick_day)) { onOpen(); open = true }
    if (open) {
        val picker = rememberDatePickerState((day ?: today()).toEpochDays() * DAY_MILLIS)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton({
                    picker.selectedDateMillis?.let { onPick(LocalDate.fromEpochDays(it / DAY_MILLIS)) }
                    open = false
                }) { Text(stringResource(Res.string.save)) }
            },
            dismissButton = { TextButton({ open = false }) { Text(stringResource(Res.string.cancel)) } },
        ) { DatePicker(picker) }
    }
}

private const val DAY_MILLIS = 24 * 60 * 60 * 1000L // the date picker works in UTC, where every day is this long

/** Asks before a [changed] form is left. Gives the action for the form's own Back or Close button. */
@Composable
fun askBeforeLeaving(changed: Boolean, onLeave: () -> Unit): () -> Unit {
    var asks by rememberSaveable { mutableStateOf(false) }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = changed) { asks = true }
    SheetWhile(asks) {
        ConfirmDialog(
            stringResource(Res.string.discard), stringResource(Res.string.discard_text), stringResource(Res.string.leave), stringResource(Res.string.stay),
            onConfirm = { asks = false; onLeave() }, onClose = { asks = false },
        )
    }
    return { if (changed) asks = true else onLeave() }
}

/** The Save button of a form, with the reason above it when saving failed. */
@Composable
fun SaveButton(submit: Submit, onSave: () -> Unit) {
    if (submit is Submit.Failed) Text(stringResource(Res.string.retry_later), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = Space.s))
    PressButton(stringResource(Res.string.save), onSave, Modifier.fillMaxWidth().padding(vertical = Space.m), enabled = submit != Submit.Sending)
}

/** Keeps what is typed, so it survives the system closing the app. [restoreFrom] puts it back. */
suspend fun <F : Enum<F>, M> FormHandler<F, M>.keepIn(saved: SavedStateHandle): Nothing =
    state.collect { form -> form.values.forEach { (field, value) -> saved[field.name] = value } }

fun <F : Enum<F>, M> FormHandler<F, M>.restoreFrom(saved: SavedStateHandle) =
    change(state.value.values.keys.mapNotNull { field -> saved.get<String>(field.name)?.let { field to it } }.toMap())

/** A small label over an amount. */
@Composable
fun Figure(label: String, text: String, color: Color = Color.Unspecified) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MoneyText(text, color = color)
    }
}

/** A category and its share of everything spent. */
@Composable
fun SpentRow(name: String, minor: Long, color: Long, allMinor: Long) {
    Column(Modifier.padding(vertical = Space.xs), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            MoneyText(money(minor), style = MaterialTheme.typography.titleSmall)
        }
        Meter(minor.toFloat() / allMinor, color = dotColor(color))
    }
}
