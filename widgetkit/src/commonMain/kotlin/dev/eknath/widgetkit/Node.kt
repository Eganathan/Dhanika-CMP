package dev.eknath.widgetkit

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Finished content, ready to draw. A renderer only has to know these seven types.
 * Serializable because the iOS app hands nodes to its widget, see [WidgetSnapshot].
 */
@Serializable
public sealed interface Node {
    @Serializable @SerialName("column") public data class Column(val children: List<Node>) : Node
    @Serializable @SerialName("row") public data class Row(val children: List<Node>) : Node
    @Serializable @SerialName("text") public data class Text(val text: String, val style: TextStyle = TextStyle.Body) : Node

    /** [asset] is a name; each platform maps it to its own image. */
    @Serializable @SerialName("image") public data class Image(val asset: String, val description: String?) : Node

    /** [action] is a name; the app decides what it does. */
    @Serializable @SerialName("button") public data class Button(val text: String, val action: String) : Node

    /** How much of something is used, from 0 to 1. [description] says it in words. */
    @Serializable @SerialName("bar") public data class Bar(val fraction: Float, val description: String) : Node

    /** Takes the free space in a row or column. */
    @Serializable @SerialName("spacer") public data object Spacer : Node
}

@Serializable
public enum class TextStyle {
    @SerialName("title") Title,
    @SerialName("body") Body,
    @SerialName("label") Label,
}

@DslMarker
public annotation class NodeDsl

/** Builds the children of a component, a row or a column. */
@NodeDsl
public class NodeScope internal constructor() {
    private val nodes = mutableListOf<Node>()

    public fun text(text: String, style: TextStyle = TextStyle.Body) { nodes += Node.Text(text, style) }
    public fun image(asset: String, description: String?) { nodes += Node.Image(asset, description) }
    public fun button(text: String, action: String) { nodes += Node.Button(text, action) }
    public fun bar(fraction: Float, description: String) { nodes += Node.Bar(fraction.coerceIn(0f, 1f), description) }
    public fun spacer() { nodes += Node.Spacer }
    public fun row(content: NodeScope.() -> Unit) { nodes += Node.Row(buildNodes(content)) }
    public fun column(content: NodeScope.() -> Unit) { nodes += Node.Column(buildNodes(content)) }

    internal fun build(): List<Node> = nodes.toList()
}

internal fun buildNodes(content: NodeScope.() -> Unit): List<Node> = NodeScope().apply(content).build()
