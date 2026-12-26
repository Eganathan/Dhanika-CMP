@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package dev.eknath.dhanika

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import dev.eknath.components.ConfirmAlert
import dev.eknath.dhanika.designsystem.DhanikaTheme
import kotlin.test.assertFalse
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import dev.eknath.dhanika.designsystem.Gallery
import java.io.File
import kotlin.test.Test
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

private val isSwitch = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)

/** The switch rows and the alert in the gallery, pressed as a person would, narrow and wide, light and dark. Pictures go to build/shots. */
class GalleryUiTest {
    private fun gallery(width: Int, height: Int, test: DesktopComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width, height) {
            setContent { Gallery() }
            test()
        }

    private fun DesktopComposeUiTest.photo(name: String) {
        waitForIdle()
        val png = Image.makeFromBitmap(onAllNodes(isRoot()).onLast().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File("build/shots").apply { mkdirs() }.resolve("$name.png").writeBytes(png)
    }

    private fun DesktopComposeUiTest.row(title: String) = onNode(hasText(title) and isSwitch)

    private fun DesktopComposeUiTest.press(text: String) = onNodeWithText(text).performScrollTo().performClick()

    private fun DesktopComposeUiTest.answer(text: String) = onNode(hasText(text) and hasAnyAncestor(isDialog())).performClick()

    @Test fun eachSwitchRowIsOneStopThatSaysOnOrOff() = gallery(390, 844) {
        row("On").assertIsOn()
        row("Off").assertIsOff()
        row("With a note, the same as the first").assertIsOn()
        // The note belongs to the switch's own stop, not to a stop of its own.
        onAllNodes(hasText("A second line", substring = true)).assertCountEquals(1)
        onAllNodes(hasText("A second line", substring = true) and isSwitch).assertCountEquals(1)
        row("On").performScrollTo().performClick()
        row("On").assertIsOff()
        row("With a note, the same as the first").assertIsOff()
        row("Off").performScrollTo().performClick()
        row("Off").assertIsOn()
    }

    @Test fun eachAnswerToTheAlertCountsOnce() = gallery(390, 844) {
        press("Ask before deleting")
        answer("Delete")
        onNodeWithText("Deleted 1, kept 0").assertExists()
        onAllNodes(isDialog()).assertCountEquals(0)
        press("Ask before deleting")
        answer("Keep")
        onNodeWithText("Deleted 1, kept 1").assertExists()
    }

    @Test fun backKeepsAndCountsOnce() {
        val backPress = DirectNavigationEventInput()
        val owner = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(backPress) }
        }
        runDesktopComposeUiTest(390, 844) {
            setContent { CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) { Gallery() } }
            press("Ask before deleting")
            waitForIdle() // the alert must be up before Back can reach it
            runOnUiThread { backPress.backCompleted() }
            waitForIdle()
            onNodeWithText("Deleted 0, kept 1").assertExists()
            onAllNodes(isDialog()).assertCountEquals(0)
        }
    }

    @Test fun bothAnswersCanBeReadWholeAtLargeText() = runDesktopComposeUiTest(360, 640) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f)) {
                DhanikaTheme(false) { ConfirmAlert(true, "Delete this?", "It cannot be brought back.", "Delete everything", "Keep everything", {}, {}) }
            }
        }
        for (answer in listOf("Delete everything", "Keep everything")) {
            val layouts = mutableListOf<TextLayoutResult>()
            onNodeWithText(answer).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val text = layouts.single()
            assertFalse((0 until text.lineCount).any(text::isLineEllipsized), "$answer is cut")
        }
        photo("alert-large-text-answers")
    }

    @Test fun aSwitchInASheetSwitches() = gallery(390, 844) {
        press("Open a sheet")
        row("A switch in a sheet").assertIsOn()
        photo("gallery-sheet-narrow")
        row("A switch in a sheet").performClick()
        row("A switch in a sheet").assertIsOff()
    }

    @Test fun aSheetThatAsksFirstLeavesOnlyWhenTheQuestionSaysSo() = gallery(390, 844) {
        press("Open a sheet that asks first")
        onNodeWithText("Close without asking").performClick()
        onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Test fun pictures() {
        for ((window, width, height) in listOf(Triple("narrow", 390, 844), Triple("wide", 1100, 800))) {
            for (theme in listOf("light", "dark")) gallery(width, height) {
                if (theme == "dark") press("Dark")
                press("Open a long sheet")
                photo("gallery-long-sheet-$window-$theme")
                onNodeWithText("Done").performClick()
                onNodeWithText("Calendar").performScrollTo()
                onNodeWithText("Pick a day in a sheet").performScrollTo()
                photo("gallery-new-parts-$window-$theme")
                // Bringing what comes after into view leaves the whole part above it.
                onNodeWithText("InkChip and Dock").performScrollTo()
                photo("gallery-$window-$theme")
                press("Ask before deleting")
                photo("gallery-alert-$window-$theme")
            }
        }
    }
}
