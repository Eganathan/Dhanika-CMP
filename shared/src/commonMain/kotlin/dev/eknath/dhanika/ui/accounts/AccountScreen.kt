package dev.eknath.dhanika.ui.accounts

import androidx.compose.foundation.layout.Box
import dev.eknath.components.SheetWhile
import dev.eknath.components.PressLook
import dev.eknath.components.PressButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.data.AccountGroup
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.Payout
import dev.eknath.dhanika.data.depositPlan
import dev.eknath.dhanika.data.loanPlan
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.FormField
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.state.asContent
import dev.eknath.dhanika.state.stateFor
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.EditDialog
import dev.eknath.dhanika.ui.EntryLine
import dev.eknath.dhanika.ui.LocalCurrency
import dev.eknath.dhanika.ui.canSpend
import dev.eknath.dhanika.ui.dateName
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.parseBalance
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.absoluteValue

data class AccountData(val balance: AccountBalance, val rows: List<EntryRow>)

class AccountViewModel(id: Long, private val ledger: Ledger) : ViewModel() {
    val state = combine(ledger.balances.map { list -> list.find { it.account.id == id } }.filterNotNull(), ledger.entriesOf(id), ::AccountData)
        .asContent().stateFor(viewModelScope)

    fun correct(account: AccountBalance, balanceMinor: Long, onFail: () -> Unit) = write(onFail) { ledger.correct(account, balanceMinor) }
}

