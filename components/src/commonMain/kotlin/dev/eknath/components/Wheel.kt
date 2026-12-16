package dev.eknath.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val line = 44.dp

/** Values on a wheel, where the one in the middle is chosen. It turns under a finger, with the arrow keys, by pressing another value, and as a slider for a screen reader. */
@Composable
public fun Wheel(values: List<String>, chosen: Int, onChoose: (Int) -> Unit, label: String, modifier: Modifier = Modifier) {
    val kit = LocalKit.current
    val touch = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val choose by rememberUpdatedState(onChoose)
    val list = rememberLazyListState(chosen)
    val height = with(LocalDensity.current) { line.toPx() }
    val middle by remember { derivedStateOf { list.firstVisibleItemIndex + (list.firstVisibleItemScrollOffset / height).roundToInt() } }
    LaunchedEffect(list) {
        snapshotFlow { middle }.drop(1).collect { choose(it); touch.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    }
    fun turnTo(index: Int) { scope.launch { list.animateScrollToItem(index.coerceIn(values.indices)) } }
    val presses = remember { MutableInteractionSource() }
    val focused by presses.collectIsFocusedAsState()
    val shape = RoundedCornerShape(kit.corner * 0.7f)
    Box(
        modifier.height(line * 5).clearAndSetSemantics {
            contentDescription = label
            stateDescription = values.getOrElse(middle) { "" }
            progressBarRangeInfo = ProgressBarRangeInfo(middle.toFloat(), 0f..values.lastIndex.toFloat(), (values.size - 2).coerceAtLeast(0))
            setProgress { turnTo(it.roundToInt()); true }
        }.onKeyEvent {
            val step = when (it.key) { Key.DirectionUp -> -1; Key.DirectionDown -> 1; else -> return@onKeyEvent false }
            if (it.type == KeyEventType.KeyDown) turnTo(middle + step)
            true
        }.focusable(interactionSource = presses),
        Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth().height(line).background(kit.soft, shape).then(if (focused) Modifier.border(2.dp, kit.ink, shape) else Modifier))
        LazyColumn(state = list, contentPadding = PaddingValues(vertical = line * 2), flingBehavior = rememberSnapFlingBehavior(list)) {
            items(values.size) { index ->
                Box(
                    Modifier.fillMaxWidth().height(line).clickable(null, indication = null) { turnTo(index) }.graphicsLayer {
                        val far = abs(index - list.firstVisibleItemIndex - list.firstVisibleItemScrollOffset / height).coerceAtMost(2.5f)
                        alpha = 1f - 0.3f * far
                        scaleX = 1.15f - 0.13f * far
                        scaleY = scaleX
                    },
                    Alignment.Center,
                ) { BasicText(values[index], style = kit.body.copy(color = if (index == middle) kit.onSoft else kit.ink)) }
            }
        }
    }
}
