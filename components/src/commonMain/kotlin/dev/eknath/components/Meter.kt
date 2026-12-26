package dev.eknath.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * How much of a limit is used, with a [mark] such as how much of the month is over, named by [markLabel].
 * Turns to the bad colour past the limit. It says nothing to a screen reader, so put the same in words beside it.
 */
@Composable
public fun Meter(fraction: Float, modifier: Modifier = Modifier, color: Color = LocalKit.current.accent, mark: Float? = null, markLabel: String = "") {
    val kit = LocalKit.current
    val grown by growing(fraction.coerceIn(0f, 1f))
    val fill = if (fraction > 1f) kit.bad else color
    if (mark == null) return Track(modifier) { used(grown, fill) }
    Column(modifier.fillMaxWidth().clearAndSetSemantics {}) {
        Track(Modifier) {
            used(grown, fill)
            val x = size.width * if (layoutDirection == LayoutDirection.Rtl) 1 - mark else mark
            drawRect(kit.page, Offset(x - 3.dp.toPx(), 0f), Size(6.dp.toPx(), size.height))
            drawRect(kit.ink, Offset(x - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
        }
        BasicText(
            markLabel,
            Modifier.padding(top = 2.dp).layout { measurable, constraints ->
                val label = measurable.measure(constraints.copy(minWidth = 0))
                layout(constraints.maxWidth, label.height) { label.placeRelative((constraints.maxWidth * mark - label.width / 2f).toInt().coerceIn(0, constraints.maxWidth - label.width), 0) }
            },
            kit.caption.copy(color = kit.quietInk),
        )
    }
}

private fun DrawScope.used(part: Float, color: Color) {
    val length = size.width * part.coerceIn(0f, 1f)
    drawRoundRect(color, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - length else 0f, 0f), Size(length, size.height), CornerRadius(size.height / 2))
}

@Composable
private fun Track(modifier: Modifier, draw: DrawScope.() -> Unit) =
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(LocalKit.current.line).drawBehind(draw).clearAndSetSemantics {})
