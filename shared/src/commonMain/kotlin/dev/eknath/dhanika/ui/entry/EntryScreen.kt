package dev.eknath.dhanika.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import dev.eknath.dhanika.ui.Choices
import dev.eknath.dhanika.ui.accounts.AccountPicker
import dev.eknath.dhanika.ui.DayField
import dev.eknath.dhanika.ui.EntryRoute
import dev.eknath.dhanika.ui.SaveButton
import dev.eknath.dhanika.ui.askBeforeLeaving
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.LocalCurrency
import dev.eknath.dhanika.ui.LocalMessages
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
fun EntryScreen(form: EntryRoute, onClose: () -> Unit, modelKey: String? = null, beside: Boolean = false, onChanged: (Boolean) -> Unit = {}) {
    val model = koinViewModel<EntryViewModel>(key = modelKey) { parametersOf(form) }
    val state by model.state.collectAsStateWithLifecycle()
    ContentHost(state, empty = { EmptyMessage(stringResource(Res.string.gone), stringResource(Res.string.gone_text), action = stringResource(Res.string.close), onAction = onClose) }) {
        EntryFormContent(it, model, isNew = form.id == 0L, beside, onClose, onChanged)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryFormContent(form: EntryForm, model: EntryViewModel, isNew: Boolean, beside: Boolean, onClose: () -> Unit, onChanged: (Boolean) -> Unit) {
    val handler = form.handler
    val state by handler.state.collectAsStateWithLifecycle()
    val leave = askBeforeLeaving(state.changed && state.submit != Submit.Done, onClose)
    LaunchedEffect(state.changed) { onChanged(state.changed) }
    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (isNew) amountFocus.requestFocus() } // adding starts with typing the amount
    LaunchedEffect(state.submit) { if (state.submit == Submit.Done) onClose() }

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
                listOf(EntryKind.Expense to Res.string.expense, EntryKind.Income to Res.string.income, EntryKind.Transfer to Res.string.transfer).forEachIndexed { i, (value, label) ->
                    SegmentedButton(kind == value, { model.changeKind(form, value) }, SegmentedButtonDefaults.itemShape(i, 3)) { Text(stringResource(label)) }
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
            val from = state[EntryField.Account].toLongOrNull()
            if (kind == EntryKind.Transfer) {
                AccountPicker(stringResource(Res.string.from_account), form.accounts, from, state.shown(EntryField.Account)?.let { stringResource(it) }) {
                    handler.change(EntryField.Account, it.toString())
                }
                AccountPicker(
                    stringResource(Res.string.to_account), form.accounts.filter { it.account.id != from }, state[EntryField.ToAccount].toLongOrNull(),
                    state.shown(EntryField.ToAccount)?.let { stringResource(it) },
                ) { handler.change(EntryField.ToAccount, it.toString()) }
            } else {
                Choices(
                    stringResource(Res.string.category), form.categories.filter { it.kind == kind }.map { it.id to it.name },
                    state[EntryField.Category].toLongOrNull(), state.shown(EntryField.Category)?.let { stringResource(it) },
                ) { handler.change(EntryField.Category, it.toString()) }
                AccountPicker(stringResource(Res.string.account), form.accounts, from, state.shown(EntryField.Account)?.let { stringResource(it) }) {
                    handler.change(EntryField.Account, it.toString())
                }
            }
            DayField(stringResource(Res.string.date), LocalDate.parse(state[EntryField.Day])) { handler.change(EntryField.Day, it.toString()) }
            FormField(
                label = stringResource(Res.string.note),
                value = state[EntryField.Note],
                message = null,
                onChange = { handler.change(EntryField.Note, it.take(120)) },
                onLeave = {},
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
        SaveButton(state.submit) { model.save(form) }
    }
}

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
