package dev.eknath.dhanika.designsystem

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.key
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.getValue
import dev.eknath.components.growing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

class Slice(val fraction: Float, val color: Color)

/** A ring filled by [slices], which are parts of 1. What is not filled stays quiet. [center] says the number in words. */
@Composable
fun Ring(slices: List<Slice>, modifier: Modifier = Modifier, width: Dp = 18.dp, center: @Composable BoxScope.() -> Unit) {
    val track = MaterialTheme.colorScheme.outlineVariant
    // Counted from the first, so a part that changes moves from where it was, and a new one grows from nothing.
    val total = slices.sumOf { it.fraction.toDouble() }.toFloat().coerceAtLeast(1f)
    val parts = slices.mapIndexed { index, slice -> key(index) { growing(slice.fraction / total) } }
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            val line = width.toPx()
            val area = Size(size.width - line, size.height - line)
            val corner = Offset(line / 2, line / 2)
            drawArc(track, 0f, 360f, false, corner, area, style = Stroke(line))
            val gap = if (slices.size > 1) 1.5f else 0f
            var from = -90f
            slices.forEachIndexed { index, it ->
                val sweep = parts[index].value.coerceIn(0f, 1f) * 360f
                if (sweep > gap) drawArc(it.color, from, sweep - gap, false, corner, area, style = Stroke(line, cap = StrokeCap.Butt))
                from += sweep
            }
        }
        center()
    }
}

/** [spoken] is the full sentence for a screen reader, since the bar itself only has a short [label]. */
class Bar(val value: Float, val label: String, val spoken: String, val onClick: () -> Unit)

@Composable
fun Bars(bars: List<Bar>, modifier: Modifier = Modifier) {
    val most = bars.maxOfOrNull { it.value }?.takeIf { it > 0 } ?: 1f
    Row(modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        bars.forEach { bar ->
            val grown by growing(bar.value / most)
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(MaterialTheme.shapes.extraSmall).clickable(onClick = bar.onClick)
                    .semantics { contentDescription = bar.spoken },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val fill = if (bar.value > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 2.dp).drawBehind {
                        val height = size.height * grown.coerceIn(0.015f, 1f)
                        drawRoundRect(fill, Offset(0f, size.height - height), Size(size.width, height), CornerRadius(minOf(6.dp.toPx(), height / 2)))
                    },
                )
                Text(bar.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = Space.xs).clearAndSetSemantics {})
            }
        }
    }
}

/** Two amounts side by side, such as what came in and what went out in a month. */
class BarPair(val first: Float, val second: Float, val label: String, val spoken: String, val chosen: Boolean, val onClick: () -> Unit)

@Composable
fun PairBars(pairs: List<BarPair>, firstColor: Color, secondColor: Color, modifier: Modifier = Modifier) {
    val most = pairs.maxOfOrNull { maxOf(it.first, it.second) }?.takeIf { it > 0 } ?: 1f
    val empty = MaterialTheme.colorScheme.outlineVariant
    Row(modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        pairs.forEach { pair ->
            val first by growing(pair.first / most)
            val second by growing(pair.second / most)
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(MaterialTheme.shapes.small).background(if (pair.chosen) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                    .selectable(pair.chosen, role = Role.Tab, onClick = pair.onClick).semantics { contentDescription = pair.spoken }.padding(Space.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth().drawBehind {
                    val width = minOf(14.dp.toPx(), size.width / 2 - 2.dp.toPx())
                    listOf(first to firstColor, second to secondColor).forEachIndexed { index, (value, color) ->
                        val height = size.height * value.coerceIn(0.015f, 1f)
                        drawRoundRect(if (value > 0f) color else empty, Offset(size.width / 2 + if (index == 0) -width - 1.dp.toPx() else 1.dp.toPx(), size.height - height), Size(width, height), CornerRadius(minOf(4.dp.toPx(), height / 2)))
                    }
                })
                Text(pair.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = Space.xs).clearAndSetSemantics {})
            }
        }
    }
}

/** One bar cut into coloured parts, for comparing a few amounts. */
@Composable
fun SplitBar(parts: List<Slice>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(12.dp).clip(CircleShape).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        parts.filter { it.fraction > 0 }.forEach { Box(Modifier.weight(it.fraction).fillMaxHeight().background(it.color)) }
    }
}
