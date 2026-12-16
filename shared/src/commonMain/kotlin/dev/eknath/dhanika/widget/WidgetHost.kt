package dev.eknath.dhanika.widget

/** A platform that can show Dhanika's widgets. It is only registered where that is so. */
interface WidgetHost {
    /** False when the Home Screen app doesn't let apps ask. People can still add one by hand. */
    val canAdd: Boolean
    fun add(designId: Long)
}
