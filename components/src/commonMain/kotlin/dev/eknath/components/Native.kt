package dev.eknath.components

import androidx.compose.runtime.Composable

/** The controls a system draws in its own way. */
internal interface NativeControls {
    @Composable fun Switch(on: Boolean, onChange: (Boolean) -> Unit)

    /** An alert that is there for as long as this is called. */
    @Composable fun Alert(title: String, text: String, confirm: String, dismiss: String, onConfirm: () -> Unit, onClose: () -> Unit)
}

/** What draws them on this system, or null for our own look. */
internal expect val native: NativeControls?
