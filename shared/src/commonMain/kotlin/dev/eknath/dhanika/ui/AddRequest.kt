package dev.eknath.dhanika.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Set when something outside the screens asks for the add form: the widget, or a keyboard shortcut. */
object AddRequest {
    private val state = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = state

    fun ask() { state.value = true }
    fun done() { state.value = false }
}
