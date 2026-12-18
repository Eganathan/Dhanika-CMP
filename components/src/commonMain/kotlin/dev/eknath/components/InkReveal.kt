package dev.eknath.components

import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.max

/** Where a finger or mouse last went down. Put [Modifier.tracksTouch] on the root of the app. */
public class LastTouch {
    public var position: Offset? = null
        internal set
}

public fun Modifier.tracksTouch(touch: LastTouch): Modifier = pointerInput(touch) {
    awaitPointerEventScope {
        while (true) {
            val down = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.changedToDownIgnoreConsumed() }
            if (down != null) touch.position = down.position
        }
    }
}

/**
 * A screen that spreads like ink from where it was asked for, and is drawn back there when it closes.
 * It follows the screen change it is in, so it also follows a back gesture. Without a touch it starts at the bottom.
 */
@Composable
public fun AnimatedVisibilityScope.InkReveal(touch: LastTouch, content: @Composable () -> Unit) {
    val kit = LocalKit.current
    val from = remember { touch.position }
    var place by remember { mutableStateOf(Offset.Zero) }
    // Building the screen takes a few frames, longest the first time. The ink waits for that, or it would jump ahead.
    val arrived = remember { Animatable(if (transition.currentState == EnterExitState.Visible) 1f else 0f) }
    val arrive = moving<Float>(tween(if (clipsSlowly) 260 else 480, easing = FastOutSlowInEasing))
    LaunchedEffect(Unit) {
        repeat(3) { withFrameNanos { } }
        arrived.animateTo(1f, arrive)
    }
    val staying by transition.animateFloat({ moving(tween(if (clipsSlowly) 200 else 340, easing = FastOutSlowInEasing)) }, "ink") { if (it == EnterExitState.PostExit) 0f else 1f }
    if (clipsSlowly) {
        // In a browser: a fade and a short rise, which a canvas draws cheaply, instead of cutting the screen to a circle.
        Box(Modifier.fillMaxSize().graphicsLayer {
            val spread = arrived.value * staying
            alpha = spread
            translationY = (1f - spread) * 24.dp.toPx()
        }.background(kit.page)) { content() }
        return
    }
    val path = remember { Path() }
    Box(
        Modifier.fillMaxSize().onGloballyPositioned { place = it.positionInRoot() }.drawWithContent {
            val spread = arrived.value * staying
            if (spread >= 1f) {
                drawContent()
                return@drawWithContent
            }
            val center = from?.minus(place) ?: Offset(size.width / 2, size.height)
            val radius = spread * hypot(max(center.x, size.width - center.x), max(center.y, size.height - center.y))
            drawCircle(kit.soft, radius, center)
            path.rewind()
            path.addOval(Rect(center, radius * (0.8f + 0.2f * spread)))
            clipPath(path) { this@drawWithContent.drawContent() }
        }.background(kit.page),
    ) { Box(Modifier.fillMaxSize().graphicsLayer { }) { content() } } // its own layer: only the circle is drawn again, not the screen
}
