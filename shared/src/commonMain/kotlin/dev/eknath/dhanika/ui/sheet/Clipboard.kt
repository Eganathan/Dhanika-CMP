package dev.eknath.dhanika.ui.sheet

import androidx.compose.runtime.Composable

/**
 * Reads the copied text. Call [read] in the press itself: a browser only hands the text over then.
 * [done] gets "" when there is no text or it may not be read, and may never be called when a browser's question is left open.
 */
internal fun interface ClipboardText {
    fun read(done: (String) -> Unit)
}

@Composable
internal expect fun rememberClipboardText(): ClipboardText
