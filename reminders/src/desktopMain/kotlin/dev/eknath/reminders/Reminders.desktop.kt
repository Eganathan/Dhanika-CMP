package dev.eknath.reminders

import androidx.compose.runtime.Composable

/** There is nothing here that shows a message while the app is closed. */
@Composable
public actual fun rememberReminderPermission(onAnswer: (Boolean) -> Unit): () -> Unit = { onAnswer(false) }
