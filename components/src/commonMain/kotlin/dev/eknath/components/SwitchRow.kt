package dev.eknath.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp

/**
 * A setting that is on or off, with its words: one stop for a screen reader. On iPhone and iPad only the switch
 * is pressed, as in Settings there; elsewhere the whole row is.
 *
 *     SwitchRow("Reminders", on, { on = it }, note = "Every evening")
 */
@Composable
public fun SwitchRow(title: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, note: String? = null) {
    val kit = LocalKit.current
    val system = LocalNative.current
    val press = if (system == null) {
        Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange)
    } else {
        // The row speaks for the switch inside it.
        Modifier.clearAndSetSemantics {
            contentDescription = if (note == null) title else "$title, $note"
            role = Role.Switch
            toggleableState = ToggleableState(on)
            onClick { onChange(!on); true }
        }
    }
    Row(modifier.fillMaxWidth().then(press).heightIn(min = 48.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = kit.body.copy(color = kit.ink))
            if (note != null) BasicText(note, style = kit.note.copy(color = kit.quietInk))
        }
        if (system == null) InkSwitch(on) else system.Switch(on, onChange)
    }
}
