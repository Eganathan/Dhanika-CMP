package dev.eknath.state.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.state.Answer
import dev.eknath.state.FormState
import kotlinx.coroutines.launch

// What joins a FormState to Compose, the same way for every form and app.

/** Saves in the model's scope, so turning the phone or closing the form doesn't stop it. */
public fun <F : Enum<F>, T> ViewModel.submit(form: FormState<F, *, T>, save: suspend (T) -> Answer<*>) {
    viewModelScope.launch { form.submit(save) }
}

/** A form that lives as long as its sheet. What was typed survives turning the phone. A form with its own screen belongs in a ViewModel, see [keepIn]. */
@Composable
public fun <F : Enum<F>, S : FormState<F, *, *>> rememberForm(vararg key: Any?, make: () -> S): S = rememberSaveable(
    *key,
    saver = listSaver<S, String>(
        save = { form -> form.state.value.run { initial.keys.map { values.getValue(it) } } },
        restore = { typed -> make().also { form -> form.change(form.state.value.initial.keys.zip(typed).toMap()) } },
    ),
    init = make,
)

/** Keeps what is typed, so it survives the system closing the app. [restoreFrom] puts it back. */
public suspend fun <F : Enum<F>> FormState<F, *, *>.keepIn(saved: SavedStateHandle): Nothing =
    state.collect { form -> form.values.forEach { (field, value) -> saved[field.name] = value } }

public fun <F : Enum<F>> FormState<F, *, *>.restoreFrom(saved: SavedStateHandle): Unit =
    change(state.value.values.keys.mapNotNull { field -> saved.get<String>(field.name)?.let { field to it } }.toMap())

/** Marks where [field] is drawn, so the form can scroll to it and focus it when it has the first problem. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun <F : Enum<F>> Modifier.formField(form: FormState<F, *, *>, field: F): Modifier {
    val state by form.state.collectAsStateWithLifecycle()
    val place = remember { BringIntoViewRequester() }
    val focus = remember { FocusRequester() }
    val asked = state.focusOn == field
    LaunchedEffect(asked) {
        if (asked) {
            place.bringIntoView()
            focus.requestFocus()
            form.focusHandled()
        }
    }
    return bringIntoViewRequester(place).focusRequester(focus)
}
