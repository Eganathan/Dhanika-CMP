@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.eknath.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.js.ExperimentalWasmJsInterop

// A browser doesn't say whether a download was kept, so saving counts as done once it has started.

@Composable
public actual fun rememberFileSaver(kind: FileKind, text: suspend () -> String, onDone: (Boolean) -> Unit): (name: String) -> Unit {
    val scope = rememberCoroutineScope()
    val content by rememberUpdatedState(text)
    val done by rememberUpdatedState(onDone)
    return { name ->
        scope.launch {
            done(try { download("$name.${kind.ending}", kind.mimeType, content()); true } catch (e: CancellationException) { throw e } catch (e: Throwable) { false })
        }
    }
}

@Composable
public actual fun rememberFileOpener(onText: (String?) -> Unit): () -> Unit {
    val done by rememberUpdatedState(onText)
    return { pick { done(it) } }
}

private fun download(name: String, type: String, text: String): Unit = js(
    """{
        const link = document.createElement('a');
        link.href = URL.createObjectURL(new Blob([text], { type: type }));
        link.download = name;
        link.click();
        setTimeout(() => URL.revokeObjectURL(link.href), 60000);
    }"""
)

/** The input has to be in the page: iPhone Safari may forget one that isn't. */
private fun pick(onText: (String?) -> Unit): Unit = js(
    """{
        const input = document.createElement('input');
        input.type = 'file';
        input.style.display = 'none';
        document.body.append(input);
        input.oncancel = () => input.remove();
        input.onchange = () => {
            const file = input.files[0];
            input.remove();
            if (!file) return;
            file.arrayBuffer().then((data) => new TextDecoder('utf-8', { fatal: true }).decode(data)).then((text) => onText(text), () => onText(null));
        };
        input.click();
    }"""
)
