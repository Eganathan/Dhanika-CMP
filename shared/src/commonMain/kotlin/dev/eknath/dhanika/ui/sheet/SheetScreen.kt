package dev.eknath.dhanika.ui.sheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.components.SheetFor
import dev.eknath.components.SheetWhile
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.sheet.SheetCode
import dev.eknath.dhanika.data.sheet.SheetException
import dev.eknath.dhanika.data.sheet.SheetProblem
import dev.eknath.dhanika.data.sheet.SheetStatus
import dev.eknath.dhanika.data.sheet.SheetSync
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.components.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.ConfirmDialog
import dev.eknath.dhanika.ui.SwitchRow
import dev.eknath.dhanika.ui.TextOf
import dev.eknath.dhanika.ui.dayAndMonth
import dev.eknath.dhanika.ui.timeName
import dev.eknath.state.FormHandler
import dev.eknath.state.FormState
import dev.eknath.state.FormSnapshot
import dev.eknath.state.compose.rememberForm
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Instant

enum class CodeField { Code }

class CodeForm : FormState<CodeField, StringResource, SheetCode> by FormHandler(
    initial = mapOf(CodeField.Code to ""),
    check = { if (SheetCode.read(it.getValue(CodeField.Code)) == null) mapOf(CodeField.Code to Res.string.sheet_code_wrong) else emptyMap() },
    make = { requireNotNull(SheetCode.read(it.getValue(CodeField.Code))) },
)

/** While connecting. [both] asks first: there are transactions here and in the sheet. */
data class Connecting(val busy: Boolean = false, val problem: SheetProblem? = null, val both: Both? = null, val demo: Boolean = false) {
    data class Both(val code: SheetCode, val here: Int, val there: Int)
}

class SheetViewModel(private val sync: SheetSync, private val ledger: Ledger) : ViewModel() {
    val status: StateFlow<SheetStatus?> = sync.status.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _connecting = MutableStateFlow(Connecting())
    val connecting: StateFlow<Connecting> = _connecting

    fun connect(form: CodeForm) {
        if (_connecting.value.busy) return
        viewModelScope.launch {
            form.submit { code -> dev.eknath.state.answerOf { look(code) } }
        }
    }

