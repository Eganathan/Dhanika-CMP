package dev.eknath.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.datetime.LocalDate

/** The controls a system draws in its own way. */
internal interface NativeControls {
    @Composable fun Switch(on: Boolean, onChange: (Boolean) -> Unit)

    /** An alert that is there for as long as this is called. */
    @Composable fun Alert(title: String, text: String, confirm: String, dismiss: String, onConfirm: () -> Unit, onClose: () -> Unit)

    /**
     * A sheet that is there for as long as this is called. [open] turns false while it leaves. [mayClose] is asked before
     * the person takes it away, and [onClose] is heard only when they did.
     */
    @Composable fun Sheet(open: Boolean, onClose: () -> Unit, mayClose: () -> Boolean, content: @Composable ColumnScope.() -> Unit)

    @Composable fun Calendar(chosen: LocalDate?, today: LocalDate, onPick: (LocalDate) -> Unit, modifier: Modifier)

    /** A button that opens a menu of [names]. [chosen] is -1 when none is, and the button then says [title]. */
    @Composable fun Menu(title: String, names: List<String>, chosen: Int, onChoose: (Int) -> Unit, modifier: Modifier)
}

/** What draws them on this system, or null for our own look. */
internal expect val native: NativeControls?

/** [native], where a test can put its own. */
internal val LocalNative = staticCompositionLocalOf { native }
