package dev.eknath.dhanika.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** Knows which forms have changes that aren't saved, so that the menu can't throw them away without asking. */
class Leaving {
    private val changed = mutableSetOf<String>()
    private var ask: ((then: () -> Unit) -> Unit)? = null

    /** [screen] is the id of its back stack entry. */
    fun isChanged(screen: String): Boolean = screen in changed

    /** Does [then], or lets the form in front ask first. */
    fun leave(then: () -> Unit) = ask?.invoke(then) ?: then()

    /** The form in front says whether it has changes, and how it asks. Gives what to do when it isn't in front any more. */
    fun inFront(screen: String?, isChanged: Boolean, asks: (then: () -> Unit) -> Unit): () -> Unit {
        if (screen != null) { if (isChanged) changed += screen else changed -= screen }
        if (!isChanged) return {}
        ask = asks
        return { if (ask === asks) ask = null }
    }
}

val LocalLeaving = staticCompositionLocalOf { Leaving() }
