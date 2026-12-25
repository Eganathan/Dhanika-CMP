package dev.eknath.dhanika.ui.entry

import dev.eknath.dhanika.designsystem.ChipRow
import dev.eknath.dhanika.ui.TagSheet
import dev.eknath.dhanika.data.CategoryIcon
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import dev.eknath.dhanika.ui.TimeField
import kotlinx.datetime.LocalTime
import dev.eknath.dhanika.ui.kindTints
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Alignment
import dev.eknath.dhanika.ui.money
import dev.eknath.components.InkChip
import androidx.compose.foundation.layout.Row
import dev.eknath.dhanika.ui.vector
import dev.eknath.dhanika.ui.icon
import org.jetbrains.compose.resources.StringResource
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.data.Every
import dev.eknath.dhanika.ui.repeats.RepeatChoice
import dev.eknath.components.SheetWhile
import dev.eknath.dhanika.ui.categories.CategorySheet
import dev.eknath.state.compose.formField
import dev.eknath.dhanika.ui.messageOf
import dev.eknath.dhanika.ui.TextOf
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import dev.eknath.dhanika.util.typedMoney
import dev.eknath.dhanika.util.regionMarks
import dev.eknath.dhanika.ui.dotColor
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.components.typeAmount
import dev.eknath.components.SlidePicker
import dev.eknath.components.RollingNumber
import dev.eknath.components.DELETE_KEY
import dev.eknath.components.AmountPad
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.focusable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.state.Submit
import dev.eknath.dhanika.ui.Choices
import dev.eknath.dhanika.ui.accounts.AccountPicker
import dev.eknath.dhanika.ui.DayField
import dev.eknath.dhanika.ui.EntryRoute
import dev.eknath.dhanika.ui.SaveButton
import dev.eknath.dhanika.ui.askBeforeLeaving
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.LocalCurrency
import dhanika.shared.generated.resources.*
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The form, as its own screen or [beside] the list. */
@Composable
fun EntryScreen(form: EntryRoute, onClose: () -> Unit, modelKey: String? = null, beside: Boolean = false) {
    val model = koinViewModel<EntryViewModel>(key = modelKey) { parametersOf(form) }
    val state by model.state.collectAsStateWithLifecycle()
    ContentHost(state, empty = { EmptyMessage(stringResource(Res.string.gone), stringResource(Res.string.gone_text), action = stringResource(Res.string.close), onAction = onClose) }) {
        EntryFormContent(it, model, isNew = form.id == 0L, beside, onClose, filled = form.copy != 0L)
    }
}

