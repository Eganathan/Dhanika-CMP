package dev.eknath.dhanika

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.DATABASE_FILE
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File

internal actual val deviceName = "Computer"

internal actual val browserOn: Pair<String, Boolean>? = null

internal actual suspend fun browserMayClearData(): Boolean = false

internal actual suspend fun publishedVersion(): String? = null

internal actual fun reload() = Unit

internal actual val platformModule: Module = module {
    single {
        val folder = File(System.getProperty("dhanika.data") ?: "${System.getProperty("user.home")}/.dhanika").apply { mkdirs() }
        Room.databaseBuilder<AppDatabase>(File(folder, DATABASE_FILE).absolutePath).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO)
    }
}
