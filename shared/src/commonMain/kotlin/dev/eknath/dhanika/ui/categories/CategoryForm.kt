package dev.eknath.dhanika.ui.categories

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

enum class CategoryField { Name, Kind, Color, Icon, Archived }

private val swatches = listOf(0xFFD9772B, 0xFFC9A227, 0xFF6FA287, 0xFF3B8A55, 0xFF2E8C8C, 0xFF3C7EBB, 0xFF8A63B8, 0xFFC24E77, 0xFFB5482F, 0xFF8C8577)

/** Adds a category of [kind], or edits the one from [before]. */
class CategoryForm(before: Category?, kind: EntryKind = EntryKind.Expense) : FormState<CategoryField, StringResource, Category> by FormHandler(
    initial = mapOf(
        CategoryField.Name to before?.name.orEmpty(),
        CategoryField.Kind to (before?.kind ?: kind).name,
        CategoryField.Color to (before?.color ?: swatches.first()).toString(),
        CategoryField.Icon to (before?.icon ?: CategoryIcon.Tag).name,
        CategoryField.Archived to (before?.archived ?: false).toString(),
    ),
    check = { if (it.getValue(CategoryField.Name).isBlank()) mapOf(CategoryField.Name to Res.string.need_name) else emptyMap() },
    make = {
        val named = EntryKind.valueOf(it.getValue(CategoryField.Kind))
        (before ?: Category(name = "", kind = named, color = 0)).copy(
            name = it.getValue(CategoryField.Name).trim(),
            color = it.getValue(CategoryField.Color).toLong(),
            icon = CategoryIcon.valueOf(it.getValue(CategoryField.Icon)),
            archived = it.getValue(CategoryField.Archived).toBoolean(),
        )
    },
)

/** With [onlyKind] the sheet adds a category of that kind and doesn't ask for it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategorySheet(before: Category?, onSave: (CategoryForm) -> Unit, onClose: () -> Unit, onlyKind: EntryKind? = null) {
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
    }
}
