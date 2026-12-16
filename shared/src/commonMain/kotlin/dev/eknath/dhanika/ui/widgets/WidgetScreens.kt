package dev.eknath.dhanika.ui.widgets

import dev.eknath.components.LocalCalm
import dev.eknath.components.PressLook
import dev.eknath.components.PressButton
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.Design
import dev.eknath.dhanika.data.WidgetStore
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.state.Answer
import dev.eknath.state.Submit
import dev.eknath.state.asContent
import dev.eknath.state.stateFor
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.SaveButton
import dev.eknath.dhanika.ui.askBeforeLeaving
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.widget.WidgetGroup
import dev.eknath.dhanika.widget.WidgetHost
import dev.eknath.dhanika.widget.widgetLabel
import dev.eknath.widgetkit.WidgetKit
import dev.eknath.widgetkit.WidgetLayout
import dev.eknath.widgetkit.editor.WidgetEditor
import dev.eknath.widgetkit.editor.WidgetEditorTexts
import dev.eknath.widgetkit.editor.WidgetPreview
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.getKoin
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** An id for a design that doesn't exist yet. 0 is the one everybody starts with. */
internal const val NEW = -1L

class WidgetsViewModel(private val store: WidgetStore) : ViewModel() {
    val state = store.designs.asContent().stateFor(viewModelScope)
    fun delete(id: Long, onFail: () -> Unit) = write(onFail) { store.delete(id) }
}

/** The widgets someone built, with a way to put each one on the Home Screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetsScreen(onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val model = koinViewModel<WidgetsViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    val kit = koinInject<WidgetKit>()
    val host = getKoin().getOrNull<WidgetHost>()
    val fail = rememberFail()
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Page(maxWidth = 640) {
        ScreenTitle(
            stringResource(Res.string.widgets), back = AppIcons.Back to stringResource(Res.string.back), onBack = onBack,
            actions = { if (host?.manyDesigns != false) TextButton({ onEdit(NEW) }) { Text(stringResource(Res.string.new_widget)) } },
        )
        ContentHost(state) { all ->
            val designs = if (host?.manyDesigns != false) all else all.take(1)
            LazyColumn(contentPadding = PaddingValues(bottom = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.xl)) {
                items(designs, key = { it.id }) { design ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        WidgetPreview(kit, design.layout, isDark(), Modifier.widthIn(max = 380.dp).fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(kit.tokens.cornerRadius.dp)))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.Center) {
                            if (host?.canAdd == true) PressButton(stringResource(Res.string.add_to_home), { host.add(design.id) }, look = PressLook.Soft)
                            TextButton({ onEdit(design.id) }) { Text(stringResource(Res.string.edit)) }
                            if (design.id != 0L) IconButton({ model.delete(design.id, fail) }) { Icon(AppIcons.Delete, stringResource(Res.string.delete)) }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        if (host?.canAdd != true) Text(stringResource(Res.string.add_by_hand), style = MaterialTheme.typography.bodyMedium, color = quiet)
                        Text(stringResource(Res.string.widget_private), style = MaterialTheme.typography.bodySmall, color = quiet)
                    }
                }
            }
        }
    }
}

/** The theme chosen in the app, so a preview matches what is around it. */
@Composable
internal fun isDark() = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** The layout being built survives the system closing the app. */
class WidgetEditorViewModel(private val id: Long, private val store: WidgetStore, private val saved: SavedStateHandle) : ViewModel() {
    private var before: WidgetLayout? = null
    private val _layout = MutableStateFlow<WidgetLayout?>(null)
    val layout: StateFlow<WidgetLayout?> = _layout
    private val _submit = MutableStateFlow<Submit>(Submit.Idle)
    val submit: StateFlow<Submit> = _submit

    init {
        viewModelScope.launch {
            before = store.designs.first().find { it.id == id }?.layout ?: WidgetLayout(emptyList())
            _layout.value = saved.get<String>("layout")?.let(WidgetLayout::fromJson) ?: before
        }
    }

    fun isChanged(layout: WidgetLayout) = layout != before && submit.value != Submit.Done

    fun change(layout: WidgetLayout) {
        _layout.value = layout
        saved["layout"] = layout.toJson()
    }

    fun save() {
        val layout = _layout.value ?: return
        if (_submit.value == Submit.Sending) return
        _submit.value = Submit.Sending
        viewModelScope.launch {
            val answer = store.save(Design(id.coerceAtLeast(0), layout))
            _submit.value = if (answer is Answer.Failure) Submit.Failed(answer.cause) else Submit.Done
        }
    }
}

@Composable
fun WidgetEditorScreen(id: Long, onClose: () -> Unit, modelKey: String? = null) {
    val model = koinViewModel<WidgetEditorViewModel>(key = modelKey) { parametersOf(id) }
    val layout = model.layout.collectAsStateWithLifecycle().value ?: return
    val submit by model.submit.collectAsStateWithLifecycle()
    LaunchedEffect(submit) { if (submit == Submit.Done) onClose() }
    val leave = askBeforeLeaving(model.isChanged(layout), onClose)
    val kit = koinInject<WidgetKit>()
    Page(maxWidth = 1080) {
        ScreenTitle(stringResource(Res.string.build_widget), back = AppIcons.Back to stringResource(Res.string.back), onBack = leave)
        Box(Modifier.weight(1f)) { WidgetEditor(kit, layout, model::change, editorTexts(kit), isDark(), calm = LocalCalm.current) }
        if (layout.components.isNotEmpty()) SaveButton(submit, model::save)
    }
}

@Composable
private fun editorTexts(kit: WidgetKit): WidgetEditorTexts {
    val names = kit.components.filter { it.variants == null }.associate { it.name to stringResource(widgetLabel(it.name)) }
    val groups = WidgetGroup.entries.associate { it.name to stringResource(it.label) }
    return WidgetEditorTexts(
        component = { names[it] ?: it },
        group = { groups[it] ?: it },
        empty = stringResource(Res.string.widget_empty),
        dragHint = stringResource(Res.string.widget_drag_hint),
        tapHint = stringResource(Res.string.widget_tap_hint),
        noRoom = stringResource(Res.string.widget_no_room),
        moveUp = stringResource(Res.string.move_up),
        moveDown = stringResource(Res.string.move_down),
        remove = stringResource(Res.string.remove),
    )
}
