package dev.eknath.components

import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection

/**
 * An amount whose digits roll to their new value, up when they grow and down when they shrink. A long one is drawn smaller.
 * It reads left to right in every language, and its place still follows the layout.
 */
@Composable
public fun RollingNumber(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val calm = LocalCalm.current
    val pieces = rollingPieces(text)
    Box(modifier.shrinkToFit().clearAndSetSemantics { contentDescription = text }) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row {
                pieces.forEachIndexed { index, piece ->
                    // Counted from the right, so the last digits stay themselves when the number gets longer.
                    key(pieces.size - index) {
                        AnimatedContent(
                            piece, Modifier.clipToBounds(),
                            transitionSpec = {
                                if (calm) return@AnimatedContent EnterTransition.None togetherWith ExitTransition.None
                                val way = if (targetState > initialState) 1 else -1
                                (slideInVertically { it * way } + fadeIn()) togetherWith (slideOutVertically { -it * way } + fadeOut()) using SizeTransform(clip = false)
                            },
                        ) { BasicText(it, style = style) }
                    }
                }
            }
        }
    }
}

/**
 * What [RollingNumber] draws, left to right: one character each, but a sign written right to left, such as "د.إ", is one piece.
 * So its letters stay joined and in their own order, and it goes after the number, as in a line of text.
 */
private fun rollingPieces(text: String): List<String> {
    val from = text.indexOfFirst { it.isRightToLeftLetter() }
    if (from < 0) return text.map { it.toString() }
    val to = text.indexOfLast { it.isRightToLeftLetter() } + 1
    val before = text.take(from).map { it.toString() }
    val after = text.drop(to).map { it.toString() }
    val sign = text.substring(from, to)
    return if (text.drop(to).any { it.isDigit() }) before + after + sign else before + sign + after
}

/** Hebrew, Arabic and the scripts between them. Their digits are not letters. */
private fun Char.isRightToLeftLetter() = this in '\u0590'..'\u08FF' && isLetter()
