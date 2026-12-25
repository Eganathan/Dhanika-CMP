package dev.eknath.dhanika.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.components.AmountField
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.components.Sheet
import dev.eknath.components.SheetWhile
import dev.eknath.dhanika.designsystem.FormField
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.onLeave
import dev.eknath.dhanika.util.regionMarks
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

/**
 * An amount field of a form. It groups what is typed or pasted with the region's marks, and the form holds the plain number.
 * It is an amount of the chosen currency, unless [prefix], [decimals] and [lakhs] say otherwise. With [minus] it can go below zero.
 */
@Composable
fun <F : Enum<F>> AmountOf(
    form: FormState<F, StringResource, *>, state: FormSnapshot<F, StringResource>, field: F, label: String,
    prefix: String? = LocalCurrency.current.symbol, decimals: Int = LocalCurrency.current.decimals,
    lakhs: Boolean = LocalCurrency.current.indianGroups, minus: Boolean = false,
) = AmountField(
    label, state[field], { form.change(field, it) }, stringResource(Res.string.done),
    Modifier.formField(form, field).onLeave { form.leave(field) }, messageOf(state, field), prefix, regionMarks(), decimals, lakhs,
    stringResource(Res.string.below_zero).takeIf { minus },
)

@Composable
fun <F : Enum<F>> messageOf(state: FormSnapshot<F, StringResource>, field: F): String? = state.shown(field)?.let { stringResource(it) }

/**
 * A short form in a sheet. It closes once the save worked, and stays with everything typed when it didn't. Once something was
 * changed, a press outside, a drag, Back and Escape ask before they lose it; Cancel doesn't. Goes inside a SheetWhile or SheetFor.
 */
@Composable
fun <F : Enum<F>> FormSheet(
    title: String, form: FormState<F, StringResource, *>, onSave: () -> Unit, onClose: () -> Unit, fields: @Composable (FormSnapshot<F, StringResource>) -> Unit,
) {
    val state by form.state.collectAsStateWithLifecycle()
    var asks by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.submit) { if (state.submit == Submit.Done) onClose() }
    val open = LocalOpenForms.current
    DisposableEffect(open) {
        open.count++
        onDispose { open.count-- }
    }
    Sheet(
        onClose,
        actions = {
            PressButton(stringResource(Res.string.cancel), onClose, Modifier.weight(1f), look = PressLook.Soft)
            PressButton(stringResource(Res.string.save), onSave, Modifier.weight(1f), enabled = state.submit != Submit.Sending)
        },
        // Once saved there is nothing left to lose, though the sheet is still seen while it leaves.
        mayClose = { !form.state.value.let { it.changed && it.submit != Submit.Done }.also { asks = it } },
    ) {
        SheetTitle(title)
        SaveFailed(state.submit)
        fields(state)
    }
    SheetWhile(asks) {
        ConfirmDialog(
            stringResource(Res.string.discard), stringResource(Res.string.discard_text), stringResource(Res.string.leave), stringResource(Res.string.stay),
            onConfirm = { asks = false; onClose() }, onClose = { asks = false },
        )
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
