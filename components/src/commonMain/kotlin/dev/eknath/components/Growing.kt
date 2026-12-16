package dev.eknath.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember

/** For bars and rings: starts at nothing, grows to [target], and moves there again each time it changes. */
@Composable
public fun growing(target: Float): State<Float> {
    val value = remember { Animatable(0f) }
    LaunchedEffect(target) { value.animateTo(target, spring(dampingRatio = 0.8f, stiffness = 120f)) }
    return value.asState()
}
