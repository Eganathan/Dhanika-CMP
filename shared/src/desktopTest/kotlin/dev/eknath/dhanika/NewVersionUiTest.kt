@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package dev.eknath.dhanika

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import dev.eknath.components.SearchHit
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.ui.LocalWebsite
import dev.eknath.dhanika.ui.SettingsRoute
import dev.eknath.dhanika.ui.Website
import dev.eknath.dhanika.ui.findHits
import dev.eknath.dhanika.ui.shownVersion
import dev.eknath.dhanika.ui.thisBuild
import java.io.File
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform

private const val NEW = "A new version of Dhanika is ready."
private const val RELOAD = "Reload"

/** The line that says a new version is out, in the whole app: where it shows, and where it must not. And finding the version. */
class NewVersionUiTest {
    private val before = Locale.getDefault()
    private val data = File.createTempFile("dhanika", "").apply { delete() }
    private var reloads = 0

    @BeforeTest fun english() {
        Locale.setDefault(Locale.US)
        System.setProperty("dhanika.data", data.path)
        Dispatchers.setMain(Dispatchers.Unconfined) // the screens' lifecycles want the main thread, which here is the test's
    }

    @AfterTest fun clean() {
        Dispatchers.resetMain()
        Locale.setDefault(before)
        System.clearProperty("dhanika.data")
        data.deleteRecursively()
    }

    /** The app, past its first steps, while the website says [published]. */
    private fun app(published: String?, block: DesktopComposeUiTest.() -> Unit) {
        initKoin()
        val ledger = KoinPlatform.getKoin().get<Ledger>()
        runBlocking { ledger.change { it.copy(welcomed = true) } }
        val store = ViewModelStore()
        try {
            runDesktopComposeUiTest(390, 800) {
                val owner = object : LifecycleOwner, ViewModelStoreOwner {
                    override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
                    override val viewModelStore = store
                }
                setContent {
                    CompositionLocalProvider(
                        LocalLifecycleOwner provides owner, LocalViewModelStoreOwner provides owner,
                        LocalWebsite provides Website({ published }, { reloads++ }),
                    ) { App() }
                }
                waitUntil(timeoutMillis = 10_000) { onAllNodes(hasContentDescription("Add transaction")).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                block()
            }
        } finally {
            // The database stays open: what follows it for the whole run of the app can't be stopped, and would fail on a closed one.
            store.clear()
            stopKoin()
        }
    }

    private fun DesktopComposeUiTest.assertShown() = onNodeWithText(NEW).assertExists()

    private fun DesktopComposeUiTest.assertHidden() {
        onNodeWithText(NEW).assertDoesNotExist()
        onNodeWithText(RELOAD).assertDoesNotExist()
    }

    private fun DesktopComposeUiTest.press(text: String) {
        onAllNodes(hasText(text)).onLast().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.picture(name: String) {
        val png = Image.makeFromBitmap(onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File("build/shots/$name.png").apply { parentFile.mkdirs() }.writeBytes(png)
    }

    @Test fun aNewerVersionIsSaidAndOnlyReloadReloads() = app("9.9.9 abc1234") {
        assertShown()
        picture("new-version")
        assertEquals(0, reloads)
        onNodeWithText(RELOAD).performClick()
        waitForIdle()
        assertEquals(1, reloads)
    }

    @Test fun hiddenOnTheTransactionScreen() = app("9.9.9 abc1234") {
        onNodeWithContentDescription("Add transaction").performClick()
        waitForIdle()
        onNodeWithText("Save").assertExists()
        assertHidden()
    }

    @Test fun hiddenWhileASheetFormIsOpenAndBackAfterwards() = app("9.9.9 abc1234") {
        press("Accounts")
        assertShown()
        onNodeWithText("Goal:", substring = true).performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Cancel").assertExists()
        assertHidden()
        picture("new-version-hidden-by-a-form")
        press("Cancel")
        assertShown()
    }

    @Test fun hiddenOnTheAccountScreen() = app("9.9.9 abc1234") {
        press("Accounts")
        onNodeWithContentDescription("Add account").performClick()
        waitForIdle()
        onNodeWithText("Save").assertExists()
        assertHidden()
    }

    @Test fun nothingIsSaidAboutTheSameVersion() = app(thisBuild) { assertHidden() }

    @Test fun norWhenItCannotBeTold() = app(null) { assertHidden() }

    @Test fun norForAPageThatIsNotAVersion() = app("<html>Sign in to the Wi-Fi</html>") { assertHidden() }

    @Test fun searchFindsTheVersion() {
        listOf("version", "update", "Version").forEach { typed ->
            runDesktopComposeUiTest {
                var hits = emptyList<SearchHit<Any>>()
                setContent { hits = findHits(typed) }
                waitForIdle()
                assertEquals(SettingsRoute, hits.first().to, typed)
                assertEquals("Dhanika $shownVersion", hits.first().title, typed)
            }
        }
    }
}
