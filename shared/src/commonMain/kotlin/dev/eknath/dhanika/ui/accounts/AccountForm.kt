package dev.eknath.dhanika.ui.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountGroup
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.Payout
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.FormField
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.state.FormHandler
import dev.eknath.dhanika.state.FormState
import dev.eknath.dhanika.state.Submit
import dev.eknath.dhanika.ui.ArchiveSwitch
import dev.eknath.dhanika.ui.Choices
import dev.eknath.dhanika.ui.DayField
import dev.eknath.dhanika.ui.LocalCurrency
import dev.eknath.dhanika.ui.SaveButton
import dev.eknath.dhanika.ui.SwitchRow
import dev.eknath.dhanika.ui.askBeforeLeaving
import dev.eknath.dhanika.ui.keepIn
import dev.eknath.dhanika.ui.moneyKeyboard
import dev.eknath.dhanika.ui.restoreFrom
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.parseBalance
import dev.eknath.dhanika.util.parseMoney
import dev.eknath.dhanika.util.today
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

enum class AccountField { Type, Name, Purpose, Amount, Rate, Payout, Start, End, Monthly, SafetyNet, Archived }

private val Map<AccountField, String>.type get() = AccountType.valueOf(getValue(AccountField.Type))
private val AccountType.isDeposit get() = this == AccountType.FixedDeposit || this == AccountType.RecurringDeposit
private val AccountType.hasRate get() = isDeposit || this == AccountType.Loan
private val AccountType.hasMonthly get() = this == AccountType.RecurringDeposit || this == AccountType.Loan

/** Only fields that the type has are checked. A rate is optional, since not everyone knows theirs. */
fun checkAccount(values: Map<AccountField, String>): Map<AccountField, StringResource> = buildMap {
    val type = values.type
    fun text(field: AccountField) = values.getValue(field)
    if (text(AccountField.Name).isBlank()) put(AccountField.Name, Res.string.need_name)
    if (parseBalance(text(AccountField.Amount)) == null) put(AccountField.Amount, Res.string.need_amount)
    if (type.hasRate && text(AccountField.Rate).isNotBlank() && (parseMoney(text(AccountField.Rate)) ?: 100_01) > 100_00) put(AccountField.Rate, Res.string.need_rate)
    if (type.hasMonthly && text(AccountField.Monthly).isNotBlank() && parseMoney(text(AccountField.Monthly)) == null) put(AccountField.Monthly, Res.string.need_amount)
    if (type.isDeposit && text(AccountField.End).isNotEmpty() && text(AccountField.End) <= text(AccountField.Start)) put(AccountField.End, Res.string.need_end)
}

/** Writes the form over [before], so what the form doesn't show is kept. */
fun Map<AccountField, String>.toAccount(before: Account?): Account {
    val type = type
    val amount = requireNotNull(parseBalance(getValue(AccountField.Amount)))
    return (before ?: Account(name = "")).copy(
        name = getValue(AccountField.Name).trim(),
        type = type,
        purpose = getValue(AccountField.Purpose).trim(),
        openingMinor = if (type.group == AccountGroup.Owed) -amount else amount,
        rateBasis = parseMoney(getValue(AccountField.Rate))?.toInt()?.takeIf { type.hasRate },
        payout = Payout.valueOf(getValue(AccountField.Payout)).takeIf { type == AccountType.FixedDeposit },
        startDay = LocalDate.parse(getValue(AccountField.Start)).takeIf { type.isDeposit },
        endDay = getValue(AccountField.End).takeIf { type.isDeposit && it.isNotEmpty() }?.let(LocalDate::parse),
        monthlyMinor = parseMoney(getValue(AccountField.Monthly))?.takeIf { type.hasMonthly && it > 0 },
        inSafetyNet = getValue(AccountField.SafetyNet).toBoolean() && type.group != AccountGroup.Owed,
        archived = getValue(AccountField.Archived).toBoolean(),
    )
}

private fun valuesOf(account: Account?) = mapOf(
    AccountField.Type to (account?.type ?: AccountType.Bank).name,
    AccountField.Name to account?.name.orEmpty(),
    AccountField.Purpose to account?.purpose.orEmpty(),
    AccountField.Amount to editableMoney((account?.openingMinor ?: 0) * if (account?.type?.group == AccountGroup.Owed) -1 else 1),
    AccountField.Rate to account?.rateBasis?.let { editableMoney(it.toLong()) }.orEmpty(),
    AccountField.Payout to (account?.payout ?: Payout.AtEnd).name,
    AccountField.Start to (account?.startDay ?: today()).toString(),
    AccountField.End to account?.endDay?.toString().orEmpty(),
    AccountField.Monthly to account?.monthlyMinor?.let(::editableMoney).orEmpty(),
    AccountField.SafetyNet to (account?.inSafetyNet ?: false).toString(),
    AccountField.Archived to (account?.archived ?: false).toString(),
)

