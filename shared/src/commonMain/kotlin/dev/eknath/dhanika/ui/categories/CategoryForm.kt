package dev.eknath.dhanika.ui.categories

import dev.eknath.dhanika.ui.SheetTitle
import dev.eknath.dhanika.ui.ConfirmDialog
import dev.eknath.dhanika.ui.Choices
import dev.eknath.components.Sheet
import dev.eknath.components.PressButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.ui.moneyKeyboard
import dev.eknath.dhanika.ui.limitOf
import dev.eknath.dhanika.ui.isLimit
import dev.eknath.dhanika.ui.LocalCurrency
import androidx.compose.material3.TextButton
import org.jetbrains.compose.resources.stringArrayResource
import dev.eknath.dhanika.ui.vector
import dev.eknath.dhanika.designsystem.IconDisc
import dev.eknath.dhanika.data.CategoryIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.eknath.components.InkChip
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.state.FormHandler
import dev.eknath.state.FormState
import dev.eknath.dhanika.ui.ArchiveSwitch
import dev.eknath.dhanika.ui.FormSheet
import dev.eknath.dhanika.ui.TextOf
import dev.eknath.dhanika.ui.dotColor
import dev.eknath.state.compose.rememberForm
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

enum class CategoryField { Name, Kind, Limit, Color, Icon, Archived }

private val swatches = listOf(0xFFD9772B, 0xFFC9A227, 0xFF6FA287, 0xFF3B8A55, 0xFF2E8C8C, 0xFF3C7EBB, 0xFF8A63B8, 0xFFC24E77, 0xFFB5482F, 0xFF8C8577)

/** Adds a category of [kind], or edits the one from [before]. */
class CategoryForm(before: Category?, kind: EntryKind = EntryKind.Expense) : FormState<CategoryField, StringResource, Category> by FormHandler(
    initial = mapOf(
        CategoryField.Name to before?.name.orEmpty(),
        CategoryField.Kind to (before?.kind ?: kind).name,
        CategoryField.Limit to before?.limitMinor?.let(::editableMoney).orEmpty(),
        CategoryField.Color to (before?.color ?: swatches.first()).toString(),
        CategoryField.Icon to (before?.icon ?: CategoryIcon.Tag).name,
        CategoryField.Archived to (before?.archived ?: false).toString(),
    ),
    check = {
        buildMap {
            if (it.getValue(CategoryField.Name).isBlank()) put(CategoryField.Name, Res.string.need_name)
            if (!isLimit(it.getValue(CategoryField.Limit))) put(CategoryField.Limit, Res.string.need_amount)
        }
    },
    make = {
        val named = EntryKind.valueOf(it.getValue(CategoryField.Kind))
        (before ?: Category(name = "", kind = named, color = 0)).copy(
            name = it.getValue(CategoryField.Name).trim(),
            limitMinor = limitOf(it.getValue(CategoryField.Limit)).takeIf { named == EntryKind.Expense },
            color = it.getValue(CategoryField.Color).toLong(),
            icon = CategoryIcon.valueOf(it.getValue(CategoryField.Icon)),
            archived = it.getValue(CategoryField.Archived).toBoolean(),
        )
    },
)

/** With [onlyKind] the sheet adds a category of that kind and doesn't ask for it. [limits] asks for a monthly limit too, where that is what someone is busy with. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategorySheet(before: Category?, onSave: (CategoryForm) -> Unit, onClose: () -> Unit, onlyKind: EntryKind? = null, limits: Boolean = false, onDelete: (() -> Unit)? = null) {
    val form = rememberForm(before?.id, onlyKind) { CategoryForm(before, onlyKind ?: EntryKind.Expense) }
    FormSheet(stringResource(if (before == null) Res.string.add_category else Res.string.edit_category), form, { onSave(form) }, onClose) { state ->
        TextOf(form, state, CategoryField.Name, stringResource(Res.string.name), keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        if (before == null && onlyKind == null) { // the kind of a used category can't change, its transactions depend on it
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                listOf(EntryKind.Expense to Res.string.expense, EntryKind.Income to Res.string.income).forEach { (value, label) ->
                    InkChip(state[CategoryField.Kind] == value.name, stringResource(label), { form.change(CategoryField.Kind, value.name) })
                }
            }
        }
        if (limits && state[CategoryField.Kind] == EntryKind.Expense.name) {
            TextOf(form, state, CategoryField.Limit, stringResource(Res.string.category_limit), prefix = LocalCurrency.current.symbol, keyboard = moneyKeyboard)
        }
        Text(stringResource(Res.string.color), style = MaterialTheme.typography.titleSmall)
        FlowRow {
            swatches.forEachIndexed { index, swatch ->
                val label = stringResource(Res.string.color_number, index + 1)
                val chosen = state[CategoryField.Color] == swatch.toString()
                Box(
                    Modifier.size(48.dp).clip(CircleShape).selectable(chosen, role = Role.RadioButton) { form.change(CategoryField.Color, swatch.toString()) }
                        .semantics { contentDescription = label }.padding(6.dp).clip(CircleShape).background(dotColor(swatch)),
                    contentAlignment = Alignment.Center,
                ) { if (chosen) Icon(AppIcons.Check, null, tint = Color.White) }
            }
        }
        Text(stringResource(Res.string.icon), style = MaterialTheme.typography.titleSmall)
        val names = stringArrayResource(Res.array.category_icons)
        FlowRow {
            CategoryIcon.entries.forEachIndexed { index, icon ->
                val chosen = state[CategoryField.Icon] == icon.name
                Box(
                    Modifier.size(48.dp).clip(CircleShape).selectable(chosen, role = Role.RadioButton) { form.change(CategoryField.Icon, icon.name) }
                        .semantics { contentDescription = names.getOrElse(index) { icon.name } },
                    contentAlignment = Alignment.Center,
                ) {
                    if (chosen) IconDisc(icon.vector, dotColor(state[CategoryField.Color].toLong()))
                    else Icon(icon.vector, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (before != null) ArchiveSwitch(state[CategoryField.Archived].toBoolean()) { form.change(CategoryField.Archived, it.toString()) }
        if (onDelete != null) TextButton(onDelete) { Text(stringResource(Res.string.category_delete), color = MaterialTheme.colorScheme.error) }
    }
}

/** Deletes a category. When it is [used], its transactions first need another one of the [others]. */
@Composable
fun DeleteCategorySheet(category: Category, used: Int, others: List<Category>, onDelete: (to: Long?) -> Unit, onClose: () -> Unit) {
    val title = stringResource(Res.string.category_delete_title, category.name)
    val delete = stringResource(Res.string.category_delete)
    val cancel = stringResource(Res.string.cancel)
    if (used == 0) return ConfirmDialog(title, stringResource(Res.string.category_delete_text), delete, cancel, onConfirm = { onDelete(null) }, onClose)
    var to by rememberSaveable { mutableStateOf<Long?>(null) }
    Sheet(onClose, actions = {
        val chosen = to
        if (chosen != null) TextButton({ onDelete(chosen) }, Modifier.weight(1f)) { Text(delete, color = MaterialTheme.colorScheme.error) }
        PressButton(cancel, onClose, Modifier.weight(1f))
    }) {
        SheetTitle(title)
        Text(if (others.isEmpty()) stringResource(Res.string.category_last) else stringResource(Res.string.category_move, used), style = MaterialTheme.typography.bodyMedium)
        Choices("", others.map { it.id to it.name }, to, color = { id -> others.find { it.id == id }?.let { dotColor(it.color) } }, icon = { id -> others.find { it.id == id }?.icon.vector }) { to = it }
    }
}
