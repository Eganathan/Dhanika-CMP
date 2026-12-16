package dev.eknath.components

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.hypot
import kotlin.math.max

/** Where this was last pressed, or null when it never was, such as when a keyboard chose it. */
@Composable
public fun InteractionSource.lastPress(): State<Offset?> {
    val place = remember(this) { mutableStateOf<Offset?>(null) }
    LaunchedEffect(this) { interactions.collect { if (it is PressInteraction.Press) place.value = it.pressPosition } }
    return place
}

/**
 * Ink that spreads from where something was pressed until it is full, and is drawn back there as [filled] returns to 0.
 * Clip to the shape first. Both values are read while drawing, so the content is not built again for each frame.
 */
public fun Modifier.ink(color: Color, filled: () -> Float, from: () -> Offset?): Modifier = drawBehind {
    val part = filled()
    if (part <= 0f) return@drawBehind
    val start = from() ?: Offset(size.width / 2, size.height / 2)
    drawCircle(color, part * hypot(max(start.x, size.width - start.x), max(start.y, size.height - start.y)), start)
}
