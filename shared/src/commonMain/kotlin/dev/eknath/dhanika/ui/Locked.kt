package dev.eknath.dhanika.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import dev.eknath.applock.DeviceLock
import dev.eknath.applock.HideFromRecents
import dev.eknath.applock.rememberDeviceLock
import dev.eknath.components.PressButton
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Space
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

/**
 * Shows [content] only to the owner of the device, when [on]. While it is locked the screens aren't drawn at all, and where someone was comes
 * back afterwards. A device without a lock of its own has nothing to ask for, so it stays open there.
 */
@Composable
fun Locked(on: Boolean, app: AppViewModel, content: @Composable () -> Unit) {
    val lock = rememberDeviceLock { if (it) app.recognised() }
    val locks = on && lock != null && lock.isSet
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { app.left() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { app.cameBack() }
    if (lock != null) HideFromRecents(on)
    val places = rememberSaveableStateHolder()
    if (locks && !app.isOwner) {
        LockScreen(lock)
        return
    }
    Box(Modifier.fillMaxSize()) {
        places.SaveableStateProvider("screens") { content() }
        val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
        if (locks && !state.isAtLeast(Lifecycle.State.RESUMED)) Cover {} // what the list of open apps shows
    }
}

@Composable
private fun LockScreen(lock: DeviceLock) {
    val title = stringResource(Res.string.lock_open)
    val reason = stringResource(Res.string.lock_reason)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var asked by rememberSaveable { mutableStateOf(false) } // by itself only once, or a refusal would ask forever
    LaunchedEffect(lifecycle) {
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        if (!asked) { asked = true; lock.ask(title, reason) }
    }
    Cover {
        Text(stringResource(Res.string.locked), style = MaterialTheme.typography.titleLarge)
        PressButton(stringResource(Res.string.unlock), { lock.ask(title, reason) })
    }
}

@Composable
private fun Cover(below: @Composable () -> Unit) = Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Alignment.Center) {
    Column(Modifier.padding(Space.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.l)) {
        Icon(AppIcons.Lock, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        below()
    }
}
