package dev.eknath.dhanika.ui.welcome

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

/** Shown once. Both choices can be changed later. */
@Composable
fun WelcomeScreen(onStart: (WelcomeForm) -> Unit) {
    val form = rememberForm { WelcomeForm() }
    val state by form.state.collectAsStateWithLifecycle()
    val currency = Currency.valueOf(state[WelcomeField.Currency])
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.l),
        ) {
            Text(stringResource(Res.string.welcome), style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
            Text(stringResource(Res.string.welcome_text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(Res.string.currency), style = MaterialTheme.typography.titleMedium)
            CurrencyChoice(currency) { form.change(WelcomeField.Currency, it.name) }
            TextOf(form, state, WelcomeField.Limit, stringResource(Res.string.monthly_limit), prefix = currency.symbol, keyboard = moneyKeyboard)
            SaveFailed(state.submit)
            PressButton(stringResource(Res.string.start), { onStart(form) }, Modifier.fillMaxWidth(), enabled = state.submit != Submit.Sending)
        }
    }
}
