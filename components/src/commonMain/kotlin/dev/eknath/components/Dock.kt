package dev.eknath.components

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

public class DockItem(public val label: String, public val icon: ImageVector, public val selected: Boolean, public val onClick: () -> Unit)

/** The main places of an app, on a bar that floats above the page. The current one hops up onto its own colour. For narrow windows. */
@Composable
public fun Dock(items: List<DockItem>, modifier: Modifier = Modifier) {
    val kit = LocalKit.current
    val shape = RoundedCornerShape(kit.corner + 8.dp)
    Row(modifier.fillMaxWidth().background(kit.raised, shape).border(1.dp, kit.line, shape).padding(6.dp).selectableGroup()) {
        items.forEach { item -> Cell(item, Modifier.weight(1f)) { color, hop -> Stacked(item, color, hop) } }
    }
}

/** The same places down the side of a wider window, where the pointer is. With [beside], words stand next to the icons. */
@Composable
public fun SideDock(items: List<DockItem>, modifier: Modifier = Modifier, beside: Boolean = false) {
    Column(modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { item ->
            Cell(item, Modifier.fillMaxWidth()) { color, hop ->
                if (!beside) Stacked(item, color, hop)
                else Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Image(item.icon, null, hop, colorFilter = ColorFilter.tint(color))
                    Label(item.label, { color })
                }
            }
        }
    }
}

@Composable
private fun Stacked(item: DockItem, color: Color, hop: Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Image(item.icon, null, hop, colorFilter = ColorFilter.tint(color))
        BasicText(item.label, style = LocalKit.current.label, color = { color }, maxLines = 1, autoSize = TextAutoSize.StepBased(6.sp, 12.sp))
    }
}

@Composable
private fun Cell(item: DockItem, modifier: Modifier, content: @Composable (color: Color, hop: Modifier) -> Unit) {
    val kit = LocalKit.current
    val touch = LocalHapticFeedback.current
    val presses = remember { MutableInteractionSource() }
    val focused by presses.collectIsFocusedAsState()
    val hovered by presses.collectIsHoveredAsState()
    val up by animateFloatAsState(if (item.selected) 1f else if (hovered) 0.5f else 0f, spring(dampingRatio = 0.45f, stiffness = 500f))
    val back by animateColorAsState(if (item.selected) kit.soft else kit.soft.copy(alpha = 0f))
    val color by animateColorAsState(if (item.selected) kit.onSoft else kit.quietInk)
    val inner = RoundedCornerShape(kit.corner + 2.dp)
    Box(
        modifier.clip(inner).drawBehind { drawRect(back) }.then(if (focused) Modifier.border(2.dp, kit.ink, inner) else Modifier)
            .selectable(item.selected, presses, indication = null, role = Role.Tab) {
                if (!item.selected) touch.performHapticFeedback(HapticFeedbackType.SegmentTick)
                item.onClick()
            }.heightIn(min = 56.dp).padding(horizontal = 2.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        content(color, Modifier.size(24.dp).graphicsLayer { scaleX = 1f + 0.12f * up; scaleY = scaleX; translationY = -2.dp.toPx() * up })
    }
}
