package dev.eknath.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/** What the panes inside a frame tell it: how many of them have their extra pane open. */
internal class FrameDemand {
    var deep by mutableIntStateOf(0)
}

internal val LocalFrameDemand = staticCompositionLocalOf<FrameDemand?> { null }

/** How many panes the frame has room for once it has settled, so they don't rearrange while the navigation moves. */
internal val LocalPaneRoom = staticCompositionLocalOf<Int?> { null }

/**
 * The navigation leaves only when an extra pane is open, three panes would fit without it, and not beside it.
 * Then, on a device that folds twice, each pane gets one of its parts.
 */
internal fun navigationFits(total: Dp, navigation: Dp, deep: Boolean): Boolean =
    !(deep && panesFor(total) == 3 && panesFor(total - navigation) < 3)

/**
 * The navigation beside the app, as one more segment: it slides out of sight when the panes of [content] need its room,
 * and comes back when they close. It stays alive meanwhile. Pass null where there is no navigation at the side.
 */
@Composable
public fun PaneFrame(navigation: (@Composable () -> Unit)?, navigationWidth: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val demand = remember { FrameDemand() }
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val shown = navigation != null && navigationFits(maxWidth, navigationWidth, demand.deep > 0)
        val out by animateFloatAsState(if (shown) 0f else 1f, moving(Motion.follow()))
        val room = panesFor(if (shown) maxWidth - navigationWidth else maxWidth)
        Box(
            Modifier.fillMaxSize().layout { measurable, constraints ->
                val taken = if (navigation == null) 0 else (navigationWidth.roundToPx() * (1f - out)).roundToInt().coerceIn(0, constraints.maxWidth)
                val width = constraints.maxWidth - taken
                val placed = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, constraints.maxHeight) { placed.placeRelative(taken, 0) }
            },
        ) {
            CompositionLocalProvider(LocalFrameDemand provides demand, LocalPaneRoom provides room, content = content)
        }
        if (navigation != null) {
            Box(
                Modifier.layout { measurable, constraints ->
                    val width = navigationWidth.roundToPx()
                    val placed = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(width, constraints.maxHeight) { placed.placeRelative((-width * out).roundToInt(), 0) }
                }.then(if (shown) Modifier else Modifier.clearAndSetSemantics {}).fillMaxHeight(),
            ) { navigation() }
        }
    }
}
