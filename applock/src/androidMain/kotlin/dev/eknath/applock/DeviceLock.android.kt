package dev.eknath.applock

import android.app.Activity
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/** The screen of the phone itself, which offers a fingerprint or a face where the phone does, and always its code. */
@Composable
public actual fun rememberDeviceLock(onAnswer: (Boolean) -> Unit): DeviceLock? {
    val keyguard = LocalContext.current.getSystemService(KeyguardManager::class.java) ?: return null
    val answer by rememberUpdatedState(onAnswer)
    val question = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { answer(it.resultCode == Activity.RESULT_OK) }
    return remember(keyguard, question) {
        object : DeviceLock {
            override val isSet: Boolean get() = keyguard.isDeviceSecure

            override fun ask(title: String, reason: String) {
                @Suppress("DEPRECATION") // what replaces it needs a fragment activity and one more library, for the same screen
                val screen: Intent? = keyguard.createConfirmDeviceCredentialIntent(title, reason)
                if (screen == null) return answer(false)
                try { question.launch(screen) } catch (e: ActivityNotFoundException) { answer(false) }
            }
        }
    }
}

/** From Android 13 on. Before that only a switch that also blocks screenshots would do it. */
@Composable
public actual fun HideFromRecents(hidden: Boolean) {
    val activity = LocalActivity.current ?: return
    SideEffect { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) activity.setRecentsScreenshotEnabled(!hidden) }
}
