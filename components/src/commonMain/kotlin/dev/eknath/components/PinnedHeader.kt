package dev.eknath.components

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
 * [parts] says which part each key of the list belongs to, and headers are the items with [headerType] as their content type.
 * A screen reader reads the header in the list instead. Compose has stickyHeader, but in 1.13 its second header ends up above the list.
 */
@Composable
public fun <T : Any> PinnedHeader(state: LazyListState, parts: Map<Any, T>, headerType: Any, modifier: Modifier = Modifier, header: @Composable (T) -> Unit) {
    val top by remember(state, parts) { derivedStateOf { state.top(parts) } }
    val shown = top ?: return
    Box(
        modifier.clipToBounds().clearAndSetSemantics {}.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minHeight = 0))
            layout(placeable.width, placeable.height) {
                if (state.top(parts) != shown) return@layout // the list is a frame ahead, and its own header is in the right place
                val next = state.layoutInfo.visibleItemsInfo.firstOrNull { it.offset > 0 && it.contentType == headerType }
                placeable.place(0, if (next == null) 0 else minOf(0, next.offset - placeable.height))
            }
        },
    ) { header(shown) }
}

private fun <T : Any> LazyListState.top(parts: Map<Any, T>): T? = layoutInfo.visibleItemsInfo.firstOrNull { it.offset + it.size > 0 }?.let { parts[it.key] }
