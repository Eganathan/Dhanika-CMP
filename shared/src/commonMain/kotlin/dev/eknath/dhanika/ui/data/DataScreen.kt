package dev.eknath.dhanika.ui.data

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.components.InkChip
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.components.Sheet
import dev.eknath.components.SheetFor
import dev.eknath.dhanika.browserMayClearData
import dev.eknath.dhanika.data.Backup
import dev.eknath.dhanika.data.Import
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.components.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.ConfirmDialog
import dev.eknath.dhanika.ui.LocalMessages
import dev.eknath.dhanika.ui.SheetTitle
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.util.today
import dev.eknath.files.FileKind
import dev.eknath.files.rememberFileOpener
import dev.eknath.files.rememberFileSaver
import dev.eknath.state.Answer
import dev.eknath.state.answerOf
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** What an opened file would do, shown before anything changes. */
sealed interface Question {
    data class Restore(val backup: Backup) : Question
    data class Add(val import: Import) : Question
}

class DataViewModel(private val ledger: Ledger) : ViewModel() {
    private val _question = MutableStateFlow<Question?>(null)
    val question: StateFlow<Question?> = _question

    /** A short message, kept until it was shown. */
    private val _news = MutableStateFlow<StringResource?>(null)
    val news: StateFlow<StringResource?> = _news

    suspend fun backup(): String = ledger.backup()
    suspend fun table(): String = ledger.table()

    fun tell(message: StringResource) { _news.value = message }
    fun told() { _news.value = null }
    fun forget() { _question.value = null }

    fun openBackup(text: String?) = when (val read = text?.let(Backup::read) ?: Backup.Reading.NotABackup) {
        is Backup.Reading.Good -> _question.value = Question.Restore(read.backup)
        Backup.Reading.NotABackup -> tell(Res.string.backup_wrong)
        Backup.Reading.TooNew -> tell(Res.string.backup_new)
    }

    fun openTable(text: String?) {
        viewModelScope.launch {
            when (val read = answerOf { ledger.look(text.orEmpty()) }) {
                is Answer.Failure -> tell(Res.string.retry_later)
                is Answer.Success -> read.data.let {
                    if (!it.hasColumns) tell(Res.string.table_wrong)
                    else if (it.count == 0 && it.unread.isEmpty() && it.ways.isEmpty()) tell(Res.string.table_nothing)
                    else _question.value = Question.Add(it)
                }
            }
        }
    }

    fun agree(question: Question) {
        forget()
        viewModelScope.launch {
            val (answer, done) = when (question) {
                is Question.Restore -> ledger.restore(question.backup) to Res.string.backup_restored
                is Question.Add -> ledger.add(question.import) to Res.string.table_added
            }
            tell(if (answer is Answer.Failure) Res.string.retry_later else done)
        }
    }
}

@Composable
fun DataScreen(onBack: () -> Unit) {
    val model = koinViewModel<DataViewModel>()
    val news by model.news.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val text = news?.let { stringResource(it) }
    LaunchedEffect(text) { if (!text.isNullOrEmpty()) { messages.show(text); model.told() } }

    val saveBackup = rememberFileSaver(FileKind.Json, model::backup) { model.tell(if (it) Res.string.backup_saved else Res.string.retry_later) }
    val saveTable = rememberFileSaver(FileKind.Csv, model::table) { model.tell(if (it) Res.string.table_saved else Res.string.retry_later) }
    val openBackup = rememberFileOpener(model::openBackup)
    val openTable = rememberFileOpener(model::openTable)

    Page(maxWidth = 640) {
        ScreenTitle(stringResource(Res.string.data), back = AppIcons.Back to stringResource(Res.string.back), onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            val mayClear by produceState(false) { value = browserMayClearData() }
            BackupPart(mayClear, onSave = { saveBackup("dhanika-backup-${today()}") }, onOpen = openBackup)
            Part(Res.string.table, Res.string.table_text, Res.string.table_save, { saveTable("dhanika-${today()}") }, Res.string.table_open, openTable)
        }
    }
    Asks(model)
}

/** The question about an opened file. */
@Composable
fun Asks(model: DataViewModel) {
    val question by model.question.collectAsStateWithLifecycle()
    SheetFor(question) {
        when (it) {
            is Question.Restore -> ConfirmDialog(
                stringResource(Res.string.backup_ask), stringResource(Res.string.backup_ask_text, it.backup.entries.size, it.backup.accounts.size),
                stringResource(Res.string.backup_replace), stringResource(Res.string.cancel), onConfirm = { model.agree(it) }, onClose = model::forget,
            )
            is Question.Add -> AddSheet(it.import, onAdd = { read -> model.agree(Question.Add(read)) }, onClose = model::forget)
        }
    }
}

/** With [mayClear], says that the browser may clear what it keeps, so a backup matters. */
@Composable
internal fun BackupPart(mayClear: Boolean, onSave: () -> Unit, onOpen: () -> Unit) =
    Part(Res.string.backup, Res.string.backup_text, Res.string.backup_save, onSave, Res.string.backup_open, onOpen, Res.string.backup_may_clear.takeIf { mayClear })

@Composable
private fun Part(
    title: StringResource, text: StringResource, save: StringResource, onSave: () -> Unit, open: StringResource, onOpen: () -> Unit, warning: StringResource? = null,
) = Panel {
    SectionTitle(stringResource(title))
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
    if (warning != null) Text(stringResource(warning), Modifier.padding(top = Space.s), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    PressButton(stringResource(save), onSave, Modifier.fillMaxWidth().padding(top = Space.s))
    PressButton(stringResource(open), onOpen, Modifier.fillMaxWidth(), look = PressLook.Soft)
}

/** Says exactly what will be added and what won't. A file that could be read two ways asks first, with neither chosen. */
@Composable
private fun AddSheet(import: Import, onAdd: (Import) -> Unit, onClose: () -> Unit) {
    var chosen by remember(import) { mutableStateOf<Import.Way?>(null) }
    val asks = import.ways.isNotEmpty()
    val adds = if (asks) chosen?.import else import
    Sheet(onClose, actions = {
        PressButton(stringResource(Res.string.cancel), onClose, Modifier.weight(1f), look = PressLook.Soft)
        PressButton(stringResource(Res.string.table_add), { adds?.let(onAdd) }, Modifier.weight(1f), enabled = adds != null && adds.count > 0)
    }) {
        if (asks) {
            SheetTitle(stringResource(Res.string.table_marks))
            Text(stringResource(Res.string.table_marks_text), style = MaterialTheme.typography.bodyLarge)
            FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(Space.s), Arrangement.spacedBy(Space.s)) {
                import.ways.forEach { InkChip(chosen == it, stringResource(Res.string.table_way, it.written, money(it.amountMinor)), { chosen = it }) }
            }
        }
        if (adds != null) {
            val count = stringResource(Res.string.table_ask, adds.count)
            if (asks) Text(count, style = MaterialTheme.typography.bodyLarge) else SheetTitle(count)
            Added(adds)
        }
    }
}

@Composable
private fun Added(import: Import) {
    val names = import.newCategories.map { it.name } + import.newAccounts.map { it.name }
    if (names.isNotEmpty()) Text(stringResource(Res.string.table_new, names.joinToString()), style = MaterialTheme.typography.bodyLarge)
    if (import.known > 0) Text(stringResource(Res.string.table_known, import.known), style = MaterialTheme.typography.bodyLarge)
    if (import.unread.isNotEmpty()) {
        val lines = import.unread.take(12).joinToString() + if (import.unread.size > 12) " …" else ""
        Text(stringResource(Res.string.table_unread, lines), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
    }
}
