package dev.eknath.dhanika.ui.sheet

import androidx.compose.runtime.Composable
import platform.UIKit.UIPasteboard

@Composable
internal actual fun rememberClipboardText(): ClipboardText = ClipboardText { done -> done(UIPasteboard.generalPasteboard.string.orEmpty()) }
