@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package dev.eknath.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.awt.datatransfer.StringSelection
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.skia.EncodedImageFormat

private val Look = KitStyle(
    page = Color(0xFFF7F2EA), surface = Color(0xFFEDE7DB), raised = Color.White, ink = Color(0xFF1C1A17), quietInk = Color(0xFF6B665C),
    line = Color(0xFFD8D1C3), accent = Color(0xFF0E5A5E), onAccent = Color.White, soft = Color(0xFFDCE9E8), onSoft = Color(0xFF0E5A5E),
    bad = Color(0xFFB3382C), label = TextStyle(fontSize = 14.sp), body = TextStyle(fontSize = 16.sp),
)

/** The field drawn on the desktop, then pressed and typed in as a person would. The clipboard is the test's own. */
class AmountFieldUiTest {
    private var held by mutableStateOf("")
    private var pasting = ""
    private var time = 0L
    private var scene: ImageComposeScene? = null

    private val clipboard = object : Clipboard {
        override suspend fun getClipEntry(): ClipEntry = ClipEntry(StringSelection(pasting))
        override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
        override val nativeClipboard: Any get() = this
    }

    private fun show(value: String = "", marks: NumberMarks = NumberMarks(), lakhs: Boolean = true, decimals: Int = 2, minus: Boolean = false) {
        held = value
        scene = ImageComposeScene(420, 100, Density(1f)) {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                KitTheme(Look) {
                    Column(Modifier.fillMaxSize().background(Look.page).padding(16.dp), Arrangement.spacedBy(12.dp)) {
                        AmountField(
                            "Amount", held, { held = it }, "Done", prefix = "₹", marks = marks, lakhs = lakhs, decimals = decimals,
                            minusLabel = "Below zero".takeIf { minus },
                        )
                    }
                }
            }
        }
        draw()
        press(200f, 46f) // into the field
        key(Key.DirectionDown) // to the end of the line
    }

    @AfterTest fun close() { scene?.close() }

    private fun draw() = repeat(3) { time += 500_000_000; scene!!.render(time) }

    private fun press(x: Float, y: Float) {
        scene!!.sendPointerEvent(PointerEventType.Press, Offset(x, y), button = PointerButton.Primary)
        scene!!.sendPointerEvent(PointerEventType.Release, Offset(x, y), button = PointerButton.Primary)
        draw()
    }

    private fun key(key: Key, char: Char? = null, meta: Boolean = false, shift: Boolean = false) {
        for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) {
            scene!!.sendKeyEvent(KeyEvent(key, type, codePoint = char?.code ?: 0, isMetaPressed = meta, isCtrlPressed = false, isShiftPressed = shift))
        }
        draw()
    }

    // A desktop field takes its characters from the system's "key typed" event, so that is what is sent.
    private fun type(text: String) = text.forEach {
        val typed = java.awt.event.KeyEvent(object : java.awt.Component() {}, java.awt.event.KeyEvent.KEY_TYPED, 0L, 0, 0, it)
        scene!!.sendKeyEvent(KeyEvent(Key.Unknown, KeyEventType.Unknown, codePoint = it.code, nativeEvent = typed))
        draw()
    }
    private fun backspace(times: Int = 1) = repeat(times) { key(Key.Backspace) }
    private fun left(times: Int) = repeat(times) { key(Key.DirectionLeft) }
    private fun right(times: Int) = repeat(times) { key(Key.DirectionRight) }

    private fun paste(text: String) {
        pasting = text
        key(Key.A, meta = true)
        key(Key.V, meta = true)
        repeat(3) { Thread.sleep(100); draw() } // the clipboard is read off the test's thread
    }

    private fun photo(name: String) {
        val folder = File("build/shots").apply { mkdirs() }
        File(folder, "$name.png").writeBytes(scene!!.render(time).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    @Test fun typingThenANineInTheMiddleThenDeletingTwice() {
        show()
        type("125000")
        assertEquals("125000", held)
        left(4) // between 2 and 5
        type("9")
        assertEquals("1295000", held)
        backspace(2)
        assertEquals("15000", held)
        photo("field-cursor-after-1") // the cursor should be after the 1
        type("7")
        assertEquals("175000", held)
    }

    @Test fun theRightArrowStepsOverAGroupingMark() {
        show("125000") // shown as 1,25,000
        left(6)
        right(2)
        type("9")
        assertEquals("1295000", held)
        right(3) // over the second mark
        type("8")
        assertEquals("12950080", held)
    }

    @Test fun shiftAndArrowsSelectAcrossAGroupingMark() {
        show("125000")
        left(6)
        repeat(3) { key(Key.DirectionRight, shift = true) }
        type("7")
        assertEquals("7000", held)
    }

    @Test fun anArrowLeavesASelectionAtItsEnd() {
        show("125000")
        key(Key.A, meta = true)
        right(1)
        type("1")
        assertEquals("1250001", held)
    }

    @Test fun backspaceAndDeleteBesideAGroupingMarkTakeOneDigit() {
        show("125000") // 1,25,000
        left(5) // just before the first mark
        key(Key.Delete)
        assertEquals("15000", held)
        backspace()
        assertEquals("5000", held)
    }

    @Test fun aRefusedKeyLeavesTheNextOneInPlace() {
        show("250.50")
        type("5")
        left(4) // "25|0.50"
        type("a7 ")
        assertEquals("2570.50", held)
    }

    @Test fun otherScriptsDigitsAreTyped() {
        show()
        type("\u0967\u0968\u096B\u0966") // १२५०, as a Hindi keyboard types it
        assertEquals("1250", held)
    }

    @Test fun commaIsTheDecimalMarkAndTheRegionGroups() {
        show(marks = NumberMarks(',', '.'), lakhs = false)
        type("125000,5")
        assertEquals("125000.5", held)
        type("5")
        assertEquals("125000.55", held)
        type("5")
        assertEquals("125000.55", held)
        photo("field-german")
    }

    @Test fun pasteShowsTheResultAtOnce() {
        show("99")
        paste("₹ 1,250.50")
        assertEquals("1250.50", held)
        photo("field-pasted")
        paste("hello")
        assertEquals("1250.50", held)
    }

    @Test fun aTypedMinusGoesBothWays() {
        show("2050", minus = true)
        type("-")
        assertEquals("-2050", held)
        type("-")
        assertEquals("2050", held)
    }

    @Test fun theMinusSwitchWorksAndTypingGoesOn() {
        show("20", minus = true)
        press(374f, 46f) // "±"
        assertEquals("-20", held)
        type("5")
        assertEquals("-205", held)
        photo("field-below-zero")
        press(374f, 46f)
        assertEquals("205", held)
    }

    @Test fun noDecimalsMeansNoDecimalMark() {
        show(decimals = 0, lakhs = false)
        type("12.5,")
        assertEquals("125", held)
    }

    @Test fun aValueChangedFromOutsideReplacesTheText() {
        show("12")
        held = "990"
        draw()
        type("1")
        assertEquals("9901", held)
    }
}
