package dev.eknath.shortcuts

/** One action shown when someone holds the app icon. The words and the icon come from the app. */
public data class Shortcut(
    /** Comes back when the shortcut is used. Keep it the same between versions: people pin shortcuts. */
    val id: String,
    /** Two or three words that match the button in the app. */
    val label: String,
    /** A name; each platform maps it to its own icon. */
    val icon: String,
    /** Says more where there is room. Android only. */
    val longLabel: String = label,
)

/** The shortcuts of this app's icon. They appear after the app has been opened once. */
public abstract class Shortcuts {
    /**
     * Replaces all shortcuts, in this order. Those after [MAX] are left out, so put the most useful first.
     * Call it at every start: Android doesn't bring shortcuts back when a phone is restored.
     */
    public fun publish(shortcuts: List<Shortcut>): Unit = show(checked(shortcuts))

    protected abstract fun show(shortcuts: List<Shortcut>)

    public companion object {
        /** Home Screens show about this many. */
        public const val MAX: Int = 4
    }
}

internal fun checked(shortcuts: List<Shortcut>): List<Shortcut> {
    require(shortcuts.distinctBy { it.id }.size == shortcuts.size) { "Two shortcuts have the same id." }
    require(shortcuts.none { it.id.isBlank() || it.label.isBlank() }) { "A shortcut needs an id and a label." }
    return shortcuts.take(Shortcuts.MAX)
}
