package dev.eknath.dhanika.state

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface Submit {
    data object Idle : Submit
    data object Sending : Submit
    data object Done : Submit

    /** Not about one field: shown for the whole form. */
    data class Failed(val cause: Cause) : Submit
}

/** Everything a form knows. [M] is the app's type for a message, so no text lives here. */
data class FormState<F : Enum<F>, M>(
    val initial: Map<F, String>,
    val values: Map<F, String> = initial,
    val errors: Map<F, M> = emptyMap(),
    val touched: Set<F> = emptySet(),
    val attempted: Boolean = false,
    val submit: Submit = Submit.Idle,
) {
    val changed: Boolean get() = values != initial

    operator fun get(field: F): String = values.getValue(field)

    /** The message to show under a field: only after the person left it, or tried to save. */
    fun shown(field: F): M? = errors[field]?.takeIf { attempted || field in touched }
}

class FormHandler<F : Enum<F>, M>(
    initial: Map<F, String>,
    private val check: (Map<F, String>) -> Map<F, M>,
) {
    private val _state = MutableStateFlow(FormState(initial, errors = check(initial)))
    val state: StateFlow<FormState<F, M>> = _state.asStateFlow()

    fun change(field: F, value: String) = change(mapOf(field to value))

    fun change(changes: Map<F, String>) = _state.update { s ->
        val values = s.values + changes
        s.copy(values = values, errors = check(values), submit = if (s.submit is Submit.Failed) Submit.Idle else s.submit)
    }

    fun leave(field: F) = _state.update { it.copy(touched = it.touched + field) }

    /** Call from the main thread. Does nothing while a save is running, and shows every error if the form isn't ready. */
    suspend fun submit(send: suspend (Map<F, String>) -> Answer<*>) {
        val before = _state.value
        if (before.submit == Submit.Sending || before.submit == Submit.Done) return
        _state.update { it.copy(attempted = true, submit = if (before.errors.isEmpty()) Submit.Sending else Submit.Idle) }
        if (before.errors.isNotEmpty()) return
        val answer = try {
            send(before.values)
        } catch (e: CancellationException) {
            _state.update { it.copy(submit = Submit.Idle) }
            throw e
        }
        _state.update { it.copy(submit = if (answer is Answer.Failure) Submit.Failed(answer.cause) else Submit.Done) }
    }
}
