package dev.eknath.dhanika.ui.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.components.ShellPlatform
import dev.eknath.components.shellPlatform
import dev.eknath.dhanika.data.defaultCategories
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.dhanika.ui.PartsRing
import dev.eknath.dhanika.ui.RingPart
import dev.eknath.dhanika.ui.data.Asks
import dev.eknath.dhanika.ui.data.DataViewModel
import dev.eknath.dhanika.ui.money
import dev.eknath.files.rememberFileOpener
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** How much of the three things Dhanika does is written out. */
internal enum class LandingRows { None, Titles, Full }

/** What the landing screen shows in a window. [ring] is its size, or null when there is no room for it. */
internal data class LandingParts(val sideBySide: Boolean, val ring: Dp?, val rows: LandingRows)

private val RING = 232.dp
private val SMALLEST_RING = 190.dp

/**
 * The landing screen never scrolls, so what doesn't fit is left out: first the second line of the rows, then the rows, then the ring.
 * The title and the actions always stay. The heights are those of the type and the rows, with text [fontScale] times its usual size.
 */
internal fun landingParts(width: Dp, height: Dp, fontScale: Float): LandingParts {
    val scale = fontScale.coerceAtLeast(1f)
    val sideBySide = width >= 600.dp && width > height
    // Margins, a title of two lines, the line under it and three buttons.
    val kept = 56.dp + 80.dp * scale + (8.dp + 24.dp * scale) + ((28.dp + 20.dp * scale) * 3 + 16.dp)
    val titles = max(56.dp, 16.dp + 24.dp * scale) * 3 + Space.l
    val full = max(72.dp, 16.dp + 44.dp * scale) * 3 + Space.l
    val room = height - kept
    if (sideBySide) {
        val rows = if (room >= full) LandingRows.Full else if (room >= titles) LandingRows.Titles else LandingRows.None
        val beside = height - Space.l * 2 // the ring has a column of its own
        return LandingParts(true, min(RING, beside).takeIf { it >= SMALLEST_RING }, rows)
    }
    fun ringWith(rows: Dp) = room - rows - Space.l
    val rows = when {
        ringWith(full) >= SMALLEST_RING -> LandingRows.Full
        ringWith(titles) >= SMALLEST_RING -> LandingRows.Titles
        else -> LandingRows.None
    }
    val taken = when (rows) { LandingRows.Full -> full; LandingRows.Titles -> titles; LandingRows.None -> 0.dp }
    return LandingParts(false, min(RING, ringWith(taken)).takeIf { it >= SMALLEST_RING }, rows)
}

/** The first screen: what Dhanika does, with a ring that works, and the ways in. Someone who has a backup can skip the rest. */
@Composable
internal fun Landing(onSetUp: () -> Unit, onDemo: (() -> Unit)?, restores: Boolean, modifier: Modifier = Modifier) {
    // Once a backup is restored the app opens by itself: a backup is always from one that was set up.
    val backup = koinViewModel<DataViewModel>()
    val news by backup.news.collectAsStateWithLifecycle()
    val open = rememberFileOpener(backup::openBackup)
    val onRestore: (() -> Unit)? = if (restores) ({ backup.told(); open() }) else null
    val failed = news.takeIf { restores }
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val parts = landingParts(maxWidth, maxHeight, scale)
        val margins = Modifier.fillMaxSize().padding(horizontal = Space.xl, vertical = Space.l)
        // Apple centres a screen like this; a window wide enough for two columns reads from the leading edge everywhere.
        val align = if (shellPlatform == ShellPlatform.Apple && !parts.sideBySide) TextAlign.Center else TextAlign.Start
        if (parts.sideBySide) {
            Row(Modifier.widthIn(max = 960.dp).then(margins), Arrangement.spacedBy(Space.xxl), Alignment.CenterVertically) {
                if (parts.ring != null) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ExampleRing(parts.ring) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.l)) {
                    Words(align, parts.ring != null, failed)
                    Features(parts.rows)
                    Actions(wide = true, onSetUp, onDemo, onRestore)
                }
            }
        } else {
            Column(Modifier.widthIn(max = 520.dp).then(margins), Arrangement.spacedBy(Space.l)) {
                Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(Space.l, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                    // Measured last, so it takes what the words leave and gets smaller rather than pushing them away.
                    if (parts.ring != null) Box(Modifier.weight(1f, fill = false)) { ExampleRing(parts.ring) }
                    Words(align, parts.ring != null, failed)
                    Features(parts.rows)
                }
                Actions(wide = false, onSetUp, onDemo, onRestore)
            }
        }
    }
    if (restores) Asks(backup)
}

