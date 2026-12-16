package dev.eknath.dhanika.ui.categories

import dev.eknath.dhanika.ui.TagForm
import dev.eknath.dhanika.ui.EditTagSheet
import androidx.compose.material3.MaterialTheme
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.data.CategoryIcon
import dev.eknath.dhanika.ui.vector
import dev.eknath.state.compose.submit
import dev.eknath.components.SheetFor
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.state.asContent
import dev.eknath.state.stateFor
import dev.eknath.dhanika.ui.ContentHost
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

class TagsViewModel(private val ledger: Ledger) : ViewModel() {
    val state = ledger.tagCounts.asContent().stateFor(viewModelScope)
    fun rename(tag: String, form: TagForm) = submit(form) { ledger.renameTag(tag, it) }
    fun delete(tag: String, onFail: () -> Unit) = write(onFail) { ledger.deleteTag(tag) }
}

/** The tags that transactions have. A new one is made where a transaction gets it. */
@Composable
fun TagsScreen(onBack: () -> Unit) {
    val model = koinViewModel<TagsViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    val fail = rememberFail()
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    Page(maxWidth = 640) {
        ScreenTitle(stringResource(Res.string.tags), back = AppIcons.Back to stringResource(Res.string.back), onBack = { onBack() })
        ContentHost(state) { tags ->
            if (tags.isEmpty()) EmptyMessage(stringResource(Res.string.tags_empty), stringResource(Res.string.tags_empty_text))
            LazyColumn(contentPadding = PaddingValues(bottom = Space.xl)) {
                items(tags.toList(), key = { it.first }) { (name, times) ->
                    ListRow(name, stringResource(Res.string.tag_used, times), Modifier.animateItem(), dot = MaterialTheme.colorScheme.primary, icon = CategoryIcon.Tag.vector, onClick = { editing = name })
                }
            }
            SheetFor(editing) { name ->
                EditTagSheet(name, tags.keys.toList() - name, onSave = { model.rename(name, it) }, onDelete = { editing = null; model.delete(name, fail) }, onClose = { editing = null })
            }
        }
    }
}