/** One account: what it holds, what its terms mean in money, and its transactions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountScreen(id: Long, actions: AccountActions, onClose: () -> Unit, beside: Boolean = false) {
    val model = koinViewModel<AccountViewModel>(key = "account-$id") { parametersOf(id) }
    val state by model.state.collectAsStateWithLifecycle()
    var corrects by rememberSaveable { mutableStateOf(false) }
    val fail = rememberFail()
    ContentHost(state) { data ->
        val balance = data.balance
        val account = balance.account
        val owed = account.type.group == AccountGroup.Owed
        val isInvestment = account.type == AccountType.Investment
        Page(maxWidth = 640) {
            ScreenTitle(
                account.name,
                back = if (beside) AppIcons.Close to stringResource(Res.string.close) else AppIcons.Back to stringResource(Res.string.back),
                onBack = onClose,
                actions = { TextButton({ actions.onForm(id) }) { Text(stringResource(Res.string.edit)) } },
            )
            LazyColumn(contentPadding = PaddingValues(bottom = Space.xl)) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
                        Text(
                            listOf(stringResource(account.type.label), account.purpose).filter { it.isNotEmpty() }.joinToString(", "),
                            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Balance(balance.balanceMinor, MaterialTheme.typography.displayMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                            if (account.canSpend) PressButton(stringResource(Res.string.add_transaction), { actions.onAdd(id) })
                            if (account.type.group != AccountGroup.Everyday) {
                                PressButton(stringResource(if (owed) Res.string.pay_back else Res.string.add_money), { actions.onMoveTo(id) }, look = if (account.canSpend) PressLook.Soft else PressLook.Solid)
                            }
                            PressButton(stringResource(if (isInvestment) Res.string.update_value else Res.string.correct_balance), { corrects = true }, look = PressLook.Soft)
                        }
                        when (account.type) {
                            AccountType.Investment -> InvestmentTerms(balance)
                            AccountType.FixedDeposit, AccountType.RecurringDeposit -> DepositTerms(balance)
                            AccountType.Loan -> LoanTerms(balance)
                            else -> {}
                        }
                    }
                }
                item { SectionTitle(stringResource(Res.string.transactions), Modifier.padding(top = Space.xl)) }
                if (data.rows.isEmpty()) item { EmptyMessage(stringResource(Res.string.account_empty), "") }
                items(data.rows, key = { it.entry.id }) { Box(Modifier.animateItem()) { EntryLine(it, showDay = true, inAccount = id) { actions.onEntry(it.entry.id) } } }
            }
        }
        SheetWhile(corrects) {
            CorrectDialog(balance, onSave = { model.correct(balance, it, fail) }, onClose = { corrects = false })
        }
    }
}

@Composable
private fun Term(label: String, value: String, color: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MoneyText(value, style = MaterialTheme.typography.titleSmall, color = color)
    }
}

@Composable
private fun InvestmentTerms(balance: AccountBalance) {
    val gain = balance.account.adjustMinor
    val share = if (balance.paidInMinor > 0) " (${editableMoney(gain.absoluteValue * 10_000 / balance.paidInMinor)}%)" else ""
    Panel {
        Term(stringResource(Res.string.invested), money(balance.paidInMinor))
        Term(
            stringResource(if (gain < 0) Res.string.loss else Res.string.gain), money(gain.absoluteValue) + share,
            if (gain < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
        )
    }
}

@Composable
private fun DepositTerms(balance: AccountBalance) {
    val account = balance.account
    Panel {
        account.rateBasis?.let { Term(stringResource(Res.string.interest_rate), stringResource(Res.string.percent, editableMoney(it.toLong()))) }
        account.monthlyMinor?.takeIf { account.type == AccountType.RecurringDeposit }?.let { Term(stringResource(Res.string.monthly_in), money(it)) }
        account.payout?.takeIf { account.type == AccountType.FixedDeposit }?.let { Term(stringResource(Res.string.payout), stringResource(it.label)) }
        account.endDay?.let { Term(stringResource(Res.string.ends), dateName(it)) }
        val plan = depositPlan(balance, today()) ?: return@Panel
        plan.eachPayoutMinor?.let { Term(stringResource(Res.string.each_payout), money(it)) }
        plan.nextPayout?.let { Term(stringResource(Res.string.next_payout), dateName(it)) }
        Term(stringResource(Res.string.interest_total), money(plan.interestMinor), MaterialTheme.colorScheme.tertiary)
        // Interest that was paid along the way is no longer in the deposit.
        val keptToTheEnd = account.type == AccountType.RecurringDeposit || account.payout == Payout.AtEnd
        Term(stringResource(Res.string.at_end_total), money(plan.paidInMinor + if (keptToTheEnd) plan.interestMinor else 0))
        Text(stringResource(Res.string.estimate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LoanTerms(balance: AccountBalance) {
    val account = balance.account
    val plan = loanPlan(balance)
    if (account.rateBasis == null && plan == null) return
    Panel {
        account.rateBasis?.let { Term(stringResource(Res.string.interest_rate), stringResource(Res.string.percent, editableMoney(it.toLong()))) }
        account.monthlyMinor?.let { Term(stringResource(Res.string.monthly_pay), money(it)) }
        if (plan == null) return@Panel
        if (plan.payments == null) {
            Text(stringResource(Res.string.never_ends), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        } else {
            Term(stringResource(Res.string.payments_left), stringResource(Res.string.about_count, plan.payments))
            Term(stringResource(Res.string.interest_left), money(plan.interestMinor))
            Text(stringResource(Res.string.estimate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** For when the real number moved on its own: a fund grew, or a loan added interest. */
@Composable
private fun CorrectDialog(balance: AccountBalance, onSave: (Long) -> Unit, onClose: () -> Unit) {
    val type = balance.account.type
    val sign = if (type.group == AccountGroup.Owed) -1 else 1
    var text by rememberSaveable { mutableStateOf(editableMoney(balance.balanceMinor * sign)) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val amount = parseBalance(text)
    EditDialog(stringResource(if (type == AccountType.Investment) Res.string.update_value else Res.string.correct_balance), onClose = onClose, onSave = {
        tried = true
        if (amount != null) { onSave(amount * sign); onClose() }
    }) {
        FormField(
            stringResource(if (type == AccountType.Investment) Res.string.value_now else if (sign < 0) Res.string.owed_now else Res.string.balance_now),
            text, stringResource(Res.string.need_amount).takeIf { tried && amount == null }, { text = it }, {}, prefix = LocalCurrency.current.symbol,
        )
    }
}
