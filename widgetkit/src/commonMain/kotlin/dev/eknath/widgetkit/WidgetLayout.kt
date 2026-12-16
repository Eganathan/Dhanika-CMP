package dev.eknath.widgetkit

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What gets saved for one widget: component names and settings, never drawn content or user data. */
@Serializable
public data class WidgetLayout(val components: List<Placed>, val version: Int = 1) {

    @Serializable
    public data class Placed(val name: String, val settings: Map<String, String> = emptyMap())

    public fun toJson(): String = json.encodeToString(serializer(), this)

    public companion object {
        // Unknown fields are ignored, so a layout saved by a newer app still opens.
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        /** Throws [IllegalArgumentException] when [text] is not a layout. */
        public fun fromJson(text: String): WidgetLayout = json.decodeFromString(serializer(), text)
    }
}
