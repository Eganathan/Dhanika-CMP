package dev.eknath.dhanika.ui

import dev.eknath.components.SheetWhile
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.TextButton
import dev.eknath.state.Answer
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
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
internal fun limitOf(text: String) = parseMoney(text)?.takeIf { it > 0 }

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

enum class TagField { Name }

/** Names a new tag, or gives [before] another name that none of the [others] has. */
class TagForm(before: String = "", others: List<String> = emptyList()) : FormState<TagField, StringResource, String> by FormHandler(
    initial = mapOf(TagField.Name to before),
    check = { values ->
        val name = values.getValue(TagField.Name).trim()
        if (name.isEmpty()) mapOf(TagField.Name to Res.string.need_name)
        else if (others.any { it.equals(name, ignoreCase = true) }) mapOf(TagField.Name to Res.string.tag_taken) else emptyMap()
    },
    make = { it.getValue(TagField.Name).trim() },
)

/** Names a tag. It is saved with the transaction it is for, so [onAdd] can't fail. */
@Composable
fun TagSheet(onAdd: (String) -> Unit, onClose: () -> Unit) {
    val form = rememberForm { TagForm() }
    val scope = rememberCoroutineScope()
    FormSheet(stringResource(Res.string.add_tag), form, { scope.launch { form.submit { onAdd(it); Answer.Success(it) } } }, onClose) { state ->
        TextOf(form, state, TagField.Name, stringResource(Res.string.name), keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), longest = 30)
        Text(stringResource(Res.string.tag_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Renames a tag or deletes it, everywhere it is used. */
@Composable
fun EditTagSheet(tag: String, others: List<String>, onSave: (TagForm) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    val form = rememberForm(tag) { TagForm(tag, others) }
    var asks by rememberSaveable { mutableStateOf(false) }
    FormSheet(stringResource(Res.string.edit_tag), form, { onSave(form) }, onClose) { state ->
        TextOf(form, state, TagField.Name, stringResource(Res.string.name), keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), longest = 30)
        TextButton({ asks = true }) { Text(stringResource(Res.string.tag_delete), color = MaterialTheme.colorScheme.error) }
    }
    SheetWhile(asks) {
        ConfirmDialog(
            stringResource(Res.string.tag_delete_title, tag), stringResource(Res.string.tag_delete_text), stringResource(Res.string.tag_delete), stringResource(Res.string.cancel),
            onConfirm = { asks = false; onDelete() }, onClose = { asks = false },
        )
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
