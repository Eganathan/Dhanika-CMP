package dev.eknath.dhanika.ui.entry

import dev.eknath.dhanika.ui.RowsSheet
import dev.eknath.dhanika.data.withoutTags
import dev.eknath.dhanika.data.tagsOf
import dev.eknath.components.SheetFor
import dev.eknath.components.InkChip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import dev.eknath.dhanika.ui.timeName
import dev.eknath.dhanika.ui.color
import dev.eknath.components.PressLook
import dev.eknath.components.PressButton
import androidx.compose.ui.unit.dp
import dev.eknath.dhanika.designsystem.IconDisc
import dev.eknath.dhanika.ui.dotColor
import dev.eknath.dhanika.ui.iconOf
import dev.eknath.state.stateFor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.components.RollingNumber
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.dayName
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.rememberDelete
import dev.eknath.state.ContentState
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.withIndex
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

class EntryDetailViewModel(id: Long, private val ledger: Ledger) : ViewModel() {
    /** Once shown it stays while it is deleted, so that the page can close without turning empty first. */
    val state = ledger.row(id).withIndex().filter { (index, row) -> index == 0 || row != null }
        .map { (_, row) -> if (row == null) ContentState.Empty else ContentState.Content(row) }
        .stateFor(viewModelScope)

    fun tagged(tag: String) = ledger.tagged(tag)
}

/** One transaction to read, as its own screen or [beside] the list. Changing it is a step further, in the form. */
@Composable
fun EntryDetail(id: Long, onEdit: () -> Unit, onCopy: () -> Unit, onOpen: (Long) -> Unit, onClose: () -> Unit, beside: Boolean = false) {
    val model = koinViewModel<EntryDetailViewModel>(key = "entry-$id") { parametersOf(id) }
    val state: ContentState<EntryRow> by model.state.collectAsStateWithLifecycle()
    val delete = rememberDelete()
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    ContentHost(state, empty = { EmptyMessage(stringResource(Res.string.gone), stringResource(Res.string.gone_text), action = stringResource(Res.string.close), onAction = onClose) }) { row ->
        val entry = row.entry
        Page(maxWidth = 560) {
            ScreenTitle(
                stringResource(when (entry.kind) { EntryKind.Expense -> Res.string.expense; EntryKind.Income -> Res.string.income; EntryKind.Transfer -> Res.string.transfer }),
                back = if (beside) AppIcons.Close to stringResource(Res.string.close) else AppIcons.Back to stringResource(Res.string.back),
                onBack = onClose,
                actions = {
                    IconButton({ delete(entry, onClose) }) { Icon(AppIcons.Delete, stringResource(Res.string.delete)) }
                    TextButton(onEdit) { Text(stringResource(Res.string.edit)) }
                },
            )
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.l)) {
                val income = entry.kind == EntryKind.Income
                IconDisc(iconOf(entry.kind, row.categoryIcon), row.categoryColor?.let(::dotColor) ?: MaterialTheme.colorScheme.outline, size = 64.dp)
                RollingNumber(
                    (if (income) "+" else "") + money(entry.amountMinor),
                    MaterialTheme.typography.displayLarge.forMoney().copy(color = entry.kind.color ?: MaterialTheme.colorScheme.onBackground),
                )
                withoutTags(entry.note).let { if (it.isNotEmpty()) Text(it, style = MaterialTheme.typography.titleLarge) }
                val tags = tagsOf(entry.note)
                if (tags.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    tags.forEach { InkChip(false, "#$it", { tag = it }, role = Role.Button) }
                }
                Panel {
                    Fact(stringResource(Res.string.date), dayName(entry.day))
                    entry.time?.let { Fact(stringResource(Res.string.time), timeName(it)) }
                    if (entry.kind == EntryKind.Transfer) {
                        Fact(stringResource(Res.string.from_account), row.accountName)
                        Fact(stringResource(Res.string.to_account), row.toAccountName.orEmpty())
                    } else {
                        row.categoryName?.let { Fact(stringResource(Res.string.category), it) }
                        Fact(stringResource(Res.string.account), row.accountName)
                    }
                }
                PressButton(stringResource(Res.string.add_again), onCopy, look = PressLook.Soft, icon = AppIcons.Add)
            }
        }
        SheetFor(tag) { shown ->
            val rows by remember(shown) { model.tagged(shown) }.collectAsStateWithLifecycle(emptyList())
            RowsSheet("#$shown", rows, onOpen = { tag = null; if (it != id) onOpen(it) }, onClose = { tag = null })
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = Space.xs).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Space.l)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
    }
}
