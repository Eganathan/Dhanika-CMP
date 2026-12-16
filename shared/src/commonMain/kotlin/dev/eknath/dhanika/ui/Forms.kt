package dev.eknath.dhanika.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.components.Sheet
import dev.eknath.dhanika.designsystem.FormField
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.state.compose.formField
import dev.eknath.state.FormSnapshot
import dev.eknath.state.FormState
import dev.eknath.state.Submit
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// How a form looks in Dhanika. What it does is in the state and state-compose modules.

/** A text field of a form: its value, its message and its place all come from the form. */
@Composable
fun <F : Enum<F>> TextOf(
    form: FormState<F, StringResource, *>, state: FormSnapshot<F, StringResource>, field: F, label: String,
    modifier: Modifier = Modifier, prefix: String? = null, keyboard: KeyboardOptions = KeyboardOptions.Default, longest: Int = 40,
) = FormField(
    label, state[field], messageOf(state, field), { form.change(field, it.take(longest)) }, { form.leave(field) },
    modifier.formField(form, field), prefix = prefix, keyboard = keyboard,
)

@Composable
fun <F : Enum<F>> messageOf(state: FormSnapshot<F, StringResource>, field: F): String? = state.shown(field)?.let { stringResource(it) }

/** A short form in a sheet. It closes once the save worked, and stays with everything typed when it didn't. Goes inside a SheetWhile or SheetFor. */
@Composable
fun <F : Enum<F>> FormSheet(
    title: String, form: FormState<F, StringResource, *>, onSave: () -> Unit, onClose: () -> Unit, fields: @Composable (FormSnapshot<F, StringResource>) -> Unit,
) {
    val state by form.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.submit) { if (state.submit == Submit.Done) onClose() }
    Sheet(onClose, actions = {
        PressButton(stringResource(Res.string.cancel), onClose, Modifier.weight(1f), look = PressLook.Soft)
        PressButton(stringResource(Res.string.save), onSave, Modifier.weight(1f), enabled = state.submit != Submit.Sending)
    }) {
        SheetTitle(title)
        SaveFailed(state.submit)
        fields(state)
    }
}

/** The Save button of a form with its own screen, with the reason above it when saving failed. */
@Composable
fun SaveButton(submit: Submit, onSave: () -> Unit) {
    SaveFailed(submit)
    PressButton(stringResource(Res.string.save), onSave, Modifier.fillMaxWidth().padding(vertical = Space.m), enabled = submit != Submit.Sending)
}

@Composable
fun SaveFailed(submit: Submit) {
    if (submit is Submit.Failed) Text(stringResource(Res.string.retry_later), Modifier.padding(top = Space.s), color = MaterialTheme.colorScheme.error)
}