typealias AccountFormHandler = FormHandler<AccountField, StringResource>

/** Null until the account is read, which is at once for a new one. */
class AccountFormViewModel(private val id: Long, private val ledger: Ledger, private val saved: SavedStateHandle) : ViewModel() {
    private var before: Account? = null
    private val _form = MutableStateFlow<AccountFormHandler?>(null)
    val form: StateFlow<AccountFormHandler?> = _form

    init {
        viewModelScope.launch {
            before = if (id == 0L) null else ledger.accounts.first().find { it.id == id }
            val handler = AccountFormHandler(valuesOf(before), ::checkAccount)
            handler.restoreFrom(saved)
            _form.value = handler
            handler.keepIn(saved)
        }
    }

    fun save(form: AccountFormHandler) {
        viewModelScope.launch { form.submit { ledger.save(it.toAccount(before)) } }
    }
}

@Composable
fun AccountFormScreen(id: Long, onClose: () -> Unit) {
    val model = koinViewModel<AccountFormViewModel> { parametersOf(id) }
    val handler = model.form.collectAsStateWithLifecycle().value ?: return
    val state by handler.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.submit) { if (state.submit == Submit.Done) onClose() }
    val leave = askBeforeLeaving(state.changed && state.submit != Submit.Done, onClose)
    Page(maxWidth = 560) {
        ScreenTitle(
            stringResource(if (id == 0L) Res.string.add_account else Res.string.edit_account),
            back = AppIcons.Back to stringResource(Res.string.back), onBack = leave,
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.l)) { Fields(handler, state, isNew = id == 0L) }
        SaveButton(state.submit) { model.save(handler) }
    }
}

@Composable
private fun ColumnScope.Fields(handler: AccountFormHandler, state: FormState<AccountField, StringResource>, isNew: Boolean) {
    val type = state.values.type
    val symbol = LocalCurrency.current.symbol

    @Composable
    fun field(field: AccountField, label: StringResource, prefix: String? = null, keyboard: KeyboardOptions = moneyKeyboard) = FormField(
        stringResource(label), state[field], state.shown(field)?.let { stringResource(it) }, { handler.change(field, it.take(40)) }, { handler.leave(field) },
        prefix = prefix, keyboard = keyboard,
    )

    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    Choices(stringResource(Res.string.type), AccountType.entries.map { it to stringResource(it.label) }, type) { handler.change(AccountField.Type, it.name) }
    field(AccountField.Name, Res.string.name, keyboard = words)
    field(AccountField.Purpose, Res.string.purpose, keyboard = words)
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
    if (type.hasMonthly) field(AccountField.Monthly, if (type == AccountType.Loan) Res.string.monthly_pay else Res.string.monthly_in, prefix = symbol)
    if (type.hasRate) field(AccountField.Rate, Res.string.rate)
    if (type == AccountType.FixedDeposit) {
        Choices(stringResource(Res.string.payout), Payout.entries.map { it to stringResource(it.label) }, Payout.valueOf(state[AccountField.Payout])) { handler.change(AccountField.Payout, it.name) }
    }
    if (type.isDeposit) {
        DayField(stringResource(Res.string.starts), LocalDate.parse(state[AccountField.Start])) { handler.change(AccountField.Start, it.toString()) }
        DayField(
            stringResource(Res.string.ends), state[AccountField.End].takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
            state.shown(AccountField.End)?.let { stringResource(it) },
        ) { handler.change(AccountField.End, it.toString()); handler.leave(AccountField.End) }
    }
    if (type.group != AccountGroup.Owed) {
        SwitchRow(stringResource(Res.string.in_safety_net), stringResource(Res.string.in_safety_net_help), state[AccountField.SafetyNet].toBoolean()) { handler.change(AccountField.SafetyNet, it.toString()) }
    }
    if (!isNew) ArchiveSwitch(state[AccountField.Archived].toBoolean()) { handler.change(AccountField.Archived, it.toString()) }
}
