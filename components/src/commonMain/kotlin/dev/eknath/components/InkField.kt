package dev.eknath.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One line of typing. Its baseline fills with ink from where it is pressed, and the label makes room for the text.
 * A [message] says what is wrong. [trailing] is for a small button, such as one that clears the text.
 */
@Composable
public fun InkField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    prefix: String? = null,
    leading: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
) {
    val kit = LocalKit.current
    val presses = remember { MutableInteractionSource() }
    BasicTextField(
        value, onChange, modifier.fillMaxWidth().says(message), textStyle = kit.body.copy(color = kit.ink), keyboardOptions = keyboard,
        singleLine = true, interactionSource = presses, cursorBrush = SolidColor(kit.accent),
        decorationBox = { typed -> Written(label, value.isEmpty(), presses, message, prefix, leading, trailing, typed) },
    )
}

/** What is around the text of a field that is typed into: its label, line, [prefix] and message. */
@Composable
internal fun Written(
    label: String, empty: Boolean, presses: InteractionSource, message: String?, prefix: String?,
    leading: ImageVector?, trailing: (@Composable () -> Unit)?, typed: @Composable () -> Unit,
) {
    val kit = LocalKit.current
    val focused by presses.collectIsFocusedAsState()
    val up = focused || !empty
    Lines(label, up, focused, presses, message, leading, trailing) {
        Row {
            if (prefix != null && up) BasicText(prefix, style = kit.body.copy(color = kit.ink))
            Box(Modifier.weight(1f)) { typed() }
        }
    }
}

/** Looks like an [InkField], but is filled by choosing: pressing it does [onOpen]. A screen reader says [openLabel] for that. */
@Composable
public fun PickField(
    label: String, value: String, icon: ImageVector, openLabel: String, onOpen: () -> Unit,
    modifier: Modifier = Modifier, message: String? = null,
) {
    val kit = LocalKit.current
    val presses = remember { MutableInteractionSource() }
    val focused by presses.collectIsFocusedAsState()
    val pressed by presses.collectIsPressedAsState()
    Box(modifier.fillMaxWidth().says(message).clickable(presses, indication = null, onClickLabel = openLabel, role = Role.DropdownList, onClick = onOpen)) {
        Lines(label, value.isNotEmpty(), focused || pressed, presses, message, null, {
            Box(Modifier.size(48.dp), Alignment.Center) { Image(icon, null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(kit.quietInk)) }
        }) { BasicText(value, style = kit.body.copy(color = kit.ink), maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

internal fun Modifier.says(message: String?): Modifier = if (message == null) this else semantics { error(message) }

@Composable
private fun Lines(
    label: String, up: Boolean, active: Boolean, presses: InteractionSource, message: String?,
    leading: ImageVector?, trailing: (@Composable () -> Unit)?, content: @Composable () -> Unit,
) {
    val kit = LocalKit.current
    val press by presses.lastPress()
    val raised by animateFloatAsState(if (up) 1f else 0f, moving(Motion.slide()))
    val inked by animateFloatAsState(if (active) 1f else 0f, moving(Motion.ink()))
    val rest = if (message == null) kit.quietInk else kit.bad
    val ink = if (message == null) kit.accent else kit.bad
    val room = with(LocalDensity.current) { 20.sp.toDp() } // grows with the size of the text the person chose
    val start = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else 0f
    Column {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(kit.corner * 0.7f)).background(kit.surface).drawBehind {
                val line = 1.5.dp.toPx()
                drawRect(rest, Offset(0f, size.height - line), Size(size.width, line))
                if (inked > 0f) {
                    val from = press?.x ?: (size.width / 2)
                    val left = from * (1f - inked)
                    drawRect(ink, Offset(left, size.height - line * 2), Size(from + (size.width - from) * inked - left, line * 2))
                }
            }.heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) Image(leading, null, Modifier.padding(start = 16.dp).size(22.dp), colorFilter = ColorFilter.tint(kit.quietInk))
            Box(Modifier.weight(1f).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                // At rest the label is drawn larger than it was measured, so it is given that much less room: it must not run under [trailing].
                val fits = if (trailing == null) Modifier else Modifier.layout { label, space ->
                    val wide = (space.maxWidth / (1.1f - 0.2f * raised).coerceAtLeast(1f)).toInt()
                    val placed = label.measure(space.copy(minWidth = 0, maxWidth = wide))
                    layout(placed.width, placed.height) { placed.place(0, 0) }
                }
                Label(label, { if (message != null) kit.bad else if (active) kit.accent else kit.quietInk }, fits.graphicsLayer {
                    transformOrigin = TransformOrigin(start, 0.5f)
                    translationY = -13.sp.toPx() * raised
                    scaleX = 1.1f - 0.2f * raised
                    scaleY = scaleX
                })
                Box(Modifier.padding(top = room, bottom = 4.dp)) { content() }
            }
            trailing?.invoke()
        }
        AnimatedVisibility(message != null) {
            BasicText(message.orEmpty(), Modifier.padding(start = 16.dp, top = 4.dp), style = kit.label.copy(color = kit.bad))
        }
    }
}
