package dev.eknath.dhanika.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import dev.eknath.dhanika.App
import dev.eknath.dhanika.data.WidgetStore
import dev.eknath.dhanika.ui.widgets.WidgetSetup
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/** Picks or builds the design of one widget: when it is added from the list of widgets, and later from its own menu. */
class WidgetSetupActivity : ComponentActivity() {
    private val store: WidgetStore by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val answer = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        setResult(RESULT_CANCELED, answer) // leaving without a choice doesn't add the widget
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        setContent {
            App {
                WidgetSetup(onClose = ::finish, onUse = { design ->
                    lifecycleScope.launch {
                        store.place(widgetId, design)
                        DhanikaGlanceWidget().update(this@WidgetSetupActivity, GlanceAppWidgetManager(this@WidgetSetupActivity).getGlanceIdBy(widgetId))
                        setResult(RESULT_OK, answer)
                        finish()
                    }
                })
            }
        }
    }
}
