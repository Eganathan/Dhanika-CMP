package dev.eknath.dhanika.designsystem

import dev.eknath.components.KitStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Warm paper, dark ink and one accent, peacock.
 * The only place with colour values: screens use [androidx.compose.material3.MaterialTheme], widgets use this.
 */
class Palette(
    val paper: Color,
    val panel: Color,
    val raised: Color,
    val ink: Color,
    val quietInk: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val good: Color,
    val bad: Color,
    val onBad: Color,
) {
    companion object {
        /** For things that are told apart by colour on both light and dark paper, such as cards. */
        val Inks = listOf(0xFF2F7352, 0xFF0E5A5E, 0xFF8A5714, 0xFFB5701C, 0xFF4C4A8C, 0xFF4A423A, 0xFFA83A1C).map(::Color)

        val Light = Palette(
            paper = Color(0xFFFAF7F0),
            panel = Color(0xFFF2EDE1),
            raised = Color(0xFFFFFDF8),
            ink = Color(0xFF1E1C19),
            quietInk = Color(0xFF635D53),
            line = Color(0xFFDCD5C6),
            accent = Color(0xFF0E5A5E),
            onAccent = Color(0xFFFFFFFF),
            accentSoft = Color(0xFFD3E6E3),
            onAccentSoft = Color(0xFF0A3F42),
            good = Color(0xFF2B6640),
            bad = Color(0xFFA83A1C),
            onBad = Color(0xFFFFFFFF),
        )
        val Dark = Palette(
            paper = Color(0xFF151412),
            panel = Color(0xFF1F1D1A),
            raised = Color(0xFF292622),
            ink = Color(0xFFEDE8DE),
            quietInk = Color(0xFFADA598),
            line = Color(0xFF3B3731),
            accent = Color(0xFF8CCFCB),
            onAccent = Color(0xFF06302F),
            accentSoft = Color(0xFF1D4443),
            onAccentSoft = Color(0xFFC6EAE7),
            good = Color(0xFF9BD0A6),
            bad = Color(0xFFF0A48B),
            onBad = Color(0xFF4A1505),
        )
    }
}

internal fun Palette.toScheme(dark: Boolean): ColorScheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = accent, onPrimary = onAccent, primaryContainer = accentSoft, onPrimaryContainer = onAccentSoft,
    secondary = accent, onSecondary = onAccent, secondaryContainer = accentSoft, onSecondaryContainer = onAccentSoft,
    tertiary = good, onTertiary = paper,
    background = paper, onBackground = ink, surface = paper, onSurface = ink,
    surfaceVariant = panel, onSurfaceVariant = quietInk, surfaceTint = accent,
    surfaceContainerLowest = raised, surfaceContainerLow = panel, surfaceContainer = panel,
    surfaceContainerHigh = panel, surfaceContainerHighest = raised,
    error = bad, onError = onBad, outline = quietInk, outlineVariant = line,
    inverseSurface = ink, inverseOnSurface = paper, inversePrimary = accentSoft,
)

/** The same colours for our own components. */
internal fun Palette.toKit(label: TextStyle, body: TextStyle, title: TextStyle, note: TextStyle, caption: TextStyle, heading: TextStyle) = KitStyle(
    page = paper, surface = panel, raised = raised, ink = ink, quietInk = quietInk, line = line,
    accent = accent, onAccent = onAccent, soft = accentSoft, onSoft = onAccentSoft, bad = bad, label = label, body = body, title = title, note = note, caption = caption, heading = heading,
)
