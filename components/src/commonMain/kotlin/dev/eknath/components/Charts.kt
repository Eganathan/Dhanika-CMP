package dev.eknath.components

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.key
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.getValue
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

public class Slice(public val fraction: Float, public val color: Color)

/**
 * A ring filled by [slices], which are parts of 1. What is not filled stays quiet. [center] says the number in words.
 * With [onChoose] a slice can be pressed: the [chosen] one is thicker and the others step back. It gets null when that one is pressed again.
 * Sliding around the ring goes from slice to slice. On a touch screen that starts with a hold, or at once when one is chosen, so that the page still scrolls.
 */
@Composable
public fun Ring(slices: List<Slice>, modifier: Modifier = Modifier, width: Dp = 18.dp, chosen: Int? = null, onChoose: ((Int?) -> Unit)? = null, center: @Composable BoxScope.() -> Unit) {
    val track = LocalKit.current.line
    // Counted from the first, so a part that changes moves from where it was, and a new one grows from nothing.
    val total = slices.sumOf { it.fraction.toDouble() }.toFloat().coerceAtLeast(1f)
    val parts = slices.mapIndexed { index, slice -> key(index) { growing(slice.fraction / total) } }
    val strength = slices.indices.map { index -> key(index) { animateFloatAsState(if (chosen == null) 0f else if (index == chosen) 1f else -1f, moving(Motion.ink())) } }
    val now by rememberUpdatedState(slices)
    val held by rememberUpdatedState(chosen)
    val choose by rememberUpdatedState(onChoose)
    val touch = LocalHapticFeedback.current
    val press = if (onChoose == null) Modifier else Modifier.pointerInput(Unit) {
        fun at(point: Offset, anywhere: Boolean = false) =
            sliceAt(point, now.map { it.fraction / now.sumOf { one -> one.fraction.toDouble() }.toFloat().coerceAtLeast(1f) }, width.toPx(), anywhere)
        awaitEachGesture {
            val down = awaitFirstDown()
            val first = at(down.position) ?: return@awaitEachGesture
            val before = held
            var shown = before
            fun show(index: Int?) { if (index != shown) { shown = index; choose?.invoke(index); touch.performHapticFeedback(HapticFeedbackType.SegmentTick) } }
            if (down.type != PointerType.Mouse && before == null) {
                var up: PointerInputChange? = null
                val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { up = waitForUpOrCancellation(); true }
                if (ended != null) { if (up != null) show(first); return@awaitEachGesture } // pressed, or the page scrolls
                show(first)
            }
            var slides = false
            val lifted = drag(down.id) { change ->
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) slides = true
                if (slides) at(change.position, anywhere = true)?.let(::show)
                change.consume()
            }
            if (lifted && !slides && shown == before) show(first.takeIf { it != before })
        }
    }
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().then(press).clearAndSetSemantics {}) {
            val grows = if (onChoose == null) 0f else 8.dp.toPx() // room for the chosen one
            val line = width.toPx() - grows / 2
            val area = Size(size.width - line - grows, size.height - line - grows)
            val corner = Offset((line + grows) / 2, (line + grows) / 2)
            drawArc(track, 0f, 360f, false, corner, area, style = Stroke(line))
            val gap = if (slices.size > 1) 1.5f else 0f
            var from = -90f
            slices.forEachIndexed { index, it ->
                val sweep = parts[index].value.coerceIn(0f, 1f) * 360f
                val stands = strength[index].value
                if (sweep > gap) drawArc(it.color, from, sweep - gap, false, corner, area, alpha = 1f + 0.7f * minOf(stands, 0f), style = Stroke(line + grows * maxOf(stands, 0f), cap = StrokeCap.Butt))
                from += sweep
            }
        }
        center()
    }
}

private const val THIN = 14f

