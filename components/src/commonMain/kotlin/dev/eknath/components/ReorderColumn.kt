package dev.eknath.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

/**
 * Rows that can be dragged into another order by their end, where [row] should draw a grip as wide as [grip]. The rest of a row stays free for
 * a press, and for scrolling. [onMoved] gets the new order once, when a row is let go. [up] and [down] name the same steps for a screen reader.
 */
@Composable
public fun <T> ReorderColumn(
    items: List<T>, key: (T) -> Any, onMoved: (List<T>) -> Unit, up: String, down: String, modifier: Modifier = Modifier, grip: Dp = 56.dp, row: @Composable (T) -> Unit,
) {
    val kit = LocalKit.current
    val touch = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val moved by rememberUpdatedState(onMoved)
    val settle = moving<Float>(Motion.arrive())
    var order by remember(items) { mutableStateOf(items) }
    var held by remember { mutableStateOf<Any?>(null) }
    var pulled by remember { mutableFloatStateOf(0f) } // how far the held row is from its place
    val heights = remember { mutableMapOf<Any, Int>() }
    val slides = remember { mutableMapOf<Any, Animatable<Float, *>>() } // how far the others still are from theirs

    fun slideFrom(id: Any, from: Float) = scope.launch { slides[id]?.run { snapTo(from); animateTo(0f, settle) } }
    fun swap(from: Int, to: Int) { order = order.toMutableList().apply { add(to, removeAt(from)) } }

    fun drag(by: Float) {
        val id = held ?: return
        pulled += by
        while (true) {
            val at = order.indexOfFirst { key(it) == id }
            val step = if (pulled > 0) 1 else -1
            val other = order.getOrNull(at + step)?.let(key) ?: break
            val height = heights[other] ?: break
            if (pulled * step <= height / 2f) break
            swap(at, at + step)
            pulled -= height * step
            slideFrom(other, (heights[id] ?: 0) * step.toFloat())
            touch.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }

    fun drop() {
        val id = held ?: return
        slideFrom(id, pulled)
        held = null
        pulled = 0f
        if (order != items) moved(order)
    }

    fun rowAt(y: Float): Any? {
        var end = 0
        return order.firstOrNull { end += heights[key(it)] ?: 0; y < end }?.let(key)
    }

    val find by rememberUpdatedState(::rowAt)
    val dragBy by rememberUpdatedState(::drag)
    val dropIt by rememberUpdatedState(::drop)
    Column(
        modifier.pointerInput(rtl) {
            awaitEachGesture {
                val press = awaitFirstDown(requireUnconsumed = false)
                val x = press.position.x
                if (if (rtl) x > grip.toPx() else x < size.width - grip.toPx()) return@awaitEachGesture
                val id = find(press.position.y) ?: return@awaitEachGesture
                val first = awaitVerticalTouchSlopOrCancellation(press.id) { change, over ->
                    change.consume()
                    held = id
                    touch.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                    dragBy(over)
                } ?: return@awaitEachGesture
                try {
                    verticalDrag(first.id) { dragBy(it.positionChange().y); it.consume() }
                } finally { dropIt() }
            }
        },
    ) {
        order.forEachIndexed { index, item ->
            val id = key(item)
            key(id) {
                val slide = remember { Animatable(0f) }.also { slides[id] = it }
                val isHeld = held == id
                fun step(to: Int): Boolean { swap(index, to); moved(order); return true }
                Box(
                    Modifier.zIndex(if (isHeld) 1f else 0f).onSizeChanged { heights[id] = it.height }
                        .semantics {
                            customActions = listOfNotNull(
                                if (index > 0) CustomAccessibilityAction(up) { step(index - 1) } else null,
                                if (index < order.lastIndex) CustomAccessibilityAction(down) { step(index + 1) } else null,
                            )
                        }
                        .graphicsLayer {
                            translationY = if (held == id) pulled else slide.value
                            val scale = if (held == id) 1.02f else 1f
                            scaleX = scale; scaleY = scale
                        }
                        .background(if (isHeld) kit.raised else Color.Transparent, RoundedCornerShape(kit.corner)),
                ) { row(item) }
            }
        }
    }
}
