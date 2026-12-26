package dev.eknath.components

import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.DialogProperties
import com.mohamedrejeb.calf.ui.ExperimentalCalfUiApi
import com.mohamedrejeb.calf.ui.dialog.AdaptiveAlertDialog
import com.mohamedrejeb.calf.ui.dialog.uikit.AlertDialogIosActionStyle
import com.mohamedrejeb.calf.ui.toggle.CupertinoSwitch
import com.mohamedrejeb.calf.ui.toggle.LiquidGlassSwitch
import com.mohamedrejeb.calf.ui.toggle.LiquidGlassSwitchDefaults
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.Foundation.NSProcessInfo

internal actual val native: NativeControls? = Calf

/** The one place that knows Calf, and the Material it brings. */
private object Calf : NativeControls {
    // Calf draws both switches itself. Not its AdaptiveSwitch: from iOS 26 that one stays green whatever colour it is given.
    @OptIn(ExperimentalCalfUiApi::class, ExperimentalForeignApi::class)
    @Composable
    override fun Switch(on: Boolean, onChange: (Boolean) -> Unit) {
        val kit = LocalKit.current
        if (NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion } >= 26) {
            LiquidGlassSwitch(on, onChange, colors = LiquidGlassSwitchDefaults.colors(checkedTrackColor = kit.accent, checkedTrackBorderColor = kit.accent))
        } else {
            CupertinoSwitch(
                on, onChange,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, uncheckedThumbColor = Color.White, checkedTrackColor = kit.accent, uncheckedTrackColor = kit.line),
            )
        }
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
