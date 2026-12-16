package dev.eknath.dhanika.ui.welcome

import org.jetbrains.compose.resources.StringResource
import dev.eknath.state.FormSnapshot
import dev.eknath.dhanika.ui.isLimit
import dev.eknath.dhanika.ui.accounts.label
import dev.eknath.dhanika.ui.accounts.AccountStack
import dev.eknath.dhanika.ui.accounts.AccountSheet
import dev.eknath.dhanika.ui.LocalCurrency
import dev.eknath.dhanika.ui.AppViewModel
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.data.AccountType
import dev.eknath.components.SheetFor
import dev.eknath.components.PressLook
import dev.eknath.components.Motion
import dev.eknath.components.LocalCalm
import dev.eknath.components.InkChip
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedContent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.state.Submit
import dev.eknath.state.compose.rememberForm
import dev.eknath.dhanika.ui.SaveFailed
import dev.eknath.dhanika.ui.TextOf
import dev.eknath.dhanika.ui.WelcomeField
import dev.eknath.dhanika.ui.WelcomeForm
import dev.eknath.components.PressButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.moneyKeyboard
import dev.eknath.dhanika.ui.settings.CurrencyChoice
import dev.eknath.dhanika.util.Currency
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Shown once, in two steps: how money is counted, and where it is. Everything can be changed later. */
@Composable
fun WelcomeScreen(app: AppViewModel) {
    val form = rememberForm { WelcomeForm() }
    val state by form.state.collectAsStateWithLifecycle()
    var atAccounts by rememberSaveable { mutableStateOf(false) }
    val calm = LocalCalm.current
    val accounts by app.balances.collectAsStateWithLifecycle()
    val untouched = accounts.size < 2 // accounts that were added already would be lost
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = atAccounts) { atAccounts = false }
    CompositionLocalProvider(LocalCurrency provides Currency.valueOf(state[WelcomeField.Currency])) {
        AnimatedContent(atAccounts, transitionSpec = {
            if (calm) return@AnimatedContent EnterTransition.None togetherWith ExitTransition.None
            val way = if (targetState) 1 else -1
            (slideInHorizontally(Motion.arrive()) { it / 3 * way } + fadeIn()) togetherWith (slideOutHorizontally(Motion.arrive()) { -it / 3 * way } + fadeOut())
        }) { second ->
            Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(Space.xl),
                    verticalArrangement = Arrangement.spacedBy(Space.l),
                ) { if (second) Accounts(app, form, state.submit) { atAccounts = false } else Counting(form, state, onDemo = { app.showDemo(Currency.valueOf(state[WelcomeField.Currency])) {} }.takeIf { untouched }) { atAccounts = true } }
            }
        }
    }
}

@Composable
private fun Heading(title: String, text: String) {
    Text(title, style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Counting(form: WelcomeForm, state: FormSnapshot<WelcomeField, StringResource>, onDemo: (() -> Unit)?, onNext: () -> Unit) {
    val currency = LocalCurrency.current
    Heading(stringResource(Res.string.welcome), stringResource(Res.string.welcome_text))
    Text(stringResource(Res.string.currency), style = MaterialTheme.typography.titleMedium)
    CurrencyChoice(currency) { form.change(WelcomeField.Currency, it.name) }
    TextOf(form, state, WelcomeField.Limit, stringResource(Res.string.monthly_limit), prefix = currency.symbol, keyboard = moneyKeyboard)
    PressButton(stringResource(Res.string.next), { form.leave(WelcomeField.Limit); if (isLimit(state[WelcomeField.Limit])) onNext() }, Modifier.fillMaxWidth())
    if (onDemo != null) PressButton(stringResource(Res.string.demo_look), onDemo, Modifier.fillMaxWidth(), look = PressLook.Soft)
}

/** Cash is there from the start. The others are the usual ones; every kind can be picked in the sheet that opens. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Accounts(app: AppViewModel, form: WelcomeForm, submit: Submit, onBack: () -> Unit) {
    val accounts by app.balances.collectAsStateWithLifecycle()
    var adds by rememberSaveable { mutableStateOf<AccountType?>(null) }
    var edits by rememberSaveable { mutableLongStateOf(0) }
    Heading(stringResource(Res.string.welcome_accounts), stringResource(Res.string.welcome_accounts_text))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        listOf(AccountType.Bank, AccountType.Card, AccountType.FixedDeposit, AccountType.Investment, AccountType.Loan).forEach { type ->
            InkChip(false, stringResource(type.label), { adds = type }, trailing = AppIcons.Add, role = Role.Button)
        }
    }
    AccountStack(accounts, selected = 0) { edits = it }
    SaveFailed(submit)
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        PressButton(stringResource(Res.string.back), onBack, Modifier.weight(1f), look = PressLook.Soft)
        PressButton(stringResource(Res.string.start), { app.start(form) }, Modifier.weight(1f), enabled = submit != Submit.Sending)
    }
    SheetFor(adds) { type -> AccountSheet(null, type, stringResource(type.label), app::save, onClose = { adds = null }) }
    SheetFor(accounts.find { it.account.id == edits }?.account) { account -> AccountSheet(account, account.type, "", app::save, onClose = { edits = 0 }) }
}
