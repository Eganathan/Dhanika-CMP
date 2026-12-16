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
    private val components: Map<String, Component>,
    private val onProblem: (component: String, cause: Throwable?) -> Unit,
) {
    public val componentNames: Set<String> get() = components.keys

    /**
     * The content for [layout], again each time its data changes.
     * An unknown or failing component is left out and reported; the others are still drawn.
     * Every source must emit at least once, because nothing is drawn until all of them have.
     */
    public fun observe(layout: WidgetLayout): Flow<Node.Column> {
        val parts = layout.components.mapNotNull { placed ->
            val component = components[placed.name]
            if (component == null) onProblem(placed.name, null)
            component?.nodes(placed.settings)?.catch { cause ->
                onProblem(placed.name, cause)
                emit(emptyList())
            }
        }
        if (parts.isEmpty()) return flowOf(Node.Column(emptyList()))
        return combine(parts) { lists -> Node.Column(lists.flatMap { it }) }.distinctUntilChanged()
    }
}

internal fun interface Component {
    fun nodes(settings: Map<String, String>): Flow<List<Node>>
}

@NodeDsl
public class WidgetKitScope internal constructor() {
    public var tokens: WidgetTokens = WidgetTokens()

    /** Called when a component is unknown (no cause) or fails. */
    public var onProblem: (component: String, cause: Throwable?) -> Unit = { _, _ -> }

    private val components = mutableMapOf<String, Component>()

    /** A component that shows data. [source] is opened each time a widget is drawn. */
    public fun <T> component(
        name: String,
        source: (settings: Map<String, String>) -> Flow<T>,
        content: NodeScope.(T) -> Unit,
    ) {
        require(name !in components) { "There are two components named '$name'." }
        // Opened inside flow { }, so a source that throws is handled like one that fails later.
        components[name] = Component { settings ->
            flow { emitAll(source(settings)) }.map { data -> buildNodes { content(data) } }
        }
    }

    /** A component that needs no data. */
    public fun component(name: String, content: NodeScope.() -> Unit): Unit =
        component(name, source = { flowOf(Unit) }) { content() }

    internal fun build() = WidgetKit(tokens, components.toMap(), onProblem)
}

public fun widgetKit(setup: WidgetKitScope.() -> Unit): WidgetKit = WidgetKitScope().apply(setup).build()
