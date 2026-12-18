package dev.eknath.dhanika

import dev.eknath.dhanika.ui.Locked
import dev.eknath.dhanika.ui.repeats.publishReminders
import dev.eknath.reminders.Reminders
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.dhanika.data.sheet.SheetSync
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.Preferences
import dev.eknath.dhanika.data.ThemeChoice
import dev.eknath.dhanika.designsystem.DhanikaTheme
import dev.eknath.dhanika.designsystem.MeasureWindow
import dev.eknath.state.ContentState
import dev.eknath.dhanika.ui.AppViewModel
import dev.eknath.dhanika.ui.LoadFailed
import dev.eknath.dhanika.ui.MainScreen
import dev.eknath.dhanika.ui.publishShortcuts
import dev.eknath.dhanika.ui.welcome.WelcomeScreen
import dev.eknath.shortcuts.Shortcuts
import org.koin.compose.getKoin
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** [onShown] is called once there is something to see, after the database is open. [instead] takes the place of the main screens. */
@Composable
fun App(onShown: () -> Unit = {}, instead: (@Composable () -> Unit)? = null) {
    val model = koinViewModel<AppViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    val preferences = (state as? ContentState.Content<Preferences>)?.data
    val dark = when (preferences?.theme) {
        ThemeChoice.Light -> false
        ThemeChoice.Dark -> true
        else -> isSystemInDarkTheme()
    }
    LaunchedEffect(state == ContentState.Loading) { if (state != ContentState.Loading) onShown() }
    SystemBars(dark)
    PublishShortcuts()
    PublishReminders()
    if (preferences != null) SyncWithSheet()
    DhanikaTheme(dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                state is ContentState.Error -> LoadFailed()
                preferences == null -> Box(Modifier) // a moment, while the database opens
                !preferences.welcomed -> WelcomeScreen(model)
                else -> Locked(preferences.locked, model) { MeasureWindow { if (instead != null) instead() else MainScreen(preferences, model) } }
            }
        }
    }
}

/** Only where the app icon can have shortcuts. */
@Composable
private fun PublishShortcuts() {
    val shortcuts = getKoin().getOrNull<Shortcuts>() ?: return
    val ledger = koinInject<Ledger>()
    LaunchedEffect(shortcuts, ledger) { publishShortcuts(ledger, shortcuts) }
}

/** Only on a phone, which can show one while the app is closed. */
@Composable
private fun PublishReminders() {
    val reminders = getKoin().getOrNull<Reminders>() ?: return
    val ledger = koinInject<Ledger>()
    LaunchedEffect(reminders, ledger) { publishReminders(ledger, reminders) }
}

/** When the app opens or comes back it asks whether the sheet changed, and when it is left it sends what waits. */
@Composable
private fun SyncWithSheet() {
    val sync = koinInject<SheetSync>()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { sync.comeBack() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { sync.leave() }
}

/** Makes the system bar icons readable on the theme chosen in the app. */
@Composable
internal expect fun SystemBars(dark: Boolean)
