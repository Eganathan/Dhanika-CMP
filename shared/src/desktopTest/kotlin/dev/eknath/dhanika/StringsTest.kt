package dev.eknath.dhanika

import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.help_sheet_text
import dhanika.shared.generated.resources.your_data_text
import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString

/** What the string files hold is what people read. */
class StringsTest {
    @Test fun frenchShowsAPlainApostrophe() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.FRANCE)
        try {
            runBlocking {
                listOf(Res.string.your_data_text, Res.string.help_sheet_text).forEach {
                    val text = getString(it)
                    assertContains(text, "'")
                    assertFalse('\\' in text, text)
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    /** The resources take an escaped quote as two characters, so the backslash would show. */
    @Test fun noLanguageEscapesAQuote() {
        val files = File("src/commonMain/composeResources").listFiles { it -> it.name.startsWith("values") }!!.map { File(it, "strings.xml") }
        assertEquals(10, files.size)
        val escaped = files.flatMap { file -> file.readLines().filter { "\\'" in it || "\\\"" in it }.map { "${file.parentFile.name}: ${it.trim()}" } }
        assertEquals(emptyList(), escaped)
    }
}
