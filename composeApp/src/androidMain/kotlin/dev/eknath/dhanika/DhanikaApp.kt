package dev.eknath.dhanika

import android.app.Application
import androidx.glance.appwidget.updateAll
import dev.eknath.dhanika.di.initKoin
import dev.eknath.dhanika.widget.DhanikaGlanceWidget
import dev.eknath.dhanika.widget.defaultWidgetLayout
import dev.eknath.widgetkit.WidgetKit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext

/** Koin starts here and not in the activity, so the widget has data when no screen is open. */
class DhanikaApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        initKoin { androidContext(this@DhanikaApp) }
        redrawWidgetsWhenDataChanges()
    }

    private fun redrawWidgetsWhenDataChanges() = scope.launch {
        get<WidgetKit>().observe(defaultWidgetLayout).collect { DhanikaGlanceWidget().updateAll(this@DhanikaApp) }
    }
}
