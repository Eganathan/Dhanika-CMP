package dev.eknath.dhanika.ui.widgets

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.widgetkit.WidgetKit
import dev.eknath.widgetkit.editor.WidgetPreview
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** Picks the design of one widget that is already on the Home Screen, or builds it first. */
@Composable
fun WidgetSetup(onClose: () -> Unit, onUse: (Long) -> Unit) {
    var building by rememberSaveable { mutableStateOf(false) }
    var built by rememberSaveable { mutableStateOf(0) } // each new widget gets an editor of its own
    if (building) {
        Box(Modifier.safeDrawingPadding()) { WidgetEditorScreen(NEW, onClose = { building = false; built++ }, modelKey = "new-$built") }
        return
    }
    val state by koinViewModel<WidgetsViewModel>().state.collectAsStateWithLifecycle()
    val kit = koinInject<WidgetKit>()
    Page(Modifier.safeDrawingPadding(), maxWidth = 640) {
        ScreenTitle(
            stringResource(Res.string.widget_pick), back = AppIcons.Close to stringResource(Res.string.close), onBack = onClose,
            actions = { TextButton({ building = true }) { Text(stringResource(Res.string.new_widget)) } },
        )
        ContentHost(state) { designs ->
            LazyColumn(contentPadding = PaddingValues(bottom = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.xl)) {
                items(designs, key = { it.id }) { design ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        WidgetPreview(kit, design.layout, isDark(), Modifier.widthIn(max = 380.dp).fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(kit.tokens.cornerRadius.dp)))
                        PressButton(stringResource(Res.string.widget_use), { onUse(design.id) }, look = PressLook.Soft)
                    }
                }
            }
        }
    }
}
