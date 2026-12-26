package dev.eknath.dhanika.ui.sheet

import androidx.compose.runtime.Composable
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor

@Composable
internal actual fun rememberClipboardText(): ClipboardText = ClipboardText { done ->
    done(runCatching { Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as String }.getOrDefault(""))
}
