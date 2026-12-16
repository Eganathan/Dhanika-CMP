package dev.eknath.dhanika.ui.budget

import dev.eknath.state.ContentState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.components.Sheet
import dev.eknath.components.SheetFor
import dev.eknath.components.SheetWhile
import dev.eknath.dhanika.data.Budget
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.ConfirmDialog
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.FormSheet
import dev.eknath.dhanika.ui.LocalCurrency
import dev.eknath.dhanika.ui.SheetTitle
import dev.eknath.dhanika.ui.TextOf
import dev.eknath.dhanika.ui.isLimit
import dev.eknath.dhanika.ui.limitOf
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.moneyKeyboard
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.state.FormHandler
import dev.eknath.state.FormState
import dev.eknath.state.asContent
import dev.eknath.state.compose.rememberForm
import dev.eknath.state.compose.submit
import dev.eknath.state.stateFor
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

enum class BudgetField { Name, Limit }

/** Makes a budget, or edits the one from [before]. [names] are those of the others. */
class BudgetForm(before: Budget?, name: String, names: List<String>) : FormState<BudgetField, StringResource, Budget> by FormHandler(
    initial = mapOf(BudgetField.Name to name, BudgetField.Limit to before?.limitMinor?.let(::editableMoney).orEmpty()),
    check = { values ->
        val typed = values.getValue(BudgetField.Name).trim()
        buildMap {
            if (typed.isEmpty()) put(BudgetField.Name, Res.string.need_name)
            else if (names.any { it.equals(typed, ignoreCase = true) }) put(BudgetField.Name, Res.string.budget_taken)
            if (!isLimit(values.getValue(BudgetField.Limit))) put(BudgetField.Limit, Res.string.need_amount)
        }
    },
    make = {
        (before ?: Budget(name = "")).copy(
            name = it.getValue(BudgetField.Name).trim(),
            limitMinor = limitOf(it.getValue(BudgetField.Limit)),
        )
    },
)

class BudgetsViewModel(private val ledger: Ledger) : ViewModel() {
    val state = ledger.budgets.asContent().stateFor(viewModelScope)
    fun save(form: BudgetForm) = submit(form) { ledger.save(it) }
    fun use(budget: Budget, onFail: () -> Unit) = write(onFail) { ledger.use(budget) }
}

@Composable
fun nameOf(budget: Budget?): String = budget?.name.orEmpty().ifEmpty { stringResource(Res.string.budget) }

@Composable
fun BudgetsScreen(onOpen: (Long) -> Unit, onBack: () -> Unit) {
    var adds by rememberSaveable { mutableStateOf(false) }
    Page(maxWidth = 640) {
        ScreenTitle(
            stringResource(Res.string.budgets), back = AppIcons.Back to stringResource(Res.string.back), onBack = { onBack() },
            actions = { TextButton({ adds = true }) { Text(stringResource(Res.string.new_budget)) } },
        )
        Budgets(adds, onAdded = { adds = false }, modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = Space.xl), onPress = { onOpen(it.id) })
    }
}

/** The same list on the Budget page, to switch without leaving it. */
@Composable
fun BudgetsSheet(onClose: () -> Unit) {
    var adds by rememberSaveable { mutableStateOf(false) }
    var switching by rememberSaveable { mutableStateOf<Long?>(null) }
    Sheet(onClose, actions = {
        PressButton(stringResource(Res.string.new_budget), { adds = true }, Modifier.weight(1f), look = PressLook.Soft)
        PressButton(stringResource(Res.string.done), onClose, Modifier.weight(1f))
    }) {
        SheetTitle(stringResource(Res.string.pick_budget))
        Budgets(adds, onAdded = { adds = false }, onPress = { if (it.inUse) onClose() else switching = it.id })
        SwitchSheet(switching, onClose = { switching = null }, onUsed = onClose)
    }
}

@Composable
private fun Budgets(adds: Boolean, onAdded: () -> Unit, onPress: (Budget) -> Unit, modifier: Modifier = Modifier) {
    val model = koinViewModel<BudgetsViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    ContentHost(state) { budgets ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.s)) {
            budgets.forEach { budget ->
                val limit = budget.limitMinor?.let { stringResource(Res.string.budget_a_month, money(it)) } ?: stringResource(Res.string.no_limit)
                ListRow(
                    nameOf(budget), if (budget.inUse) stringResource(Res.string.budget_current, limit) else limit, Modifier.semantics { selected = budget.inUse },
                    dot = MaterialTheme.colorScheme.primary, icon = AppIcons.Budget, selected = budget.inUse, onClick = { onPress(budget) },
                )
            }
        }
        SheetWhile(adds) { BudgetSheet(null, budgets, model::save, onClose = onAdded) }
    }
}

/** Asks before another budget becomes the current one. */
@Composable
fun SwitchSheet(to: Long?, onClose: () -> Unit, onUsed: () -> Unit = {}) {
    val model = koinViewModel<BudgetsViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    val fail = rememberFail()
    val budgets = (state as? ContentState.Content<List<Budget>>)?.data.orEmpty()
    SheetFor(to?.let { id -> budgets.find { it.id == id } }) { budget ->
        Sheet(onClose, actions = {
            PressButton(stringResource(Res.string.cancel), onClose, Modifier.weight(1f), look = PressLook.Soft)
            PressButton(stringResource(Res.string.budget_use), { onClose(); model.use(budget, fail); onUsed() }, Modifier.weight(1f))
        }) {
            SheetTitle(stringResource(Res.string.budget_use_title, nameOf(budget)))
            Text(stringResource(Res.string.budget_use_text), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** With [onDelete] the budget can be deleted too. */
@Composable
fun BudgetSheet(before: Budget?, all: List<Budget>, onSave: (BudgetForm) -> Unit, onClose: () -> Unit, onDelete: (() -> Unit)? = null) {
    val name = if (before == null) "" else nameOf(before)
    val others = all.filter { it.id != before?.id }.map { nameOf(it) }
    val form = rememberForm(before?.id ?: -1L) { BudgetForm(before, name, others) }
    var asks by rememberSaveable { mutableStateOf(false) }
    FormSheet(stringResource(if (before == null) Res.string.new_budget else Res.string.edit_budget), form, { onSave(form) }, onClose) { state ->
        TextOf(form, state, BudgetField.Name, stringResource(Res.string.name), keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), longest = 30)
        TextOf(form, state, BudgetField.Limit, stringResource(Res.string.category_limit), prefix = LocalCurrency.current.symbol, keyboard = moneyKeyboard)
        if (onDelete != null) TextButton({ asks = true }) { Text(stringResource(Res.string.budget_delete), color = MaterialTheme.colorScheme.error) }
    }
    SheetWhile(asks) {
        ConfirmDialog(
            stringResource(Res.string.budget_delete_title, name), stringResource(Res.string.budget_delete_text), stringResource(Res.string.budget_delete), stringResource(Res.string.cancel),
            onConfirm = { asks = false; onDelete?.invoke() }, onClose = { asks = false },
        )
    }
}
