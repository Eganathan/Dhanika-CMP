@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.eknath.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny

/** Follows the setting, also when it changes while the page is open. */
@Composable
internal actual fun asksForCalm(): Boolean {
    var calm by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val watch = watchCalm { calm = it }
        onDispose { stop(watch) }
    }
    return calm
}

private fun watchCalm(onChange: (Boolean) -> Unit): JsAny = js(
    """{
        const query = matchMedia('(prefers-reduced-motion: reduce)');
        const tell = () => onChange(query.matches);
        tell();
        query.addEventListener('change', tell);
        return () => query.removeEventListener('change', tell);
    }"""
)

private fun stop(watch: JsAny): Unit = js("watch()")

internal actual val clipsSlowly: Boolean = true
