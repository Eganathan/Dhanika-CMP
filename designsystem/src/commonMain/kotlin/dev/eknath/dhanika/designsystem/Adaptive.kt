package dev.eknath.dhanika.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.unit.sp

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
    content: @Composable () -> Unit,
) {
    val width = LocalWindowWidth.current
    Scaffold(
        snackbarHost = { SnackbarHost(messages) },
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            if (showPlaces && width == WindowWidth.Compact) {
                ExtendedFloatingActionButton(
                    onClick = onAdd,
                    icon = { Icon(addIcon, addLabel) }, // named here: Material hides the text from screen readers
                    text = { Text(addLabel) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        bottomBar = {
            if (showPlaces && width == WindowWidth.Compact) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    places.forEach {
                        NavigationBarItem(it.selected, it.onClick, icon = { Icon(it.icon, null) }, label = {
                            // Shrinks in place of being cut off when someone uses very large text.
                            Text(it.label, maxLines = 1, autoSize = TextAutoSize.StepBased(6.sp, 12.sp))
                        })
                    }
                }
            }
        },
    ) { insets ->
        Row(Modifier.fillMaxSize().padding(insets)) {
            if (showPlaces && width == WindowWidth.Medium) {
                NavigationRail(
                    modifier = Modifier.widthIn(min = 104.dp),
                    containerColor = MaterialTheme.colorScheme.background,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    header = { FloatingActionButton(onAdd, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) { Icon(addIcon, addLabel) } },
                ) {
                    Spacer(Modifier.height(Space.l))
                    places.forEach {
                        NavigationRailItem(it.selected, it.onClick, icon = { Icon(it.icon, null) }, label = { Text(it.label) })
                    }
                }
                VerticalDivider()
            }
            if (showPlaces && width == WindowWidth.Expanded) {
                Column(Modifier.width(232.dp).fillMaxHeight().padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(appName, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(Space.m))
                    ExtendedFloatingActionButton(
                        onClick = onAdd,
                        icon = { Icon(addIcon, addLabel) }, // named here: Material hides the text from screen readers
                        text = { Text(addLabel) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(vertical = Space.m),
                    )
                    places.forEach {
                        NavigationDrawerItem(label = { Text(it.label) }, selected = it.selected, onClick = it.onClick, icon = { Icon(it.icon, null) })
                    }
                }
                VerticalDivider()
            }
            Box(Modifier.weight(1f).fillMaxHeight()) { content() }
        }
    }
}