/** What was spent in the example, for the first categories, in hundredths. */
private val example = listOf(1_250_000L, 420_000L, 680_000L, 350_000L, 180_000L)
private const val EXAMPLE_LIMIT = 4_500_000L

/** The amounts are made up, and the word under the ring says so, also while a part of it is in the middle. */
@Composable
private fun ExampleRing(size: Dp) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    val parts = remember { defaultCategories.zip(example) { category, minor -> RingPart(category.name, minor, category.color, category.icon) }.sortedByDescending { it.minor } }
    // Measured after the word, so a ring that is short of room gets smaller and the word stays.
    PartsRing(parts, EXAMPLE_LIMIT, Modifier.weight(1f, fill = false).sizeIn(maxWidth = size, maxHeight = size), onOpen = null) {
        // Clear of the ring also with large text: the amount shrinks to what is left of the middle.
        Column(Modifier.padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(
                money(EXAMPLE_LIMIT - example.sum()), style = MaterialTheme.typography.headlineMedium.forMoney().copy(color = MaterialTheme.colorScheme.onBackground),
                maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 26.sp),
            )
            Text(stringResource(Res.string.budget_left), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Text(stringResource(Res.string.welcome_example), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The title, shrunk to two lines where it must, and the line under it. A failed restore takes that line's place. */
@Composable
private fun Words(align: TextAlign, hasRing: Boolean, failed: StringResource?) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        BasicText(
            stringResource(Res.string.welcome), Modifier.fillMaxWidth().semantics { heading() },
            style = MaterialTheme.typography.displaySmall.copy(color = MaterialTheme.colorScheme.onBackground, lineHeight = 1.2.em, textAlign = align),
            maxLines = 2, autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 34.sp),
        )
        val line = failed ?: Res.string.welcome_text.takeIf { hasRing } // it asks to press the ring
        if (line != null) Text(
            stringResource(line), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, textAlign = align,
            color = if (failed != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Features(rows: LandingRows) {
    if (rows == LandingRows.None) return
    val full = rows == LandingRows.Full
    val dot = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth()) {
        ListRow(stringResource(Res.string.welcome_limit), if (full) stringResource(Res.string.welcome_limit_text) else null, icon = AppIcons.Budget, dot = dot)
        ListRow(stringResource(Res.string.welcome_places), if (full) stringResource(Res.string.welcome_places_text) else null, icon = AppIcons.Accounts, dot = dot)
        ListRow(stringResource(Res.string.welcome_private), if (full) stringResource(Res.string.welcome_private_text) else null, icon = AppIcons.Lock, dot = dot)
    }
}

/** As wide as the screen on a narrow window, as wide as their words on a wide one. */
@Composable
private fun Actions(wide: Boolean, onSetUp: () -> Unit, onDemo: (() -> Unit)?, onRestore: (() -> Unit)?) {
    val width = if (wide) Modifier else Modifier.fillMaxWidth()
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s), if (wide) Alignment.Start else Alignment.CenterHorizontally) {
        Action(stringResource(Res.string.set_up), onSetUp, width)
        if (onDemo != null) Action(stringResource(Res.string.demo_look), onDemo, width, PressLook.Soft)
        if (onRestore != null) TextButton(onRestore) { Text(stringResource(Res.string.backup_open)) }
    }
}

/** A button whose words go on to a second line with large text or a long translation, and are never cut off. */
@Composable
private fun Action(label: String, onClick: () -> Unit, modifier: Modifier, look: PressLook = PressLook.Solid) {
    PressButton(onClick, modifier, look = look) { color ->
        Text(label, color = color, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}
