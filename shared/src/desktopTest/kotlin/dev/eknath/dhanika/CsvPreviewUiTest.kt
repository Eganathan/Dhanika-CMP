@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package dev.eknath.dhanika

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.open
import dev.eknath.dhanika.designsystem.DhanikaTheme
import dev.eknath.dhanika.ui.data.Asks
import dev.eknath.dhanika.ui.data.DataViewModel
import dev.eknath.dhanika.ui.data.Question
import java.io.File
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

private const val TWO_WAYS = "Date;Amount;Note\n2026-12-01;1,250;a\n2026-12-02;300;b\n"
private const val ADD = "Add them"
private const val QUESTION = "How are the amounts written?"
private const val GROUPS = "“1,250” means ₹1,250"
private const val CENTS = "“1,250” means ₹1.25"

/** The preview of an opened CSV file, drawn on the desktop and pressed as a person would, in a wide and a narrow window. */
class CsvPreviewUiTest {
    private val file = File.createTempFile("dhanika", ".db").apply { delete() }
    private val database = Room.databaseBuilder<AppDatabase>(file.absolutePath).setDriver(BundledSQLiteDriver()).open()
    private val ledger = Ledger(database.ledger())
    private val before = Locale.getDefault()

    @BeforeTest fun english() = Locale.setDefault(Locale.US)

    @AfterTest fun clean() {
        Locale.setDefault(before)
        database.close()
        listOf("", "-wal", "-shm", ".lck").forEach { File(file.path + it).delete() }
    }

    private fun amounts() = runBlocking { ledger.recent(99).first().map { it.entry.amountMinor }.sorted() }

    /** Opens [text] as a chosen file would be, in a window of [width]. */
    private fun opened(text: String, width: Int = 1100, block: DesktopComposeUiTest.(DataViewModel) -> Unit) = runDesktopComposeUiTest(width, 800) {
        val model = DataViewModel(ledger)
        setContent { DhanikaTheme(false) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { Asks(model) } } }
        model.openTable(text)
        waitUntil(timeoutMillis = 10_000) { model.question.value != null || model.news.value != null }
        waitForIdle()
        block(model)
    }

    private fun DesktopComposeUiTest.picture(name: String) {
        waitForIdle()
        val roots = onAllNodes(isRoot())
        val image = roots[roots.fetchSemanticsNodes().lastIndex].captureToImage()
        val png = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File("build/shots/$name.png").apply { parentFile.mkdirs() }.writeBytes(png)
    }

    private fun asksThenAddsAsChosen(width: Int, size: String) = opened(TWO_WAYS, width) { model ->
        onNodeWithText(QUESTION).assertExists()
        onNodeWithText(GROUPS).assertIsNotSelected()
        onNodeWithText(CENTS).assertIsNotSelected()
        onNodeWithText(ADD).assertIsNotEnabled()
        onNodeWithText("Transactions to add", substring = true).assertDoesNotExist()
        picture("csv-asks-$size")

        onNodeWithText(GROUPS).performClick()
        onNodeWithText(CENTS).performClick()
        onNodeWithText(CENTS).assertIsSelected()
        onNodeWithText(GROUPS).assertIsNotSelected()
        onNodeWithText("Transactions to add: 2").assertExists()
        onNodeWithText(ADD).assertIsEnabled()
        picture("csv-chosen-$size")
        assertEquals(emptyList(), amounts()) // a choice alone adds nothing

        onNodeWithText(ADD).performClick()
        waitUntil(timeoutMillis = 10_000) { model.news.value != null }
        assertEquals(listOf(1_25L, 300_00L), amounts())
    }

    @Test fun aWideWindowAsksAndAddsAsChosen() = asksThenAddsAsChosen(1100, "wide")

    @Test fun aNarrowWindowAsksAndAddsAsChosen() = asksThenAddsAsChosen(390, "narrow")

    @Test fun cancellingAfterAChoiceAddsNothing() = opened(TWO_WAYS) { model ->
        onNodeWithText(GROUPS).performClick()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertNull(model.question.value)
        assertEquals(emptyList(), amounts())
    }

    @Test fun aClearFileHasNoQuestion() = opened("Date;Amount\n2026-12-01;12,50\n2026-12-02;1,250\n2026-12-03;7,25\n") {
        onNodeWithText(QUESTION).assertDoesNotExist()
        onNodeWithText("Transactions to add: 2").assertExists()
        onNodeWithText("Lines that can't be read: 3").assertExists()
        onNodeWithText(ADD).assertIsEnabled()
        picture("csv-unread-wide")
    }

    @Test fun theAppsOwnExportHasNothingToAskOrAdd() {
        val added = runBlocking { ledger.add(ledger.look("Date,Amount,Note,Tags\n2026-12-01,1250.50,\"Tea, hot\",Goa; Gift\n2026-12-02,1250,a;b,\n")); ledger.table() }
        opened(added) { model ->
            assertNull(model.question.value)
            assertEquals("table_nothing", model.news.value?.key?.substringAfterLast(':'))
        }
    }

    @Test fun aFileWithoutTheColumnsSaysSo() = opened("a,b\n1,2\n") { model ->
        assertNull(model.question.value)
        assertEquals("table_wrong", model.news.value?.key?.substringAfterLast(':'))
    }

    @Test fun aFileWithOnlyUnreadLinesCannotBeAdded() = opened("Date,Amount\n" + "2026-12-01,x\n".repeat(40)) { model ->
        assertEquals(0, (model.question.value as Question.Add).import.count)
        onNodeWithText("Transactions to add: 0").assertExists()
        onNodeWithText("Lines that can't be read: 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13 …").assertExists()
        onNodeWithText(ADD).assertIsNotEnabled()
    }
}
