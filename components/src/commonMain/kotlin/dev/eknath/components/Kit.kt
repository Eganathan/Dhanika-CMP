package dev.eknath.components

import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.TransformOrigin

/**
 * Everything an app decides about how the components look. They have no colours or fonts of their own.
 * [label] is the text style of buttons and chips, [body] of what people type. [edge] is how far a button stands above the page.
 */
@Immutable
public class KitStyle(
    public val page: Color,
    public val surface: Color,
    public val raised: Color,
    public val ink: Color,
    public val quietInk: Color,
    public val line: Color,
    public val accent: Color,
    public val onAccent: Color,
    public val soft: Color,
    public val onSoft: Color,
    public val bad: Color,
    public val label: TextStyle,
    public val body: TextStyle,
    public val corner: Dp = 18.dp,
    public val edge: Dp = 4.dp,
    /** The text of section titles, of second lines and of small captions. */
    public val title: TextStyle = label,
    public val note: TextStyle = body,
    public val caption: TextStyle = label,
    /** The text of what heads a question, above the page. */
    public val heading: TextStyle = title,
) {
    /** For parts that lie on something with the colour of [surface], such as chips on a panel. They would be invisible there. */
    public fun onSurface(): KitStyle = KitStyle(page, raised, raised, ink, quietInk, line, accent, onAccent, soft, onSoft, bad, label, body, corner, edge, title, note, caption, heading)
}

public val LocalKit: ProvidableCompositionLocal<KitStyle> = staticCompositionLocalOf { error("Wrap the app in KitTheme") }

@Composable
public fun KitTheme(style: KitStyle, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalKit provides style, LocalCalm provides asksForCalm(), content = content)
}

/** Black or white, whichever is easier to read on this colour. */
public fun Color.readable(): Color = if (luminance() > 0.179f) Color.Black else Color.White

@Composable
internal fun Label(text: String, color: ColorProducer, modifier: Modifier = Modifier) {
    BasicText(text, modifier, LocalKit.current.label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = color)
}

/** Draws something wide smaller, so that it fits. A long amount is never cut off. */
public fun Modifier.shrinkToFit(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val scale = if (constraints.hasBoundedWidth && placeable.width > constraints.maxWidth) constraints.maxWidth.toFloat() / placeable.width else 1f
    layout((placeable.width * scale).toInt(), (placeable.height * scale).toInt()) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}
