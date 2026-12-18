package dev.eknath.dhanika

import androidx.compose.runtime.Composable
import androidx.room3.Room
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.DATABASE_FILE
import dev.eknath.sqliteweb.browserSQLiteDriver
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val deviceName = "Browser"

internal actual val platformModule: Module = module {
    single { Room.databaseBuilder<AppDatabase>(DATABASE_FILE).setDriver(browserSQLiteDriver()) }
}

@Composable
internal actual fun SystemBars(dark: Boolean) = Unit
