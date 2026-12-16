package dev.eknath.dhanika

import androidx.room.Room
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.DATABASE_FILE
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

internal actual val platformModule: Module = module {
    single { Room.databaseBuilder<AppDatabase>("${documents()}/$DATABASE_FILE") }
}

@OptIn(ExperimentalForeignApi::class)
private fun documents(): String =
    requireNotNull(NSFileManager.defaultManager.URLForDirectory(NSDocumentDirectory, NSUserDomainMask, null, false, null)?.path)
