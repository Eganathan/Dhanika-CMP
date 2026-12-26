package dev.eknath.dhanika.ui.sheet

import android.content.ClipboardManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberClipboardText(): ClipboardText {
    val context = LocalContext.current.applicationContext
    return ClipboardText { done ->
        val copied = runCatching { context.getSystemService(ClipboardManager::class.java)?.primaryClip?.getItemAt(0)?.text?.toString() }
        done(copied.getOrNull().orEmpty())
    }
}
