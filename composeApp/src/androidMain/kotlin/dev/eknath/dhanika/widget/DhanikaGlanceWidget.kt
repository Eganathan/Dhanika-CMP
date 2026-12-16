package dev.eknath.dhanika.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import dev.eknath.dhanika.MainActivity
import dev.eknath.widgetkit.GlanceWidget
import dev.eknath.widgetkit.WidgetKit
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class DhanikaGlanceWidget : GlanceAppWidget(), KoinComponent {
    private val kit: WidgetKit by inject()

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val content = kit.observe(defaultWidgetLayout)
        val first = content.first() // ready before drawing, so the widget never shows an empty frame
        provideContent {
            // Glance keeps this running for a while after an update, so it also follows later changes.
            val current by remember { content }.collectAsState(first)
            GlanceWidget(
                content = current,
                tokens = kit.tokens,
                onAction = { name -> actionStartActivity(openApp(context).setAction(name)) },
                onClick = actionStartActivity(openApp(context)),
            )
        }
    }

    private fun openApp(context: Context) = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

class DhanikaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = DhanikaGlanceWidget()
}
