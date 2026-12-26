@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package dev.eknath.dhanika

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import dev.eknath.dhanika.designsystem.DhanikaTheme
import dev.eknath.dhanika.ui.settings.Devices
import dev.eknath.dhanika.ui.sheet.SheetScreen
import dev.eknath.dhanika.ui.welcome.Landing
import java.io.File
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.koin.core.context.stopKoin

private const val IPHONE = "iPhone and iPad"
private const val COMING = "Coming to the App Store"

/** What screens must not claim, and what they have to say: the iPhone app, the example ring and what goes to a sheet. */
class OnlyWhatIsTrueUiTest {
    private val before = Locale.getDefault()
    private val data = File.createTempFile("dhanika", "").apply { delete() }

    @BeforeTest fun english() {
        Locale.setDefault(Locale.US)
        System.setProperty("dhanika.data", data.path)
        Dispatchers.setMain(Dispatchers.Unconfined)
    }

    @AfterTest fun clean() {
        Dispatchers.resetMain()
        Locale.setDefault(before)
        System.clearProperty("dhanika.data")
        data.deleteRecursively()
    }

    private val screen = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this)
    }

    private fun shown(width: Int = 390, height: Int = 800, fontScale: Float = 1f, content: @Composable () -> Unit, block: DesktopComposeUiTest.() -> Unit) {
        initKoin()
        val store = ViewModelStore()
        try {
            runDesktopComposeUiTest(width, height) {
                screen.lifecycle.currentState = Lifecycle.State.RESUMED
                val models = object : ViewModelStoreOwner {
                    override val viewModelStore = store
                }
                setContent {
                    CompositionLocalProvider(
                        LocalLifecycleOwner provides screen, LocalViewModelStoreOwner provides models,
                        LocalDensity provides Density(1f, fontScale),
                    ) { DhanikaTheme(false) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() } } }
                }
                waitForIdle()
                block()
            }
        } finally {
            // The database stays open, as in NewVersionUiTest.
            store.clear()
            stopKoin()
        }
    }

    private fun DesktopComposeUiTest.picture(name: String) {
        val png = Image.makeFromBitmap(onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File("build/shots/$name.png").apply { parentFile.mkdirs() }.writeBytes(png)
    }

    @Test fun insideTheIPhoneAppTheIPhoneAppIsNotSaidToBeComing() = shown(content = { Devices(on = null, iPhoneApp = true) }) {
        onNodeWithText("Android").assertExists()
        onNodeWithText(IPHONE).assertDoesNotExist()
        onNodeWithText(COMING, substring = true).assertDoesNotExist()
        picture("devices-in-the-iphone-app")
    }

    @Test fun elsewhereIPhoneIsStillListed() {
        shown(content = { Devices(on = null, iPhoneApp = false) }) { onNodeWithText(IPHONE).assertExists() }
        shown(content = { Devices(on = "iphone" to false, iPhoneApp = false) }) { onNodeWithText(COMING, substring = true).assertExists() }
    }

    @Test fun theRingSaysItIsAnExample() = ring(390, 800, shot = "ring-example")

    @Test fun alsoOnASmallPhone() = ring(360, 640, shot = "ring-example-small")

    @Test fun alsoWhereThreeThingsAreNamedUnderIt() = ring(393, 740, shot = "ring-example-titles")

    @Test fun alsoWithLargeText() = ring(393, 852, fontScale = 1.5f, shot = "ring-example-large-text")

    @Test fun alsoInAWideWindow() = ring(1180, 800, shot = "ring-example-wide")

    @Test fun alsoOnAPhoneOnItsSide() = ring(640, 360, shot = "ring-example-on-its-side")

    private fun ring(width: Int, height: Int, fontScale: Float = 1f, shot: String) =
        shown(width, height, fontScale, content = { Landing(onSetUp = {}, onDemo = {}, restores = true) }) {
            onNodeWithText("Example").assertIsDisplayed()
            picture(shot)
        }

    @Test fun theSheetScreenSaysWhatIsSentAndWhatIsNot() = shown(content = { SheetScreen(onBack = {}) }) {
        waitUntil(timeoutMillis = 10_000) { onAllNodes(androidx.compose.ui.test.hasText("Connection code")).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Sent to the sheet: transactions, accounts, and categories with their limits.", substring = true).assertIsDisplayed()
        onNodeWithText("Not sent: budgets, the monthly limit, repeating payments and settings", substring = true).assertIsDisplayed()
        onNodeWithText("a new device won't get them from the sheet", substring = true).assertIsDisplayed()
        picture("sheet-what-is-sent")
    }
}
