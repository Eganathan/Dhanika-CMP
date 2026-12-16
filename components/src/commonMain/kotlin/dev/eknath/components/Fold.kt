package dev.eknath.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A line that opens to show [content] below it, such as a question and its answer. It stays open when the screen is turned. */
@Composable
public fun Fold(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val kit = LocalKit.current
    var open by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 1f else 0f, moving(Motion.ink()))
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(kit.corner)).clickable(role = Role.Button) { open = !open }
            .semantics { if (open) collapse { open = false; true } else expand { open = true; true } }.padding(horizontal = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            BasicText(title, Modifier.weight(1f), kit.body, color = { kit.ink })
            Canvas(Modifier.size(12.dp, 7.dp)) { // points down, and up when it is open
                val line = 2.dp.toPx()
                val side = size.height * turn
                val middle = Offset(size.width / 2, size.height - side)
                drawLine(kit.quietInk, Offset(0f, side), middle, line, StrokeCap.Round)
                drawLine(kit.quietInk, middle, Offset(size.width, side), line, StrokeCap.Round)
            }
        }
        val calm = LocalCalm.current
        if (calm) { if (open) content() }
        else AnimatedVisibility(open, enter = expandVertically(Motion.arrive()) + fadeIn(), exit = shrinkVertically(Motion.arrive()) + fadeOut()) { content() }
    }
}
