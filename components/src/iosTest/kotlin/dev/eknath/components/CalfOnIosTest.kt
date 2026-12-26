@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package dev.eknath.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.UIKit.UIViewController
import platform.UIKit.presentationController
import platform.UIKit.sheetPresentationController

/** Writes down what it is asked to present, and can stand for a controller that already presents another. */
private class Screen(private val above: UIViewController? = null) : UIViewController(nibName = null, bundle = null) {
    val presented = mutableListOf<UIViewController>()

    override fun presentedViewController(): UIViewController? = above

    override fun presentViewController(viewControllerToPresent: UIViewController, animated: Boolean, completion: (() -> Unit)?) {
        presented += viewControllerToPresent
        completion?.invoke()
    }
}

private class NoNodes : AbstractApplier<Unit>(Unit) {
    override fun insertTopDown(index: Int, instance: Unit) {}
    override fun insertBottomUp(index: Int, instance: Unit) {}
    override fun remove(index: Int, count: Int) {}
    override fun move(from: Int, to: Int, count: Int) {}
    override fun onClear() {}
}

/**
 * What Calf 1.0.0 does with the controller and the answers it is given. Nothing is shown: a test has no window and no
 * graphics device, so what lies in a sheet is not drawn. `iosTest/Info.plist` is what lets a sheet be made at all.
 * Run by `:components:iosSimulatorArm64Test --tests '*CalfOnIosTest'`.
 */
class CalfOnIosTest {
    private fun compose(from: Screen, content: @Composable () -> Unit, check: (frames: suspend () -> Unit) -> Unit = {}, then: suspend (suspend () -> Unit) -> Unit) = runBlocking {
        val clock = BroadcastFrameClock()
        withContext(clock) {
            val recomposer = Recomposer(coroutineContext)
            val running = launch { recomposer.runRecomposeAndApplyChanges() }
            val composition = Composition(NoNodes(), recomposer)
            var time = 0L
            val frames: suspend () -> Unit = {
                repeat(20) {
                    Snapshot.sendApplyNotifications()
                    yield()
                    time += 16_000_000
                    clock.sendFrame(time)
                    yield()
                    NSRunLoop.currentRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.01))
                }
            }
            composition.setContent {
                KitTheme(look) {
                    CompositionLocalProvider(
                        LocalUIViewController provides from, LocalDensity provides Density(1f), LocalLayoutDirection provides LayoutDirection.Ltr, content = content,
                    )
                }
            }
            frames()
            then(frames)
            composition.dispose()
            frames()
            recomposer.cancel()
            running.cancel()
        }
    }

    private val look = KitStyle(
        page = androidx.compose.ui.graphics.Color.White, surface = androidx.compose.ui.graphics.Color.White, raised = androidx.compose.ui.graphics.Color.White,
        ink = androidx.compose.ui.graphics.Color.Black, quietInk = androidx.compose.ui.graphics.Color.Black, line = androidx.compose.ui.graphics.Color.Gray,
        accent = androidx.compose.ui.graphics.Color.Blue, onAccent = androidx.compose.ui.graphics.Color.White, soft = androidx.compose.ui.graphics.Color.White,
        onSoft = androidx.compose.ui.graphics.Color.Black, bad = androidx.compose.ui.graphics.Color.Red,
        label = androidx.compose.ui.text.TextStyle.Default, body = androidx.compose.ui.text.TextStyle.Default,
    )

    @Test fun anAlertIsPresentedFromTheControllerOnTop() {
        val top = Screen()
        val below = Screen(above = top)
        compose(below, { native!!.Alert("Delete?", "Gone for good.", "Delete", "Keep", {}, {}) }) {}
        assertEquals(0 to 1, below.presented.size to top.presented.size)
    }

    @Test fun aSheetIsPresentedFromTheControllerOnTop() {
        val top = Screen()
        val below = Screen(above = top)
        compose(below, { native!!.Sheet(true, {}, { true }) { BasicText("Inside") } }) {}
        assertEquals(0 to 1, below.presented.size to top.presented.size)
    }

    @Test fun calfAsksBeforeItDismissesAndSaysWhenItHas() {
        val screen = Screen()
        var allows by mutableStateOf(false)
        var asked = 0
        var closed = 0
        compose(screen, { native!!.Sheet(true, { closed++ }, { asked++; allows }) { BasicText("Inside") } }) {
            val sheet = screen.presented.single()
            val controller = sheet.presentationController!!
            val delegate = controller.delegate!!
            assertEquals(false, delegate.presentationControllerShouldDismiss(controller))
            allows = true
            assertEquals(true, delegate.presentationControllerShouldDismiss(controller))
            assertEquals(2 to 0, asked to closed)
            delegate.presentationControllerDidDismiss(controller)
            assertEquals(1, closed)
        }
    }

    /** As when the account picker closes and the form for a new account opens: what is on its way out can't present. */
    @Test fun aSheetThatReplacesAnotherWaitsForItToGo() {
        val screen = Screen()
        var first by mutableStateOf(true)
        var firstThere by mutableStateOf(true)
        var second by mutableStateOf(false)
        compose(screen, {
            if (firstThere) native!!.Sheet(first, {}, { true }) { BasicText("First") }
            if (second) native!!.Sheet(true, {}, { true }) { BasicText("Second") }
        }) { frames ->
            first = false
            second = true
            frames()
            assertEquals(1, screen.presented.size)
            firstThere = false
            frames()
            assertEquals(2, screen.presented.size)
        }
    }

    @Test fun aSheetClosedWhileItWaitsIsNeverShown() {
        val screen = Screen()
        var first by mutableStateOf(true)
        var firstThere by mutableStateOf(true)
        var second by mutableStateOf(true)
        var secondThere by mutableStateOf(false)
        compose(screen, {
            if (firstThere) native!!.Sheet(first, {}, { true }) { BasicText("First") }
            if (secondThere) native!!.Sheet(second, {}, { true }) { BasicText("Second") }
        }) { frames ->
            first = false
            secondThere = true
            frames()
            second = false
            firstThere = false
            frames()
            assertEquals(1, screen.presented.size)
        }
    }

    @Test fun theSheetKeepsCalfsGrabber() {
        val screen = Screen()
        compose(screen, { native!!.Sheet(true, {}, { true }) { BasicText("Inside") } }) {
            assertEquals(true, screen.presented.single().sheetPresentationController?.prefersGrabberVisible)
        }
    }
}
