@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package dev.eknath.dhanika

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.dhanika.designsystem.DhanikaTheme
import dev.eknath.dhanika.ui.sheet.ClipboardText
import dev.eknath.dhanika.ui.sheet.CodeBox
import dev.eknath.dhanika.ui.sheet.CodeField
import dev.eknath.dhanika.ui.sheet.CodeForm
import java.io.File
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** Paste beside the connection code box, with a made-up clipboard. A real browser's clipboard is not tried here. */
class PasteCodeUiTest {
    private val before = Locale.getDefault()
    private val form = CodeForm()

    @BeforeTest fun english() = Locale.setDefault(Locale.US)

    @AfterTest fun restore() = Locale.setDefault(before)

    private val code get() = form.state.value[CodeField.Code]

    private fun box(clipboard: ClipboardText, width: Int = 390, textSize: Float = 1f, block: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width, 300) {
        setContent {
            val state by form.state.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, textSize)) {
                DhanikaTheme(false) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) { CodeBox(form, state, clipboard) }
                }
            }
        }
        waitForIdle()
        block()
    }

    private fun DesktopComposeUiTest.paste() {
        onNodeWithText("Paste").performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.shot(name: String) {
        val png = Image.makeFromBitmap(onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File("build/shots/$name.png").apply { parentFile.mkdirs() }.writeBytes(png)
    }

    @Test fun onePressPutsTheCopiedCodeInWithoutTheSpacesAroundIt() = box({ it("  made-up-code\n") }) {
        paste()
        assertEquals("made-up-code", code)
        shot("paste-code")
    }

    @Test fun aRefusedOrEmptyClipboardLeavesWhatWasTyped() = box({ it("") }) {
        form.change(CodeField.Code, "typed")
        paste()
        assertEquals("typed", code)
        onNodeWithText("typed").assertIsDisplayed()
    }

    @Test fun aBrowserThatNeverAnswersChangesNothing() = box({ }) {
        paste()
        assertEquals("", code)
    }

    @Test fun bothFitOnANarrowPhoneWithLargeText() = box({ it("made-up-code") }, width = 320, textSize = 2f) {
        onNodeWithText("Paste").assertIsDisplayed()
        shot("paste-code-narrow-large-empty")
        paste()
        onNodeWithText("made-up-code", substring = true).assertIsDisplayed()
        shot("paste-code-narrow-large")
    }
}
