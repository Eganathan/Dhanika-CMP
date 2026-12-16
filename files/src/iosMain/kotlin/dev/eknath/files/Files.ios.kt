@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package dev.eknath.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.launch
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.darwin.NSObject

@Composable
public actual fun rememberFileSaver(kind: FileKind, text: suspend () -> String, onDone: (Boolean) -> Unit): (name: String) -> Unit {
    val screen = LocalUIViewController.current
    val scope = rememberCoroutineScope()
    val content by rememberUpdatedState(text)
    val done by rememberUpdatedState(onDone)
    val answer = remember { Picked { done(true) } }
    return { name ->
        scope.launch {
            // iOS moves a finished file to the chosen place.
            val file = NSURL.fileURLWithPath(NSTemporaryDirectory() + "$name.${kind.ending}")
            if (NSString.create(string = content()).writeToURL(file, atomically = true, encoding = NSUTF8StringEncoding, error = null)) {
                screen.presentViewController(UIDocumentPickerViewController(forExportingURLs = listOf(file)).apply { delegate = answer }, animated = true, completion = null)
            } else {
                done(false)
            }
        }
    }
}

@Composable
public actual fun rememberFileOpener(onText: (String?) -> Unit): () -> Unit {
    val screen = LocalUIViewController.current
    val done by rememberUpdatedState(onText)
    val answer = remember { Picked { done(it.read()) } }
    return { screen.presentViewController(UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeItem), asCopy = true).apply { delegate = answer }, animated = true, completion = null) }
}

private fun NSURL.read(): String? = NSData.dataWithContentsOfURL(this)?.let { NSString.create(data = it, encoding = NSUTF8StringEncoding) }?.toString()

/** The picker doesn't hold on to this, so the screen has to remember it. */
private class Picked(private val onFile: (NSURL) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        (didPickDocumentsAtURLs.firstOrNull() as? NSURL)?.let(onFile)
    }
}
