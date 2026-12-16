package dev.eknath.dhanika.ui.categories

import kotlinx.coroutines.flow.combine
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.data.Category
import dev.eknath.components.ReorderColumn
import dev.eknath.dhanika.ui.vector
import dev.eknath.state.compose.submit
import dev.eknath.components.SheetFor
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.state.asContent
import dev.eknath.state.stateFor
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.dotColor
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

class CategoriesViewModel(private val ledger: Ledger) : ViewModel() {
    val state = combine(ledger.categories, ledger.categoryUses, ::Pair).asContent().stateFor(viewModelScope)
    fun delete(category: Long, to: Long?, onFail: () -> Unit) = write(onFail) { ledger.deleteCategory(category, to) }
    fun save(form: CategoryForm) = submit(form) { ledger.save(it) }
    fun arrange(categories: List<Category>, onFail: () -> Unit) = write(onFail) { ledger.arrange(categories) }
}

@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val model = koinViewModel<CategoriesViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    val fail = rememberFail()
    var editing by rememberSaveable { mutableStateOf<Long?>(null) } // a category, or 0 for a new one
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    Page(maxWidth = 640) {
        ScreenTitle(
            stringResource(Res.string.categories), back = AppIcons.Back to stringResource(Res.string.back), onBack = { onBack() },
            actions = { TextButton({ editing = 0 }) { Text(stringResource(Res.string.add_category)) } },
        )
        ContentHost(state) { (categories, uses) ->
            LazyColumn(contentPadding = PaddingValues(bottom = Space.xl)) {
                listOf(EntryKind.Expense to Res.string.expenses, EntryKind.Income to Res.string.income).forEach { (kind, title) ->
                    item { SectionTitle(stringResource(title), Modifier.padding(top = Space.m)) }
                    val (archived, active) = categories.filter { it.kind == kind }.partition { it.archived }
                    item {
                        ReorderColumn(active, { it.id }, { model.arrange(it, fail) }, up = stringResource(Res.string.move_up), down = stringResource(Res.string.move_down)) {
                            ListRow(it.name, null, dot = dotColor(it.color), icon = it.icon.vector, onClick = { editing = it.id }) {
                                Icon(AppIcons.Grip, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    items(archived, key = { it.id }) {
                        ListRow(it.name, stringResource(Res.string.archived), Modifier.animateItem(), dot = dotColor(it.color), icon = it.icon.vector, onClick = { editing = it.id })
                    }
                }
            }
            SheetFor(editing) { id ->
                CategorySheet(categories.find { it.id == id }, onSave = model::save, onClose = { editing = null }, limits = true, onDelete = if (id == 0L) null else ({ deleting = id }))
            }
            SheetFor(deleting?.let { id -> categories.find { it.id == id } }) { category ->
                DeleteCategorySheet(
                    category, uses[category.id] ?: 0, categories.filter { it.kind == category.kind && it.id != category.id && !it.archived },
                    onDelete = { deleting = null; editing = null; model.delete(category.id, it, fail) }, onClose = { deleting = null },
                )
            }
        }
    }
}
