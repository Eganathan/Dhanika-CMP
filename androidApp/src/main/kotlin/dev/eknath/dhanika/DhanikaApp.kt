package dev.eknath.dhanika

import dev.eknath.reminders.Reminders
import dev.eknath.reminders.AndroidReminders
import android.app.Application
import androidx.glance.appwidget.updateAll
import dev.eknath.dhanika.data.WidgetStore
import dev.eknath.dhanika.widget.AndroidWidgetHost
import dev.eknath.dhanika.widget.DhanikaGlanceWidget
import dev.eknath.dhanika.widget.WidgetHost
import dev.eknath.shortcuts.AndroidShortcuts
import dev.eknath.shortcuts.Shortcuts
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
            modules(module {
                single<WidgetHost> { AndroidWidgetHost(this@DhanikaApp) }
                single<Shortcuts> { AndroidShortcuts(this@DhanikaApp, MainActivity::class.java, ::shortcutIcon) }
                single<Reminders> { AndroidReminders(this@DhanikaApp, getString(R.string.reminders), R.drawable.ic_launcher_monochrome) }
            })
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

private fun shortcutIcon(name: String): Int = when (name) {
    "income" -> R.drawable.shortcut_income
    "transfer" -> R.drawable.shortcut_transfer
    "pay" -> R.drawable.shortcut_pay
    else -> R.drawable.shortcut_expense
}
