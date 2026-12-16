package dev.eknath.dhanika.ui.accounts

import dev.eknath.components.Scene
import dev.eknath.dhanika.designsystem.Palette
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import dev.eknath.components.StackCard
import dev.eknath.components.CardStack
import dev.eknath.dhanika.ui.SafetySheet
import dev.eknath.dhanika.ui.SafetyForm
import dev.eknath.dhanika.designsystem.bottomRoom
import dev.eknath.components.SheetWhile
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.data.AccountGroup
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.Payout
import dev.eknath.dhanika.data.Worth
import dev.eknath.dhanika.data.worth
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.dhanika.designsystem.Meter
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Slice
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.SplitBar
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.state.asContent
import dev.eknath.state.stateFor
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.Figure
import dev.eknath.dhanika.ui.dateName
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.util.editableMoney
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

val AccountType.label: StringResource
    get() = when (this) {
        AccountType.Cash -> Res.string.type_cash
        AccountType.Bank -> Res.string.type_bank
        AccountType.FixedDeposit -> Res.string.type_fd
        AccountType.RecurringDeposit -> Res.string.type_rd
        AccountType.Investment -> Res.string.type_investment
        AccountType.Card -> Res.string.type_card
        AccountType.Loan -> Res.string.type_loan
    }

private val AccountType.color: Color get() = Palette.Inks[ordinal % Palette.Inks.size]

val Payout.label: StringResource
    get() = when (this) {
        Payout.AtEnd -> Res.string.pay_end
        Payout.Daily -> Res.string.pay_daily
        Payout.Monthly -> Res.string.pay_monthly
        Payout.EveryTwoMonths -> Res.string.pay_two
        Payout.Quarterly -> Res.string.pay_quarter
        Payout.HalfYearly -> Res.string.pay_half
        Payout.Yearly -> Res.string.pay_year
    }

/** What can be opened from an account. */
class AccountActions(val onForm: (id: Long) -> Unit, val onEntry: (id: Long) -> Unit, val onMoveTo: (account: Long) -> Unit, val onAdd: (account: Long) -> Unit)

data class AccountsData(val accounts: List<AccountBalance>, val worth: Worth)

@OptIn(ExperimentalCoroutinesApi::class)
class AccountsViewModel(ledger: Ledger) : ViewModel() {
    val state = combine(ledger.balances, ledger.currentMonth().flatMapLatest(ledger::usualMonth)) { accounts, usual -> AccountsData(accounts, worth(accounts, usual)) }
        .asContent().stateFor(viewModelScope)
}

/** Net worth, the safety net and every account. On a wide window an account opens beside the list. */
@Composable
fun AccountsScreen(safetyMonths: Int, onSafetyMonths: (SafetyForm) -> Unit, actions: AccountActions, onOpen: (Long) -> Unit) {
    if (LocalWindowWidth.current != WindowWidth.Expanded) {
        AccountList(safetyMonths, onSafetyMonths, selected = 0, actions, onOpen)
        return
    }
    var selected by rememberSaveable { mutableLongStateOf(0) }
    Row {
        Box(Modifier.weight(1f)) { AccountList(safetyMonths, onSafetyMonths, selected, actions) { selected = it } }
        VerticalDivider()
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (selected == 0L) EmptyMessage(stringResource(Res.string.pick_account), stringResource(Res.string.pick_one_text), scene = Scene.Press)
            else key(selected) { AccountScreen(selected, actions, onClose = { selected = 0 }, beside = true) }
        }
    }
}

