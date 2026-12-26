package dev.eknath.dhanika.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import dev.eknath.components.Sheet
import dev.eknath.components.SheetWhile
import dev.eknath.dhanika.browserOn
import dev.eknath.dhanika.deviceName
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.SheetTitle
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The newest release. The files carry no version in their name, so these links stay right (.github/workflows/release.yml). */
private const val DOWNLOADS = "https://github.com/Eganathan/Dhanika-CMP/releases/latest/download/Dhanika-"

private class App(val system: String, val title: StringResource, val text: StringResource, val file: String?)

private val apps = listOf(
    App("android", Res.string.devices_android, Res.string.devices_android_text, "android.apk"),
    App("mac", Res.string.devices_mac, Res.string.devices_mac_text, "mac.dmg"),
    App("windows", Res.string.devices_windows, Res.string.devices_windows_text, "windows.msi"),
    App("linux", Res.string.devices_linux, Res.string.devices_linux_text, "linux.deb"),
    App("iphone", Res.string.devices_iphone, Res.string.devices_iphone_text, null),
)

/** Settings → Dhanika on your devices: the apps to download, and in a browser how to add this one like an app. */
@Composable
internal fun DevicesRow() {
    var open by rememberSaveable { mutableStateOf(false) }
    ListRow(stringResource(Res.string.devices), stringResource(Res.string.devices_text), onClick = { open = true }) { Icon(AppIcons.Next, null) }
    SheetWhile(open) { Sheet({ open = false }) { Devices() } }
}

/** [on] is [browserOn]. Inside the iPhone and iPad app, iPhone is left out: the person has it, and "coming" would not be true. */
@Composable
internal fun Devices(on: Pair<String, Boolean>? = browserOn, iPhoneApp: Boolean = deviceName == "iPhone") = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    val links = LocalUriHandler.current
    val (system, installed) = on ?: (null to false)
    SheetTitle(stringResource(Res.string.devices))
    Text(stringResource(Res.string.devices_intro), style = MaterialTheme.typography.bodyMedium)
    if (system != null && !installed) Panel {
        Text(stringResource(Res.string.devices_here), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(addHere(system)), style = MaterialTheme.typography.bodyMedium)
    }
    Column {
        apps.filterNot { iPhoneApp && it.system == "iphone" }.sortedByDescending { it.system == system }.forEach { app ->
            if (app.file == null) ListRow(stringResource(app.title), stringResource(app.text))
            else ListRow(stringResource(app.title), stringResource(app.text), onClick = { links.openUri(DOWNLOADS + app.file) }) { Icon(AppIcons.Next, null) }
        }
    }
    Text(stringResource(Res.string.devices_sync), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun addHere(system: String) = when (system) {
    "iphone" -> Res.string.devices_add_iphone
    "android" -> Res.string.devices_add_android
    "mac" -> Res.string.devices_add_mac
    else -> Res.string.devices_add_computer
}
