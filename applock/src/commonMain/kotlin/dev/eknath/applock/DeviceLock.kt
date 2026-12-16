package dev.eknath.applock

import androidx.compose.runtime.Composable

/** The lock that the device already has. Nothing about a face, a finger or a code ever reaches the app: it only hears yes or no. */
public interface DeviceLock {
    /** False while the device itself has no code. Then there is nothing to ask for. */
    public val isSet: Boolean

    /** Shows the question of the device, with a [title] and a [reason] where it has room for them. The answer is true when it was the owner. */
    public fun ask(title: String, reason: String)
}

/** Null where a device has no such question: on a computer and in a browser. */
@Composable
public expect fun rememberDeviceLock(onAnswer: (Boolean) -> Unit): DeviceLock?

/** Keeps the picture of the app out of the list of open apps, where the system doesn't ask whose device it is. */
@Composable
public expect fun HideFromRecents(hidden: Boolean)
