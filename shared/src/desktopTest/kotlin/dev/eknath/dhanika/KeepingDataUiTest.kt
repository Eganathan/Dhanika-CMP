@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package dev.eknath.dhanika

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import dev.eknath.dhanika.designsystem.DhanikaTheme
import dev.eknath.dhanika.ui.data.BackupPart
import java.io.File
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

private const val WARNING = "This browser may clear"

/** What the backup screen says about data that can be cleared. Only a browser that didn't agree to keep it gets the words. */
class KeepingDataUiTest {
    private val before = Locale.getDefault()

    @BeforeTest fun english() = Locale.setDefault(Locale.US)

    @AfterTest fun restore() = Locale.setDefault(before)

    private fun backup(mayClear: Boolean, width: Int = 390, block: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width, 500) {
        setContent { DhanikaTheme(false) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { BackupPart(mayClear, onSave = {}, onOpen = {}) } } }
        waitForIdle()
        block()
    }

    @Test fun aBrowserThatDidNotAgreeIsNamed() = named(width = 390, "backup-may-clear")

    @Test fun inAWideWindowToo() = named(width = 1100, "backup-may-clear-wide")

    private fun named(width: Int, shot: String) = backup(mayClear = true, width) {
        onNodeWithText(WARNING, substring = true).assertExists()
        val png = Image.makeFromBitmap(onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File("build/shots/$shot.png").apply { parentFile.mkdirs() }.writeBytes(png)
    }

    @Test fun otherwiseNothingIsSaid() = backup(mayClear = false) {
        onNodeWithText("Save a backup").assertExists()
        onNodeWithText(WARNING, substring = true).assertDoesNotExist()
    }
}
