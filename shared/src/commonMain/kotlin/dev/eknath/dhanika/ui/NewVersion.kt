package dev.eknath.dhanika.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.dhanika.APP_COMMIT
import dev.eknath.dhanika.APP_VERSION
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.publishedVersion
import dev.eknath.dhanika.reload
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.new_version
import dhanika.shared.generated.resources.reload
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** The version and commit that is running, as a person reads it. */
internal val shownVersion = if (APP_COMMIT.isEmpty()) APP_VERSION else "$APP_VERSION ($APP_COMMIT)"

/** The same as the web build writes it into version.txt: webApp/build.gradle.kts. */
internal val thisBuild = "$APP_VERSION $APP_COMMIT".trim()

/** How many short forms are open in sheets. [FormSheet] counts itself. */
class OpenForms {
    var count by mutableIntStateOf(0)
}

val LocalOpenForms = staticCompositionLocalOf { OpenForms() }

/** Where the app is published: what version is there, and how to open it. */
internal class Website(val published: suspend () -> String?, val reload: () -> Unit)

internal val LocalWebsite = staticCompositionLocalOf { Website(::publishedVersion, ::reload) }

/**
 * Says that a new version is out, and offers to load it. It asks each time the app comes back to view, and every half hour
 * while open. It only shows [onMainPlace] with no form open, so nothing typed is in the way, and it never reloads by itself.
 * Keep it composed where it can't show, so that it goes on asking.
 */
@Composable
internal fun NewVersionLine(onMainPlace: Boolean, modifier: Modifier = Modifier) {
    val website = LocalWebsite.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var out by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(website, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                // A version starts with a digit. Anything else, such as a sign-in page of a Wi-Fi network, says nothing.
                website.published()?.trim()?.takeIf { it.firstOrNull()?.isDigit() == true }?.let { out = it != thisBuild }
                delay(30.minutes)
            }
        }
    }
    // Read now, while the website still has this version's files: a browser fetches words when they are first used, and
    // after a release the file holds the new version's words at other places.
    val words = stringResource(Res.string.new_version)
    val button = stringResource(Res.string.reload)
    if (!out || !onMainPlace || LocalOpenForms.current.count > 0) return
    Panel(modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = Space.l, vertical = Space.xs).semantics { liveRegion = LiveRegionMode.Polite }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Text(words, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            PressButton(button, website.reload, look = PressLook.Soft)
        }
    }
}
