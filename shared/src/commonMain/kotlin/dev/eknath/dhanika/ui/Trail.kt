package dev.eknath.dhanika.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import dev.eknath.dhanika.designsystem.Crumb
import dev.eknath.dhanika.designsystem.Crumbs
import dev.eknath.dhanika.designsystem.LocalCrumbs

private const val LONGEST = 3 // the nearest ones, so the title keeps its room

/** What is open below each screen, from the main place it started on. */
class Trail(private val nav: NavController, private val leaving: Leaving) {
    /** What each open screen calls itself, by the id of its back stack entry. */
    private val names = mutableStateMapOf<String, String>()

    /** The main place that [destination][NavController.getCurrentDestination] was opened from. */
    val place: NavBackStackEntry? get() = nav.currentBackStack.value.lastOrNull { it.destination.isPlace() }

    @Composable
    fun Around(entry: NavBackStackEntry, content: @Composable () -> Unit) {
        // Read once: what is below a screen stays the same, and a screen on its way out has left the stack already.
        val below = remember(entry.id) {
            val open = nav.currentBackStack.value.takeWhile { it.id != entry.id }
            if (entry.destination.isPlace()) emptyList() else open.drop(open.indexOfLast { it.destination.isPlace() }.coerceAtLeast(0)).filter { it.destination.route != null }
        }
        val named = remember(entry.id) { { name: String -> names[entry.id] = name } }
        val before = below.mapNotNull { screen -> names[screen.id]?.let { Crumb(it) { backTo(screen.id) } } }.takeLast(LONGEST)
        CompositionLocalProvider(LocalCrumbs provides Crumbs(before, named), content = content)
    }

    /** Closes what is above a screen. A form with changes asks first, and one further down is shown, not lost. */
    private fun backTo(screen: String) = leaving.leave {
        while (nav.currentBackStackEntry?.id != screen && nav.popBackStack()) {
            if (nav.currentBackStackEntry?.let { leaving.isChanged(it.id) } == true) break
        }
    }
}

val LocalTrail = staticCompositionLocalOf<Trail> { error("No trail outside MainScreen") }
