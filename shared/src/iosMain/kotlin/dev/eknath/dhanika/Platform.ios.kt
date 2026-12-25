package dev.eknath.dhanika

import dev.eknath.dhanika.widget.WidgetHost
import dev.eknath.reminders.Reminders
import dev.eknath.reminders.IosReminders
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.DATABASE_FILE
import dev.eknath.shortcuts.IosShortcuts
import dev.eknath.shortcuts.Shortcuts
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

internal actual val deviceName = "iPhone"

internal actual val browserOn: Pair<String, Boolean>? = null

internal actual suspend fun browserMayClearData(): Boolean = false

internal actual suspend fun publishedVersion(): String? = null

internal actual fun reload() = Unit

internal actual val platformModule: Module = module {
    single { Room.databaseBuilder<AppDatabase>("${documents()}/$DATABASE_FILE").setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO) }
    single<Shortcuts> { IosShortcuts(::shortcutSymbol) }
    single<Reminders> { IosReminders() }
    single<WidgetHost> { IosWidgetHost }
}

private fun shortcutSymbol(name: String): String = when (name) {
    "income" -> "arrow.down.circle"
    "transfer" -> "arrow.left.arrow.right"
    "pay" -> "creditcard"
    else -> "plus"
}

@OptIn(ExperimentalForeignApi::class)
private fun documents(): String =
    requireNotNull(NSFileManager.defaultManager.URLForDirectory(NSDocumentDirectory, NSUserDomainMask, null, false, null)?.path)
