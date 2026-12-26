package dev.eknath.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** The main thing a screen is for, such as adding. [short] is the word on a wide window, where [label] is too long. */
public class ShellAction(public val label: String, public val short: String, public val icon: ImageVector, public val onClick: () -> Unit)

/**
 * Whose habits to follow. [Material]: the main action floats over a phone's screen and heads the rail or sidebar.
 * See m3.material.io/components/floating-action-button/guidelines and /navigation-rail/guidelines.
 * [Apple]: it sits at the trailing end of the top bar, and bars at the bottom only navigate.
 * See developer.apple.com/design/human-interface-guidelines/toolbars and /tab-bars.
 */
public enum class ShellPlatform { Material, Apple }

public expect val shellPlatform: ShellPlatform

/**
 * The frame of an app, the same in every app: a top bar, the places to go, one main action and the screens.
 *
 * One thing asks for attention: the [primary] action is the only filled control here. The current place has a quiet
 * marker. A screen with nothing main to do passes null.
 *
 * Narrow: places on a bar at the bottom and in a drawer. Medium: a rail. Wide: a sidebar. The menu button switches
 * between rail and sidebar, and both slide away when three panes need the room.
 *
 * [topBar] draws the bar, normally with [SearchFrame]: it gets what goes at its start and end, and what goes below.
 */
@Composable
public fun AppShell(
    places: List<DockItem>,
    showPlaces: Boolean,
    appName: String,
    menuLabel: String,
    menuIcon: ImageVector,
    primary: ShellAction?,
    topBar: @Composable (start: @Composable () -> Unit, end: (@Composable () -> Unit)?, body: @Composable () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    platform: ShellPlatform = shellPlatform,
    messages: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxWidth < 600.dp
            // The menu button widens or narrows the navigation; the window decides where it starts.
            var chosen by rememberSaveable { mutableStateOf<Boolean?>(null) }
            var drawer by remember { mutableStateOf(false) }
            val wide = chosen ?: (maxWidth >= 1000.dp)
            val navigationWidth by animateDpAsState(if (wide) 232.dp else 96.dp, moving(Motion.follow()))
            val apple = platform == ShellPlatform.Apple

            val start: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconPress(menuIcon, menuLabel) { if (compact) drawer = true else chosen = !wide }
                    if (!compact) BasicText(appName, Modifier.padding(start = 8.dp), LocalKit.current.title.copy(color = LocalKit.current.ink), maxLines = 1)
                }
            }
            val end: (@Composable () -> Unit)? = if (!apple || primary == null) null else {
                { PressButton(primary.onClick, padding = androidx.compose.foundation.layout.PaddingValues(10.dp)) { color -> Picture(primary.icon, primary.label, color) } }
            }
            val navigation: @Composable () -> Unit = {
                Row(Modifier.fillMaxHeight()) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp),
                        Arrangement.spacedBy(16.dp),
                        if (wide) Alignment.Start else Alignment.CenterHorizontally,
                    ) {
                        if (!apple && primary != null) {
                            if (wide) PressButton(primary.short, primary.onClick, Modifier.padding(start = 4.dp), icon = primary.icon)
                            else PressButton(primary.onClick) { color -> Picture(primary.icon, primary.label, color) }
                        }
                        SideDock(places, beside = wide)
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight().background(LocalKit.current.line))
                }
            }

            topBar(start, end) {
                PaneFrame(navigation.takeIf { showPlaces && !compact }, navigationWidth, content = content)
            }

            val ime = WindowInsets.ime
            val density = LocalDensity.current
            val typing = compact && ime.getBottom(density) > 0
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.End) {
                messages()
                if (compact && !typing) {
                    AnimatedVisibility(showPlaces && !apple && primary != null, enter = scaleIn(moving(Motion.arrive())), exit = scaleOut(moving(Motion.ink()))) {
                        primary?.let { action -> PressButton(action.onClick, padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) { color -> Picture(action.icon, action.label, color) } }
                    }
                    if (showPlaces) Dock(places)
                }
            }

            if (drawer && compact) Drawer(appName, places) { drawer = false }
        }
    }
}

@Composable
private fun Drawer(appName: String, places: List<DockItem>, onClose: () -> Unit) {
    val kit = LocalKit.current
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        val shown = remember { MutableTransitionState(false).apply { targetState = true } }
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onClose() } }) {
            AnimatedVisibility(shown, enter = slideInHorizontally(moving(Motion.arrive())) { -it }) {
                Column(
                    Modifier.width(280.dp).fillMaxHeight().background(kit.page).pointerInput(Unit) { detectTapGestures { } }
                        .safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BasicText(appName, Modifier.padding(12.dp), kit.title.copy(color = kit.ink))
                    SideDock(places.map { DockItem(it.label, it.icon, it.selected) { onClose(); it.onClick() } }, beside = true)
                }
            }
        }
    }
}

@Composable
private fun Picture(icon: ImageVector, label: String?, color: androidx.compose.ui.graphics.Color) =
    Image(icon, label, Modifier.size(24.dp), colorFilter = ColorFilter.tint(color))

@Composable
private fun IconPress(icon: ImageVector, label: String, onClick: () -> Unit) = Box(
    Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
) { Picture(icon, label, LocalKit.current.ink) }
