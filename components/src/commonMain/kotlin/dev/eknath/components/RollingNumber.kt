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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle

/** An amount whose digits roll to their new value, up when they grow and down when they shrink. A long one is drawn smaller. */
@Composable
public fun RollingNumber(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val calm = LocalCalm.current
    Row(modifier.shrinkToFit().clearAndSetSemantics { contentDescription = text }) {
        text.forEachIndexed { index, char ->
            // Counted from the right, so the last digits stay themselves when the number gets longer.
            key(text.length - index) {
                AnimatedContent(
                    char, Modifier.clipToBounds(),
                    transitionSpec = {
                        if (calm) return@AnimatedContent EnterTransition.None togetherWith ExitTransition.None
                        val way = if (targetState > initialState) 1 else -1
                        (slideInVertically { it * way } + fadeIn()) togetherWith (slideOutVertically { -it * way } + fadeOut()) using SizeTransform(clip = false)
                    },
                ) { BasicText(it.toString(), style = style) }
            }
        }
    }
}
