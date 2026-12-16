package dev.eknath.files

import androidx.compose.runtime.Composable

/** A kind of file. [ending] is without the dot. */
public class FileKind(public val mimeType: String, public val ending: String) {
    public companion object {
        public val Json: FileKind = FileKind("application/json", "json")
        public val Csv: FileKind = FileKind("text/csv", "csv")
    }
}

/**
 * Gives a function that asks where to save a file with the suggested name, without its ending.
 * [text] is only asked for once there is a place. [onDone] says whether it worked, and isn't called when the person changed their mind.
 */
@Composable
public expect fun rememberFileSaver(kind: FileKind, text: suspend () -> String, onDone: (Boolean) -> Unit): (name: String) -> Unit

/** Gives a function that lets the person pick a file. [onText] gets what is in it, or null when it can't be read as text. */
@Composable
public expect fun rememberFileOpener(onText: (String?) -> Unit): () -> Unit

/** Text in a file is UTF-8. Anything else, such as a picture, gives null. */
internal fun ByteArray.asText(): String? = runCatching { decodeToString(throwOnInvalidSequence = true) }.getOrNull()
