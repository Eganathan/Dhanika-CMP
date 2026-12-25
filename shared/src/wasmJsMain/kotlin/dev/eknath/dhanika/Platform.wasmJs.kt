package dev.eknath.dhanika

import androidx.compose.runtime.Composable
import androidx.room3.Room
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.DATABASE_FILE
import dev.eknath.sqliteweb.browserSQLiteDriver
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

internal actual val deviceName = "Browser"

internal actual val browserOn: Pair<String, Boolean>? by lazy { browserSystem() to installedAsWebApp() }

// An iPad says it is a Mac; it is the one "Mac" with a touch screen.
private fun browserSystem(): String = js("""(() => {
    const agent = navigator.userAgent;
    if (/iPhone|iPad|iPod/.test(agent) || (/Macintosh/.test(agent) && navigator.maxTouchPoints > 1)) return "iphone";
    if (/Android/.test(agent)) return "android";
    if (/Macintosh/.test(agent)) return "mac";
    if (/Windows/.test(agent)) return "windows";
    if (/Linux|CrOS/.test(agent)) return "linux";
    return "other";
})()""")

private fun installedAsWebApp(): Boolean = js("matchMedia('(display-mode: standalone)').matches || navigator.standalone === true")

// The web app asks the browser to keep its storage once it has started (webApp, main.kt). This reads what the browser answered.
internal actual suspend fun browserMayClearData(): Boolean = suspendCoroutine { done -> askIfKept { kept -> done.resume(!kept) } }

private fun askIfKept(answer: (Boolean) -> Unit): Unit =
    js("{ Promise.resolve(navigator.storage?.persisted?.()).then((kept) => answer(kept === true), () => answer(false)); }")

internal actual val platformModule: Module = module {
    single { Room.databaseBuilder<AppDatabase>(DATABASE_FILE).setDriver(browserSQLiteDriver()) }
}

@Composable
internal actual fun SystemBars(dark: Boolean) = Unit
