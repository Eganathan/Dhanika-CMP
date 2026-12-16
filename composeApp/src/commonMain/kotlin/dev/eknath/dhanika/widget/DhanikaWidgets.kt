package dev.eknath.dhanika.widget

import dev.eknath.dhanika.repository.TransactionRepository
import dev.eknath.dhanika.util.Log
import dev.eknath.dhanika.util.d
import dev.eknath.dhanika.util.formatMoney
import dev.eknath.dhanika.util.monthRange
import dev.eknath.widgetkit.TextStyle
import dev.eknath.widgetkit.TokenColor
import dev.eknath.widgetkit.WidgetKit
import dev.eknath.widgetkit.WidgetLayout
import dev.eknath.widgetkit.WidgetLayout.Placed
import dev.eknath.widgetkit.WidgetTokens
import dev.eknath.widgetkit.widgetKit
import kotlin.time.Clock

const val ADD_EXPENSE = "add_expense"

/** Everything a Dhanika widget can be made of. */
fun dhanikaWidgets(repository: TransactionRepository): WidgetKit = widgetKit {
    tokens = WidgetTokens(
        background = TokenColor(0xFFFDFDFD, 0xFF1F1B1B),
        accent = TokenColor(0xFFF6A5A5, 0xFFF6A5A5),
        onAccent = TokenColor(0xFF1F1F1F, 0xFF1F1F1F),
    )
    onProblem = { name, cause -> Log.d("Widget", "Left out '$name': ${cause ?: "unknown component"}") }

    component("month_total", source = { repository.observeExpenseTotal(monthRange(Clock.System.now())) }) { spent ->
        text("Spent this month", TextStyle.Label)
        text(formatMoney(spent), TextStyle.Title)
    }
    component(ADD_EXPENSE) {
        spacer()
        button("Add expense", action = ADD_EXPENSE)
    }
}

/** Until people can build their own (milestone 3), every widget uses this one. */
val defaultWidgetLayout = WidgetLayout(listOf(Placed("month_total"), Placed(ADD_EXPENSE)))
