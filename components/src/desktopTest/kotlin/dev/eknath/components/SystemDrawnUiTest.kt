@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package dev.eknath.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

private val kit = KitStyle(
    page = Color.White, surface = Color.LightGray, raised = Color.White, ink = Color.Black, quietInk = Color.DarkGray,
    line = Color.Gray, accent = Color.Blue, onAccent = Color.White, soft = Color.LightGray, onSoft = Color.Black,
    bad = Color.Red, label = TextStyle.Default, body = TextStyle.Default,
)

/** Stands in for the system's controls, and remembers what they were told. */
private class Fake : NativeControls {
    var sheets = 0
    var open: Boolean? = null
    var inside = 0
    var close: () -> Unit = {}
    var may: () -> Boolean = { true }
    var day: LocalDate? = null
    var pick: (LocalDate) -> Unit = {}
    var menu: Triple<String, List<String>, Int>? = null
    var choose: (Int) -> Unit = {}

    @Composable override fun Switch(on: Boolean, onChange: (Boolean) -> Unit) {}

    @Composable override fun Alert(title: String, text: String, confirm: String, dismiss: String, onConfirm: () -> Unit, onClose: () -> Unit) {}

    @Composable override fun Sheet(open: Boolean, onClose: () -> Unit, mayClose: () -> Boolean, content: @Composable ColumnScope.() -> Unit) {
        SideEffect {
            this.open = open
            close = onClose
            may = mayClose
        }
        DisposableEffect(Unit) {
            sheets++
            onDispose { sheets-- }
        }
        Column(content = content)
    }

    @Composable override fun Calendar(chosen: LocalDate?, today: LocalDate, onPick: (LocalDate) -> Unit, modifier: Modifier) {
        SideEffect {
            day = chosen
            pick = onPick
        }
    }

    @Composable override fun Menu(title: String, names: List<String>, chosen: Int, onChoose: (Int) -> Unit, modifier: Modifier) {
        SideEffect {
            menu = Triple(title, names, chosen)
            choose = onChoose
        }
    }
}

/** The sheet, the calendar and the choice menu, as they are wired to a system's controls and as they look without. */
class SystemDrawnUiTest {
    private val fake = Fake()
    private var scene: ImageComposeScene? = null
    private var time = 0L

    @AfterTest fun close() { scene?.close() }

    private fun show(system: NativeControls?, content: @Composable () -> Unit) {
        scene = ImageComposeScene(360, 640, Density(1f)) {
            KitTheme(kit) { CompositionLocalProvider(LocalNative provides system) { Column(Modifier.fillMaxSize().padding(16.dp)) { content() } } }
        }
        draw()
    }

    private fun draw(frames: Int = 6) = repeat(frames) { time += 250_000_000; scene!!.render(time) }

    private fun press(x: Float, y: Float) {
        scene!!.sendPointerEvent(PointerEventType.Press, Offset(x, y), button = PointerButton.Primary)
        scene!!.sendPointerEvent(PointerEventType.Release, Offset(x, y), button = PointerButton.Primary)
        draw()
    }

    @Test fun aSystemSheetIsToldItIsClosingAndIsKeptWhileItLeaves() {
        var open by mutableStateOf(false)
        var closed = 0
        show(fake) { SheetWhile(open) { Sheet({ open = false; closed++ }) { SideEffect { fake.inside++ }; BasicText("Inside") } } }
        assertEquals(0, fake.sheets)
        open = true; draw()
        assertEquals(1 to true, fake.sheets to fake.open)
        open = false
        scene!!.render(time)
        time += 16_000_000
        scene!!.render(time)
        assertEquals(1 to false, fake.sheets to fake.open) // still there, so that the system can take it away
        draw()
        assertEquals(0 to 0, fake.sheets to closed)
    }

    @Test fun aSystemSheetAsksBeforeItGoesAndTellsItsCaller() {
        var closed = 0
        var allows = false
        show(fake) { SheetWhile(true) { Sheet({ closed++ }, mayClose = { allows }) { BasicText("Inside") } } }
        assertEquals(false, fake.may())
        allows = true
        assertEquals(true, fake.may())
        fake.close()
        assertEquals(1, closed)
    }

    @Test fun aSystemCalendarTakesAndGivesTheDayItself() {
        var day by mutableStateOf<LocalDate?>(null)
        val words = CalendarWords(List(12) { "$it" }, List(7) { "$it" }, { "$it" }, "", "", "", blank(), blank())
        show(fake) { Calendar(day, LocalDate(2026, 12, 26), words, { day = it }) }
        assertEquals(null, fake.day)
        fake.pick(LocalDate(2028, 2, 29)); draw()
        assertEquals(LocalDate(2028, 2, 29), fake.day)
    }

    @Test fun aSystemMenuGetsTheNamesAndGivesBackTheValue() {
        var chosen by mutableStateOf<Long?>(null)
        show(fake) { ChoiceMenu(listOf(7L to "Cash", 9L to "Bank"), chosen, { chosen = it }, "Account") }
        assertEquals(Triple("Account", listOf("Cash", "Bank"), -1), fake.menu)
        fake.choose(1); draw()
        assertEquals(9L, chosen)
        assertEquals(1, fake.menu?.third)
    }

    @Test fun withoutASystemMenuEachOptionIsAChip() {
        var chosen by mutableStateOf<Int?>(null)
        show(null) { ChoiceMenu(listOf(1 to "Cash", 2 to "Bank"), chosen, { chosen = it }, "Account") }
        press(40f, 40f) // the first chip
        assertEquals(1, chosen)
    }

    @Test fun aChoiceMenuWithoutOptionsDrawsNothingAndDoesNotFail() {
        show(null) { ChoiceMenu(emptyList<Pair<Int, String>>(), null, {}, "Account") }
        show(fake) { ChoiceMenu(emptyList<Pair<Int, String>>(), null, {}, "Account") }
        assertEquals(-1, fake.menu?.third)
    }

    private fun blank() = ImageVector.Builder(defaultWidth = 1.dp, defaultHeight = 1.dp, viewportWidth = 1f, viewportHeight = 1f).build()
}
