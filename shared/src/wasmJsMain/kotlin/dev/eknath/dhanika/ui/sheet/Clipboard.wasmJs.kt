package dev.eknath.dhanika.ui.sheet

import androidx.compose.runtime.Composable

// Safari on an iPhone may first show a small "Paste" of its own. A browser that refuses, or has no clipboard, gives "".
private fun readText(done: (String) -> Unit): Unit =
    js("{ try { navigator.clipboard.readText().then((text) => done(text), () => done('')); } catch (refused) { done(''); } }")

@Composable
internal actual fun rememberClipboardText(): ClipboardText = ClipboardText(::readText)
