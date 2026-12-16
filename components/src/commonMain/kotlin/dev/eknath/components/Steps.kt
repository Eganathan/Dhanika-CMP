package dev.eknath.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A few pages in a fixed order, such as the first steps in an app. Going on slides one way, going back the other, and dots below say how far it is.
 * The caller holds the [step], counted from 0, and decides what moves it. [spoken] is the dots in words, like "Step 1 of 3".
 */
@Composable
public fun Steps(step: Int, count: Int, spoken: String, modifier: Modifier = Modifier, maxWidth: Dp = 520.dp, page: @Composable ColumnScope.(Int) -> Unit) {
    val kit = LocalKit.current
    val calm = LocalCalm.current
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(step, Modifier.weight(1f), transitionSpec = {
            if (calm) return@AnimatedContent EnterTransition.None togetherWith ExitTransition.None
            val way = if (targetState > initialState) 1 else -1
            (slideInHorizontally(Motion.arrive()) { it / 3 * way } + fadeIn()) togetherWith (slideOutHorizontally(Motion.arrive()) { -it / 3 * way } + fadeOut())
        }) { shown ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(Modifier.widthIn(max = maxWidth).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { page(shown) }
            }
        }
        Row(Modifier.padding(bottom = 16.dp).clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(8.dp)) {
            repeat(count) {
                val width by animateDpAsState(if (it == step) 24.dp else 8.dp, moving(Motion.ink()))
                Box(Modifier.size(width, 8.dp).background(if (it == step) kit.accent else kit.line, CircleShape))
            }
        }
    }
}
