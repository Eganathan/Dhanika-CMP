package dev.eknath.dhanika.ui.entry

import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import dev.eknath.dhanika.util.typedMoney
import dev.eknath.dhanika.ui.dotColor
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.components.typeAmount
import dev.eknath.components.SlidePicker
import dev.eknath.components.RollingNumber
import dev.eknath.components.DELETE_KEY
import dev.eknath.components.AmountPad
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.focusable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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

@Composable
private fun EntryFormContent(form: EntryForm, model: EntryViewModel, isNew: Boolean, beside: Boolean, onClose: () -> Unit, onChanged: (Boolean) -> Unit) {
    val handler = form.handler
    val state by handler.state.collectAsStateWithLifecycle()
    val leave = askBeforeLeaving(state.changed && state.submit != Submit.Done, onClose)
    LaunchedEffect(state.changed) { onChanged(state.changed) }
    val focus = LocalFocusManager.current
    val compact = LocalWindowWidth.current == WindowWidth.Compact
    var typing by rememberSaveable { mutableStateOf(isNew) } // adding starts with the amount
    val done = { typing = false } // the number keys are only there for the amount: anything else puts them away
    val pad = @Composable {
        AmountPad(
            state[EntryField.Amount], { handler.change(EntryField.Amount, it) }, AppIcons.Backspace, stringResource(Res.string.delete),
            Modifier.widthIn(max = 400.dp),
        )
    }
    LaunchedEffect(state.submit) { if (state.submit == Submit.Done) onClose() }

    Page(Modifier.typesAmount(typing, state[EntryField.Amount]) { handler.change(EntryField.Amount, it) }, maxWidth = 560) {
        ScreenTitle(
            stringResource(if (isNew) Res.string.add_transaction else Res.string.edit_transaction),
            back = if (beside) AppIcons.Close to stringResource(Res.string.close) else AppIcons.Back to stringResource(Res.string.back),
            onBack = leave,
            actions = { form.entry?.let { DeleteButton(form, model, onClose) } },
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            val kind = EntryKind.valueOf(state[EntryField.Kind])
            SlidePicker(
                listOf(EntryKind.Expense to stringResource(Res.string.expense), EntryKind.Income to stringResource(Res.string.income), EntryKind.Transfer to stringResource(Res.string.transfer)),
                kind, { model.changeKind(form, it) },
            )
            Amount(state[EntryField.Amount], state.shown(EntryField.Amount)?.let { stringResource(it) }, typing) { if (!typing) focus.clearFocus(); typing = true }
            AnimatedVisibility(typing && !compact, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { pad() }
            val from = state[EntryField.Account].toLongOrNull()
            if (kind == EntryKind.Transfer) {
                AccountPicker(stringResource(Res.string.from_account), form.accounts, from, state.shown(EntryField.Account)?.let { stringResource(it) }, onOpen = done) {
                    handler.change(EntryField.Account, it.toString())
                }
                AccountPicker(
                    stringResource(Res.string.to_account), form.accounts.filter { it.account.id != from }, state[EntryField.ToAccount].toLongOrNull(),
                    state.shown(EntryField.ToAccount)?.let { stringResource(it) }, onOpen = done,
                ) { handler.change(EntryField.ToAccount, it.toString()) }
            } else {
                Choices(
                    stringResource(Res.string.category), form.categories.filter { it.kind == kind }.map { it.id to it.name },
                    state[EntryField.Category].toLongOrNull(), state.shown(EntryField.Category)?.let { stringResource(it) },
                    color = { id -> form.categories.find { it.id == id }?.let { dotColor(it.color) } },
                ) { done(); handler.change(EntryField.Category, it.toString()) }
                AccountPicker(stringResource(Res.string.account), form.accounts, from, state.shown(EntryField.Account)?.let { stringResource(it) }, onOpen = done) {
                    handler.change(EntryField.Account, it.toString())
                }
            }
            DayField(stringResource(Res.string.date), LocalDate.parse(state[EntryField.Day]), onOpen = done) { handler.change(EntryField.Day, it.toString()) }
            FormField(
                label = stringResource(Res.string.note),
                value = state[EntryField.Note],
                message = null,
                onChange = { handler.change(EntryField.Note, it.take(120)) },
                onLeave = {},
                modifier = Modifier.onFocusChanged { if (it.isFocused) done() },
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
        AnimatedVisibility(typing && compact, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { pad() }
        SaveButton(state.submit) { model.save(form) }
    }
}

/** The amount, large. Pressing it brings the number keys back. */
@Composable
private fun Amount(value: String, message: String?, typing: Boolean, onOpen: () -> Unit) {
    val label = stringResource(Res.string.amount)
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = onOpen).padding(vertical = Space.s)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (typing) colors.primary else colors.onSurfaceVariant)
        RollingNumber(typedMoney(value, LocalCurrency.current), MaterialTheme.typography.displayLarge.forMoney().copy(color = if (value.isEmpty()) colors.outline else colors.onBackground))
        if (message != null) Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.error)
    }
}

/** A real keyboard types into the amount too, while the number keys are shown. */
@Composable
private fun Modifier.typesAmount(on: Boolean, value: String, onChange: (String) -> Unit): Modifier {
    if (!on) return this
    val here = remember { FocusRequester() }
    LaunchedEffect(Unit) { here.requestFocus() }
    return onKeyEvent { event ->
        val key = if (event.key == Key.Backspace) DELETE_KEY else event.utf16CodePoint.toChar().let { if (it == ',') '.' else it }
        val known = key == DELETE_KEY || key == '.' || key in '0'..'9'
        if (known && event.type == KeyEventType.KeyDown) onChange(typeAmount(value, key))
        known
    }.focusRequester(here).focusable()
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
