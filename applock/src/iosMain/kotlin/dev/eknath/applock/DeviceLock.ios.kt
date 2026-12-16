package dev.eknath.applock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** Face ID or Touch ID, and the code of the phone when that doesn't work. Face ID needs NSFaceIDUsageDescription in the app's Info.plist. */
@OptIn(ExperimentalForeignApi::class)
@Composable
public actual fun rememberDeviceLock(onAnswer: (Boolean) -> Unit): DeviceLock? {
    val answer by rememberUpdatedState(onAnswer)
    return remember {
        object : DeviceLock {
            override val isSet: Boolean get() = LAContext().canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, null)

            override fun ask(title: String, reason: String) {
                LAContext().evaluatePolicy(LAPolicyDeviceOwnerAuthentication, reason) { isOwner, _ ->
                    dispatch_async(dispatch_get_main_queue()) { answer(isOwner) } // it comes on another thread
                }
            }
        }
    }
}

/** An iPhone has no switch for it. The app covers itself instead when it stops being the active one. */
@Composable
public actual fun HideFromRecents(hidden: Boolean): Unit = Unit