    private suspend fun look(code: SheetCode) {
        if (ledger.preferences.first().demo) { _connecting.value = Connecting(demo = true); return }
        _connecting.value = Connecting(busy = true)
        _connecting.value = try {
            val there = sync.peek(code)
            val here = sync.entriesHere()
            if (here > 0 && there > 0) Connecting(both = Connecting.Both(code, here, there)) else { sync.connect(code); Connecting() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SheetException) {
            Connecting(problem = e.problem)
        }
    }

    fun agree(both: Connecting.Both) { forget(); viewModelScope.launch { sync.connect(both.code) } }
    fun forget() = _connecting.update { it.copy(both = null) }
    fun syncNow() { viewModelScope.launch { sync.sync() } }
    fun auto(on: Boolean) { viewModelScope.launch { sync.setAuto(on); if (on) sync.sync() } }
    fun settle(deletes: Boolean) { viewModelScope.launch { sync.settleMissing(deletes) } }
    fun disconnect() { viewModelScope.launch { sync.disconnect() } }
}

@Composable
fun SheetScreen(onBack: () -> Unit) {
    val model = koinViewModel<SheetViewModel>()
    val status by model.status.collectAsStateWithLifecycle()
    Page(maxWidth = 640) {
        ScreenTitle(stringResource(Res.string.sheet), back = AppIcons.Back to stringResource(Res.string.back), onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            val now = status ?: return@Column
            Text(stringResource(Res.string.sheet_sends), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (now.link == null) Connect(model) else Connected(now, model)
        }
    }
}

@Composable
private fun Connect(model: SheetViewModel) {
    val connecting by model.connecting.collectAsStateWithLifecycle()
    val form = rememberForm { CodeForm() }
    val state by form.state.collectAsStateWithLifecycle()
    Panel {
        SectionTitle(stringResource(Res.string.sheet_connect))
        Text(stringResource(Res.string.sheet_about), style = MaterialTheme.typography.bodyMedium)
        Steps()
        CodeBox(form, state)
        val problem = if (connecting.demo) Res.string.sheet_demo else connecting.problem?.text
        if (problem != null) Text(stringResource(problem), Modifier.padding(top = Space.s), color = MaterialTheme.colorScheme.error)
        PressButton(stringResource(if (connecting.busy) Res.string.sheet_connecting else Res.string.sheet_connect), { model.connect(form) }, Modifier.fillMaxWidth().padding(top = Space.m), enabled = !connecting.busy)
    }
    SheetFor(connecting.both) {
        ConfirmDialog(
            stringResource(Res.string.sheet_both), stringResource(Res.string.sheet_both_text, it.here, it.there), stringResource(Res.string.sheet_both_agree), stringResource(Res.string.cancel),
            onConfirm = { model.agree(it) }, onClose = model::forget,
        )
    }
}

private const val LONGEST_CODE = 400

/**
 * The box for the connection code, and Paste beside it, or under it where large text leaves no room beside.
 * A clipboard that gives nothing leaves the box as it was.
 */
@Composable
internal fun CodeBox(form: CodeForm, state: FormSnapshot<CodeField, StringResource>, clipboard: ClipboardText = rememberClipboardText()) {
    val narrowest = 150.dp * LocalDensity.current.fontScale // below this the box's own name is cut off
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        TextOf(
            form, state, CodeField.Code, stringResource(Res.string.sheet_code), Modifier.weight(1f).widthIn(min = narrowest),
            keyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password), longest = LONGEST_CODE,
        )
        PressButton(
            stringResource(Res.string.paste),
            { clipboard.read { copied -> copied.trim().takeIf { it.isNotEmpty() }?.let { form.change(CodeField.Code, it.take(LONGEST_CODE)) } } },
            look = PressLook.Soft,
        )
    }
}

/** Google makes a copy of the template sheet, the script included, in the Drive of whoever opens this. */
private const val SHEET_TEMPLATE = "https://docs.google.com/spreadsheets/d/1WjT9Ef22IbPiy9xOqdDdq2a5mDSB3mOYbOq3OJljgfk/copy"
private const val SHEET_GUIDE = "https://github.com/Eganathan/Dhanika-CMP/blob/master/sheet/README.md#set-it-up"

