package dev.eknath.dhanika.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.state.ContentState
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.formatMoney
import dev.eknath.dhanika.util.parseMoney
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.amount
import dhanika.shared.generated.resources.archive_help
import dhanika.shared.generated.resources.archived
import dhanika.shared.generated.resources.cancel
import dhanika.shared.generated.resources.limit_help
import dhanika.shared.generated.resources.load_failed
import dhanika.shared.generated.resources.load_failed_text
import dhanika.shared.generated.resources.months
import dhanika.shared.generated.resources.need_amount
import dhanika.shared.generated.resources.retry_later
import dhanika.shared.generated.resources.save
import dhanika.shared.generated.resources.today
import dhanika.shared.generated.resources.weekdays
import dhanika.shared.generated.resources.yesterday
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
    when (state) {
        ContentState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        ContentState.Empty -> empty()
        is ContentState.Error -> LoadFailed()
        is ContentState.Content -> content(state.data)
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

@Composable
fun EntryLine(row: EntryRow, showDay: Boolean, selected: Boolean = false, onClick: () -> Unit) {
    val income = row.entry.kind == EntryKind.Income
    val place = if (showDay) dayName(row.entry.day) else row.accountName
    ListRow(
        title = row.entry.note.ifEmpty { row.categoryName },
        subtitle = if (row.entry.note.isEmpty()) place else "${row.categoryName}, $place",
        dot = dotColor(row.categoryColor),
        selected = selected,
        onClick = onClick,
        trailing = {
            MoneyText(
                (if (income) "+" else "") + money(row.entry.amountMinor),
                color = if (income) MaterialTheme.colorScheme.tertiary else Color.Unspecified,
            )
        },
    )
}

val moneyKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)

/** A dialog with Save and Cancel around [fields]. */
@Composable
fun EditDialog(title: String, onSave: () -> Unit, onClose: () -> Unit, fields: @Composable () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title) },
    text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.s)) { fields() } },
    confirmButton = { TextButton(onSave) { Text(stringResource(Res.string.save)) } },
    dismissButton = { TextButton(onClose) { Text(stringResource(Res.string.cancel)) } },
)

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, dismiss: String, onConfirm: () -> Unit, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton(onConfirm) { Text(confirm, color = MaterialTheme.colorScheme.error) } },
    dismissButton = { TextButton(onClose) { Text(dismiss) } },
)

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
fun ArchiveSwitch(archived: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(archived, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.archived), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(Res.string.archive_help), style = MaterialTheme.typography.bodySmall)
        }
        Switch(archived, onCheckedChange = null)
    }
}