@Composable
private fun EntryFormContent(data: EntryData, model: EntryViewModel, isNew: Boolean, beside: Boolean, onClose: () -> Unit, filled: Boolean) {
    val form = data.form
    val state by form.state.collectAsStateWithLifecycle()
    val leave = askBeforeLeaving(state.changed && state.submit != Submit.Done, onClose)
    val focus = LocalFocusManager.current
    val compact = LocalWindowWidth.current == WindowWidth.Compact
    var typing by rememberSaveable { mutableStateOf(isNew && !filled) } // adding starts with the amount
    var addsTag by rememberSaveable { mutableStateOf(false) }
    var addsCategory by rememberSaveable { mutableStateOf(false) }
    val done = { typing = false } // the number keys are only there for the amount: anything else puts them away
    val decimals = LocalCurrency.current.decimals
    val pad = @Composable {
        AmountPad(
            state[EntryField.Amount], { form.change(EntryField.Amount, it) }, AppIcons.Backspace, stringResource(Res.string.delete),
            Modifier.widthIn(max = 400.dp), decimals = decimals, decimalMark = regionMarks().decimal,
        )
    }
    val asked = state.focusOn
    LaunchedEffect(asked) { if (asked != null) typing = asked == EntryField.Amount }
    LaunchedEffect(state.submit) { if (state.submit == Submit.Done) onClose() }

    Page(Modifier.typesAmount(typing, decimals, { form.state.value[EntryField.Amount] }) { form.change(EntryField.Amount, it) }, maxWidth = 560) {
        ScreenTitle(
            stringResource(if (isNew) Res.string.add_transaction else Res.string.edit_transaction),
            back = if (beside) AppIcons.Close to stringResource(Res.string.close) else AppIcons.Back to stringResource(Res.string.back),
            onBack = leave,
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            val kind = EntryKind.valueOf(state[EntryField.Kind])
            SlidePicker(
                listOf(EntryKind.Expense to stringResource(Res.string.expense), EntryKind.Income to stringResource(Res.string.income), EntryKind.Transfer to stringResource(Res.string.transfer)),
                kind, form::changeKind, icons = EntryKind.entries.associateWith { it.icon }, tints = kindTints(),
            )
            Amount(state[EntryField.Amount], messageOf(state, EntryField.Amount), typing, Modifier.formField(form, EntryField.Amount)) { if (!typing) focus.clearFocus(); typing = true }
            AnimatedVisibility(data.often.isNotEmpty() && state[EntryField.Amount].isEmpty(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                ChipRow {
                    data.often.forEach { row ->
                        InkChip(
                            false, "${row.entry.note.ifEmpty { row.categoryName.orEmpty() }} ${money(row.entry.amountMinor)}", { done(); form.fillIn(row.entry) },
                            color = row.categoryColor?.let(::dotColor), icon = row.categoryIcon.vector, role = Role.Button,
                        )
                    }
                }
            }
            AnimatedVisibility(typing && !compact, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { pad() }
            val from = state[EntryField.Account].toLongOrNull()

            @Composable
            fun account(field: EntryField, title: StringResource, accounts: List<AccountBalance> = data.accounts) = AccountPicker(
                stringResource(title), accounts, state[field].toLongOrNull(), messageOf(state, field), onAdd = { model.addAccount(form, field, it) },
                Modifier.formField(form, field), onOpen = done,
            ) { form.change(field, it.toString()) }

            if (kind == EntryKind.Transfer) {
                account(EntryField.Account, Res.string.from_account)
                if (state[EntryField.ToAccount].isNotEmpty() && from != null) IconButton(form::swapAccounts, Modifier.align(Alignment.CenterHorizontally)) {
                    Icon(AppIcons.Transfer, stringResource(Res.string.swap_accounts), Modifier.rotate(90f))
                }
                account(EntryField.ToAccount, Res.string.to_account, data.accounts.filter { it.account.id != from })
            } else {
                Choices(
                    stringResource(Res.string.category), data.categories.filter { it.kind == kind }.map { it.id to it.name },
                    state[EntryField.Category].toLongOrNull(), messageOf(state, EntryField.Category),
                    color = { id -> data.categories.find { it.id == id }?.let { dotColor(it.color) } },
                    icon = { id -> data.categories.find { it.id == id }?.icon.vector },
                    modifier = Modifier.formField(form, EntryField.Category),
                    addLabel = stringResource(Res.string.add_category), onAdd = { done(); addsCategory = true },
                ) { done(); form.change(EntryField.Category, it.toString()) }
                account(EntryField.Account, Res.string.account)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                DayField(stringResource(Res.string.date), LocalDate.parse(state[EntryField.Day]), modifier = Modifier.weight(1.4f), onOpen = done, onPick = form::changeDay)
                TimeField(stringResource(Res.string.time), state[EntryField.Time].takeIf { it.isNotEmpty() }?.let(LocalTime::parse), Modifier.weight(1f), onOpen = done) { form.change(EntryField.Time, it?.toString().orEmpty()) }
            }
            if (isNew) RepeatChoice(
                Every.entries.find { it.name == state[EntryField.Every] }, state[EntryField.AddsItself].toBoolean(), onOpen = done,
                onEvery = { form.change(EntryField.Every, it?.name.orEmpty()) }, onAddsItself = { form.change(EntryField.AddsItself, it.toString()) },
            )
            TextOf(
                form, state, EntryField.Note, stringResource(Res.string.note), Modifier.onFocusChanged { if (it.isFocused) done() },
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), longest = 120,
            )
            Tags(state[EntryField.Tags].toTags(), data.tags, onToggle = { done(); form.toggleTag(it) }) { done(); addsTag = true }
        }
        AnimatedVisibility(typing && compact, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { pad() }
        SaveButton(state.submit) { model.save(form) }
    }
    SheetWhile(addsTag) {
        TagSheet(onAdd = { addsTag = false; form.addTag(it, data.tags) }, onClose = { addsTag = false })
    }
    SheetWhile(addsCategory) {
        CategorySheet(null, onSave = { model.addCategory(form, it) }, onClose = { addsCategory = false }, onlyKind = EntryKind.valueOf(state[EntryField.Kind]))
    }
}

/** What was used before can be picked again. Any number of them fits. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tags(chosen: List<String>, known: List<String>, onToggle: (String) -> Unit, onAdd: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
    val label = stringResource(Res.string.add_tag)
    Text(stringResource(Res.string.tags_optional), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        (known + (chosen - known.toSet())).forEach { InkChip(it in chosen, it, { onToggle(it) }, icon = CategoryIcon.Tag.vector, role = Role.Checkbox) }
        InkChip(false, stringResource(Res.string.add_new), onAdd, Modifier.semantics { contentDescription = label }, trailing = AppIcons.Add, role = Role.Button)
    }
}

/** The amount, large. Pressing it brings the number keys back. */
@Composable
private fun Amount(value: String, message: String?, typing: Boolean, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val label = stringResource(Res.string.amount)
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = onOpen).padding(vertical = Space.s)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (typing) colors.primary else colors.onSurfaceVariant)
        RollingNumber(typedMoney(value, LocalCurrency.current), MaterialTheme.typography.displayLarge.forMoney().copy(color = if (value.isEmpty()) colors.outline else colors.onBackground))
        if (message != null) Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.error)
    }
}

/** A real keyboard types into the amount too, while the number keys are shown. */
@Composable
private fun Modifier.typesAmount(on: Boolean, decimals: Int, value: () -> String, onChange: (String) -> Unit): Modifier {
    if (!on) return this
    val here = remember { FocusRequester() }
    LaunchedEffect(Unit) { here.requestFocus() }
    return onKeyEvent { event ->
        val key = if (event.key == Key.Backspace) DELETE_KEY else event.utf16CodePoint.toChar().let { if (it == ',') '.' else it }
        val known = key == DELETE_KEY || key == '.' || key in '0'..'9'
        if (known && event.type == KeyEventType.KeyDown) onChange(typeAmount(value(), key, decimals)) // asked for now, because two quick keys can come before the screen is drawn again
        known
    }.focusRequester(here).focusable()
}
