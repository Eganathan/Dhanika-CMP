package dev.eknath.dhanika.ui

import androidx.navigation.NavDestination
import androidx.navigationevent.NavigationEvent
import androidx.compose.animation.core.LinearEasing
import dev.eknath.components.LocalCalm
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute

typealias ScreenChange = AnimatedContentTransitionScope<NavBackStackEntry>

private val places = listOf(HomeRoute::class, TransactionsRoute::class, BudgetRoute::class, AccountsRoute::class, SettingsRoute::class)

/** One of the main places in the menu, also Settings, which is only in a wide one. Not something opened on top of one. */
internal fun NavDestination.isPlace(): Boolean = places.any { hasRoute(it) }

/**
 * How screens follow each other, so that movement says where you are going:
 * main places move sideways in the order of the bar, details come in from the side, and a form spreads from where it was
 * pressed (InkReveal) while the page below steps back.
 */
class ScreenMotion(private val step: Int, private val forward: Int, private val calm: Boolean = false) {
    private fun NavBackStackEntry.place() = places.indexOfFirst { destination.hasRoute(it) }
    private fun NavBackStackEntry.isForm() = destination.hasRoute<EntryRoute>() || destination.hasRoute<AccountFormRoute>()

    /** 1 towards the next screen, -1 back. Between main places it follows the bar, also for Back. */
    private fun ScreenChange.way(back: Boolean): Int {
        val from = initialState.place()
        val to = targetState.place()
        val next = if (from >= 0 && to >= 0) to > from else !back
        return if (next) forward else -forward
    }

    fun enter(change: ScreenChange, back: Boolean): EnterTransition = with(change) {
        when {
            calm || targetState.isForm() -> EnterTransition.None // InkReveal draws the form
            initialState.isForm() -> scaleIn(tween(TIME, easing = FastOutSlowInEasing), 0.94f) + fadeIn(tween(TIME), 0.4f)
            else -> way(back).let { way -> slideInHorizontally(tween(TIME, easing = FastOutSlowInEasing)) { travel(it) * way } + fadeIn(tween(TIME)) }
        }
    }

    fun exit(change: ScreenChange, back: Boolean): ExitTransition = with(change) {
        when {
            calm -> ExitTransition.None
            initialState.isForm() -> fadeOut(tween(TIME), 0.99f) // stays while InkReveal draws it back
            targetState.isForm() -> scaleOut(tween(FORM_TIME, easing = FastOutSlowInEasing), 0.94f) + fadeOut(tween(FORM_TIME), 0.4f)
            else -> way(back).let { way -> slideOutHorizontally(tween(TIME, easing = FastOutSlowInEasing)) { -travel(it) * way } + fadeOut(tween(TIME / 2)) }
        }
    }

    // While a finger drags a screen away from the edge of the phone. Linear, so it stays under the finger. The page below gets its
    // colour back on the way instead of lying under a shade, because a shade would end at the status bar.
    fun enterUnderFinger(change: ScreenChange, edge: Int): EnterTransition =
        if (change.initialState.isForm()) enter(change, back = true)
        else slideInHorizontally(tween(TIME, easing = LinearEasing)) { -it / 4 * awayFrom(edge) } + fadeIn(tween(TIME, easing = LinearEasing), 0.3f)

    fun exitUnderFinger(change: ScreenChange, edge: Int): ExitTransition =
        if (change.initialState.isForm()) exit(change, back = true)
        else slideOutHorizontally(tween(TIME, easing = LinearEasing)) { it * awayFrom(edge) }

    private fun awayFrom(edge: Int) = if (edge == NavigationEvent.EDGE_LEFT) 1 else -1

    /** A part of a phone's width, but never a long way across a large window. */
    private fun travel(width: Int) = minOf(width / 3, step)

    private companion object {
        const val TIME = 340
        const val FORM_TIME = 600 // a little longer than the ink, which starts once the form is ready
    }
}

@Composable
fun rememberScreenMotion(): ScreenMotion {
    val step = with(LocalDensity.current) { 120.dp.roundToPx() }
    val forward = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val calm = LocalCalm.current
    return remember(step, forward, calm) { ScreenMotion(step, forward, calm) }
}
