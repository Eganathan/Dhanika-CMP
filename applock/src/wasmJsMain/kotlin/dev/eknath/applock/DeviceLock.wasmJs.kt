package dev.eknath.applock

import androidx.compose.runtime.Composable

@Composable
public actual fun rememberDeviceLock(onAnswer: (Boolean) -> Unit): DeviceLock? = null

@Composable
public actual fun HideFromRecents(hidden: Boolean): Unit = Unit
