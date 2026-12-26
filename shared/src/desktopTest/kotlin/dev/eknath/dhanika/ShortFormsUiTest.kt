@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package dev.eknath.dhanika

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runDesktopComposeUiTest
import dev.eknath.components.SheetWhile
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.data.Budget
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.designsystem.DhanikaTheme
import dev.eknath.dhanika.ui.BalanceSheet
import dev.eknath.dhanika.ui.EditTagSheet
import dev.eknath.dhanika.ui.LimitSheet
import dev.eknath.dhanika.ui.SafetySheet
import dev.eknath.dhanika.ui.TagSheet
import dev.eknath.dhanika.ui.accounts.AccountSheet
import dev.eknath.dhanika.ui.budget.BudgetSheet
import dev.eknath.dhanika.ui.categories.CategorySheet
import java.io.File
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

private const val ASKS = "Leave without saving?"

private typealias Form = @Composable (onClose: () -> Unit) -> Unit

/** Every short form, and the presses and pulls that [FormSheetUiTest] doesn't try. */
class ShortFormsUiTest {
    private val before = Locale.getDefault()
    private var closed = false

    @AfterTest fun restore() = Locale.setDefault(before)

    /** Each short form, filled with what is already saved, so nothing in it counts as typed just by showing it. */
    private val forms: Map<String, Form> = mapOf(
        "no limit yet" to { close -> LimitSheet("Limit", null, key = 1, onSave = {}, onClose = close) },
        "a limit" to { close -> LimitSheet("Limit", 1_25_000_50, key = 2, onSave = {}, onClose = close) },
        "the safety net" to { close -> SafetySheet(6, onSave = {}, onClose = close) },
        "a new tag" to { close -> TagSheet(onAdd = {}, onClose = close) },
        "a tag" to { close -> EditTagSheet("Goa", listOf("Gift"), onSave = {}, onDelete = {}, onClose = close) },
        "an overpaid card" to { close ->
            BalanceSheet(AccountBalance(Account(name = "Card", type = AccountType.Card, openingMinor = 2_000_10), paidInMinor = 0), onSave = {}, onClose = close)
        },
        "a new category" to { close -> CategorySheet(null, onSave = {}, onClose = close, limits = true) },
        "a category" to { close -> CategorySheet(Category(1, "Food", EntryKind.Expense, 0, limitMinor = 8_000_50), onSave = {}, onClose = close, limits = true) },
        "a new budget" to { close -> BudgetSheet(null, emptyList(), onSave = {}, onClose = close) },
        "a budget" to { close -> BudgetSheet(Budget(id = 2, name = "Trip", limitMinor = 900_50), emptyList(), onSave = {}, onClose = close) },
        "a new account" to { close -> AccountSheet(null, AccountType.Bank, "", onSave = {}, onClose = close) },
        "an account below zero" to { close -> AccountSheet(Account(3, "Bank", AccountType.Bank, openingMinor = -1_250_50), AccountType.Bank, "", onSave = {}, onClose = close) },
    )

    private fun sheet(form: Form = forms.getValue("a new tag"), width: Int = 390, block: DesktopComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width, 800) {
            var open by mutableStateOf(true)
            closed = false
            setContent {
                DhanikaTheme(false) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { SheetWhile(open) { form { closed = true; open = false } } }
                }
            }
            waitForIdle()
            block()
        }

    private fun DesktopComposeUiTest.top() = onAllNodes(isRoot()).onLast()

    private fun DesktopComposeUiTest.fields() = onAllNodes(hasSetTextAction())

    private fun DesktopComposeUiTest.pressOutside() {
        top().performMouseInput { click(Offset(5f, 5f)) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.write(text: String) {
        fields()[0].performTextInput(text)
        waitForIdle()
    }

    /** Also where the region writes a decimal comma, and after going into each field without typing. */
    @Test fun everyShortFormClosesAtOnceWhileUntouched() {
        listOf(Locale.US, Locale.GERMANY).forEach { region ->
            Locale.setDefault(Locale.Builder().setLanguage("en").setRegion(region.country).build())
            forms.forEach { (name, form) ->
                sheet(form) {
                    repeat(fields().fetchSemanticsNodes().size) { fields()[it].performClick() }
                    waitForIdle()
                    pressOutside()
                    onNodeWithText(ASKS).assertDoesNotExist()
                    assertTrue(closed, "$name in ${region.country}")
                }
            }
        }
    }

    @Test fun everyShortFormWithAFieldAsksOnceSomethingIsTyped() {
        Locale.setDefault(Locale.US)
        forms.filterKeys { it != "the safety net" }.forEach { (name, form) ->
            sheet(form) {
                fields()[0].performTextReplacement("7") // a filled amount has no room for another decimal
                waitForIdle()
                pressOutside()
                onNodeWithText(ASKS).assertExists(name)
                assertFalse(closed, name)
            }
        }
    }

    /** Less than the distance that closes, and slowly, so it isn't a flick either. */
    @Test fun aShortPullSpringsBackWithoutAQuestion() {
        Locale.setDefault(Locale.US)
        sheet {
            write("Goa")
            fun titleAt() = onNodeWithText("Add tag").fetchSemanticsNode().positionInRoot.y
            val where = titleAt()
            val handle = Offset(195f, onNodeWithText("Add tag").fetchSemanticsNode().boundsInRoot.top - 18)
            top().performMouseInput {
                moveTo(handle)
                press()
                repeat(4) { moveBy(Offset(0f, 10f), delayMillis = 300) }
                release()
            }
            waitForIdle()
            onNodeWithText(ASKS).assertDoesNotExist()
            assertEquals(where, titleAt())
            assertFalse(closed)
        }
    }

    @Test fun inAWideWindowAPressOutsideAsksToo() {
        Locale.setDefault(Locale.US)
        sheet(width = 1100) {
            write("Goa")
            pressOutside()
            onNodeWithText(ASKS).assertExists()
            assertFalse(closed)
            val png = Image.makeFromBitmap(top().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
            File("build/shots/form-asks-wide.png").apply { parentFile.mkdirs() }.writeBytes(png)
        }
    }

    /** The second press is outside the question, which only puts the question away. */
    @Test fun pressingOutsideTwiceKeepsTheForm() {
        Locale.setDefault(Locale.US)
        sheet {
            write("Goa")
            pressOutside()
            pressOutside()
            onNodeWithText(ASKS).assertDoesNotExist()
            fields()[0].assertTextContains("Goa")
            assertFalse(closed)
        }
    }

    /** The sheet is still on screen for a moment while it leaves, and what was in it is saved by then. */
    @Test fun aPressWhileASavedFormLeavesAsksNothing() {
        Locale.setDefault(Locale.US)
        sheet {
            write("Goa")
            mainClock.autoAdvance = false
            onNodeWithText("Save").performClick()
            mainClock.advanceTimeBy(48)
            assertTrue(closed)
            top().performMouseInput { click(Offset(5f, 5f)) }
            mainClock.advanceTimeBy(48)
            onNodeWithText(ASKS).assertDoesNotExist()
        }
    }
}
