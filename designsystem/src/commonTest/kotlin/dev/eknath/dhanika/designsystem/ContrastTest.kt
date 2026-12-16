package dev.eknath.dhanika.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals

/** Text needs 4.5 to 1 and the outline of a control 3 to 1, see WCAG 2.2, 1.4.3 and 1.4.11. */
class ContrastTest {
    private fun contrast(a: Color, b: Color) = listOf(a.luminance() + 0.05f, b.luminance() + 0.05f).sorted().let { (low, high) -> high / low }

    private fun tooWeak(p: Palette): List<String> {
        val pages = listOf("paper" to p.paper, "panel" to p.panel, "raised" to p.raised)
        val words = listOf("ink" to p.ink, "quietInk" to p.quietInk, "accent" to p.accent, "good" to p.good, "bad" to p.bad)
        val pairs = words.flatMap { word -> pages.map { word to it } } +
            listOf(("onAccent" to p.onAccent) to ("accent" to p.accent), ("onAccentSoft" to p.onAccentSoft) to ("accentSoft" to p.accentSoft), ("onBad" to p.onBad) to ("bad" to p.bad))
        return pairs.filter { (word, page) -> contrast(word.second, page.second) < 4.5f }.map { (word, page) -> "${word.first} on ${page.first}: ${contrast(word.second, page.second)}" }
    }

    @Test fun everyWordCanBeReadInLight() = assertEquals(emptyList(), tooWeak(Palette.Light))
    @Test fun everyWordCanBeReadInDark() = assertEquals(emptyList(), tooWeak(Palette.Dark))
}
