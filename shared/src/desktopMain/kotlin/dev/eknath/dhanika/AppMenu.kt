package dev.eknath.dhanika

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import dev.eknath.components.ShellPlatform
import dev.eknath.components.shellPlatform
import dev.eknath.dhanika.ui.ADD_EXPENSE
import dev.eknath.dhanika.ui.SettingsRequest
import dev.eknath.dhanika.ui.openAction
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** A Mac app has its own menu at the top of the screen. Elsewhere the keys alone are enough. */
@Composable
fun FrameWindowScope.AppMenu() {
    if (shellPlatform != ShellPlatform.Apple) return
    val file = stringResource(Res.string.menu_file)
    val add = stringResource(Res.string.add_transaction)
    val settings = stringResource(Res.string.settings)
    MenuBar {
        Menu(file) {
            Item(add, shortcut = KeyShortcut(Key.N, meta = true)) { openAction(ADD_EXPENSE) }
            Item(settings, shortcut = KeyShortcut(Key.Comma, meta = true)) { SettingsRequest.ask() }
        }
    }
}
