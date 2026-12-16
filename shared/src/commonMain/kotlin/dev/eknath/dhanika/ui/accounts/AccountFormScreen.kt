package dev.eknath.dhanika.ui.accounts

import dev.eknath.dhanika.data.Account
import dev.eknath.state.FormSnapshot
import dev.eknath.state.compose.submit
import dev.eknath.state.compose.rememberForm
import dev.eknath.state.compose.formField
import dev.eknath.dhanika.ui.messageOf
import dev.eknath.dhanika.ui.FormSheet
import dev.eknath.dhanika.ui.TextOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.AccountGroup
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.Payout
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.state.Submit
import dev.eknath.dhanika.ui.ArchiveSwitch
import dev.eknath.dhanika.ui.Choices
import dev.eknath.dhanika.ui.DayField
import dev.eknath.dhanika.ui.LocalCurrency
import dev.eknath.dhanika.ui.SaveButton
import dev.eknath.dhanika.ui.SwitchRow
import dev.eknath.dhanika.ui.askBeforeLeaving
import dev.eknath.state.compose.keepIn
import dev.eknath.dhanika.ui.moneyKeyboard
import dev.eknath.state.compose.restoreFrom
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Null until the account is read, which is at once for a new one. */
class AccountFormViewModel(private val id: Long, private val ledger: Ledger, private val saved: SavedStateHandle) : ViewModel() {
    private val _form = MutableStateFlow<AccountForm?>(null)
    val form: StateFlow<AccountForm?> = _form

    init {
        viewModelScope.launch {
            val form = AccountForm(if (id == 0L) null else ledger.accounts.first().find { it.id == id })
            form.restoreFrom(saved)
            _form.value = form
            form.keepIn(saved)
        }
    }

    fun save(form: AccountForm) = submit(form) { ledger.save(it) }
}

@Composable
fun AccountFormScreen(id: Long, onClose: () -> Unit) {
    val model = koinViewModel<AccountFormViewModel> { parametersOf(id) }
    val form = model.form.collectAsStateWithLifecycle().value ?: return
    val state by form.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.submit) { if (state.submit == Submit.Done) onClose() }
    val leave = askBeforeLeaving(state.changed && state.submit != Submit.Done, onClose)
    Page(maxWidth = 560) {
        ScreenTitle(
            stringResource(if (id == 0L) Res.string.add_account else Res.string.edit_account),
            back = AppIcons.Back to stringResource(Res.string.back), onBack = leave,
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.l)) { Fields(form, state, isNew = id == 0L) }
        SaveButton(state.submit) { model.save(form) }
    }
}

/** Adds an account without leaving what is being done. It asks only what is needed to pick it: the rest can be filled in later, under Accounts. */
@Composable
fun AddAccountSheet(onSave: (AccountForm) -> Unit, onClose: () -> Unit) = AccountSheet(null, AccountType.Bank, "", onSave, onClose)

/** The same short form, starting with [type] and [name], or for an account that is there already: [before]. */
@Composable
fun AccountSheet(before: Account?, type: AccountType, name: String, onSave: (AccountForm) -> Unit, onClose: () -> Unit) {
    val form = rememberForm(before?.id, type) { AccountForm(before, type, name) }
    FormSheet(stringResource(if (before == null) Res.string.add_account else Res.string.edit_account), form, { onSave(form) }, onClose) { state ->
        Fields(form, state, isNew = before == null, short = true)
        Text(stringResource(Res.string.account_rest), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** [short] leaves out everything that isn't needed to start using the account. */
@Composable
private fun Fields(form: AccountForm, state: FormSnapshot<AccountField, StringResource>, isNew: Boolean, short: Boolean = false) {
    val type = state.values.type
    val symbol = LocalCurrency.current.symbol

    @Composable
    fun field(field: AccountField, label: StringResource, prefix: String? = null, keyboard: KeyboardOptions = moneyKeyboard) =
        TextOf(form, state, field, stringResource(label), prefix = prefix, keyboard = keyboard)

    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    Choices(stringResource(Res.string.type), AccountType.entries.map { it to stringResource(it.label) }, type) { form.change(AccountField.Type, it.name) }
    field(AccountField.Name, Res.string.name, keyboard = words)
    if (!short) field(AccountField.Purpose, Res.string.purpose, keyboard = words)
    field(
        AccountField.Amount,
        when (type.group) {
            AccountGroup.Everyday -> Res.string.now_have
            AccountGroup.Savings -> Res.string.now_invested
            AccountGroup.Owed -> Res.string.now_owe
        },
        prefix = symbol,
        keyboard = KeyboardOptions.Default.takeIf { type.group == AccountGroup.Everyday } ?: moneyKeyboard, // a bank account can be below zero
    )
    if (type.group == AccountGroup.Savings && isNew) {
        Text(stringResource(Res.string.move_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (short) return
    if (type.hasMonthly) field(AccountField.Monthly, if (type == AccountType.Loan) Res.string.monthly_pay else Res.string.monthly_in, prefix = symbol)
    if (type.hasRate) field(AccountField.Rate, Res.string.rate)
    if (type == AccountType.FixedDeposit) {
        Choices(stringResource(Res.string.payout), Payout.entries.map { it to stringResource(it.label) }, Payout.valueOf(state[AccountField.Payout])) { form.change(AccountField.Payout, it.name) }
    }
    if (type.isDeposit) {
        DayField(stringResource(Res.string.starts), LocalDate.parse(state[AccountField.Start])) { form.change(AccountField.Start, it.toString()) }
        DayField(
            stringResource(Res.string.ends), state[AccountField.End].takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
            messageOf(state, AccountField.End), Modifier.formField(form, AccountField.End),
        ) { form.change(AccountField.End, it.toString()); form.leave(AccountField.End) }
    }
    if (type.group != AccountGroup.Owed) {
        SwitchRow(stringResource(Res.string.in_safety_net), stringResource(Res.string.in_safety_net_help), state[AccountField.SafetyNet].toBoolean()) { form.change(AccountField.SafetyNet, it.toString()) }
    }
    SwitchRow(stringResource(Res.string.counted), stringResource(Res.string.counted_help), state[AccountField.NetWorth].toBoolean()) { form.change(AccountField.NetWorth, it.toString()) }
    if (!isNew) ArchiveSwitch(state[AccountField.Archived].toBoolean()) { form.change(AccountField.Archived, it.toString()) }
}
