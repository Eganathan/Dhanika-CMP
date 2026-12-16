package dev.eknath.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics

/**
 * Keeps the header of the part of a list that is on top in sight, until the next one pushes it away. Goes over the list, in the same Box.
 * [parts] says which part each key of the list belongs to, and headers are the items with one of [headerTypes] as their content type.
 * A header of a smaller part goes [below] one of a larger part, as high as that is, and is pushed away by both: give both types in [headerTypes], and put it in the Box first.
 * A screen reader reads the header in the list instead. Compose has stickyHeader, but in 1.13 its second header ends up above the list.
 */
@Composable
public fun <T : Any> PinnedHeader(state: LazyListState, parts: Map<Any, T>, headerTypes: Set<Any>, modifier: Modifier = Modifier, below: Dp = 0.dp, header: @Composable (T) -> Unit) {
    val line = with(LocalDensity.current) { below.roundToPx() }
    val top by remember(state, parts, line) { derivedStateOf { state.top(parts, line) } }
    val shown = top ?: return
    Box(
        modifier.clipToBounds().clearAndSetSemantics {}.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minHeight = 0))
            layout(placeable.width, line + placeable.height) {
                if (state.top(parts, line) != shown) return@layout // the list is a frame ahead, and its own header is in the right place
                val next = state.layoutInfo.visibleItemsInfo.firstOrNull { it.offset > line && it.contentType in headerTypes }
                placeable.place(0, if (next == null) line else minOf(line, next.offset - placeable.height))
            }
        },
    ) { header(shown) }
}

private fun <T : Any> LazyListState.top(parts: Map<Any, T>, line: Int): T? = layoutInfo.visibleItemsInfo.firstOrNull { it.offset + it.size > line }?.let { parts[it.key] }
