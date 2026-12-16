package dev.eknath.dhanika.designsystem

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import dev.eknath.components.growing
import dev.eknath.components.PressButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
        Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s), content = content)
    }
}

/** The top of a screen: an optional way back, the title, and actions. */
@Composable
fun ScreenTitle(
    text: String,
    modifier: Modifier = Modifier,
    back: Pair<ImageVector, String>? = null,
    onBack: () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) IconButton(onBack) { Icon(back.first, back.second) }
        Text(
            text,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = if (back != null) Space.xs else 0.dp).semantics { heading() },
        )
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

/** How much of a limit is used. Turns to the error colour past the limit; the text beside it says so in words. */
@Composable
fun Meter(fraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val over = fraction > 1f
    val grown by growing(fraction.coerceIn(0f, 1f))
    val fill = if (over) MaterialTheme.colorScheme.error else color
    Box(
        modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant).drawBehind {
            val length = size.width * grown.coerceIn(0f, 1f)
            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - length else 0f
            drawRoundRect(fill, Offset(left, 0f), Size(length, size.height), CornerRadius(size.height / 2))
        }.clearAndSetSemantics {},
    )
}

/**
 * For something that can be pressed: its highlight reaches past the column by [by] on both sides,
 * so the text inside still lines up with the headings.
 */
fun Modifier.highlightPast(by: Dp = Space.s): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = extra * 2))
    layout(placeable.width - extra * 2, placeable.height) { placeable.place(-extra, 0) }
}

/** One line of a list: a colour dot, two lines of text and an amount. */
@Composable
fun ListRow(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    dot: Color? = null,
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
        if (dot != null) Box(Modifier.size(12.dp).clip(CircleShape).background(dot))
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
fun EmptyMessage(title: String, text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().padding(vertical = Space.xxl, horizontal = Space.l),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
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
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    prefix: String? = null,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
) {
    var hadFocus by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        prefix = prefix?.let { { Text(it, style = textStyle) } },
        isError = message != null,
        supportingText = message?.let { { Text(it) } },
        textStyle = textStyle,
        singleLine = true,
        keyboardOptions = keyboard,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth().onFocusChanged {
            if (it.isFocused) hadFocus = true else if (hadFocus) { hadFocus = false; onLeave() }
        },
    )
}

/** A field filled by choosing, not typing. Pressing it anywhere opens the choice; the [icon] button is there for keyboards and screen readers. */
@Composable
fun PickField(label: String, value: String, message: String?, icon: ImageVector, iconLabel: String, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val presses = remember { MutableInteractionSource() }
    val open by rememberUpdatedState(onOpen)
    LaunchedEffect(presses) { presses.interactions.collect { if (it is PressInteraction.Release) open() } }
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        isError = message != null,
        supportingText = message?.let { { Text(it) } },
        trailingIcon = { IconButton(onOpen) { Icon(icon, iconLabel) } },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        interactionSource = presses,
        modifier = modifier.fillMaxWidth(),
    )
}

/** Centres a screen and keeps its lines readable on wide windows. */
@Composable
fun Page(modifier: Modifier = Modifier, maxWidth: Int = 720, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = maxWidth.dp).fillMaxSize().padding(horizontal = Space.l), content = content)
    }
}
