package dev.eknath.files

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// The result comes back to a new screen when the phone was turned meanwhile, so nothing about it is kept here.

@Composable
public actual fun rememberFileSaver(kind: FileKind, text: suspend () -> String, onDone: (Boolean) -> Unit): (name: String) -> Unit {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val content by rememberUpdatedState(text)
    val done by rememberUpdatedState(onDone)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(kind.mimeType)) { place ->
        if (place != null) scope.launch { done(works { content().let { withContext(Dispatchers.IO) { context.write(place, it) } } }) }
    }
    return { name -> try { picker.launch("$name.${kind.ending}") } catch (e: ActivityNotFoundException) { done(false) } }
}

@Composable
public actual fun rememberFileOpener(onText: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onText)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { place ->
        if (place != null) scope.launch {
            var text: String? = null
            works { text = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(place)?.use { it.readBytes() }?.asText() } }
            done(text)
        }
    }
    return { try { picker.launch(arrayOf("*/*")) } catch (e: ActivityNotFoundException) { done(null) } } // apps name these types differently, so all are offered
}

private fun Context.write(place: Uri, text: String) =
    requireNotNull(contentResolver.openOutputStream(place, "wt")).use { it.write(text.encodeToByteArray()) } // t: nothing of a longer, older file stays behind

private suspend fun works(block: suspend () -> Unit): Boolean = try {
    block()
    true
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    false
}
