package dev.eknath.widgetkit.editor

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.eknath.widgetkit.Node
import dev.eknath.widgetkit.TextStyle
import dev.eknath.widgetkit.TokenColor
import dev.eknath.widgetkit.WidgetKit
import dev.eknath.widgetkit.WidgetLayout
import dev.eknath.widgetkit.WidgetTokens

/** A widget as it looks on the Home Screen, with live data. Its buttons don't do anything here. */
@Composable
public fun WidgetPreview(kit: WidgetKit, layout: WidgetLayout, dark: Boolean, modifier: Modifier = Modifier) {
    WidgetFrame(kit.tokens, dark, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(kit.tokens.spacing.dp)) {
            layout.components.forEach { Placed(kit, it, dark) }
        }
    }
}

@Composable
internal fun WidgetFrame(tokens: WidgetTokens, dark: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(tokens.cornerRadius.dp)).background(tokens.background.pick(dark)).padding(tokens.padding.dp)) { content() }
}

/** One component, drawn from the same nodes as the real widget. */
@Composable
internal fun Placed(kit: WidgetKit, placed: WidgetLayout.Placed, dark: Boolean) {
    val content by remember(kit, placed) { kit.observe(WidgetLayout(listOf(placed))) }.collectAsState(Node.Column(emptyList()))
    Nodes(content, kit.tokens, dark)
}

@Composable
private fun Nodes(node: Node, tokens: WidgetTokens, dark: Boolean) {
    when (node) {
        is Node.Column -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(tokens.spacing.dp)) {
            node.children.forEach { Nodes(it, tokens, dark) }
        }
        is Node.Row -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.dp)) {
            node.children.forEach { if (it is Node.Spacer) Spacer(Modifier.weight(1f)) else Nodes(it, tokens, dark) }
        }
        is Node.Text -> Text(
            node.text,
            color = (if (node.style == TextStyle.Label) tokens.mutedText else tokens.text).pick(dark),
            fontSize = when (node.style) {
                TextStyle.Title -> tokens.titleSize
                TextStyle.Body -> tokens.bodySize
                TextStyle.Label -> tokens.labelSize
            }.sp,
            fontWeight = if (node.style == TextStyle.Title) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // The app's images live on each platform, so the preview only keeps their place.
        is Node.Image -> Box(Modifier.size(tokens.imageSize.dp).clip(CircleShape).background(tokens.mutedText.pick(dark).copy(alpha = 0.3f)))
        is Node.Button -> Box(
            Modifier.height(48.dp).clip(CircleShape).background(tokens.accent.pick(dark)).padding(horizontal = tokens.padding.dp),
            contentAlignment = Alignment.Center,
        ) { Text(node.text, color = tokens.onAccent.pick(dark), fontSize = tokens.bodySize.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
        is Node.Bar -> Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(tokens.mutedText.pick(dark).copy(alpha = 0.3f)).semantics { contentDescription = node.description }) {
            Box(Modifier.fillMaxWidth(node.fraction).fillMaxHeight().clip(CircleShape).background(tokens.accent.pick(dark)))
        }
        Node.Spacer -> Unit
    }
}

internal fun TokenColor.pick(dark: Boolean) = Color(if (dark) this.dark else light)
