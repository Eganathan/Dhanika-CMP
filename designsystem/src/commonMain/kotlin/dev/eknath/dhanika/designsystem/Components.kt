package dev.eknath.dhanika.designsystem

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.drawscope.DrawScope
import dev.eknath.components.InkScene
import dev.eknath.components.Scene
import dev.eknath.components.InkField
import androidx.compose.runtime.CompositionLocalProvider
import dev.eknath.components.LocalKit
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import dev.eknath.components.growing
import dev.eknath.components.PressButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/** A quiet area that groups related things. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface) {
        val kit = LocalKit.current
        CompositionLocalProvider(LocalKit provides remember(kit) { kit.onSurface() }) {
            Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s), content = content)
        }
    }
}

/** A screen below this one, to go back to in one step. */
class Crumb(val name: String, val onClick: () -> Unit)

/** The way to this screen, drawn before its title where the window has room. [named] hears what the screen calls itself, for the screens above it. */
class Crumbs(val before: List<Crumb>, val named: (String) -> Unit)

val LocalCrumbs = compositionLocalOf<Crumbs?> { null }

/** The right half of a wide screen. What opens here is part of that screen, so it has no way of its own and doesn't name it. */
@Composable
fun RowScope.Beside(content: @Composable () -> Unit) = Box(Modifier.weight(1f).fillMaxHeight()) { CompositionLocalProvider(LocalCrumbs provides null, content) }

/** The top of a screen: an optional way back, the title, and actions. With [menu], its label for a screen reader and what it does, the title itself can be pressed. */
@Composable
fun ScreenTitle(
    text: String,
    modifier: Modifier = Modifier,
    back: Pair<ImageVector, String>? = null,
    onBack: () -> Unit = {},
    menu: Pair<String, () -> Unit>? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val crumbs = LocalCrumbs.current
    LaunchedEffect(text, crumbs?.named) { crumbs?.named?.invoke(text) }
    Row(modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) IconButton(onBack) { Icon(back.first, back.second) }
        Row(Modifier.weight(1f).padding(start = if (back != null) Space.xs else 0.dp), verticalAlignment = Alignment.CenterVertically) {
            if (LocalWindowWidth.current != WindowWidth.Compact) crumbs?.before?.forEach { crumb ->
                Text(
                    crumb.name, Modifier.highlightPast().clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = crumb.onClick).padding(horizontal = Space.s, vertical = Space.m).widthIn(max = 140.dp),
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Icon(AppIcons.Next, null, Modifier.padding(end = Space.xs), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                if (menu == null) Modifier else Modifier.highlightPast().clip(MaterialTheme.shapes.medium)
                    .clickable(onClickLabel = menu.first, role = Role.DropdownList, onClick = menu.second).heightIn(min = 48.dp).padding(horizontal = Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text, Modifier.weight(1f, fill = false).semantics { heading() }, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (menu != null) Icon(AppIcons.Down, null, Modifier.padding(start = Space.xs))
            }
        }
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
        trailing()
    }
}

@Composable
fun MoneyText(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.titleMedium, color: Color = Color.Unspecified) {
    Text(text, modifier, style = style.forMoney(), color = color, maxLines = 1, softWrap = false)
}

/** How much of a limit is used, with a [mark] such as how much of the month is over, named by [markLabel]. Turns to the error colour past the limit; the text beside it says so in words. */
@Composable
fun Meter(fraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, mark: Float? = null, markLabel: String = "") {
    val over = fraction > 1f
    val grown by growing(fraction.coerceIn(0f, 1f))
    val fill = if (over) MaterialTheme.colorScheme.error else color
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.background
    if (mark == null) return Bar(modifier) { used(grown, fill) }
    Column(modifier.fillMaxWidth().clearAndSetSemantics {}) {
        Bar(Modifier) {
            used(grown, fill)
            val x = size.width * if (layoutDirection == LayoutDirection.Rtl) 1 - mark else mark
            drawRect(paper, Offset(x - 3.dp.toPx(), 0f), Size(6.dp.toPx(), size.height))
            drawRect(ink, Offset(x - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
        }
        Text(markLabel, Modifier.padding(top = 2.dp).layout { measurable, constraints ->
            val label = measurable.measure(constraints.copy(minWidth = 0))
            layout(constraints.maxWidth, label.height) { label.placeRelative((constraints.maxWidth * mark - label.width / 2f).toInt().coerceIn(0, constraints.maxWidth - label.width), 0) }
        }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun DrawScope.used(part: Float, color: Color) {
    val length = size.width * part.coerceIn(0f, 1f)
    drawRoundRect(color, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - length else 0f, 0f), Size(length, size.height), CornerRadius(size.height / 2))
}

@Composable
private fun Bar(modifier: Modifier, draw: DrawScope.() -> Unit) =
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant).drawBehind(draw).clearAndSetSemantics {})

/**
 * For something that can be pressed: its highlight reaches past the column by [by] on both sides,
 * so the text inside still lines up with the headings.
 */
fun Modifier.highlightPast(by: Dp = Space.s): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = extra * 2))
    layout(placeable.width - extra * 2, placeable.height) { placeable.place(-extra, 0) }
}

/** One line of a list: a colour dot, or an [icon] on that colour, two lines of text and an amount. */
@Composable
fun ListRow(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    dot: Color? = null,
    icon: ImageVector? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier.highlightPast().fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (selected) Modifier.background(MaterialTheme.colorScheme.primaryContainer) else Modifier)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = if (subtitle.isNullOrEmpty()) 56.dp else 72.dp) // the Material heights for one and two lines
            .padding(horizontal = Space.s, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        if (dot != null && icon != null) IconDisc(icon, dot)
        else if (dot != null) Box(Modifier.size(12.dp).clip(CircleShape).background(dot))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing()
    }
}

/** Says that nothing is here, and what to do about it. */
@Composable
fun EmptyMessage(title: String, text: String, modifier: Modifier = Modifier, scene: Scene? = null, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().padding(vertical = Space.xxl, horizontal = Space.l),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        if (scene != null) InkScene(scene)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 360.dp))
        if (action != null) {
            Spacer(Modifier.height(Space.s))
            PressButton(action, onAction)
        }
    }
}

/** A text field that reports when the person leaves it, so errors don't appear while they are still typing. */
@Composable
fun FormField(
    label: String,
    value: String,
    message: String?,
    onChange: (String) -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
) {
    var hadFocus by remember { mutableStateOf(false) }
    InkField(
        label, value, onChange, modifier.onFocusChanged {
            if (it.isFocused) hadFocus = true else if (hadFocus) { hadFocus = false; onLeave() }
        },
        message, prefix, keyboard = keyboard,
    )
}

/** Centres a screen and keeps its lines readable on wide windows. */
@Composable
fun Page(modifier: Modifier = Modifier, maxWidth: Int = 720, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = maxWidth.dp).fillMaxSize().padding(horizontal = Space.l), content = content)
    }
}

/** One line of chips that scrolls sideways. It goes through the margins of a [Page], so a chip leaves at the edge of the screen and isn't cut off before it. */
@Composable
fun ChipRow(content: @Composable RowScope.() -> Unit) = Row(
    Modifier.layout { measurable, constraints ->
        val margin = Space.l.roundToPx()
        val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + 2 * margin))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-margin, 0) }
    }.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Space.l),
    horizontalArrangement = Arrangement.spacedBy(Space.s), content = content,
)
