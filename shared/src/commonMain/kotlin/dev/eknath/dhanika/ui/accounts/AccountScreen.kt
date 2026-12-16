package dev.eknath.dhanika.ui.accounts

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import dev.eknath.dhanika.ui.transactions.ListFilter
import dev.eknath.dhanika.ui.transactions.TransactionList
import dev.eknath.dhanika.ui.transactions.PeriodSheet
import dev.eknath.dhanika.ui.transactions.FilterChip
import androidx.compose.runtime.remember
import dev.eknath.dhanika.util.Period
import dev.eknath.dhanika.ui.periodName
import dev.eknath.dhanika.designsystem.PairBars
import dev.eknath.dhanika.designsystem.BarPair
import dev.eknath.dhanika.data.EntryKind
import androidx.compose.runtime.mutableIntStateOf
import dev.eknath.state.compose.submit
import dev.eknath.dhanika.ui.BalanceSheet
import dev.eknath.dhanika.ui.BalanceForm
import dev.eknath.components.SheetWhile
import dev.eknath.components.PressLook
import dev.eknath.components.PressButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.state.asContent
import dev.eknath.state.stateFor
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.canSpend
import dev.eknath.dhanika.ui.dateName
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.absoluteValue

/** What came into an account and what left it in a month, transfers too. */
data class MonthFlow(val month: Period, val inMinor: Long, val outMinor: Long)

/** The last six months up to [now], the oldest first. */
fun monthFlows(account: Long, rows: List<EntryRow>, now: Period): List<MonthFlow> {
    val byMonth = rows.groupBy { Period.of(it.entry.day, now.startsOn) }
    return generateSequence(now) { it.earlier() }.take(6).map { month ->
        val (arrived, left) = byMonth[month].orEmpty().map { it.entry }.partition { it.kind == EntryKind.Income || it.toAccountId == account }
        MonthFlow(month, arrived.sumOf { it.amountMinor }, left.sumOf { it.amountMinor })
    }.toList().asReversed()
}

data class AccountData(val balance: AccountBalance, val rows: List<EntryRow>, val now: Period) {
    val months = monthFlows(balance.account.id, rows, now)
}

class AccountViewModel(id: Long, private val ledger: Ledger) : ViewModel() {
    val state = combine(ledger.balances.map { list -> list.find { it.account.id == id } }.filterNotNull(), ledger.entriesOf(id), ledger.currentMonth(), ::AccountData)
        .asContent().stateFor(viewModelScope)

    fun correct(account: AccountBalance, form: BalanceForm) = submit(form) { ledger.correct(account, it) }
}

/** One account: what it holds, what its terms mean in money, and its transactions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountScreen(id: Long, actions: AccountActions, onClose: () -> Unit, beside: Boolean = false) {
    val model = koinViewModel<AccountViewModel>(key = "account-$id") { parametersOf(id) }
    val state by model.state.collectAsStateWithLifecycle()
    var corrects by rememberSaveable { mutableStateOf(false) }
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
            var search by rememberSaveable { mutableStateOf("") }
            var kind by rememberSaveable { mutableStateOf<EntryKind?>(null) }
            var time by rememberSaveable { mutableStateOf("") } // a Period as text, or empty for all of it
            var picksTime by rememberSaveable { mutableStateOf(false) }
            val period = if (time.isEmpty()) null else Period.parse(time, data.now.startsOn)
            val rows = remember(data.rows, period) { if (period == null) data.rows else data.rows.filter { it.entry.day in period.firstDay..period.lastDay } }
            TransactionList(
                rows, ListFilter(search, kind), { search = it.search; kind = it.kind }, period, data.now.startsOn, onOpen = actions.onEntry, inAccount = id, narrowed = period != null,
                emptyTitle = if (period == null) stringResource(Res.string.account_empty) else stringResource(Res.string.month_empty, periodName(period)), emptyText = "",
                button = {
                    IconButton({ picksTime = true }) { Icon(AppIcons.Date, stringResource(Res.string.pick_period), tint = if (period == null) LocalContentColor.current else MaterialTheme.colorScheme.primary) }
                },
                chips = { if (period != null) FilterChip(periodName(period)) { time = "" } },
                above = {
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
                            if (data.months.count { it.inMinor + it.outMinor > 0 } > 1) Months(data.months)
                        }
                    }
                    item { SectionTitle(stringResource(Res.string.transactions), Modifier.padding(top = Space.xl)) }
                },
            )
            SheetWhile(picksTime) { PeriodSheet(period ?: data.now, onPick = { picksTime = false; time = it.toString() }, onClose = { picksTime = false }) }
        }
        SheetWhile(corrects) {
            BalanceSheet(balance, onSave = { model.correct(balance, it) }, onClose = { corrects = false })
        }
    }
}

@Composable
private fun Months(months: List<MonthFlow>) {
    var place by rememberSaveable { mutableIntStateOf(months.lastIndex) }
    val colors = MaterialTheme.colorScheme
    Panel {
        val shown = months[place]
        SectionTitle(stringResource(Res.string.in_and_out))
        PairBars(months.mapIndexed { index, it ->
            val name = periodName(it.month)
            BarPair(it.inMinor.toFloat(), it.outMinor.toFloat(), name.take(3), stringResource(Res.string.in_out_spoken, name, money(it.inMinor), money(it.outMinor)), index == place) { place = index }
        }, colors.tertiary, colors.error)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Text(periodName(shown.month), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            MoneyText("+" + money(shown.inMinor), style = MaterialTheme.typography.titleSmall, color = colors.tertiary)
            MoneyText(money(shown.outMinor), style = MaterialTheme.typography.titleSmall, color = colors.error)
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
