package dev.eknath.dhanika.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Set when something outside the screens, such as the widget, asks for the "Add Expense" form. */
object AddExpenseRequest {
    private val state = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = state

    fun ask() { state.value = true }
    fun done() { state.value = false }
}
