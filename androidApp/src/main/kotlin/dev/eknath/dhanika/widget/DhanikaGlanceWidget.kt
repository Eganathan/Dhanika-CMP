package dev.eknath.dhanika.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.glance.GlanceId
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import dev.eknath.dhanika.MainActivity
import dev.eknath.dhanika.data.WidgetStore
import dev.eknath.widgetkit.GlanceWidget
import dev.eknath.widgetkit.Node
import dev.eknath.widgetkit.WidgetKit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val DESIGN = "design"

@OptIn(ExperimentalCoroutinesApi::class)
class DhanikaGlanceWidget : GlanceAppWidget(), KoinComponent {
    private val kit: WidgetKit by inject()
    private val store: WidgetStore by inject()
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val layout = store.layoutOf(GlanceAppWidgetManager(context).getAppWidgetId(id))
        fun content(height: Int): Flow<Node.Column> = layout.flatMapLatest { kit.observe(it, height) }
        val first = content(kit.maxHeight).first() // ready before drawing, so the widget never shows an empty frame
        provideContent {
            // A widget can be made smaller than its layout. Then the lowest parts are left out.
            val room = roomIn(LocalSize.current.height)
            // Glance keeps this running for a while after an update, so it also follows later changes.
            val current by remember(room) { content(room) }.collectAsState(first)
            GlanceWidget(
                content = current,
                tokens = kit.tokens,
                onAction = { name -> actionStartActivity(openApp(context).setAction(name)) },
                onClick = actionStartActivity(openApp(context)),
            )
        }
    }

    /** The last part doesn't need the space below it. */
    private fun roomIn(height: Dp): Int = (height.value - kit.tokens.padding * 2 + kit.tokens.spacing).toInt()

    private fun openApp(context: Context) = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

class DhanikaWidgetReceiver : GlanceAppWidgetReceiver(), KoinComponent {
    private val store: WidgetStore by inject()
    override val glanceAppWidget = DhanikaGlanceWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        CoroutineScope(Dispatchers.IO).launch { appWidgetIds.forEach { store.removePlace(it) } }
    }
}

/** Asks the Home Screen to add a widget, and remembers which design it was for. */
class AndroidWidgetHost(private val context: Context) : WidgetHost {
    private val manager = AppWidgetManager.getInstance(context)
    override val canAdd: Boolean get() = manager.isRequestPinAppWidgetSupported

    override fun add(designId: Long) {
        val placed = Intent(context, WidgetPlacedReceiver::class.java).putExtra(DESIGN, designId)
        // Mutable, because the system adds the new widget's id. It can only reach our own receiver.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val answer = PendingIntent.getBroadcast(context, designId.toInt(), placed, flags)
        manager.requestPinAppWidget(ComponentName(context, DhanikaWidgetReceiver::class.java), null, answer)
    }
}

class WidgetPlacedReceiver : BroadcastReceiver(), KoinComponent {
    private val store: WidgetStore by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                store.place(widgetId, intent.getLongExtra(DESIGN, 0))
                DhanikaGlanceWidget().update(context, GlanceAppWidgetManager(context).getGlanceIdBy(widgetId))
            } finally {
                pending.finish()
            }
        }
    }
}
