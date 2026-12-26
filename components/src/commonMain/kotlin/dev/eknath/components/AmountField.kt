package dev.eknath.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * A field for one amount. It shows the number grouped with [marks], in lakhs with [lakhs], while [value] and what [onChange] gets
 * are always the plain form, as in [AmountPad]: "-1250.50". Typed and pasted text is cleaned by [editNumber].
 *
 * With a [minusLabel] the number can go below zero: a "±" switch with that name does it, and so does a typed "-".
 * Where the keyboard has no way to close it, a button with [doneLabel] is there while it is open.
 */
@Composable
public fun AmountField(
    label: String, value: String, onChange: (String) -> Unit, doneLabel: String,
    modifier: Modifier = Modifier, message: String? = null, prefix: String? = null,
    marks: NumberMarks = NumberMarks(), decimals: Int = 2, lakhs: Boolean = false,
    minusLabel: String? = null,
) {
    val kit = LocalKit.current
    val presses = remember { MutableInteractionSource() }
    val focused by presses.collectIsFocusedAsState()
    var held by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    var given by remember { mutableStateOf(value) }
    if (given != value) { // changed from outside, or an edit coming back
        given = value
        if (held.text != value) held = TextFieldValue(value, TextRange(value.length))
    }
    fun take(next: TextFieldValue) {
        val changed = next.text != held.text
        held = next
        if (changed) onChange(next.text)
    }
    val grouped = remember(marks, lakhs) { groupedBy(marks, lakhs) }
    val below = held.text.startsWith('-')
    val minus = minusLabel != null
    // A number reads left to right in every language, or its "-" would move behind it. It still stays on the side the layout starts.
    val side = if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left
    BasicTextField(
        held, { take(editAmount(held, it, marks, decimals, minus)) },
        modifier.fillMaxWidth().says(message).semantics { if (below && minusLabel != null) stateDescription = minusLabel },
        textStyle = kit.body.copy(color = kit.ink, textDirection = TextDirection.Ltr, textAlign = side),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimals == 0) KeyboardType.Number else KeyboardType.Decimal),
        singleLine = true, visualTransformation = grouped, interactionSource = presses, cursorBrush = SolidColor(kit.accent),
        decorationBox = { typed ->
            // The iPhone's number keys have no key that closes them.
            val done = focused && shellPlatform == ShellPlatform.Apple && WindowInsets.ime.getBottom(LocalDensity.current) > 0
            val focus = LocalFocusManager.current
            val buttons: (@Composable () -> Unit)? = if (!minus && !done) null else {
                {
                    Row(Modifier.padding(end = 6.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                        // Neither takes the focus, so the keyboard stays open for "±" and the field isn't left.
                        val stays = Modifier.focusProperties { canFocus = false }
                        if (minusLabel != null) PressButton(
                            { take(pressMinus(held, marks, decimals, minus = true)) },
                            stays.semantics { contentDescription = minusLabel; role = Role.Switch; toggleableState = ToggleableState(below) },
                            look = if (below) PressLook.Solid else PressLook.Soft, padding = PaddingValues(4.dp),
                        ) { color -> Label("±", { color }) }
                        if (done) PressButton(doneLabel, { focus.clearFocus() }, stays, look = PressLook.Soft)
                    }
                }
            }
            Written(label, held.text.isEmpty(), presses, message, prefix, null, buttons, typed)
        },
    )
}

/** What the field holds after it went from [held] to [now]: an edit is cleaned, and moving only the cursor or the selection is kept. */
internal fun editAmount(held: TextFieldValue, now: TextFieldValue, marks: NumberMarks, decimals: Int, minus: Boolean): TextFieldValue {
    if (now.text == held.text) return now
    val edit = editNumber(held.text, now.text, now.selection.end, marks, held.selection.min, decimals, minus = minus)
    return if (edit.text == now.text && edit.cursor == now.selection.end) now else TextFieldValue(edit.text, TextRange(edit.cursor))
}

/** The "±" switch is a "-" typed at the cursor, or after the selection, so there is one rule for the sign. */
internal fun pressMinus(held: TextFieldValue, marks: NumberMarks, decimals: Int, minus: Boolean): TextFieldValue {
    val at = held.selection.max
    val typed = TextFieldValue(held.text.substring(0, at) + "-" + held.text.substring(at), TextRange(at + 1))
    return editAmount(held.copy(selection = TextRange(at)), typed, marks, decimals, minus)
}

/** Shows the plain number grouped, and keeps the cursor by the same digit. */
private fun groupedBy(marks: NumberMarks, lakhs: Boolean) = VisualTransformation { plain ->
    val number = groupNumber(plain.text, marks, lakhs)
    TransformedText(AnnotatedString(number.text), object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int = number.toGrouped(offset)
        override fun transformedToOriginal(offset: Int): Int = number.toPlain(offset)
    })
}
