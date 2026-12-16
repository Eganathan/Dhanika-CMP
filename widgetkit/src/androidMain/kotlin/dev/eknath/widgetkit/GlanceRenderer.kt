package dev.eknath.widgetkit

import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle as GlanceTextStyle

/**
 * Draws [content] as a whole Glance widget.
 *
 * @param onAction the Glance action for a button's action name.
 * @param onClick the action for a tap anywhere else on the widget.
 * @param image the drawable for an image name, or null to leave the image out.
 */
@Composable
public fun GlanceWidget(
    content: Node.Column,
    tokens: WidgetTokens,
    onAction: (name: String) -> Action,
    onClick: Action,
    image: (asset: String) -> Int? = { null },
) {
    val drawing = Drawing(tokens, onAction, image)
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(tokens.background.provider())
            .cornerRadius(tokens.cornerRadius.dp)
            .clickable(onClick)
            .padding(tokens.padding.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        drawing.Column(content.children, GlanceModifier.fillMaxSize())
    }
}

private class Drawing(
    private val tokens: WidgetTokens,
    private val onAction: (String) -> Action,
    private val image: (String) -> Int?,
) {
    @Composable
    fun Column(children: List<Node>, modifier: GlanceModifier) {
        Column(modifier) {
            children.withGroups().forEachIndexed { index, node ->
                val space = if (index == 0) GlanceModifier else GlanceModifier.padding(top = tokens.spacing.dp)
                if (node is Node.Spacer) Spacer(GlanceModifier.defaultWeight())
                else Box(space.fillMaxWidth()) { Draw(node) }
            }
        }
    }

    @Composable
    private fun Row(children: List<Node>) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            children.take(MAX_CHILDREN).forEachIndexed { index, node ->
                val space = if (index == 0) GlanceModifier else GlanceModifier.padding(start = tokens.spacing.dp)
                if (node is Node.Spacer) Spacer(GlanceModifier.defaultWeight())
                else Box(space) { Draw(node) }
            }
        }
    }

    @Composable
    private fun Draw(node: Node) {
        when (node) {
            is Node.Column -> Column(node.children, GlanceModifier)
            is Node.Row -> Row(node.children)
            is Node.Text -> Text(node.text, style = style(node.style), maxLines = 1)
            is Node.Image -> image(node.asset)?.let {
                Image(ImageProvider(it), node.description, GlanceModifier.size(tokens.imageSize.dp))
            }
            is Node.Button -> Box(
                GlanceModifier
                    .height(MIN_TOUCH.dp)
                    .background(tokens.accent.provider())
                    .cornerRadius((MIN_TOUCH / 2).dp)
                    .clickable(onAction(node.action))
                    .padding(horizontal = tokens.padding.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    node.text,
                    style = GlanceTextStyle(tokens.onAccent.provider(), tokens.bodySize.sp, FontWeight.Medium),
                    maxLines = 1,
                )
            }
            is Node.Bar -> LinearProgressIndicator(
                node.fraction, GlanceModifier.fillMaxWidth().height(BAR.dp).semantics { contentDescription = node.description },
                color = tokens.accent.provider(), backgroundColor = tokens.mutedText.provider(alpha = 0.3f),
            )
            Node.Spacer -> Unit // needs the weight of its row or column, so it is drawn there
        }
    }

    private fun style(style: TextStyle) = when (style) {
        TextStyle.Title -> GlanceTextStyle(tokens.text.provider(), tokens.titleSize.sp, FontWeight.Bold)
        TextStyle.Body -> GlanceTextStyle(tokens.text.provider(), tokens.bodySize.sp)
        TextStyle.Label -> GlanceTextStyle(tokens.mutedText.provider(), tokens.labelSize.sp)
    }
}

/** Glance drops everything after the tenth child, so longer lists go into nested columns. */
private fun List<Node>.withGroups(): List<Node> =
    if (size <= MAX_CHILDREN) this else chunked(MAX_CHILDREN) { Node.Column(it.toList()) }.withGroups()

private fun TokenColor.provider(alpha: Float = 1f) = ColorProvider(day = Color(light).copy(alpha = alpha), night = Color(dark).copy(alpha = alpha))

private const val MAX_CHILDREN = 10
private const val MIN_TOUCH = 48
private const val BAR = 8
