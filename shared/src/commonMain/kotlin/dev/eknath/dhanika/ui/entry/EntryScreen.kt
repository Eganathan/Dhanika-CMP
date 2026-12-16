package dev.eknath.dhanika.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.FormField
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.dhanika.state.Submit
import dev.eknath.dhanika.ui.ConfirmDialog
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.LocalCurrency
import dev.eknath.dhanika.ui.LocalMessages
import dev.eknath.dhanika.ui.dayName
import dev.eknath.dhanika.ui.moneyKeyboard
import dev.eknath.dhanika.ui.rememberFail
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The form, as its own screen or [beside] the list. */
@Composable
fun EntryScreen(id: Long, onClose: () -> Unit, modelKey: String? = null, beside: Boolean = false) {
    val model = koinViewModel<EntryViewModel>(key = modelKey) { parametersOf(id) }
    val state by model.state.collectAsStateWithLifecycle()
    ContentHost(state, empty = { EmptyMessage(stringResource(Res.string.gone), stringResource(Res.string.gone_text), action = stringResource(Res.string.close), onAction = onClose) }) {
        EntryFormContent(it, model, isNew = id == 0L, beside, onClose)
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun EntryFormContent(form: EntryForm, model: EntryViewModel, isNew: Boolean, beside: Boolean, onClose: () -> Unit) {
    val handler = form.handler
    val state by handler.state.collectAsStateWithLifecycle()
    var asksToLeave by rememberSaveable { mutableStateOf(false) }
    var picksDay by rememberSaveable { mutableStateOf(false) }
    val leave = { if (state.changed) asksToLeave = true else onClose() }

    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (isNew) amountFocus.requestFocus() } // adding starts with typing the amount
    LaunchedEffect(state.submit) { if (state.submit == Submit.Done) onClose() }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = state.changed && state.submit != Submit.Done) { asksToLeave = true }

    Page(maxWidth = 560) {
        ScreenTitle(
            stringResource(if (isNew) Res.string.add_transaction else Res.string.edit_transaction),
            back = if (beside) AppIcons.Close to stringResource(Res.string.close) else AppIcons.Back to stringResource(Res.string.back),
            onBack = leave,
            actions = { form.entry?.let { DeleteButton(form, model, onClose) } },
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            val kind = EntryKind.valueOf(state[EntryField.Kind])
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(EntryKind.Expense to Res.string.expense, EntryKind.Income to Res.string.income).forEachIndexed { i, (value, label) ->
                    SegmentedButton(kind == value, { model.changeKind(form, value) }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(stringResource(label)) }
                }
            }
            FormField(
                label = stringResource(Res.string.amount),
                value = state[EntryField.Amount],
                message = state.shown(EntryField.Amount)?.let { stringResource(it) },
                onChange = { handler.change(EntryField.Amount, it) },
                onLeave = { handler.leave(EntryField.Amount) },
                modifier = Modifier.focusRequester(amountFocus),
                textStyle = MaterialTheme.typography.displaySmall.forMoney(),
                prefix = LocalCurrency.current.symbol,
                keyboard = moneyKeyboard,
            )
            Choices(
                stringResource(Res.string.category), state.shown(EntryField.Category)?.let { stringResource(it) },
                form.categories.filter { it.kind == kind || it.id == form.entry?.categoryId && form.entry.kind == kind }.map { it.id to it.name }, state[EntryField.Category],
            ) { handler.change(EntryField.Category, it) }
            Choices(
                stringResource(Res.string.account), state.shown(EntryField.Account)?.let { stringResource(it) },
                form.accounts.map { it.id to it.name }, state[EntryField.Account],
            ) { handler.change(EntryField.Account, it) }
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text(stringResource(Res.string.date), style = MaterialTheme.typography.titleSmall)
                OutlinedButton({ picksDay = true }) {
                    Icon(AppIcons.Date, null, Modifier.padding(end = Space.s))
                    Text(dayName(LocalDate.parse(state[EntryField.Day])))
                }
            }
            FormField(
                label = stringResource(Res.string.note),
                value = state[EntryField.Note],
                message = null,
                onChange = { handler.change(EntryField.Note, it.take(120)) },
                onLeave = {},
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
        if (state.submit is Submit.Failed) Text(stringResource(Res.string.retry_later), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = Space.s))
        Button({ model.save(form) }, Modifier.fillMaxWidth().padding(vertical = Space.m).heightIn(min = 52.dp), enabled = state.submit != Submit.Sending) {
            Text(stringResource(Res.string.save))
        }
    }

    if (asksToLeave) {
        ConfirmDialog(
            stringResource(Res.string.discard), stringResource(Res.string.discard_text), stringResource(Res.string.leave), stringResource(Res.string.stay),
            onConfirm = { asksToLeave = false; onClose() }, onClose = { asksToLeave = false },
        )
    }
    if (picksDay) {
        val picker = rememberDatePickerState(LocalDate.parse(state[EntryField.Day]).toEpochDays() * DAY_MILLIS)
        DatePickerDialog(
            onDismissRequest = { picksDay = false },
            confirmButton = {
                TextButton({
                    picker.selectedDateMillis?.let { handler.change(EntryField.Day, LocalDate.fromEpochDays(it / DAY_MILLIS).toString()) }
                    picksDay = false
                }) { Text(stringResource(Res.string.save)) }
            },
            dismissButton = { TextButton({ picksDay = false }) { Text(stringResource(Res.string.cancel)) } },
        ) { DatePicker(picker) }
    }
}

private const val DAY_MILLIS = 24 * 60 * 60 * 1000L // the date picker works in UTC, where every day is this long

/** Deletes at once and offers Undo, which is faster than asking first and as safe. */
@Composable
private fun DeleteButton(form: EntryForm, model: EntryViewModel, onClose: () -> Unit) {
    val entry = form.entry ?: return
    val ledger = koinInject<Ledger>()
    val messages = LocalMessages.current
    val fail = rememberFail()
    val deleted = stringResource(Res.string.deleted)
    val undo = stringResource(Res.string.undo)
    IconButton({
        model.delete(entry, fail) {
            // This form is gone by the time someone presses Undo, so its scope can't be used.
            messages.show(deleted, undo) { CoroutineScope(Dispatchers.Default).launch { ledger.save(entry) } }
            onClose()
        }
    }) { Icon(AppIcons.Delete, stringResource(Res.string.delete)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(title: String, message: String?, options: List<Pair<Long, String>>, chosen: String, onChoose: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            options.forEach { (id, name) ->
                val selected = chosen == id.toString()
                FilterChip(selected, { onChoose(id.toString()) }, label = { Text(name) }, leadingIcon = if (selected) { { Icon(AppIcons.Check, null) } } else null)
            }
        }
        if (message != null) Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}
