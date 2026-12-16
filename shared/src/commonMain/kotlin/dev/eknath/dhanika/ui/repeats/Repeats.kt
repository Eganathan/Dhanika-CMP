package dev.eknath.dhanika.ui.repeats

import dev.eknath.dhanika.ui.color
import dev.eknath.dhanika.ui.iconOf
import dev.eknath.components.Scene
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.components.Sheet
import dev.eknath.components.SheetFor
import dev.eknath.components.SheetWhile
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Every
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.Repeat
import dev.eknath.dhanika.data.RepeatRow
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.components.PickField
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.Choices
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.DayField
import dev.eknath.dhanika.ui.FormSheet
import dev.eknath.dhanika.ui.LocalCurrency
import dev.eknath.dhanika.ui.LocalMessages
import dev.eknath.dhanika.ui.SheetTitle
import dev.eknath.dhanika.ui.SwitchRow
import dev.eknath.dhanika.ui.TextOf
import dev.eknath.dhanika.ui.dateName
import dev.eknath.dhanika.ui.dayName
import dev.eknath.dhanika.ui.dotColor
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.moneyKeyboard
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.parseMoney
import dev.eknath.state.FormHandler
import dev.eknath.state.FormState
import dev.eknath.state.asContent
import dev.eknath.state.compose.rememberForm
import dev.eknath.state.compose.submit
import dev.eknath.state.stateFor
import dhanika.shared.generated.resources.*
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val Every.label: StringResource
    get() = when (this) {
        Every.Week -> Res.string.repeat_week
        Every.Month -> Res.string.repeat_month
        Every.Quarter -> Res.string.repeat_quarter
        Every.Year -> Res.string.repeat_year
    }

@Composable
private fun RepeatRow.title(): String = repeat.note.ifEmpty {
    if (repeat.kind == EntryKind.Transfer) stringResource(Res.string.from_to, accountName, toAccountName.orEmpty()) else categoryName.orEmpty()
}

/** Part of the transaction form: never, or how often, and whether to ask each time. */
@Composable
fun RepeatChoice(every: Every?, addsItself: Boolean, onOpen: () -> Unit, onEvery: (Every?) -> Unit, onAddsItself: (Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val title = stringResource(Res.string.repeat)
    PickField(title, stringResource(every?.label ?: Res.string.repeat_never), AppIcons.Down, stringResource(Res.string.repeat_choose), { onOpen(); open = true })
    SheetWhile(open) {
        Sheet({ open = false }, actions = { PressButton(stringResource(Res.string.done), { open = false }, Modifier.weight(1f)) }) {
            SheetTitle(title)
            Choices("", listOf<Every?>(null).plus(Every.entries).map { it to stringResource(it?.label ?: Res.string.repeat_never) }, every) { onEvery(it) }
            if (every != null) SwitchRow(stringResource(Res.string.repeat_itself), stringResource(Res.string.repeat_itself_text), addsItself, onAddsItself)
        }
    }
}

/** What Home asks about: one line for each time that has come and wasn't recorded. */
@Composable
fun Due(due: List<RepeatRow>, onSettle: (Repeat, adds: Boolean) -> Unit) {
    if (due.isEmpty()) return
    Panel {
        SectionTitle(stringResource(Res.string.due))
        due.forEach { row ->
            val name = row.title()
            val add = stringResource(Res.string.due_add_long, name)
            val skip = stringResource(Res.string.due_skip_long, name)
            Column(Modifier.fillMaxWidth().padding(bottom = Space.s), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                ListRow(name, dayName(row.repeat.nextDay), dot = row.categoryColor?.let(::dotColor) ?: MaterialTheme.colorScheme.outline, icon = iconOf(row.repeat.kind, row.categoryIcon)) { MoneyText(money(row.repeat.amountMinor), color = row.repeat.kind.color ?: MaterialTheme.colorScheme.onSurfaceVariant) }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    PressButton(stringResource(Res.string.due_skip), { onSettle(row.repeat, false) }, Modifier.weight(1f).semantics { contentDescription = skip }, look = PressLook.Soft)
                    PressButton(stringResource(Res.string.due_add), { onSettle(row.repeat, true) }, Modifier.weight(1f).semantics { contentDescription = add })
                }
            }
        }
    }
}

