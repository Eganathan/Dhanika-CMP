@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package dev.eknath.dhanika

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import dev.eknath.components.SheetWhile
import dev.eknath.dhanika.designsystem.DhanikaTheme
import dev.eknath.dhanika.ui.SafetySheet
import dev.eknath.dhanika.ui.TagSheet
import java.io.File
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

private const val TITLE = "Add tag"
private const val ASKS = "Leave without saving?"
private const val LOST = "What you typed will be lost."
private const val STAY = "Keep editing"
private const val LEAVE = "Leave"

/** A short form in its sheet: pressed outside, dragged down and left with Back. Narrow, so the sheet can be dragged. */
class FormSheetUiTest {
    private val before = Locale.getDefault()
    private var closed = false
    private val backPress = DirectNavigationEventInput()

    @BeforeTest fun english() = Locale.setDefault(Locale.US)

    @AfterTest fun restore() = Locale.setDefault(before)

    private fun sheet(content: @Composable (onClose: () -> Unit) -> Unit = { TagSheet(onAdd = {}, onClose = it) }, block: DesktopComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(390, 800) {
            var open by mutableStateOf(true)
            val owner = object : NavigationEventDispatcherOwner {
                override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(backPress) }
            }
            setContent {
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                    DhanikaTheme(false) {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { SheetWhile(open) { content { closed = true; open = false } } }
                    }
                }
            }
            waitForIdle()
            block()
        }

    private fun DesktopComposeUiTest.top() = onAllNodes(isRoot()).onLast()

    private fun DesktopComposeUiTest.write(text: String) {
        onNode(hasSetTextAction()).performTextInput(text)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.pressOutside() {
        top().performMouseInput { click(Offset(5f, 5f)) }
        waitForIdle()
    }

    /** Back, as a phone sends it. */
    private fun DesktopComposeUiTest.back() {
        runOnUiThread { backPress.backCompleted() }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.titleAt() = onNodeWithText(TITLE).fetchSemanticsNode().positionInRoot.y

    /** Takes the handle, which is just above the title, and pulls it down. */
    private fun DesktopComposeUiTest.dragDown() {
        val title = onNodeWithText(TITLE).fetchSemanticsNode().boundsInRoot
        val handle = Offset(195f, title.top - 18)
        top().performMouseInput {
            moveTo(handle)
            press()
            repeat(10) { moveBy(Offset(0f, 30f), delayMillis = 50) }
            release()
        }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.picture(name: String) {
        val png = Image.makeFromBitmap(top().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File("build/shots/$name.png").apply { parentFile.mkdirs() }.writeBytes(png)
    }

    private fun DesktopComposeUiTest.assertAsked() {
        onNodeWithText(ASKS).assertExists()
        onNodeWithText(LOST).assertExists()
        assertFalse(closed)
    }

    private fun DesktopComposeUiTest.assertClosedWithoutAsking() {
        onNodeWithText(ASKS).assertDoesNotExist()
        onNodeWithText(TITLE).assertDoesNotExist()
        assertTrue(closed)
    }

    @Test fun anUntouchedFormClosesOnAPressOutside() = sheet { pressOutside(); assertClosedWithoutAsking() }

    @Test fun anUntouchedFormClosesOnBack() = sheet { back(); assertClosedWithoutAsking() }

    @Test fun aChangedFormAsksOnBack() = sheet {
        write("Goa")
        back()
        assertAsked()
        back() // away from the question, to the form again
        onNodeWithText(ASKS).assertDoesNotExist()
        onNode(hasSetTextAction()).assertTextContains("Goa")
        assertFalse(closed)
    }

    @Test fun anUntouchedFormClosesWhenDraggedDown() = sheet { dragDown(); assertClosedWithoutAsking() }

    @Test fun typingThatWasTakenBackIsNothingToLose() = sheet {
        write("Goa")
        onNode(hasSetTextAction()).performTextClearance()
        waitForIdle()
        pressOutside()
        assertClosedWithoutAsking()
    }

    @Test fun aChangedFormAsksOnAPressOutsideAndKeepsWhatWasTyped() = sheet {
        write("Goa")
        pressOutside()
        assertAsked()
        picture("form-asks")
        onNodeWithText(STAY).performClick()
        waitForIdle()
        onNodeWithText(ASKS).assertDoesNotExist()
        onNode(hasSetTextAction()).assertTextContains("Goa")
        assertFalse(closed)
        pressOutside() // and it asks again
        assertAsked()
    }

    @Test fun aChangedFormDraggedDownAsksAndSpringsBack() = sheet {
        write("Goa")
        val where = titleAt()
        dragDown()
        assertAsked()
        assertEquals(where, titleAt())
        onNodeWithText(STAY).performClick()
        waitForIdle()
        assertEquals(where, titleAt())
        picture("form-kept-after-drag")
        dragDown() // the handle is still there
        assertAsked()
    }

    @Test fun leavingClosesAndLosesIt() = sheet {
        write("Goa")
        pressOutside()
        onNodeWithText(LEAVE).performClick()
        waitForIdle()
        assertClosedWithoutAsking()
    }

    @Test fun cancelClosesAChangedFormAtOnce() = sheet {
        write("Goa")
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertClosedWithoutAsking()
    }

    @Test fun aChoiceIsAChangeToo() = sheet({ SafetySheet(6, onSave = {}, onClose = it) }) {
        onNodeWithText("12").performClick()
        waitForIdle()
        pressOutside()
        assertAsked()
    }
}
