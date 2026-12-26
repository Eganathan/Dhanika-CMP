package dev.eknath.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.DialogProperties
import com.mohamedrejeb.calf.ui.dialog.AdaptiveAlertDialog
import com.mohamedrejeb.calf.ui.dialog.uikit.AlertDialogIosActionStyle
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.UIKit.UIAction
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventValueChanged
import platform.UIKit.UISwitch

internal actual val native: NativeControls? = SystemControls

/** The one place that knows UIKit and Calf. */
private object SystemControls : NativeControls {
    // UIKit's own switch: the one in Calf 1.0.0 is drawn to look like it.
    @OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class)
    @Composable
    override fun Switch(on: Boolean, onChange: (Boolean) -> Unit) {
        val change by rememberUpdatedState(onChange)
        var flips by remember { mutableIntStateOf(0) }
        val switch = remember {
            UISwitch().apply {
                setOn(on, animated = false)
                addAction(
                    UIAction.actionWithHandler { action ->
                        change((action?.sender as UISwitch).on)
                        flips++
                    },
                    forControlEvents = UIControlEventValueChanged,
                )
            }
        }
        // The knob has already moved when the caller hears of it. This also moves it back if the caller does not take the change.
        LaunchedEffect(on, flips) { switch.setOn(on, animated = true) }
        val (width, height) = remember { switch.intrinsicContentSize.useContents { width.dp to height.dp } }
        val tint = LocalKit.current.accent.toUIColor()
        UIKitView(
            factory = { switch },
            modifier = Modifier.size(width, height),
            update = { it.onTintColor = tint },
            // Above the canvas: below it, the corners around the switch would not have the colour of what it lies on.
            properties = UIKitInteropProperties(placedAsOverlay = true),
        )
    }

    @Composable
    override fun Alert(title: String, text: String, confirm: String, dismiss: String, onConfirm: () -> Unit, onClose: () -> Unit) {
        val yes by rememberUpdatedState(onConfirm)
        val no by rememberUpdatedState(onClose)
        // Calf calls "dismiss" once more when it takes the alert away, so only the first answer counts, and none after that.
        var answered by remember { mutableStateOf(false) }
        fun answer(call: () -> Unit) {
            if (!answered) {
                answered = true
                call()
            }
        }
        AdaptiveAlertDialog(
            onConfirm = { answer(yes) },
            onDismiss = { answer(no) },
            confirmText = confirm,
            dismissText = dismiss,
            title = title,
            text = text,
            iosConfirmButtonStyle = AlertDialogIosActionStyle.Destructive,
            iosDismissButtonStyle = AlertDialogIosActionStyle.Cancel,
            properties = DialogProperties(dismissOnClickOutside = false), // as the system's own alerts
        )
        DisposableEffect(Unit) { onDispose { answered = true } }
    }
}

private fun Color.toUIColor() = UIColor.colorWithRed(red.toDouble(), green.toDouble(), blue.toDouble(), alpha.toDouble())
