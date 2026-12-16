package dev.eknath.dhanika.ui.welcome

import dev.eknath.components.Steps
import org.koin.compose.viewmodel.koinViewModel
import dev.eknath.dhanika.data.defaultCategories
import dev.eknath.dhanika.ui.data.DataViewModel
import dev.eknath.dhanika.ui.data.Asks
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.RingPart
import dev.eknath.dhanika.ui.PartsRing
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.files.rememberFileOpener
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.state.Submit
import dev.eknath.state.compose.rememberForm
import dev.eknath.dhanika.ui.SaveFailed
import dev.eknath.dhanika.ui.TextOf
import dev.eknath.dhanika.ui.WelcomeField
import dev.eknath.dhanika.ui.WelcomeForm
import dev.eknath.components.PressButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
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

private const val STEPS = 3

/** Shown once, in three steps: what Dhanika does, how money is counted, and where it is. Everything can be changed later. */
@Composable
fun WelcomeScreen(app: AppViewModel) {
    val form = rememberForm { WelcomeForm() }
    val state by form.state.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(0) }
    val accounts by app.balances.collectAsStateWithLifecycle()
    val untouched = accounts.size < 2 // accounts that were added already would be lost
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = step > 0) { step-- }
    CompositionLocalProvider(LocalCurrency provides Currency.valueOf(state[WelcomeField.Currency])) {
        Steps(step, STEPS, stringResource(Res.string.welcome_step, step + 1, STEPS), Modifier.safeDrawingPadding()) { shown ->
            when (shown) {
                0 -> Hello(onDemo = { app.showDemo(Currency.valueOf(state[WelcomeField.Currency])) {} }.takeIf { untouched }, restores = untouched) { step = 1 }
                1 -> Counting(form, state, onBack = { step = 0 }) { step = 2 }
                else -> Accounts(app, form, state.submit) { step = 1 }
            }
        }
    }
}

@Composable
private fun Heading(title: String, text: String) {
    Text(title, style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** What was spent in the example, for the first categories, in hundredths. */
private val example = listOf(1_250_000L, 420_000L, 680_000L, 350_000L, 180_000L)
private const val EXAMPLE_LIMIT = 4_500_000L

/** Shows the idea with a ring that works, and lets someone who has a backup skip the rest. */
@Composable
private fun ColumnScope.Hello(onDemo: (() -> Unit)?, restores: Boolean, onNext: () -> Unit) {
    val parts = remember { defaultCategories.zip(example) { category, minor -> RingPart(category.name, minor, category.color, category.icon) }.sortedByDescending { it.minor } }
    PartsRing(parts, EXAMPLE_LIMIT, Modifier.size(232.dp).align(Alignment.CenterHorizontally), onOpen = null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MoneyText(money(EXAMPLE_LIMIT - example.sum()), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(Res.string.budget_left), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Heading(stringResource(Res.string.welcome), stringResource(Res.string.welcome_text))
    Column {
        ListRow(stringResource(Res.string.welcome_limit), stringResource(Res.string.welcome_limit_text), icon = AppIcons.Budget, dot = MaterialTheme.colorScheme.primary)
        ListRow(stringResource(Res.string.welcome_places), stringResource(Res.string.welcome_places_text), icon = AppIcons.Accounts, dot = MaterialTheme.colorScheme.primary)
        ListRow(stringResource(Res.string.welcome_private), stringResource(Res.string.welcome_private_text), icon = AppIcons.Lock, dot = MaterialTheme.colorScheme.primary)
    }
    PressButton(stringResource(Res.string.set_up), onNext, Modifier.fillMaxWidth())
    if (onDemo != null) PressButton(stringResource(Res.string.demo_look), onDemo, Modifier.fillMaxWidth(), look = PressLook.Soft)
    if (restores) Restore(Modifier.align(Alignment.CenterHorizontally))
}

/** Once it is restored, the app opens by itself: a backup is always from one that was set up. */
@Composable
private fun Restore(modifier: Modifier) {
    val model = koinViewModel<DataViewModel>()
    val news by model.news.collectAsStateWithLifecycle()
    val open = rememberFileOpener(model::openBackup)
    TextButton({ model.told(); open() }, modifier) { Text(stringResource(Res.string.backup_open)) }
    news?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
    Asks(model)
}

@Composable
private fun Counting(form: WelcomeForm, state: FormSnapshot<WelcomeField, StringResource>, onBack: () -> Unit, onNext: () -> Unit) {
    val currency = LocalCurrency.current
    Heading(stringResource(Res.string.welcome_counting), stringResource(Res.string.welcome_counting_text))
    Text(stringResource(Res.string.currency), style = MaterialTheme.typography.titleMedium)
    CurrencyChoice(currency) { form.change(WelcomeField.Currency, it.name) }
    TextOf(form, state, WelcomeField.Limit, stringResource(Res.string.monthly_limit), prefix = currency.symbol, keyboard = moneyKeyboard)
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        PressButton(stringResource(Res.string.back), onBack, Modifier.weight(1f), look = PressLook.Soft)
        PressButton(stringResource(Res.string.next), { form.leave(WelcomeField.Limit); if (isLimit(state[WelcomeField.Limit])) onNext() }, Modifier.weight(1f))
    }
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
