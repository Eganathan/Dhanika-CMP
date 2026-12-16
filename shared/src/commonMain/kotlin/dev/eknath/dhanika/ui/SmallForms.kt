package dev.eknath.dhanika.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.data.AccountGroup
import dev.eknath.dhanika.data.AccountType
import dev.eknath.state.FormHandler
import dev.eknath.state.FormState
import dev.eknath.state.compose.rememberForm
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.parseBalance
import dev.eknath.dhanika.util.parseMoney
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// The forms with one or two fields. The larger ones have a file each: EntryForm, AccountForm and CategoryForm.

internal fun isLimit(text: String) = text.isBlank() || parseMoney(text) != null

/** Empty or zero means no limit. */
private fun limitOf(text: String) = parseMoney(text)?.takeIf { it > 0 }

enum class LimitField { Amount }

class LimitForm(current: Long?) : FormState<LimitField, StringResource, Long?> by FormHandler(
    initial = mapOf(LimitField.Amount to current?.let(::editableMoney).orEmpty()),
    check = { if (isLimit(it.getValue(LimitField.Amount))) emptyMap() else mapOf(LimitField.Amount to Res.string.need_amount) },
    make = { limitOf(it.getValue(LimitField.Amount)) },
)

@Composable
fun LimitSheet(title: String, current: Long?, key: Any, onSave: (LimitForm) -> Unit, onClose: () -> Unit) {
    val form = rememberForm(key) { LimitForm(current) }
    FormSheet(title, form, { onSave(form) }, onClose) { state ->
        TextOf(form, state, LimitField.Amount, stringResource(Res.string.amount), prefix = LocalCurrency.current.symbol, keyboard = moneyKeyboard)
        Text(stringResource(Res.string.limit_help), style = MaterialTheme.typography.bodySmall)
    }
}

enum class WelcomeField { Currency, Limit }

data class Welcome(val currency: Currency, val limitMinor: Long?)

class WelcomeForm : FormState<WelcomeField, StringResource, Welcome> by FormHandler(
    initial = mapOf(WelcomeField.Currency to Currency.INR.name, WelcomeField.Limit to ""),
    check = { if (isLimit(it.getValue(WelcomeField.Limit))) emptyMap() else mapOf(WelcomeField.Limit to Res.string.need_amount) },
    make = { Welcome(Currency.valueOf(it.getValue(WelcomeField.Currency)), limitOf(it.getValue(WelcomeField.Limit))) },
)

enum class SafetyField { Months }

class SafetyForm(months: Int) : FormState<SafetyField, StringResource, Int> by FormHandler(
    initial = mapOf(SafetyField.Months to "$months"),
    check = { emptyMap() },
    make = { it.getValue(SafetyField.Months).toInt() },
)

@Composable
fun SafetySheet(months: Int, onSave: (SafetyForm) -> Unit, onClose: () -> Unit) {
    val form = rememberForm { SafetyForm(months) }
    FormSheet(stringResource(Res.string.safety_net), form, { onSave(form) }, onClose) { state ->
        Choices(stringResource(Res.string.safety_months), listOf(3, 6, 9, 12).map { it to "$it" }, state[SafetyField.Months].toInt()) { form.change(SafetyField.Months, "$it") }
    }
}

enum class BalanceField { Amount }

/** What is owed is kept below zero and shown above it. */
private val AccountBalance.sign get() = if (account.type.group == AccountGroup.Owed) -1 else 1

/** For when the real number moved on its own: a fund grew, or a loan added interest. */
class BalanceForm(balance: AccountBalance) : FormState<BalanceField, StringResource, Long> by FormHandler(
    initial = mapOf(BalanceField.Amount to editableMoney(balance.balanceMinor * balance.sign)),
    check = { if (parseBalance(it.getValue(BalanceField.Amount)) != null) emptyMap() else mapOf(BalanceField.Amount to Res.string.need_amount) },
    make = { requireNotNull(parseBalance(it.getValue(BalanceField.Amount))) * balance.sign },
)

@Composable
fun BalanceSheet(balance: AccountBalance, onSave: (BalanceForm) -> Unit, onClose: () -> Unit) {
    val form = rememberForm { BalanceForm(balance) }
    val grows = balance.account.type == AccountType.Investment
    FormSheet(stringResource(if (grows) Res.string.update_value else Res.string.correct_balance), form, { onSave(form) }, onClose) { state ->
        TextOf(
            form, state, BalanceField.Amount, stringResource(if (grows) Res.string.value_now else if (balance.sign < 0) Res.string.owed_now else Res.string.balance_now),
            prefix = LocalCurrency.current.symbol,
        )
    }
}
