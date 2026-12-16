package dev.eknath.components

import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * A choice that fills with ink from where it is pressed. With a [color], a dot or the [icon] shows it before that too.
 * For a chip that opens a menu, set [role] to [Role.DropdownList] and [trailing] to an arrow.
 */
@Composable
public fun InkChip(
    selected: Boolean,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color? = null,
    trailing: ImageVector? = null,
    role: Role = Role.RadioButton,
    icon: ImageVector? = null,
) {
    val kit = LocalKit.current
    val touch = LocalHapticFeedback.current
    val ink = color ?: kit.accent
    val presses = remember { MutableInteractionSource() }
    val pressed by presses.collectIsPressedAsState()
    val press by presses.lastPress()
    val hovered by presses.collectIsHoveredAsState()
    val focused by presses.collectIsFocusedAsState()
    val filled by animateFloatAsState(if (selected) 1f else 0f, moving(Motion.ink()))
    val scale by animateFloatAsState(if (pressed) 0.94f else if (hovered) 1.04f else 1f, moving(Motion.press()))
    val textColor by animateColorAsState(if (!selected) kit.ink else if (color == null) kit.onAccent else ink.readable(), moving(Motion.ink()))
    val shape = RoundedCornerShape(kit.corner)
    Row(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape).background(kit.surface)
            .drawBehind {
                val at = 20.dp.toPx()
                if (color != null && icon == null) drawCircle(ink, 5.dp.toPx(), Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - at else at, size.height / 2))
            }
            .ink(ink, { filled }, { press })
            .then(if (focused) Modifier.border(2.dp, kit.ink, shape) else Modifier)
            .selectable(selected, presses, indication = null, role = role) {
                touch.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .heightIn(min = 48.dp).widthIn(min = 48.dp).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Image(icon, null, Modifier.padding(end = 8.dp).size(20.dp), colorFilter = ColorFilter.tint(if (selected || color == null) textColor else ink))
        else if (color != null) Spacer(Modifier.width(18.dp))
        Label(text, { textColor }, Modifier.widthIn(max = 220.dp)) // no weight: in a row that scrolls there is no width to share
        if (trailing != null) Image(trailing, null, Modifier.padding(start = 6.dp).size(18.dp), colorFilter = ColorFilter.tint(textColor))
    }
}
