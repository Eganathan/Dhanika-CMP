package dev.eknath.dhanika.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.eknath.components.PickField
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.components.Sheet
import dev.eknath.components.SheetWhile
import dev.eknath.components.Wheel
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.util.timeNow
import dhanika.shared.generated.resources.*
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

/** A time of day, which can also be left out. */
@Composable
fun TimeField(title: String, time: LocalTime?, modifier: Modifier = Modifier, onOpen: () -> Unit = {}, onPick: (LocalTime?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickField(title, time?.let { timeName(it) }.orEmpty(), AppIcons.Clock, stringResource(Res.string.pick_time), { onOpen(); open = true }, modifier)
    SheetWhile(open) { TimeSheet(title, time ?: timeNow(), onPick = { open = false; onPick(it) }, onClose = { open = false }) }
}

@Composable
private fun TimeSheet(title: String, start: LocalTime, onPick: (LocalTime?) -> Unit, onClose: () -> Unit) {
    val hours24 = LocalHours24.current
    var hour by rememberSaveable { mutableIntStateOf(start.hour) }
    var minute by rememberSaveable { mutableIntStateOf(start.minute) }
    Sheet(onClose, actions = {
        PressButton(stringResource(Res.string.no_time), { onPick(null) }, Modifier.weight(1f), look = PressLook.Soft)
        PressButton(stringResource(Res.string.set_time), { onPick(LocalTime(hour, minute)) }, Modifier.weight(1f))
    }) {
        SheetTitle(title)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            val shown = if (hours24) (0..23).map { "$it".padStart(2, '0') } else listOf("12") + (1..11).map { "$it" }
            Wheel(shown, if (hours24) hour else hour % 12, { hour = if (hours24) it else hour / 12 * 12 + it }, stringResource(Res.string.hour), Modifier.weight(1f))
            Wheel((0..59).map { "$it".padStart(2, '0') }, minute, { minute = it }, stringResource(Res.string.minute), Modifier.weight(1f))
            if (!hours24) Wheel(listOf(stringResource(Res.string.am), stringResource(Res.string.pm)), hour / 12, { hour = hour % 12 + it * 12 }, stringResource(Res.string.time), Modifier.weight(1f))
        }
    }
}
