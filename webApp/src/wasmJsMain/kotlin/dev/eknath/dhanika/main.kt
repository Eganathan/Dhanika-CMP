package dev.eknath.dhanika

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document
import kotlinx.browser.window
import dev.eknath.dhanika.designsystem.Gallery
import kotlin.js.ExperimentalWasmJsInterop

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    if (window.location.hash == "#components") { // the parts the app is made of, without its data
        ComposeViewport(document.getElementById("app")!!) {
            Gallery()
            LaunchedEffect(Unit) { hideNotice() }
        }
        return
    }
    initKoin()
    ComposeViewport(document.getElementById("app")!!) { App(onShown = { hideNotice() }) }
}

/** See start.js, which shows the page until the app is there. */
@OptIn(ExperimentalWasmJsInterop::class)
private fun hideNotice(): Unit = js("window.dhanikaReady()")
