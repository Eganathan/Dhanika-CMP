@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package dev.eknath.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.skia.EncodedImageFormat

private fun look(dark: Boolean) = KitStyle(
    page = if (dark) Color(0xFF151412) else Color(0xFFFAF7F0), surface = if (dark) Color(0xFF1F1D1A) else Color(0xFFF2EDE1),
    raised = if (dark) Color(0xFF292622) else Color(0xFFFFFDF8), ink = if (dark) Color(0xFFEDE8DE) else Color(0xFF1E1C19),
    quietInk = if (dark) Color(0xFFADA598) else Color(0xFF635D53), line = if (dark) Color(0xFF3B3731) else Color(0xFFDCD5C6),
    accent = if (dark) Color(0xFF8CCFCB) else Color(0xFF0E5A5E), onAccent = if (dark) Color(0xFF06302F) else Color.White,
    soft = if (dark) Color(0xFF1D4443) else Color(0xFFD3E6E3), onSoft = if (dark) Color(0xFFC6EAE7) else Color(0xFF0A3F42),
    bad = if (dark) Color(0xFFF0A48B) else Color(0xFFA83A1C), label = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    body = TextStyle(fontSize = 16.sp), note = TextStyle(fontSize = 14.sp), heading = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
)

/** [SwitchRow] and [ConfirmAlert] drawn on the desktop, then pressed as a person would. Pictures go to build/shots. */
class AskingUiTest {
    private var on by mutableStateOf(false)
    private var asks by mutableStateOf(false)
    private var confirmed = 0
    private var closed = 0
    private var time = 0L
    private var scene: ImageComposeScene? = null
    private var name = "Reminders"
    private var title = "Delete this?"
    private var text = "It cannot be brought back."
    private var confirm = "Delete"
    private var dismiss = "Keep"

    private fun show(width: Int = 360, height: Int = 640, dark: Boolean = false, fontScale: Float = 1f) {
        scene?.close()
        scene = ImageComposeScene(width, height, Density(1f, fontScale)) {
            KitTheme(look(dark)) {
                Column(Modifier.fillMaxSize().background(LocalKit.current.page).padding(16.dp)) {
                    SwitchRow(name, on, { on = it })
                    SwitchRow("With a note", !on, { on = !it }, note = "A second line, which wraps when the text is large or the window is narrow.")
                    ConfirmAlert(
                        asks, title, text, confirm, dismiss,
                        onConfirm = { asks = false; confirmed++ }, onClose = { asks = false; closed++ },
                    )
                }
            }
        }
        draw()
    }

    @AfterTest fun close() { scene?.close() }

    private fun draw() = repeat(6) { time += 500_000_000; scene!!.render(time) }

    private fun press(x: Float, y: Float) {
        scene!!.sendPointerEvent(PointerEventType.Press, Offset(x, y), button = PointerButton.Primary)
        scene!!.sendPointerEvent(PointerEventType.Release, Offset(x, y), button = PointerButton.Primary)
        draw()
    }

    private fun photo(name: String) {
        val folder = File("build/shots").apply { mkdirs() }
        File(folder, "$name.png").writeBytes(scene!!.render(time).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    @Test fun aPressAnywhereOnTheRowSwitchesIt() {
        show()
        press(40f, 40f) // on the words
        assertEquals(true, on)
        press(320f, 40f) // on the switch
        assertEquals(false, on)
    }

    @Test fun eachAnswerIsHeardOnce() {
        show()
        asks = true; draw()
        photo("alert-narrow")
        press(92f, 588f) // the red word
        assertEquals(1 to 0, confirmed to closed)
        asks = true; draw()
        press(262f, 588f) // the filled button
        assertEquals(1 to 1, confirmed to closed)
        asks = true; draw()
        press(180f, 20f) // outside the sheet
        assertEquals(1 to 2, confirmed to closed)
    }

    /** A press with one frame after it, so that the sheet is still on its way out. */
    private fun quickPress(x: Float, y: Float) {
        scene!!.sendPointerEvent(PointerEventType.Press, Offset(x, y), button = PointerButton.Primary)
        scene!!.sendPointerEvent(PointerEventType.Release, Offset(x, y), button = PointerButton.Primary)
        time += 16_000_000
        scene!!.render(time)
    }

    @Test fun aSecondPressWhileTheAlertLeavesIsNotHeard() {
        show()
        asks = true; draw()
        quickPress(92f, 588f) // the red word
        quickPress(92f, 588f)
        quickPress(262f, 588f) // and the other button
        draw()
        assertEquals(1 to 0, confirmed to closed)
    }

    @Test fun veryLongWordsLeaveBothButtonsInReach() {
        title = "Delete the account that has a very long name, ".repeat(4)
        text = "Everything in it goes too, and it cannot be brought back. ".repeat(60)
        show()
        asks = true; draw()
        photo("alert-very-long")
        press(92f, 588f)
        assertEquals(1 to 0, confirmed to closed)
        asks = true; draw()
        press(262f, 588f)
        assertEquals(1 to 1, confirmed to closed)
    }

    @Test fun emptyWordsStillWork() {
        name = ""; title = ""; text = ""; confirm = ""; dismiss = ""
        show()
        press(40f, 40f)
        assertEquals(true, on)
        asks = true; draw()
        photo("alert-empty")
        press(180f, 20f) // outside
        assertEquals(0 to 1, confirmed to closed)
    }

    @Test fun aVeryLongSettingAtLargeTextStillSwitches() {
        name = "Remind me about every payment that is coming up, the day before it is due. ".repeat(2) + "a".repeat(80)
        show(fontScale = 2f)
        photo("switch-very-long")
        press(330f, 100f)
        assertEquals(true, on)
    }

    @Test fun longerAnswersAtLargeText() {
        confirm = "Delete everything"; dismiss = "Keep everything"
        show(fontScale = 2f)
        asks = true; draw()
        photo("alert-large-text-long-answers")
    }

    @Test fun picturesLightAndDarkNarrowWideAndLargeText() {
        for (dark in listOf(false, true)) for ((window, width) in listOf("narrow" to 360, "wide" to 900)) {
            on = true
            asks = false
            show(width, dark = dark)
            val theme = if (dark) "dark" else "light"
            photo("switch-$window-$theme")
            asks = true; draw()
            photo("alert-$window-$theme")
        }
        asks = false
        show(dark = false, fontScale = 2f)
        photo("switch-large-text")
        asks = true; draw()
        photo("alert-large-text")
    }
}
