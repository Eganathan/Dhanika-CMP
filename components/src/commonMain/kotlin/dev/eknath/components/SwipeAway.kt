package dev.eknath.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A row that can be pushed away towards the start. Ink fills the space behind it, and when it is full, letting go does [onAway].
 * A screen reader offers the same as an action called [label]. Because it is easy to do by accident, [onAway] needs a way back, such as Undo.
 * When the row is still here a second later, because it didn't work, it slides back.
 */
@Composable
public fun SwipeAway(onAway: () -> Unit, label: String, icon: ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    val kit = LocalKit.current
    val touch = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val away by rememberUpdatedState(onAway)
    val start = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1 else -1
    val far = with(LocalDensity.current) { 112.dp.toPx() }
    val moved = remember { Animatable(0f) } // how far towards the start, in pixels
    var width by remember { mutableIntStateOf(0) }
    var left by remember { mutableStateOf(false) }
    val back = moving<Float>(Motion.arrive())
    val out = moving<Float>(Motion.slide())
    LaunchedEffect(left) {
        if (!left) return@LaunchedEffect
        moved.animateTo(width.toFloat(), out)
        away()
        delay(1000)
        moved.animateTo(0f, back)
        left = false
    }
    Box(
        modifier.onSizeChanged { width = it.width }
            .semantics { if (enabled) customActions = listOf(CustomAccessibilityAction(label) { away(); true }) }
            .draggable(
                rememberDraggableState { by ->
                    val next = (moved.value + by * start).coerceAtLeast(0f)
                    if ((next > far) != (moved.value > far)) touch.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                    scope.launch { moved.snapTo(next) }
                },
                Orientation.Horizontal, enabled = enabled && !left,
                onDragStopped = { speed -> if (moved.value > far || speed * start > far * 12) left = true else moved.animateTo(0f, back) },
            ),
    ) {
        Box(
            Modifier.matchParentSize().clip(RoundedCornerShape(kit.corner * 0.7f)).drawBehind {
                if (moved.value <= 0f) return@drawBehind
                val full = (moved.value / far).coerceAtMost(1f)
                val x = if (start < 0) size.width - 28.dp.toPx() else 28.dp.toPx()
                // Only where the row has left, so a row without a background of its own stays readable.
                clipRect(left = if (start < 0) size.width - moved.value else 0f, right = if (start < 0) size.width else moved.value) {
                    drawCircle(kit.bad, full * full * size.width * 1.1f, Offset(x, size.height / 2))
                }
            },
        ) {
            Image(
                icon, null, colorFilter = ColorFilter.tint(kit.bad.readable()),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp).size(24.dp).graphicsLayer {
                    val full = (abs(moved.value) / far).coerceAtMost(1f)
                    alpha = full
                    scaleX = 0.6f + 0.4f * full
                    scaleY = scaleX
                },
            )
        }
        Box(Modifier.graphicsLayer { translationX = (moved.value * start).roundToInt().toFloat() }) { content() }
    }
}
