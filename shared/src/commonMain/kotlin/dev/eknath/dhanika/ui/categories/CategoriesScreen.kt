package dev.eknath.dhanika.ui.categories

import dev.eknath.components.InkChip
import dev.eknath.components.SheetFor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.FormField
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.state.asContent
import dev.eknath.dhanika.state.stateFor
import dev.eknath.dhanika.ui.ArchiveSwitch
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.EditDialog
import dev.eknath.dhanika.ui.dotColor
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.ui.write
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

class CategoriesViewModel(private val ledger: Ledger) : ViewModel() {
    val state = ledger.categories.asContent().stateFor(viewModelScope)
    fun save(category: Category, onFail: () -> Unit) = write(onFail) { ledger.save(category) }
}

private val swatches = listOf(0xFFD9772B, 0xFFC9A227, 0xFF6FA287, 0xFF3B8A55, 0xFF2E8C8C, 0xFF3C7EBB, 0xFF8A63B8, 0xFFC24E77, 0xFFB5482F, 0xFF8C8577)

@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val model = koinViewModel<CategoriesViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<Long?>(null) } // a category, or 0 for a new one
    val fail = rememberFail()
    Page(maxWidth = 640) {
        ScreenTitle(
            stringResource(Res.string.categories), back = AppIcons.Back to stringResource(Res.string.back), onBack = { onBack() },
            actions = { TextButton({ editing = 0 }) { Text(stringResource(Res.string.add_category)) } },
        )
        ContentHost(state) { categories ->
            LazyColumn(contentPadding = PaddingValues(bottom = Space.xl)) {
                listOf(EntryKind.Expense to Res.string.expenses, EntryKind.Income to Res.string.income).forEach { (kind, title) ->
                    item { SectionTitle(stringResource(title), Modifier.padding(top = Space.m)) }
                    items(categories.filter { it.kind == kind }, key = { it.id }) {
                        ListRow(it.name, if (it.archived) stringResource(Res.string.archived) else null, Modifier.animateItem(), dot = dotColor(it.color), onClick = { editing = it.id })
                    }
                }
            }
            SheetFor(editing) { id ->
                CategoryDialog(categories.find { it.id == id }, onSave = { model.save(it, fail) }, onClose = { editing = null })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(category: Category?, onSave: (Category) -> Unit, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(category?.name.orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(category?.kind ?: EntryKind.Expense) }
    var color by rememberSaveable { mutableLongStateOf(category?.color ?: swatches.first()) }
    var archived by rememberSaveable { mutableStateOf(category?.archived ?: false) }
    var tried by rememberSaveable { mutableStateOf(false) }
    EditDialog(stringResource(if (category == null) Res.string.add_category else Res.string.edit_category), onClose = onClose, onSave = {
        tried = true
        if (name.isNotBlank()) {
            onSave((category ?: Category(name = "", kind = kind, color = color)).copy(name = name.trim(), color = color, archived = archived))
            onClose()
        }
    }) {
        FormField(stringResource(Res.string.name), name, stringResource(Res.string.need_name).takeIf { tried && name.isBlank() }, { name = it.take(40) }, {})
        if (category == null) { // the kind of a used category can't change, its transactions depend on it
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                listOf(EntryKind.Expense to Res.string.expense, EntryKind.Income to Res.string.income).forEach { (value, label) ->
                    InkChip(kind == value, stringResource(label), { kind = value })
                }
            }
        }
        Text(stringResource(Res.string.color), style = MaterialTheme.typography.titleSmall)
        FlowRow {
            swatches.forEachIndexed { index, swatch ->
                val label = stringResource(Res.string.color_number, index + 1)
                Box(
                    Modifier.size(48.dp).clip(CircleShape).selectable(color == swatch, role = Role.RadioButton) { color = swatch }
                        .semantics { contentDescription = label }.padding(6.dp).clip(CircleShape).background(dotColor(swatch)),
                    contentAlignment = Alignment.Center,
                ) { if (color == swatch) Icon(AppIcons.Check, null, tint = Color.White) }
            }
        }
        if (category != null) ArchiveSwitch(archived) { archived = it }
    }
}
