package dev.eknath.dhanika.designsystem

import dev.eknath.components.ShellAction
import dev.eknath.components.AppShell
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.getValue
import dev.eknath.components.DockItem
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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

/** Dhanika's use of [AppShell]: its places, its main action and its messages, inside the safe area. */
@Composable
fun AppFrame(
    places: List<Place>,
    showPlaces: Boolean,
    appName: String,
    add: ShellAction?,
    messages: SnackbarHostState,
    menuLabel: String,
    topBar: @Composable (start: @Composable () -> Unit, end: (@Composable () -> Unit)?, body: @Composable () -> Unit) -> Unit,
    content: @Composable () -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        AppShell(
            places = places.map { DockItem(it.label, it.icon, it.selected, it.onClick) },
            showPlaces = showPlaces,
            appName = appName,
            menuLabel = menuLabel,
            menuIcon = AppIcons.Menu,
            primary = add,
            topBar = topBar,
            modifier = Modifier.padding(insets),
            messages = { SnackbarHost(messages) },
            content = content,
        )
    }
}
