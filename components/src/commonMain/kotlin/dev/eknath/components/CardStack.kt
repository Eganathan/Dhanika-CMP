package dev.eknath.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** One card of a [CardStack]. [content] is the strip that stays in view, and gets the colour to write in. */
public class StackCard(public val id: Any, public val color: Color, public val onClick: () -> Unit, public val content: @Composable BoxScope.(ink: Color) -> Unit)

/**
 * Cards as they sit in a wallet: each covers the one before it, down to the strip with its name. A card rises a little under the finger,
 * and the one called [open] is pulled out whole. It shows everything at once, so keep it for a handful, not for a long list.
 */
@Composable
public fun CardStack(cards: List<StackCard>, modifier: Modifier = Modifier, open: Any? = null) {
    val edge = LocalKit.current.page
    val corner = LocalKit.current.corner
    Layout(
        modifier = modifier,
        content = {
            cards.forEach { card ->
                key(card.id) {
                    val presses = remember { MutableInteractionSource() }
                    val pressed by presses.collectIsPressedAsState()
                    val hovered by presses.collectIsHoveredAsState()
                    val focused by presses.collectIsFocusedAsState()
                    val lift by animateFloatAsState(if (pressed) 1f else if (hovered || focused) 0.6f else 0f, moving(Motion.press()))
                    val ink = card.color.readable()
                    val shape = RoundedCornerShape(corner)
                    Box(
                        Modifier.graphicsLayer { translationY = -lift * 8.dp.toPx() }
                            .background(edge, shape).padding(1.5.dp) // a thin gap, so cards of one colour stay apart
                            .clip(shape).background(card.color)
                            .drawBehind { // two rings, as on a bank card
                                val x = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width
                                for (part in listOf(0.22f, 0.36f)) drawCircle(ink.copy(alpha = 0.09f), size.width * part, Offset(x, size.height), style = Stroke(14.dp.toPx()))
                            }
                            .then(if (focused) Modifier.border(3.dp, ink, shape) else Modifier)
                            .clickable(presses, indication = null, role = Role.Button, onClick = card.onClick)
                            .semantics { if (open != null) selected = card.id == open }
                            .fillMaxWidth().padding(bottom = TAIL),
                    ) { Box(Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 20.dp, vertical = 10.dp), contentAlignment = Alignment.CenterStart) { card.content(this, ink) } }
                    val out by animateFloatAsState(if (card.id == open) 1f else 0f, moving(Motion.arrive()))
                    Box(Modifier.height(TAIL * out.coerceAtLeast(0f))) // how far the next card is pushed down
                }
            }
        },
    ) { parts, constraints ->
        val placed = parts.map { it.measure(constraints.copy(minHeight = 0, minWidth = 0)) }
        val tail = TAIL.roundToPx()
        val rise = 8.dp.roundToPx()
        var y = rise
        val tops = placed.chunked(2).map { (card, push) -> y.also { y += card.height - tail + push.height } }
        val last = placed.chunked(2).lastOrNull()
        layout(constraints.maxWidth, if (last == null) 0 else tops.last() + last[0].height) {
            placed.chunked(2).forEachIndexed { index, (card) -> card.place(0, tops[index].toFloat().roundToInt()) }
        }
    }
}

private val TAIL = 36.dp // the part of a card that the next one covers
