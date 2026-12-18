package dev.eknath.components

import androidx.compose.runtime.Composable

/** Compose follows Android's own animation setting. */
@Composable
internal actual fun asksForCalm(): Boolean = false

internal actual val clipsSlowly: Boolean = false