@Composable
private fun AccountList(safetyMonths: Int, onSafetyMonths: (SafetyForm) -> Unit, selected: Long, actions: AccountActions, onOpen: (Long) -> Unit) {
    val state by koinViewModel<AccountsViewModel>().state.collectAsStateWithLifecycle()
    var editsGoal by rememberSaveable { mutableStateOf(false) }
    Page(maxWidth = 640) {
        ScreenTitle(stringResource(Res.string.accounts))
        ContentHost(state) { data ->
            val (archived, active) = data.accounts.partition { it.account.archived }
            LazyColumn(contentPadding = PaddingValues(bottom = bottomRoom)) {
                item { WorthFigure(data.worth) }
                item { SafetyNet(data, safetyMonths, Modifier.padding(top = Space.xl)) { editsGoal = true } }
                listOf(
                    AccountGroup.Everyday to Res.string.group_everyday, AccountGroup.Savings to Res.string.group_savings, AccountGroup.Owed to Res.string.group_owed,
                ).forEach { (group, title) -> section(title, active.filter { it.account.type.group == group }, selected, onOpen) }
                section(Res.string.archived_accounts, archived, selected, onOpen)
            }
        }
    }
    SheetWhile(editsGoal) {
        SafetySheet(safetyMonths, onSafetyMonths, onClose = { editsGoal = false })
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(title: StringResource, accounts: List<AccountBalance>, selected: Long, onOpen: (Long) -> Unit) {
    if (accounts.isEmpty()) return
    item {
        SectionTitle(stringResource(title), Modifier.padding(top = Space.xl)) {
            Balance(accounts.filter { it.account.inNetWorth }.sumOf { it.balanceMinor }, MaterialTheme.typography.titleSmall)
        }
    }
    item {
        AccountStack(accounts, selected, onOpen)
    }
}

/** Accounts as cards in a wallet, with the [selected] one pulled out. */
@Composable
fun AccountStack(accounts: List<AccountBalance>, selected: Long, onOpen: (Long) -> Unit) {
    CardStack(accounts.map { item ->
        StackCard(item.account.id, item.account.type.color, { onOpen(item.account.id) }) { ink ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                Column(Modifier.weight(1f)) {
                    Text(item.account.name, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    describe(item.account)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                MoneyText(money(item.balanceMinor), color = ink)
            }
        }
    }, open = selected.takeIf { it != 0L })
}

@Composable
private fun describe(account: Account): String? {
    val type = stringResource(account.type.label)
    val first = account.purpose.ifEmpty { type }
    val end = account.endDay.takeIf { account.type.group == AccountGroup.Savings }
    val text = if (end == null) first.takeIf { it != account.name } else stringResource(Res.string.account_until, first, dateName(end))
    if (account.inNetWorth) return text
    return listOfNotNull(text, stringResource(Res.string.not_counted)).joinToString(", ")
}

@Composable
fun Balance(minor: Long, style: TextStyle = MaterialTheme.typography.titleMedium) =
    MoneyText(money(minor), style = style, color = if (minor < 0) MaterialTheme.colorScheme.error else Color.Unspecified)

@Composable
private fun WorthFigure(worth: Worth) {
    val all = (worth.ownedMinor + worth.owedMinor).coerceAtLeast(1).toFloat()
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(stringResource(Res.string.net_worth), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Balance(worth.netMinor, MaterialTheme.typography.displayMedium)
        if (worth.owedMinor > 0) {
            SplitBar(listOf(Slice(worth.ownedMinor / all, MaterialTheme.colorScheme.primary), Slice(worth.owedMinor / all, MaterialTheme.colorScheme.error)))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
                Figure(stringResource(Res.string.you_have), money(worth.ownedMinor), MaterialTheme.colorScheme.primary)
                Figure(stringResource(Res.string.you_owe), money(worth.owedMinor), MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SafetyNet(data: AccountsData, goal: Int, modifier: Modifier, onGoal: () -> Unit) {
    val worth = data.worth
    val months = worth.safetyMonths
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Panel(modifier) {
        SectionTitle(stringResource(Res.string.safety_net)) { TextButton(onGoal) { Text(stringResource(Res.string.safety_goal, goal)) } }
        if (data.accounts.none { it.account.inSafetyNet }) {
            Text(stringResource(Res.string.safety_empty), style = MaterialTheme.typography.bodyMedium, color = quiet)
            return@Panel
        }
        Balance(worth.safetyMinor, MaterialTheme.typography.headlineMedium)
        if (months == null) {
            Text(stringResource(Res.string.safety_no_month), style = MaterialTheme.typography.bodyMedium, color = quiet)
            return@Panel
        }
        Meter((months / goal).toFloat().coerceAtMost(1f), color = MaterialTheme.colorScheme.tertiary)
        Text(stringResource(Res.string.safety_covers, editableMoney((months * 10).roundToInt() * 10L).removeSuffix("0").removeSuffix(".")), style = MaterialTheme.typography.bodyMedium)
        val missing = (worth.usualMonthMinor ?: 0) * goal - worth.safetyMinor
        Text(
            if (missing > 0) stringResource(Res.string.safety_need, money(missing)) else stringResource(Res.string.safety_reached),
            style = MaterialTheme.typography.bodyMedium, color = if (missing > 0) quiet else MaterialTheme.colorScheme.tertiary,
        )
    }
}
