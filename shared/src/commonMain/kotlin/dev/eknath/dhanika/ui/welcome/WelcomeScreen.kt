package dev.eknath.dhanika.ui.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.eknath.dhanika.designsystem.FormField
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.moneyKeyboard
import dev.eknath.dhanika.ui.settings.CurrencyChoice
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.util.parseMoney
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Shown once. Both choices can be changed later. */
@Composable
fun WelcomeScreen(onStart: (Currency, Long?, onFail: () -> Unit) -> Unit) {
    var currency by rememberSaveable { mutableStateOf(Currency.INR) }
    var limit by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val ready = limit.isBlank() || parseMoney(limit) != null
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.l),
        ) {
            Text(stringResource(Res.string.welcome), style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
            Text(stringResource(Res.string.welcome_text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(Res.string.currency), style = MaterialTheme.typography.titleMedium)
            CurrencyChoice(currency) { currency = it }
            FormField(
                label = stringResource(Res.string.monthly_limit),
                value = limit,
                message = stringResource(Res.string.need_amount).takeIf { tried && !ready },
                onChange = { limit = it },
                onLeave = { tried = true },
                prefix = currency.symbol,
                keyboard = moneyKeyboard,
            )
            if (failed) Text(stringResource(Res.string.retry_later), color = MaterialTheme.colorScheme.error)
            Button({
                tried = true
                if (ready) onStart(currency, parseMoney(limit)?.takeIf { it > 0 }) { failed = true }
            }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(Res.string.start)) }
        }
    }
}
