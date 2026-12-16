package dev.eknath.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.IOException

@Composable
public actual fun rememberFileSaver(kind: FileKind, text: suspend () -> String, onDone: (Boolean) -> Unit): (name: String) -> Unit {
    val scope = rememberCoroutineScope()
    val content by rememberUpdatedState(text)
    val done by rememberUpdatedState(onDone)
    return { name ->
        scope.launch {
            val place = ask(FileDialog.SAVE, "$name.${kind.ending}") ?: return@launch
            val written = content()
            done(withContext(Dispatchers.IO) { try { place.writeText(written); true } catch (e: IOException) { false } })
        }
    }
}

@Composable
public actual fun rememberFileOpener(onText: (String?) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onText)
    return {
        scope.launch {
            val place = ask(FileDialog.LOAD, null) ?: return@launch
            done(withContext(Dispatchers.IO) { try { place.readBytes().asText() } catch (e: IOException) { null } })
        }
    }
}

/** The system's own dialog. It holds this coroutine until it closes, while the windows keep drawing. */
private fun ask(mode: Int, name: String?): File? {
    val window = Frame.getFrames().firstOrNull { it.isActive }
    val dialog = FileDialog(window, "", mode).apply { file = name; isVisible = true }
    return dialog.file?.let { File(dialog.directory, it) }
}
