package dev.eknath.dhanika

import android.app.Application
import dev.eknath.dhanika.di.initKoin
import org.koin.android.ext.koin.androidContext

/** Koin starts here and not in the activity, so rotating the screen doesn't start it twice. */
class DhanikaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin { androidContext(this@DhanikaApp) }
    }
}
