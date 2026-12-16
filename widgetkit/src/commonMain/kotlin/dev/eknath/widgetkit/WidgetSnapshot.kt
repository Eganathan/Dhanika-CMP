package dev.eknath.widgetkit

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A finished widget as JSON, for a renderer that can't run Kotlin.
 * The Swift side reads exactly these fields: change `widgetkit/ios` together with this.
 */
@Serializable
public data class WidgetSnapshot(val content: Node, val tokens: WidgetTokens, val version: Int = 1) {
    public fun toJson(): String = json.encodeToString(serializer(), this)

    private companion object {
        val json = Json { encodeDefaults = true }
    }
}

/** The widget for [layout] as JSON, again each time its data changes. */
public fun WidgetKit.snapshots(layout: WidgetLayout): Flow<String> =
    observe(layout).map { WidgetSnapshot(it, tokens).toJson() }
