package dev.eknath.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** What an [InkScene] shows: a first receipt, a search, something that comes back, or a row to press. */
public enum class Scene { Receipt, Search, Repeat, Press }

/** A small drawing for a place that is still empty. It draws itself, moves for a few seconds and then rests, so it doesn't use the battery. For decoration: a screen reader skips it. */
@Composable
public fun InkScene(scene: Scene, modifier: Modifier = Modifier) {
    val kit = LocalKit.current
    val calm = LocalCalm.current
    val drawn = remember { Animatable(if (calm) 1f else 0f) }
    val turn = remember { Animatable(0f) } // ends where it starts, so nothing jumps between two turns
    LaunchedEffect(calm) {
        if (calm) { drawn.snapTo(1f); return@LaunchedEffect }
        drawn.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        repeat(3) {
            turn.snapTo(0f)
            turn.animateTo(1f, tween(2200, easing = if (scene == Scene.Repeat) FastOutSlowInEasing else LinearEasing))
        }
        turn.snapTo(0f)
    }
    Canvas(modifier.size(width = 168.dp, height = 128.dp)) {
        when (scene) {
            Scene.Receipt -> receipt(kit, drawn.value, turn.value)
            Scene.Search -> search(kit, drawn.value, turn.value)
            Scene.Repeat -> comesBack(kit, drawn.value, turn.value)
            Scene.Press -> press(kit, drawn.value, turn.value)
        }
    }
}

private fun wave(turn: Float, times: Int = 1) = sin(turn * 2 * PI.toFloat() * times)

/** How far one step of several has come, when all of them share [whole]. */
private fun step(whole: Float, index: Int, of: Int) = (whole * of - index).coerceIn(0f, 1f)

private fun DrawScope.block(color: Color, x: Float, y: Float, width: Float, height: Float, corner: Float) =
    drawRoundRect(color, Offset(x.dp.toPx(), y.dp.toPx()), Size(width.dp.toPx(), height.dp.toPx()), CornerRadius(corner.dp.toPx()))

private fun DrawScope.disc(color: Color, radius: Float, x: Float, y: Float) = drawCircle(color, radius.dp.toPx(), Offset(x.dp.toPx(), y.dp.toPx()))

private fun DrawScope.receipt(kit: KitStyle, drawn: Float, turn: Float) {
    rotate(wave(turn) * 2f) {
        translate(top = (1f - step(drawn, 0, 2)) * 24.dp.toPx()) {
            block(kit.soft, 42f, 10f, 78f, 104f, 12f)
            listOf(46f, 34f, 50f).forEachIndexed { index, width -> block(kit.onSoft.copy(alpha = 0.55f), 56f, 30f + index * 18f, width * step(step(drawn, 1, 2), index, 3), 6f, 3f) }
        }
    }
    val hop = abs(wave(turn)) * 14f
    disc(kit.accent, 17f * step(drawn, 1, 2), 124f, 96f - hop)
    disc(kit.onAccent, 6f * step(drawn, 1, 2), 124f, 96f - hop)
}

private fun DrawScope.search(kit: KitStyle, drawn: Float, turn: Float) {
    listOf(104f, 76f, 92f).forEachIndexed { index, width -> block(kit.soft, 30f, 24f + index * 30f, width * step(drawn, index, 3), 16f, 8f) }
    val angle = turn * 2 * PI.toFloat()
    val x = 104f + 22f * (cos(angle) - 1f)
    val y = 66f + 20f * sin(angle)
    val line = Stroke(6.dp.toPx())
    drawCircle(kit.page, 20.dp.toPx() * drawn, Offset(x.dp.toPx(), y.dp.toPx()))
    drawCircle(kit.accent, 20.dp.toPx() * drawn, Offset(x.dp.toPx(), y.dp.toPx()), style = line)
    drawLine(kit.accent, Offset((x + 15f).dp.toPx(), (y + 15f).dp.toPx()), Offset((x + 15f + 16f * drawn).dp.toPx(), (y + 15f + 16f * drawn).dp.toPx()), 8.dp.toPx(), StrokeCap.Round)
}

private fun DrawScope.comesBack(kit: KitStyle, drawn: Float, turn: Float) {
    val radius = 44.dp.toPx()
    rotate(turn * 360f) {
        drawArc(kit.soft, -60f, 300f * drawn, false, center - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
        val end = (-60f + 300f * drawn) * PI.toFloat() / 180f
        drawCircle(kit.accent, 11.dp.toPx(), center + Offset(cos(end), sin(end)) * radius)
    }
    drawCircle(kit.accent, 17.dp.toPx() * drawn, center)
    drawCircle(kit.onAccent, 6.dp.toPx() * drawn, center)
}

private fun DrawScope.press(kit: KitStyle, drawn: Float, turn: Float) {
    listOf(14f, 50f, 86f).forEachIndexed { index, y -> block(if (index == 1) kit.soft else kit.surface, 24f, y, 120f * step(drawn, index, 3), 28f, 14f) }
    drawCircle(kit.accent.copy(alpha = (1f - turn) * 0.35f), 40.dp.toPx() * turn, Offset(112.dp.toPx(), 64.dp.toPx()))
    disc(kit.accent, (9f - 2f * wave(turn).coerceAtLeast(0f)) * drawn, 112f, 64f)
}
