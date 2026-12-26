package dev.eknath.components

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val LocalSheetState = staticCompositionLocalOf<MutableTransitionState<Boolean>> { error("Put the Sheet inside SheetFor or SheetWhile") }

private class Last<T>(var value: T?)

/** How long a system's sheet is kept composed while it leaves. */
private const val SYSTEM_LEAVING = 600

/**
 * Keeps a system's sheet and its caller agreeing. [mayClose] is asked only while the sheet is meant to stay, and
 * [onClose] is heard only for a close the caller did not ask for, so that nothing is closed twice.
 */
internal class SheetAnswers(private val open: () -> Boolean, private val mayClose: () -> Boolean, private val onClose: () -> Unit) {
    /** Set when the sheet is taken out of the composition. */
    var leaving: Boolean = false

    /** Asked before the sheet goes away. */
    fun mayGo(): Boolean = leaving || !open() || mayClose()

    /** It has gone away. */
    fun gone() {
        if (!leaving && open()) onClose()
    }
}

/**
 * Shows the [Sheet] in [content] while there is a [value], and keeps it long enough to leave gracefully when that becomes null.
 *
 *     SheetFor(edited) { entry -> Sheet({ edited = null }) { BasicText(entry.name) } }
 */
@Composable
public fun <T : Any> SheetFor(value: T?, content: @Composable (T) -> Unit) {
    val state = remember { MutableTransitionState(false) }
    val last = remember { Last<T>(null) }
    if (value != null) last.value = value
    state.targetState = value != null
    val shown = last.value
    if (shown != null && (state.currentState || state.targetState || !state.isIdle)) {
        CompositionLocalProvider(LocalSheetState provides state) { content(shown) }
    }
}

/**
 * On or off, for a sheet that needs no value.
 *
 *     SheetWhile(open) { Sheet({ open = false }) { BasicText("Hello") } }
 */
@Composable
public fun SheetWhile(open: Boolean, content: @Composable () -> Unit) {
    SheetFor(if (open) Unit else null) { content() }
}

/**
 * Something to choose or fill in, above the page. In a narrow window it springs up from the bottom, near the thumb, and can be
 * dragged away. In a wide one it grows in the middle. Back, Escape and a press outside close it. [actions] stay in view.
 *
 * [mayClose] is asked before any of those, and a drag, close the sheet. Say no to keep it, and a dragged one springs back.
 * What the [actions] do is not asked about.
 *
 * On iPhone and iPad it is the system's sheet, shown by Calf, at full height. What lies in it looks as elsewhere.
 *
 *     SheetWhile(open) {
 *         Sheet({ open = false }, actions = { PressButton("Done", { open = false }, Modifier.weight(1f)) }) { BasicText("Hello") }
 *     }
 */
@Composable
public fun Sheet(
    onClose: () -> Unit, modifier: Modifier = Modifier, actions: (@Composable RowScope.() -> Unit)? = null,
    mayClose: () -> Boolean = { true }, content: @Composable ColumnScope.() -> Unit,
) {
    val state = LocalSheetState.current
    val kit = LocalKit.current
    val closeNow by rememberUpdatedState(onClose)
    val may by rememberUpdatedState(mayClose)
    fun close(): Boolean = may().also { if (it) closeNow() }
    val system = LocalNative.current
    if (system != null) {
        // This draws nothing: it keeps the sheet composed while the system takes it away.
        rememberTransition(state, "sheet").animateFloat({ tween(SYSTEM_LEAVING) }, "shown") { if (it) 1f else 0f }
        system.Sheet(state.targetState, { closeNow() }, { may() }) {
            Column(modifier.fillMaxWidth()) { Inside(actions, content) }
        }
        return
    }
    Dialog({ close() }, DialogProperties(usePlatformDefaultWidth = false)) {
        val shown by rememberTransition(state, "sheet").animateFloat({ moving(if (targetState) Motion.arrive() else tween(220)) }, "shown") { if (it) 1f else 0f }
        var dragged by remember { mutableFloatStateOf(0f) }
        BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } }.imePadding().padding(12.dp)) {
            val narrow = maxWidth < 600.dp
            Column(
                modifier.align(if (narrow) Alignment.BottomCenter else Alignment.Center).widthIn(max = 480.dp).fillMaxWidth()
                    .graphicsLayer {
                        if (narrow) {
                            translationY = (1f - shown) * (size.height + 24.dp.toPx()) + dragged
                        } else {
                            scaleX = 0.85f + 0.15f * shown
                            scaleY = scaleX
                            alpha = shown.coerceIn(0f, 1f)
                        }
                    }
                    .clip(RoundedCornerShape(kit.corner + 10.dp)).background(kit.raised)
                    .pointerInput(Unit) { detectTapGestures { } } // a press inside is not a press outside
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = if (narrow) 0.dp else 20.dp),
            ) {
                if (narrow) Handle(dragged, { dragged = it }, { close() })
                Inside(actions, content)
            }
        }
    }
}

/** What scrolls, and under it the actions that stay in view. */
@Composable
private fun ColumnScope.Inside(actions: (@Composable RowScope.() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    if (actions != null) {
        Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
private fun Handle(dragged: Float, onDrag: (Float) -> Unit, close: () -> Boolean) {
    val far = with(LocalDensity.current) { 96.dp.toPx() }
    val now by rememberUpdatedState(dragged)
    Box(
        Modifier.fillMaxWidth().height(36.dp).draggable(
            rememberDraggableState { onDrag((now + it).coerceAtLeast(0f)) }, Orientation.Vertical,
            onDragStopped = { speed -> if (!((now > far || speed > far * 12) && close())) animate(now, 0f) { value, _ -> onDrag(value) } },
        ),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(width = 40.dp, height = 5.dp).clip(CircleShape).background(LocalKit.current.line)) }
}
