@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package dev.eknath.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

private val Plain = KitStyle(
    page = Color.White, surface = Color.White, raised = Color.White, ink = Color.Black, quietInk = Color.Gray, line = Color.Gray,
    accent = Color.Black, onAccent = Color.White, soft = Color.LightGray, onSoft = Color.Black, bad = Color.Red,
    label = TextStyle(fontSize = 14.sp), body = TextStyle(fontSize = 16.sp),
)

private val Money = TextStyle(fontSize = 40.sp, color = Color.Black)

/** Points left, and would be turned round in a right to left layout. */
private val Back = ImageVector.Builder("back", 24.dp, 24.dp, 24f, 24f, autoMirror = true)
    .apply { path(fill = SolidColor(Color.Black)) { moveTo(2f, 12f); lineTo(14f, 2f); lineTo(14f, 22f); close() } }.build()

/** Numbers in a right to left layout, drawn on the desktop. Pictures go to build/shots. */
class RightToLeftUiTest {
    private var time = 0L
    private var scene: ImageComposeScene? = null

    private fun show(direction: LayoutDirection, content: @Composable () -> Unit) {
        scene?.close()
        scene = ImageComposeScene(360, 320, Density(1f)) {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                KitTheme(Plain) { Column(Modifier.fillMaxSize().background(Color.White)) { content() } }
            }
        }
        draw()
    }

    @AfterTest fun close() { scene?.close() }

    private fun draw(): Image {
        repeat(3) { time += 500_000_000; scene!!.render(time) }
        return scene!!.render(time)
    }

    private fun photo(name: String) {
        File("build/shots").mkdirs()
        File("build/shots/$name.png").writeBytes(draw().encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    private fun press(x: Float, y: Float) {
        scene!!.sendPointerEvent(PointerEventType.Press, Offset(x, y), button = PointerButton.Primary)
        scene!!.sendPointerEvent(PointerEventType.Release, Offset(x, y), button = PointerButton.Primary)
        draw()
    }

    /** What is drawn: the box around everything that isn't white, its pixels row by row, and where it starts. */
    private class Ink(val left: Int, val right: Int, val width: Int, val pixels: List<Color>)

    private fun ink(wanted: (Color) -> Boolean = { it != Color.White }): Ink {
        val map = draw().toComposeImageBitmap().toPixelMap()
        val columns = (0 until map.width).filter { x -> (0 until map.height).any { wanted(map[x, it]) } }
        val rows = (0 until map.height).filter { y -> (0 until map.width).any { wanted(map[it, y]) } }
        val pixels = (rows.first()..rows.last()).flatMap { y -> (columns.first()..columns.last()).map { x -> map[x, y] } }
        return Ink(columns.first(), columns.last(), columns.last() - columns.first() + 1, pixels)
    }

    private fun drawn(direction: LayoutDirection, content: @Composable () -> Unit): Ink {
        show(direction, content)
        return ink()
    }

    /** [text] rolls into the same picture as [expected] read left to right, and the layout still puts it at the start. */
    private fun assertReads(text: String, expected: List<String>, photo: String) {
        val wanted = drawn(LayoutDirection.Ltr) { Row { expected.forEach { BasicText(it, style = Money) } } }
        for (direction in LayoutDirection.entries) {
            val rolled = drawn(direction) { RollingNumber(text, Money) }
            photo("$photo-${direction.name.lowercase()}")
            assertEquals(wanted.width, rolled.width, "$text in $direction")
            assertTrue(wanted.pixels == rolled.pixels, "$text in $direction doesn't read ${expected.joinToString(" ")}")
            if (direction == LayoutDirection.Rtl) assertTrue(rolled.right > 340, "$text should be on the right") else assertTrue(rolled.left < 20, "$text should be on the left")
        }
    }

    private fun each(text: String) = text.map { it.toString() }

    @Test fun theKeysRunLeftToRight() {
        for (direction in LayoutDirection.entries) {
            var value by mutableStateOf("")
            var height = 0
            show(direction) { AmountPad(value, { value = it }, Back, "Delete", Modifier.onSizeChanged { height = it.height }) }
            fun key(column: Int, row: Int) = press(column * 120 + 60f, (row + 0.5f) * height / 4)
            key(1, 0); key(1, 1); key(1, 3) // where 2, 5 and 0 are
            assertEquals("250", value, "$direction")
            key(0, 0); key(2, 2) // 1 and 9
            assertEquals("25019", value, "$direction")
            key(2, 3) // delete
            assertEquals("2501", value, "$direction")
        }
    }

    /** The whole pad, the arrow on the delete key too. */
    @Test fun theKeysLookTheSameBothWays() {
        val pads = LayoutDirection.entries.map { direction ->
            drawn(direction) { AmountPad("", {}, Back, "Delete") }.also { photo("pad-${direction.name.lowercase()}") }
        }
        assertEquals(pads[0].left, pads[1].left)
        assertTrue(pads[0].pixels == pads[1].pixels, "the pad is mirrored")
    }

    @Test fun aRollingNumberReadsLeftToRight() {
        assertReads("950", each("950"), "rolling-plain")
        assertReads("2026", each("2026"), "rolling-year")
    }

    @Test fun theSignAndTheMinusStayInFront() {
        assertReads("-₹1,250.50", each("-₹1,250.50"), "rolling-rupees")
        assertReads("+CHF 1.250", each("+CHF 1.250"), "rolling-francs")
    }

    /** As a line of text puts it, with its letters joined and in their own order. */
    @Test fun anArabicSignComesAfterTheNumber() {
        val line = buildAnnotatedString {
            withStyle(SpanStyle(color = Color.Red)) { append("د.إ") }
            append("950")
        }
        for (direction in LayoutDirection.entries) {
            show(direction) { Box { BasicText(line, style = Money) } }
            val sign = ink { it.red > 0.6f && it.green < 0.4f }
            val number = ink { it.red < 0.4f }
            assertTrue(sign.left > number.right, "a line of text in $direction")
        }
        assertReads("د.إ950", each("950") + "د.إ", "rolling-dirhams")
        assertReads("-د.إ1,250", each("-1,250") + "د.إ", "rolling-dirhams-below")
    }
}
