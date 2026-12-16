package dev.eknath.dhanika.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.designsystem.Palette
import dev.eknath.dhanika.util.currentMonth
import dev.eknath.dhanika.util.formatMoney
import dev.eknath.widgetkit.TextStyle
import dev.eknath.widgetkit.TokenColor
import dev.eknath.widgetkit.WidgetKit
import dev.eknath.widgetkit.WidgetLayout
import dev.eknath.widgetkit.WidgetLayout.Placed
import dev.eknath.widgetkit.WidgetTokens
import dev.eknath.widgetkit.widgetKit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest

const val ADD_EXPENSE = "add_expense"

private fun token(pick: Palette.() -> Color) = TokenColor(Palette.Light.pick().argb(), Palette.Dark.pick().argb())
private fun Color.argb(): Long = toArgb().toLong() and 0xFFFFFFFF

/** Everything a Dhanika widget can be made of. */
@OptIn(ExperimentalCoroutinesApi::class)
fun dhanikaWidgets(ledger: Ledger): WidgetKit = widgetKit {
    tokens = WidgetTokens(
        background = token { paper },
        text = token { ink },
        mutedText = token { quietInk },
        accent = token { accent },
        onAccent = token { onAccent },
    )
    onProblem = { name, cause -> println("Widget: left out '$name': ${cause ?: "unknown component"}") }

    component("month_total", source = { currentMonth().flatMapLatest(ledger::summary) }) { month ->
        val left = month.leftMinor
        text(if (left == null) "Spent this month" else if (left < 0) "Over this month" else "Left this month", TextStyle.Label)
        text(formatMoney(if (left == null) month.spentMinor else if (left < 0) -left else left, month.currency), TextStyle.Title)
    }
    component(ADD_EXPENSE) {
        spacer()
        button("Add expense", action = ADD_EXPENSE)
    }
}

/** Until people can build their own, every widget uses this one. */
val defaultWidgetLayout = WidgetLayout(listOf(Placed("month_total"), Placed(ADD_EXPENSE)))
