package dev.eknath.widgetkit

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** What the app offers: its tokens and its components. Create one with [widgetKit]. */
public class WidgetKit internal constructor(
    public val tokens: WidgetTokens,
    /** The height, in dp, that a layout may fill. */
    public val maxHeight: Int,
    private val parts: Map<String, Component>,
    private val onProblem: (component: String, cause: Throwable?) -> Unit,
) {
    public val components: List<ComponentInfo> = parts.values.map { it.info }

    public fun heightOf(layout: WidgetLayout): Int = layout.components.sumOf { parts[it.name]?.info?.height ?: 0 }

    /** Whether [placed] can join [layout]. An editor asks this before it adds something. */
    public fun check(layout: WidgetLayout, placed: WidgetLayout.Placed): AddCheck {
        val info = parts[placed.name]?.info
        return when {
            info == null -> AddCheck.Unknown
            placed in layout.components -> AddCheck.AlreadyThere
            heightOf(layout) + info.height > maxHeight -> AddCheck.NoRoom
            else -> AddCheck.Fits
        }
    }

    /** The components from the top that fit in [height]. A widget can be smaller than its layout. */
    public fun fit(layout: WidgetLayout, height: Int): WidgetLayout {
        var used = 0
        return layout.copy(components = layout.components.distinct().takeWhile { placed ->
            used += parts[placed.name]?.info?.height ?: 0
            used <= height
        })
    }

    /**
     * The content for what fits of [layout], again each time its data changes.
     * An unknown or failing component is left out and reported; the others are still drawn.
     * Every source must emit at least once, because nothing is drawn until all of them have.
     */
    public fun observe(layout: WidgetLayout, height: Int = maxHeight): Flow<Node.Column> {
        val drawn = fit(layout, height).components.mapNotNull { placed ->
            val component = parts[placed.name]
            if (component == null) onProblem(placed.name, null)
            component?.nodes?.invoke(placed.settings)?.catch { cause ->
                onProblem(placed.name, cause)
                emit(emptyList())
            }
        }
        if (drawn.isEmpty()) return flowOf(Node.Column(emptyList()))
        return combine(drawn) { lists -> Node.Column(lists.flatMap { it }) }.distinctUntilChanged()
    }
}

/** What an editor needs to know about a component. Its name for people comes from the app, in their language. */
public class ComponentInfo(
    public val name: String,
    /** Components of one group are listed together. */
    public val group: String,
    /** The room it takes in dp, with the space around it. */
    public val height: Int,
    /** The choices, when one component can show different things, such as one of several accounts. */
    public val variants: Flow<List<Variant>>?,
)

public data class Variant(val label: String, val settings: Map<String, String>)

public enum class AddCheck { Fits, AlreadyThere, NoRoom, Unknown }

internal class Component(val info: ComponentInfo, val nodes: (settings: Map<String, String>) -> Flow<List<Node>>)

@NodeDsl
public class WidgetKitScope internal constructor() {
    public var tokens: WidgetTokens = WidgetTokens()

    /** The height, in dp, that a layout may fill. */
    public var maxHeight: Int = 260

    /** Called when a component is unknown (no cause) or fails. */
    public var onProblem: (component: String, cause: Throwable?) -> Unit = { _, _ -> }

    private val components = mutableMapOf<String, Component>()

    /**
     * A component that shows data. [source] is opened each time a widget is drawn.
     * [height] is the room it takes in dp, with the space around it.
     */
    public fun <T> component(
        name: String,
        source: (settings: Map<String, String>) -> Flow<T>,
        group: String = "",
        height: Int = 32,
        variants: Flow<List<Variant>>? = null,
        content: NodeScope.(T) -> Unit,
    ) {
        require(name !in components) { "There are two components named '$name'." }
        require(height in 1..maxHeight) { "'$name' is too high for a widget." }
        // Opened inside flow { }, so a source that throws is handled like one that fails later.
        components[name] = Component(ComponentInfo(name, group, height, variants)) { settings ->
            flow { emitAll(source(settings)) }.map { data -> buildNodes { content(data) } }
        }
    }

    /** A component that needs no data. */
    public fun component(name: String, group: String = "", height: Int = 32, content: NodeScope.() -> Unit): Unit =
        component(name, source = { flowOf(Unit) }, group, height) { content() }

    internal fun build() = WidgetKit(tokens, maxHeight, components.toMap(), onProblem)
}

public fun widgetKit(setup: WidgetKitScope.() -> Unit): WidgetKit = WidgetKitScope().apply(setup).build()
