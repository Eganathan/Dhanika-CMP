package dev.eknath.widgetkit

import kotlinx.serialization.Serializable

/**
 * Finished content, ready to draw. A renderer only has to know these six types.
 * Serializable because the iOS app will hand nodes to its widget through shared storage.
 */
@Serializable
public sealed interface Node {
    @Serializable public data class Column(val children: List<Node>) : Node
    @Serializable public data class Row(val children: List<Node>) : Node
    @Serializable public data class Text(val text: String, val style: TextStyle = TextStyle.Body) : Node

    /** [asset] is a name; each platform maps it to its own image. */
    @Serializable public data class Image(val asset: String, val description: String?) : Node

    /** [action] is a name; the app decides what it does. */
    @Serializable public data class Button(val text: String, val action: String) : Node

    /** Takes the free space in a row or column. */
    @Serializable public data object Spacer : Node
}

public enum class TextStyle { Title, Body, Label }

@DslMarker
public annotation class NodeDsl

/** Builds the children of a component, a row or a column. */
@NodeDsl
public class NodeScope internal constructor() {
    private val nodes = mutableListOf<Node>()

    public fun text(text: String, style: TextStyle = TextStyle.Body) { nodes += Node.Text(text, style) }
    public fun image(asset: String, description: String?) { nodes += Node.Image(asset, description) }
    public fun button(text: String, action: String) { nodes += Node.Button(text, action) }
    public fun spacer() { nodes += Node.Spacer }
    public fun row(content: NodeScope.() -> Unit) { nodes += Node.Row(buildNodes(content)) }
    public fun column(content: NodeScope.() -> Unit) { nodes += Node.Column(buildNodes(content)) }

    internal fun build(): List<Node> = nodes.toList()
}

internal fun buildNodes(content: NodeScope.() -> Unit): List<Node> = NodeScope().apply(content).build()
