package dev.eknath.dhanika

import androidx.compose.ui.window.ComposeUIViewController
import dev.eknath.dhanika.designsystem.Gallery
import platform.Foundation.NSProcessInfo
import kotlin.experimental.ExperimentalNativeApi

fun MainViewController() =
    if (showsComponents()) ComposeUIViewController { Gallery() }
    else ComposeUIViewController(configure = { initKoin() }) { App() }

/** The parts the app is made of, to try on a simulator: launch with --components. Only in debug builds. */
@OptIn(ExperimentalNativeApi::class)
private fun showsComponents() = Platform.isDebugBinary && "--components" in NSProcessInfo.processInfo.arguments