/** The slice at a point of a ring, or null beside it, unless [anywhere] only looks at the direction. Thin ones win near their middle, or nobody could press them. */
private fun PointerInputScope.sliceAt(at: Offset, parts: List<Float>, line: Float, anywhere: Boolean): Int? {
    val x = at.x - size.width / 2f
    val y = at.y - size.height / 2f
    val radius = size.width / 2f
    if (!anywhere && hypot(x, y) !in radius - line - 16.dp.toPx()..radius + 8.dp.toPx()) return null
    val angle = (atan2(y, x) * 180f / PI.toFloat() + 450f) % 360f // from the top
    var from = 0f
    val spans = parts.map { part -> (from to from + part * 360f).also { from = it.second } }
    fun middle(index: Int) = abs((spans[index].first + spans[index].second) / 2 - angle)
    return spans.indices.filter { parts[it] > 0 && spans[it].second - spans[it].first < THIN && middle(it) < THIN / 2 }.minByOrNull(::middle)
        ?: spans.indexOfFirst { angle >= it.first && angle < it.second }.takeIf { it >= 0 }
}

/** [spoken] is the full sentence for a screen reader, since the bar itself only has a short [label]. */
public class Bar(public val value: Float, public val label: String, public val spoken: String, public val onClick: () -> Unit)

@Composable
public fun Bars(bars: List<Bar>, modifier: Modifier = Modifier) {
    val most = bars.maxOfOrNull { it.value }?.takeIf { it > 0 } ?: 1f
    Row(modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        bars.forEach { bar ->
            val grown by growing(bar.value / most)
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).clickable(onClick = bar.onClick)
                    .semantics { contentDescription = bar.spoken },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val fill = if (bar.value > 0) LocalKit.current.accent else LocalKit.current.line
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 2.dp).drawBehind {
                        val height = size.height * grown.coerceIn(0.015f, 1f)
                        drawRoundRect(fill, Offset(0f, size.height - height), Size(size.width, height), CornerRadius(minOf(6.dp.toPx(), height / 2)))
                    },
                )
                BarLabel(bar.label, Modifier.padding(top = 4.dp).clearAndSetSemantics {})
            }
        }
    }
}

/** Two amounts side by side, such as what came in and what went out in a month. */
public class BarPair(public val first: Float, public val second: Float, public val label: String, public val spoken: String, public val chosen: Boolean, public val onClick: () -> Unit)

@Composable
public fun PairBars(pairs: List<BarPair>, firstColor: Color, secondColor: Color, modifier: Modifier = Modifier) {
    val most = pairs.maxOfOrNull { maxOf(it.first, it.second) }?.takeIf { it > 0 } ?: 1f
    val empty = LocalKit.current.line
    Row(modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        pairs.forEach { pair ->
            val first by growing(pair.first / most)
            val second by growing(pair.second / most)
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(if (pair.chosen) LocalKit.current.raised else Color.Transparent)
                    .selectable(pair.chosen, role = Role.Tab, onClick = pair.onClick).semantics { contentDescription = pair.spoken }.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth().drawBehind {
                    val width = minOf(14.dp.toPx(), size.width / 2 - 2.dp.toPx())
                    listOf(first to firstColor, second to secondColor).forEachIndexed { index, (value, color) ->
                        val height = size.height * value.coerceIn(0.015f, 1f)
                        drawRoundRect(if (value > 0f) color else empty, Offset(size.width / 2 + if (index == 0) -width - 1.dp.toPx() else 1.dp.toPx(), size.height - height), Size(width, height), CornerRadius(minOf(4.dp.toPx(), height / 2)))
                    }
                })
                BarLabel(pair.label, Modifier.padding(top = 4.dp).clearAndSetSemantics {})
            }
        }
    }
}

/** One bar cut into coloured parts, for comparing a few amounts. */
@Composable
public fun SplitBar(parts: List<Slice>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(12.dp).clip(CircleShape).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        parts.filter { it.fraction > 0 }.forEach { Box(Modifier.weight(it.fraction).fillMaxHeight().background(it.color)) }
    }
}

@Composable
private fun BarLabel(text: String, modifier: Modifier) {
    val kit = LocalKit.current
    BasicText(text, modifier, kit.label.copy(fontSize = 12.sp), maxLines = 1, color = { kit.quietInk })
}
