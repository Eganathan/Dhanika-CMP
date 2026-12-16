package dev.eknath.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** On or off. The knob stretches on its way, and ink spreads from it. Only a picture: make the whole row toggleable, so there is more to press. */
@Composable
public fun InkSwitch(on: Boolean, modifier: Modifier = Modifier) {
    val kit = LocalKit.current
    val to = if (on) 1f else 0f
    val quick by animateFloatAsState(to, moving(Motion.slide()))
    val slow by animateFloatAsState(to, moving(Motion.follow()))
    val filled by animateFloatAsState(to, moving(Motion.ink()))
    Canvas(modifier.size(width = 56.dp, height = 32.dp)) {
        scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) {
            val track = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.height / 2))) }
            val gap = 6.dp.toPx()
            val knob = size.height - gap * 2
            val way = size.width - gap * 2 - knob
            val left = gap + way * minOf(quick, slow).coerceAtLeast(0f)
            val right = gap + way * maxOf(quick, slow).coerceAtMost(1f) + knob
            drawPath(track, kit.surface)
            clipPath(track) { drawCircle(kit.accent, filled * size.width, Offset((left + right) / 2, size.height / 2)) }
            drawPath(track, lerp(kit.quietInk, kit.accent, filled.coerceIn(0f, 1f)), style = Stroke(2.dp.toPx()))
            drawRoundRect(lerp(kit.quietInk, kit.onAccent, filled.coerceIn(0f, 1f)), Offset(left, gap), Size(right - left, knob), CornerRadius(knob / 2))
        }
    }
}
