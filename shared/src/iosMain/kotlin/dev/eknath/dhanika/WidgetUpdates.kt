package dev.eknath.dhanika

import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.WidgetStore
import dev.eknath.dhanika.widget.WidgetHost
import dev.eknath.dhanika.widget.dhanikaWidgets
import dev.eknath.widgetkit.WidgetKit
import dev.eknath.widgetkit.snapshots
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

private val scope = MainScope()
private const val MEDIUM = 134 // what is left for content in the medium size on most iPhones
private const val ONLY = -1 // iOS doesn't number its widgets, so all of them show the first design

/** iOS doesn't let an app place a widget. People add it from the list of widgets. */
internal object IosWidgetHost : WidgetHost {
    override val canAdd: Boolean = false
    override val manyDesigns: Boolean = false
    override fun add(designId: Long) = Unit
}

/** Calls [save] with the finished widgets now and after every change, for as long as the app runs. Those called Next are for when a new month starts. */
@OptIn(ExperimentalCoroutinesApi::class)
fun startWidgetUpdates(save: (Map<String, String>) -> Unit) {
    initKoin()
    val koin = KoinPlatform.getKoin()
    val now = koin.get<WidgetKit>()
    val ledger = koin.get<Ledger>()
    val nextMonth = ledger.currentMonth().map { it.later().firstDay }
    val next = dhanikaWidgets(ledger, nextMonth)
    scope.launch {
        koin.get<WidgetStore>().layoutOf(ONLY).flatMapLatest { layout ->
            combine(now.snapshots(layout, MEDIUM), now.snapshots(layout), next.snapshots(layout, MEDIUM), next.snapshots(layout), nextMonth) { medium, large, mediumNext, largeNext, from ->
                mapOf("medium" to medium, "large" to large, "mediumNext" to mediumNext, "largeNext" to largeNext, "nextFrom" to from.toString())
            }
        }.collect { save(it) }
    }
}
