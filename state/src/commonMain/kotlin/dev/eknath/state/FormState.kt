package dev.eknath.state

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * What every form can do. A screen only draws [state] and calls these; the rules live in the form.
 *
 * [F] names the fields, [M] is the app's type for a message, so no text lives here, and [T] is what the form makes when it is saved.
 * A form is a small class that gives its fields, its check and its result, and leaves the rest to a [FormHandler]:
 *
 * ```
 * class CategoryForm(before: Category?) : FormState<CategoryField, StringResource, Category>
 *     by FormHandler(valuesOf(before), ::checkCategory, { it.toCategory(before) })
 * ```
 */
public interface FormState<F : Enum<F>, M, T> {
    public val state: StateFlow<FormSnapshot<F, M>>

    /** Changes several fields at once, when one answer decides another. */
    public fun change(changes: Map<F, String>)
    public fun change(field: F, value: String): Unit = change(mapOf(field to value))

    /** The person was in this field and left it, so its problem may be shown. */
    public fun leave(field: F)

    /** The screen calls this once it has shown the field in [FormSnapshot.focusOn]. */
    public fun focusHandled()

    /**
     * Gives the result to [save] when every field is right. If not, shows every problem and asks for the first one.
     * Call from the main thread. Does nothing while a save is running or after one that worked.
     */
    public suspend fun submit(save: suspend (T) -> Answer<*>)
}

/** Everything a form knows at one moment. */
public data class FormSnapshot<F : Enum<F>, M>(
    public val initial: Map<F, String>,
    public val values: Map<F, String> = initial,
    public val errors: Map<F, M> = emptyMap(),
    public val touched: Set<F> = emptySet(),
    public val attempted: Boolean = false,
    public val submit: Submit = Submit.Idle,
    public val focusOn: F? = null,
) {
    public val changed: Boolean get() = values != initial

    public operator fun get(field: F): String = values.getValue(field)

    /** The message to show under a field: only after the person left it, or tried to save. */
    public fun shown(field: F): M? = errors[field]?.takeIf { attempted || field in touched }
}

public sealed interface Submit {
    public data object Idle : Submit
    public data object Sending : Submit
    public data object Done : Submit

    /** Not about one field: shown for the whole form. */
    public data class Failed(val cause: Cause) : Submit
}

/** The one implementation. [check] and [make] are plain functions, so a form's rules can be tested without a screen. [make] only gets values that passed. */
public class FormHandler<F : Enum<F>, M, T>(
    initial: Map<F, String>,
    private val check: (Map<F, String>) -> Map<F, M>,
    private val make: (Map<F, String>) -> T,
) : FormState<F, M, T> {
    private val _state = MutableStateFlow(FormSnapshot(initial, errors = check(initial)))
    override val state: StateFlow<FormSnapshot<F, M>> = _state.asStateFlow()

    override fun change(changes: Map<F, String>): Unit = _state.update { s ->
        val values = s.values + changes
        s.copy(values = values, errors = check(values), submit = if (s.submit is Submit.Failed) Submit.Idle else s.submit)
    }

    override fun leave(field: F): Unit = _state.update { it.copy(touched = it.touched + field) }

    override fun focusHandled(): Unit = _state.update { it.copy(focusOn = null) }

    override suspend fun submit(save: suspend (T) -> Answer<*>) {
        val before = _state.value
        if (before.submit == Submit.Sending || before.submit == Submit.Done) return
        if (before.errors.isNotEmpty()) {
            _state.update { it.copy(attempted = true, focusOn = before.errors.keys.minBy { field -> field.ordinal }) } // fields are named in the order shown
            return
        }
        _state.update { it.copy(attempted = true, submit = Submit.Sending) }
        val answer = try {
            save(make(before.values))
        } catch (e: CancellationException) {
            _state.update { it.copy(submit = Submit.Idle) }
            throw e
        }
        _state.update { it.copy(submit = if (answer is Answer.Failure) Submit.Failed(answer.cause) else Submit.Done) }
    }
}
