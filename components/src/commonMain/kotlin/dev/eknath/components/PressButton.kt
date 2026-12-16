package dev.eknath.components

import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** [Solid] for the one main action of a screen, [Soft] for the others, [Plain] for keys. */
public enum class PressLook { Solid, Soft, Plain }

/** A button that stands on an edge and sinks into it under the finger, then springs back. */
@Composable
public fun PressButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    look: PressLook = PressLook.Solid,
    haptic: HapticFeedbackType = HapticFeedbackType.ContextClick,
    padding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.(color: Color) -> Unit,
) {
    val kit = LocalKit.current
    val touch = LocalHapticFeedback.current
    val presses = remember { MutableInteractionSource() }
    val pressed by presses.collectIsPressedAsState()
    val hovered by presses.collectIsHoveredAsState() // a mouse lifts it a little
    val focused by presses.collectIsFocusedAsState()
    val sunk by animateFloatAsState(if (pressed) 1f else if (hovered) -0.5f else 0f, spring(dampingRatio = 0.4f, stiffness = 900f))
    val face = when (look) { PressLook.Solid -> kit.accent; PressLook.Soft -> kit.soft; PressLook.Plain -> kit.raised }
    val text = when (look) { PressLook.Solid -> kit.onAccent; PressLook.Soft -> kit.onSoft; PressLook.Plain -> kit.ink }
    val side = if (look == PressLook.Plain) kit.line else lerp(face, Color.Black, 0.3f)
    val shape = RoundedCornerShape(kit.corner)
    Box(
        modifier.alpha(if (enabled) 1f else 0.5f).clickable(presses, indication = null, enabled = enabled, role = Role.Button) {
            touch.performHapticFeedback(haptic)
            onClick()
        },
        propagateMinConstraints = true,
    ) {
        Box(Modifier.matchParentSize().padding(top = kit.edge).background(side, shape))
        Row(
            Modifier.padding(bottom = kit.edge).graphicsLayer { translationY = sunk * kit.edge.toPx() }
                .background(face, shape)
                .then(if (focused) Modifier.border(2.dp, kit.ink, shape) else Modifier)
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).padding(padding),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) { content(text) }
    }
}

/** The usual button: a word, with an icon if it helps. */
@Composable
public fun PressButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, look: PressLook = PressLook.Solid, icon: ImageVector? = null) {
    PressButton(onClick, modifier, enabled, look) { color ->
        if (icon != null) Image(icon, null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(color))
        Label(text, { color })
    }
}
