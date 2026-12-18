package dev.eknath.components

import androidx.compose.runtime.Composable

/** Compose follows Reduce Motion on iOS. */
@Composable
internal actual fun asksForCalm(): Boolean = false

internal actual val clipsSlowly: Boolean = false
