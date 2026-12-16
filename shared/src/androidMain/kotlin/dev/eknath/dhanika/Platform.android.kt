package dev.eknath.dhanika

import android.content.Context
import androidx.room3.Room
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.DATABASE_FILE
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformModule: Module = module {
    single { get<Context>().let { Room.databaseBuilder<AppDatabase>(it, it.getDatabasePath(DATABASE_FILE).absolutePath) } }
}
