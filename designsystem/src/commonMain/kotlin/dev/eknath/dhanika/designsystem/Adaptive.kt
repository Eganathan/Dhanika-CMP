package dev.eknath.dhanika.designsystem

import dev.eknath.components.moving
import dev.eknath.components.Motion
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.FabPosition
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.ime
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import dev.eknath.components.SideDock
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.components.PaneFrame
import dev.eknath.components.DockItem
import dev.eknath.components.Dock
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** How much room the window has. Never ask which device it is: windows are split and resized. */
enum class WindowWidth { Compact, Medium, Expanded }

val LocalWindowWidth = staticCompositionLocalOf { WindowWidth.Compact }

@Composable
fun MeasureWindow(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = when {
            maxWidth < 600.dp -> WindowWidth.Compact
            maxWidth < 1000.dp -> WindowWidth.Medium
            else -> WindowWidth.Expanded
        }
        CompositionLocalProvider(LocalWindowWidth provides width, content = content)
    }
}

/** The space a main screen's list leaves at its end, so its last line can be scrolled clear of what floats over it. */
val bottomRoom: Dp @Composable get() = if (LocalWindowWidth.current == WindowWidth.Compact) 176.dp else Space.xl

class Place(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/** A bottom bar, a rail or a sidebar around [content], by window width. */
@Composable
fun AppFrame(
    places: List<Place>,
    showPlaces: Boolean,
    appName: String,
    addLabel: String,
    addIcon: ImageVector,
    onAdd: () -> Unit,
    messages: SnackbarHostState,
    searchLabel: String,
    onSearch: () -> Unit,
    content: @Composable () -> Unit,
) {
    val width = LocalWindowWidth.current
    val docked = places.map { DockItem(it.label, it.icon, it.selected, it.onClick) }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val typing by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    val floats = showPlaces && width == WindowWidth.Compact && !typing
    Scaffold(
        snackbarHost = { SnackbarHost(messages) },
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButtonPosition = FabPosition.Center,
        // Both float over the page, so it keeps its size while they come and go. Lists leave [bottomRoom] for them.
        floatingActionButton = {
            if (width == WindowWidth.Compact) Column(Modifier.padding(horizontal = Space.m), Arrangement.spacedBy(Space.m), Alignment.End) {
                AnimatedVisibility(floats, enter = scaleIn(moving(Motion.arrive())) + fadeIn(), exit = scaleOut(moving(Motion.ink())) + fadeOut()) {
                    AnimatedContent(addLabel, transitionSpec = { fadeIn() togetherWith fadeOut() }) { PressButton(it, onAdd, icon = addIcon) }
                }
                AnimatedVisibility(floats, enter = slideInVertically(moving(Motion.arrive())) { it * 2 } + fadeIn(), exit = slideOutVertically(moving(Motion.ink())) { it * 2 } + fadeOut()) { Dock(docked) }
            }
        },
    ) { insets ->
        val rail = showPlaces && width == WindowWidth.Medium
        val side = showPlaces && width == WindowWidth.Expanded
        val navigation: @Composable () -> Unit = {
            Row(Modifier.fillMaxHeight()) {
                if (rail) Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(Space.s), Arrangement.spacedBy(Space.l), Alignment.CenterHorizontally) {
                    PressButton(onSearch, look = PressLook.Soft) { color -> Icon(AppIcons.Search, searchLabel, tint = color) }
                    PressButton(onAdd) { color -> Icon(addIcon, addLabel, tint = color) }
                    SideDock(docked)
                }
                if (side) Column(Modifier.weight(1f).fillMaxHeight().padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(appName, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(Space.m))
                    PressButton(searchLabel, onSearch, Modifier.fillMaxWidth(), look = PressLook.Soft, icon = AppIcons.Search)
                    PressButton(addLabel, onAdd, Modifier.fillMaxWidth().padding(vertical = Space.m), icon = addIcon)
                    SideDock(docked, beside = true)
                }
                VerticalDivider()
            }
        }
        Box(Modifier.fillMaxSize().padding(insets)) {
            PaneFrame(navigation.takeIf { rail || side }, if (side) 232.dp else 104.dp, content = content)
        }
    }
}