class RepeatsViewModel(private val ledger: Ledger) : ViewModel() {
    val state = ledger.repeats.asContent().stateFor(viewModelScope)
    fun save(form: RepeatForm) = submit(form) { ledger.save(it) }
    fun stop(repeat: Repeat, onFail: () -> Unit) = write(onFail) { ledger.delete(repeat) }
}

enum class RepeatField { Amount, Every, NextDay, AddsItself }

/** Changes what comes next. What was recorded stays as it is. */
class RepeatForm(before: Repeat) : FormState<RepeatField, StringResource, Repeat> by FormHandler(
    initial = mapOf(
        RepeatField.Amount to editableMoney(before.amountMinor),
        RepeatField.Every to before.every.name,
        RepeatField.NextDay to before.nextDay.toString(),
        RepeatField.AddsItself to before.addsItself.toString(),
    ),
    check = { if ((parseMoney(it.getValue(RepeatField.Amount)) ?: 0) > 0) emptyMap() else mapOf(RepeatField.Amount to Res.string.need_amount) },
    make = {
        val day = LocalDate.parse(it.getValue(RepeatField.NextDay))
        before.copy(
            amountMinor = requireNotNull(parseMoney(it.getValue(RepeatField.Amount))),
            every = Every.valueOf(it.getValue(RepeatField.Every)),
            nextDay = day,
            monthDay = if (day == before.nextDay) before.monthDay else day.day, // the 31st stays the 31st after a short month
            addsItself = it.getValue(RepeatField.AddsItself).toBoolean(),
        )
    },
)

@Composable
fun RepeatsScreen(onBack: () -> Unit) {
    val model = koinViewModel<RepeatsViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    val fail = rememberFail()
    val messages = LocalMessages.current
    val stopped = stringResource(Res.string.repeat_stopped)
    Page(maxWidth = 640) {
        ScreenTitle(stringResource(Res.string.repeats), back = AppIcons.Back to stringResource(Res.string.back), onBack = onBack)
        ContentHost(state) { rows ->
            if (rows.isEmpty()) EmptyMessage(stringResource(Res.string.repeats_empty), stringResource(Res.string.repeats_empty_text), scene = Scene.Repeat)
            LazyColumn(contentPadding = PaddingValues(bottom = Space.xl)) {
                items(rows, key = { it.repeat.id }) { row ->
                    ListRow(
                        row.title(), stringResource(Res.string.repeat_next, stringResource(row.repeat.every.label), dateName(row.repeat.nextDay)), Modifier.animateItem(),
                        dot = row.categoryColor?.let(::dotColor) ?: MaterialTheme.colorScheme.outline, icon = iconOf(row.repeat.kind, row.categoryIcon), onClick = { editing = row.repeat.id },
                    ) { MoneyText(money(row.repeat.amountMinor), color = row.repeat.kind.color ?: MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            SheetFor(rows.find { it.repeat.id == editing }) { row ->
                RepeatSheet(row, onSave = model::save, onStop = { model.stop(row.repeat, fail); messages.show(stopped); editing = null }, onClose = { editing = null })
            }
        }
    }
}

@Composable
private fun RepeatSheet(row: RepeatRow, onSave: (RepeatForm) -> Unit, onStop: () -> Unit, onClose: () -> Unit) {
    val form = rememberForm(row.repeat.id) { RepeatForm(row.repeat) }
    FormSheet(row.title(), form, { onSave(form) }, onClose) { state ->
        TextOf(form, state, RepeatField.Amount, stringResource(Res.string.amount), prefix = LocalCurrency.current.symbol, keyboard = moneyKeyboard)
        Choices(stringResource(Res.string.repeat), Every.entries.map { it to stringResource(it.label) }, Every.valueOf(state[RepeatField.Every])) { form.change(RepeatField.Every, it.name) }
        DayField(stringResource(Res.string.repeat_day), LocalDate.parse(state[RepeatField.NextDay])) { form.change(RepeatField.NextDay, it.toString()) }
        SwitchRow(stringResource(Res.string.repeat_itself), stringResource(Res.string.repeat_itself_text), state[RepeatField.AddsItself].toBoolean()) { form.change(RepeatField.AddsItself, it.toString()) }
        TextButton(onStop) { Text(stringResource(Res.string.repeat_stop), color = MaterialTheme.colorScheme.error) }
    }
}
