package dev.eknath.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Where one pane lies, as parts of the whole width. Before 0 or from 1 on it is out of sight. */
internal data class PanePlace(val start: Float, val part: Float) {
    val shown: Boolean get() = start >= 0f && start < 1f
}

private val TwoFrom = 600.dp
private val ThreeFrom = 900.dp

/** How many panes a window of this [width] has room for. */
internal fun panesFor(width: Dp): Int = if (width < TwoFrom) 1 else if (width < ThreeFrom) 2 else 3

/**
 * The places of the list, the detail and the extra pane. [open] is the deepest one in use: 0, 1 or 2.
 * The parts are halves and thirds, so that the edges of panes fall on the folds of devices that fold once or twice.
 */
internal fun placePanes(fits: Int, open: Int): List<PanePlace> {
    if (fits == 1) return List(3) { PanePlace(if (it < open) -1f else if (it > open) 1f else 0f, 1f) }
    val third = 1f / 3
    if (open < 2) {
        val list = if (fits == 2) 0.5f else third
        return listOf(PanePlace(0f, list), PanePlace(list, 1f - list), PanePlace(1f, if (fits == 2) 0.5f else third))
    }
    return if (fits == 2) listOf(PanePlace(-0.5f, 0.5f), PanePlace(0f, 0.5f), PanePlace(0.5f, 0.5f))
    else listOf(PanePlace(0f, third), PanePlace(third, third), PanePlace(2 * third, third))
}

private class Kept(var content: (@Composable () -> Unit)? = null)

/**
 * A list, what was picked from it and something more about that, showing as many side by side as there is room for.
 * With room for one, the deepest one in use is shown. Unfolding, folding and opening a pane slide and stretch them;
 * resizing a window does not lag, because the places are parts of the width. A pane that is out of sight stays alive,
 * so it keeps its scroll position. Going back is the caller's: pass null for what should close.
 *
 * [detail] is null while nothing is picked, and [placeholder] stands in for it where there is room beside the list.
 */
@Composable
public fun PaneLayout(
    list: @Composable () -> Unit,
    detail: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null,
    placeholder: @Composable () -> Unit = {},
) {
    // What a pane showed last, so that it can still be seen while it slides away.
    val lastDetail = remember { Kept() }
    val lastExtra = remember { Kept() }
    if (detail != null) lastDetail.content = detail
    if (extra != null) lastExtra.content = extra
    // Tell the frame, which may make room by moving its navigation away.
    val frame = LocalFrameDemand.current
    val deep = extra != null
    DisposableEffect(frame, deep) {
        if (deep) frame?.let { it.deep++ }
        onDispose { if (deep) frame?.let { it.deep-- } }
    }
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val fits = LocalPaneRoom.current ?: panesFor(maxWidth)
        val places = placePanes(fits, if (extra != null) 2 else if (detail != null) 1 else 0)
        val second = detail ?: if (fits == 1) lastDetail.content else placeholder
        listOf(list, second, extra ?: lastExtra.content).forEachIndexed { index, content ->
            Pane(places[index], divided = index > 0, content)
        }
    }
}

@Composable
private fun Pane(place: PanePlace, divided: Boolean, content: (@Composable () -> Unit)?) {
    val start by animateFloatAsState(place.start, moving(Motion.follow()))
    val part by animateFloatAsState(place.part, moving(Motion.follow()))
    Box(
        Modifier
            .layout { measurable, constraints ->
                val width = (part * constraints.maxWidth).roundToInt().coerceAtLeast(0)
                val pane = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, constraints.maxHeight) { pane.placeRelative((start * constraints.maxWidth).roundToInt(), 0) }
            }
            .then(if (place.shown) Modifier else Modifier.clearAndSetSemantics {})
            .fillMaxSize(),
    ) {
        content?.invoke()
        if (divided) Box(Modifier.width(1.dp).fillMaxHeight().background(LocalKit.current.line))
    }
}
