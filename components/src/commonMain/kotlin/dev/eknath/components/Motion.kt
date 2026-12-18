package dev.eknath.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/** How things move, by what they do. One character for all: quick to answer a finger, then a little give. */
public object Motion {
    /** Under the finger: a button sinks, a key answers. */
    public fun <T> press(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.4f, stiffness = 900f)

    /** Something becomes the current one and hops a little. */
    public fun <T> hop(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.45f, stiffness = 500f)

    /** Ink spreads or a colour changes. No bounce, because ink doesn't. */
    public fun <T> ink(): FiniteAnimationSpec<T> = spring(stiffness = 260f)

    /** A marker goes to a new place, and its tail follows. */
    public fun <T> slide(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = 700f)
    public fun <T> follow(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.9f, stiffness = 220f)

    /** Something new arrives above the page. */
    public fun <T> arrive(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.72f, stiffness = 380f)

    /** A bar or ring grows to its amount. Slow enough to read. */
    public fun <T> grow(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = 120f)
}

/** True when the person asked for less movement, and Compose doesn't act on it by itself. [KitTheme] sets it. */
public val LocalCalm: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** [spec], or no movement at all for someone who asked for less. */
@Composable
public fun <T> moving(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> = if (LocalCalm.current) snap() else spec

@Composable
internal expect fun asksForCalm(): Boolean

/** True where cutting a whole screen to a shape on every frame is slow: in a browser, Compose draws everything on one canvas. */
internal expect val clipsSlowly: Boolean
