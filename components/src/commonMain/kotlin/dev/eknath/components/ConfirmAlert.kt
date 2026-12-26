package dev.eknath.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private class Words(val title: String, val text: String, val confirm: String, val dismiss: String)

/**
 * Asks before something that cannot be undone, so [confirm] is red. The system's alert on iPhone and iPad, a [Sheet]
 * elsewhere. Set [open] to false in both callbacks. Don't put it inside [SheetWhile].
 *
 *     ConfirmAlert(asks, "Delete it?", "It cannot be brought back.", "Delete", "Keep", onConfirm = { asks = false; delete() }, onClose = { asks = false })
 */
@Composable
public fun ConfirmAlert(open: Boolean, title: String, text: String, confirm: String, dismiss: String, onConfirm: () -> Unit, onClose: () -> Unit) {
    val system = LocalNative.current
    if (system != null) {
        if (open) system.Alert(title, text, confirm, dismiss, onConfirm, onClose)
        return
    }
    SheetFor(if (open) Words(title, text, confirm, dismiss) else null) { words ->
        val kit = LocalKit.current
        // Nothing more is heard while the sheet leaves.
        val close = { if (open) onClose() }
        Sheet(close, actions = {
            BasicText(
                words.confirm,
                Modifier.weight(1f).clip(RoundedCornerShape(kit.corner)).clickable(role = Role.Button) { if (open) onConfirm() }
                    .heightIn(min = 48.dp).wrapContentHeight().padding(horizontal = 12.dp),
                style = kit.label.copy(color = kit.bad, textAlign = TextAlign.Center),
            )
            // Not the button's usual one line: at large text the whole word must still be there.
            PressButton(close, Modifier.weight(1f)) { color -> BasicText(words.dismiss, style = kit.label.copy(color = color, textAlign = TextAlign.Center)) }
        }) {
            BasicText(words.title, Modifier.semantics { heading() }, kit.heading.copy(color = kit.ink))
            BasicText(words.text, style = kit.body.copy(color = kit.ink))
        }
    }
}
