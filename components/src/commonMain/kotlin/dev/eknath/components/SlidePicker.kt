package dev.eknath.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Two to four choices in one track, with an icon above each name if there are any in [icons], in the colour from [tints] until it is chosen. The marker stretches towards the new one and pulls its tail in after it. */
@Composable
public fun <T> SlidePicker(options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier, icons: Map<T, ImageVector> = emptyMap(), tints: Map<T, Color> = emptyMap()) {
    val kit = LocalKit.current
    val touch = LocalHapticFeedback.current
    val index = options.indexOfFirst { it.first == chosen }.coerceAtLeast(0).toFloat()
    val head by animateFloatAsState(index, moving(Motion.slide()))
    val tail by animateFloatAsState(index, moving(Motion.follow()))
    Row(
        modifier.fillMaxWidth().background(kit.surface, RoundedCornerShape(kit.corner)).padding(4.dp).drawBehind {
            val part = size.width / options.size
            val start = minOf(head, tail) * part
            val width = (maxOf(head, tail) + 1) * part - start
            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - start - width else start
            drawRoundRect(kit.accent, Offset(left, 0f), Size(width, size.height), CornerRadius((kit.corner - 4.dp).toPx()))
        }.selectableGroup(),
    ) {
        options.forEach { (value, name) ->
            val presses = remember { MutableInteractionSource() }
            val focused by presses.collectIsFocusedAsState()
            val color by animateColorAsState(if (value == chosen) kit.onAccent else kit.quietInk, moving(Motion.ink()))
            Column(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .then(if (focused) Modifier.border(2.dp, kit.ink, RoundedCornerShape(kit.corner - 4.dp)) else Modifier)
                    .selectable(value == chosen, presses, indication = null, role = Role.RadioButton) {
                        if (value != chosen) touch.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onChoose(value)
                    }.padding(horizontal = 4.dp, vertical = if (icons.isEmpty()) 0.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                icons[value]?.let { Image(it, null, Modifier.size(22.dp), colorFilter = ColorFilter.tint(if (value == chosen) color else tints[value] ?: color)) }
                Label(name, { color })
            }
        }
    }
}
