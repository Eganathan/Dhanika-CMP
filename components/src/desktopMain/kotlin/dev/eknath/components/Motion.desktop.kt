package dev.eknath.components

import androidx.compose.runtime.Composable

/** Java has no way to ask for this setting. */
@Composable
internal actual fun asksForCalm(): Boolean = false

internal actual val clipsSlowly: Boolean = false
