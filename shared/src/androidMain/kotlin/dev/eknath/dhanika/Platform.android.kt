package dev.eknath.dhanika

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.DATABASE_FILE
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val deviceName = "Android"

internal actual val browserOn: Pair<String, Boolean>? = null

internal actual suspend fun browserMayClearData(): Boolean = false

internal actual suspend fun publishedVersion(): String? = null

internal actual fun reload() = Unit

internal actual val platformModule: Module = module {
    single { get<Context>().let { Room.databaseBuilder<AppDatabase>(it, it.getDatabasePath(DATABASE_FILE).absolutePath).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO) } }
}
