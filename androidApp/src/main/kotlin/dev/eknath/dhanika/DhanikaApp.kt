package dev.eknath.dhanika

import android.app.Application
import androidx.glance.appwidget.updateAll
import dev.eknath.dhanika.data.WidgetStore
import dev.eknath.dhanika.widget.AndroidWidgetHost
import dev.eknath.dhanika.widget.DhanikaGlanceWidget
import dev.eknath.dhanika.widget.WidgetHost
import dev.eknath.widgetkit.WidgetKit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/** Koin starts here and not in the activity, so the widget has data when no screen is open. */
class DhanikaApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        initKoin {
            androidContext(this@DhanikaApp)
            modules(module { single<WidgetHost> { AndroidWidgetHost(this@DhanikaApp) } })
        }
        redrawWidgetsWhenDataChanges()
    }

    /** Follows what every design shows. There is always at least one. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun redrawWidgetsWhenDataChanges() = scope.launch {
        val kit = get<WidgetKit>()
        get<WidgetStore>().designs
            .flatMapLatest { designs -> combine(designs.map { kit.observe(it.layout) }) { it.toList() } }
            .collect { DhanikaGlanceWidget().updateAll(this@DhanikaApp) }
    }
}
