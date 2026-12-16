package dev.eknath.dhanika

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document
import kotlin.js.ExperimentalWasmJsInterop

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    initKoin()
    ComposeViewport(document.getElementById("app")!!) { App(onShown = { hideNotice() }) }
}

/** See start.js, which shows the page until the app is there. */
@OptIn(ExperimentalWasmJsInterop::class)
private fun hideNotice(): Unit = js("window.dhanikaReady()")
