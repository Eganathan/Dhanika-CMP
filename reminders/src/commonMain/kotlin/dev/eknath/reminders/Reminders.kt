package dev.eknath.reminders

import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate

/**
 * Shown on [day] at [hour], in the morning unless it says otherwise. Other people can see it on a locked phone, so leave out what is private.
 * Those with the same [topic] belong together: Android shows only the newest of them, and an iPhone puts them in one stack.
 */
public data class Reminder(val id: String, val title: String, val text: String, val day: LocalDate, val hour: Int = MORNING, val topic: String = id)

/** The reminders that are waiting. A platform without them has no implementation. */
public interface Reminders {
    /** Replaces all that are waiting. Days in the past are left out. */
    public fun publish(reminders: List<Reminder>)
}

/** Gives a function that asks whether reminders may be shown, if that wasn't asked yet. [onAnswer] gets the answer. */
@Composable
public expect fun rememberReminderPermission(onAnswer: (Boolean) -> Unit): () -> Unit

/** The hour of the day for most reminders. */
public const val MORNING: Int = 9