/** The setup in four short steps, as light as Google allows: a copy, one deployment, a code, and paste. */
@Composable
private fun Steps() {
    val links = LocalUriHandler.current
    Text(stringResource(Res.string.sheet_how), Modifier.padding(top = Space.m), style = MaterialTheme.typography.titleSmall)
    Column(Modifier.padding(vertical = Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Step(1, stringResource(if (SHEET_TEMPLATE.isEmpty()) Res.string.sheet_step_copy_none else Res.string.sheet_step_copy))
        if (SHEET_TEMPLATE.isNotEmpty()) PressButton(stringResource(Res.string.sheet_make_copy), { links.openUri(SHEET_TEMPLATE) }, Modifier.padding(start = Space.l), look = PressLook.Soft)
        Step(2, stringResource(Res.string.sheet_step_deploy))
        Step(3, stringResource(Res.string.sheet_step_code))
        Step(4, stringResource(Res.string.sheet_step_paste))
    }
    Text(
        stringResource(Res.string.sheet_guide), Modifier.clickable { links.openUri(SHEET_GUIDE) }.padding(vertical = Space.xs),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Step(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        Text("$number", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Connected(status: SheetStatus, model: SheetViewModel) {
    var asks by rememberSaveable { mutableStateOf(false) }
    Panel {
        SectionTitle(statusText(status))
        val quiet = MaterialTheme.colorScheme.onSurfaceVariant
        status.link?.syncedAt?.takeIf { it > 0 }?.let { at ->
            val time = Instant.fromEpochMilliseconds(at).toLocalDateTime(TimeZone.currentSystemDefault())
            Text(stringResource(Res.string.sheet_last, dayAndMonth(time.date), timeName(LocalTime(time.hour, time.minute))), style = MaterialTheme.typography.bodyMedium, color = quiet)
        }
        if (status.problem != null && status.waiting > 0) Text(stringResource(Res.string.sheet_kept, status.waiting), style = MaterialTheme.typography.bodyMedium)
        if (status.refused > 0) Text(stringResource(Res.string.sheet_refused, status.refused), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        if (status.checks > 0) Text(stringResource(Res.string.sheet_checks, status.checks), style = MaterialTheme.typography.bodyMedium)
        PressButton(stringResource(if (status.running) Res.string.sheet_syncing else Res.string.sheet_sync), model::syncNow, Modifier.fillMaxWidth().padding(top = Space.m), enabled = !status.running)
    }
    if (status.missing.isNotEmpty()) Panel {
        SectionTitle(stringResource(Res.string.sheet_missing))
        Text(stringResource(Res.string.sheet_missing_text, status.missing.size), style = MaterialTheme.typography.bodyMedium)
        PressButton(stringResource(Res.string.sheet_missing_back), { model.settle(deletes = false) }, Modifier.fillMaxWidth().padding(top = Space.s), enabled = !status.running)
        PressButton(stringResource(Res.string.sheet_missing_delete), { model.settle(deletes = true) }, Modifier.fillMaxWidth(), enabled = !status.running, look = PressLook.Soft)
    }
    Panel {
        SwitchRow(stringResource(Res.string.sheet_auto), stringResource(Res.string.sheet_auto_text), status.link?.auto == true, model::auto)
        OutlinedButton({ asks = true }, Modifier.padding(top = Space.s)) { Text(stringResource(Res.string.sheet_disconnect)) }
    }
    SheetWhile(asks) {
        ConfirmDialog(
            stringResource(Res.string.sheet_disconnect_title), stringResource(Res.string.sheet_disconnect_text), stringResource(Res.string.sheet_disconnect), stringResource(Res.string.cancel),
            onConfirm = { asks = false; model.disconnect() }, onClose = { asks = false },
        )
    }
}

private val SheetProblem.text: StringResource get() = when (this) {
    SheetProblem.Offline -> Res.string.sheet_offline
    SheetProblem.WrongKey -> Res.string.sheet_wrong_key
    SheetProblem.NotOpen -> Res.string.sheet_not_open
    SheetProblem.NotSetUp -> Res.string.sheet_not_set_up
    SheetProblem.OldScript -> Res.string.sheet_old_script
    SheetProblem.OldApp -> Res.string.sheet_old_app
    SheetProblem.Busy -> Res.string.sheet_busy
    SheetProblem.Failed -> Res.string.sheet_failed
}

@Composable
private fun statusText(status: SheetStatus): String = when {
    status.running -> stringResource(Res.string.sheet_syncing)
    status.problem != null -> stringResource(status.problem.text)
    status.waiting > 0 -> stringResource(Res.string.sheet_waiting, status.waiting)
    status.inStep -> stringResource(Res.string.sheet_in_step)
    else -> stringResource(Res.string.sheet_not_yet)
}

/** Syncs from Home, with the number of changes that wait. Nothing without a sheet. What went wrong is on the sheet's own page. */
@Composable
fun SyncButton(onOpen: () -> Unit) {
    val model = koinViewModel<SheetViewModel>()
    val status = model.status.collectAsStateWithLifecycle().value?.takeIf { it.link != null } ?: return
    val troubled = status.problem != null || status.missing.isNotEmpty() || status.refused > 0
    val color = if (troubled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (status.running) Text(stringResource(Res.string.sheet_syncing), style = MaterialTheme.typography.bodySmall, color = color)
        else if (status.waiting > 0) Text("${status.waiting}", style = MaterialTheme.typography.bodyMedium, color = color)
        IconButton(if (troubled) onOpen else model::syncNow, enabled = !status.running) { Icon(AppIcons.Sync, "${stringResource(Res.string.sheet_sync)}. ${statusText(status)}", tint = color) }
    }
}
