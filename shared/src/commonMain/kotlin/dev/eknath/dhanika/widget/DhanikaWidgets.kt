package dev.eknath.dhanika.widget

import kotlinx.datetime.yearMonth
import kotlinx.datetime.LocalDate
import kotlinx.coroutines.flow.distinctUntilChanged
import dev.eknath.dhanika.util.currentDay
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.worth
import dev.eknath.dhanika.designsystem.Palette
import dev.eknath.dhanika.ui.ADD_EXPENSE
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.util.formatMoney
import dev.eknath.widgetkit.NodeScope
import dev.eknath.widgetkit.TextStyle
import dev.eknath.widgetkit.TokenColor
import dev.eknath.widgetkit.Variant
import dev.eknath.widgetkit.WidgetKit
import dev.eknath.widgetkit.WidgetKitScope
import dev.eknath.widgetkit.WidgetLayout
import dev.eknath.widgetkit.WidgetLayout.Placed
import dev.eknath.widgetkit.WidgetTokens
import dev.eknath.widgetkit.widgetKit
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

enum class WidgetGroup(val label: StringResource) {
    Numbers(Res.string.widget_group_numbers),
    Accounts(Res.string.widget_group_accounts),
    Categories(Res.string.widget_group_categories),
    Actions(Res.string.widget_group_actions),
}

private const val BIG = 64 // a label over a large number
private const val LINE = 28
private const val ID = "id"

private data class Line(val label: String, val value: String)

/** Everything a Dhanika widget can be made of. Names are saved in people's layouts, so they can't be renamed. [days] says which day it is about. */
@OptIn(ExperimentalCoroutinesApi::class)
fun dhanikaWidgets(ledger: Ledger, days: Flow<LocalDate> = currentDay()): WidgetKit = widgetKit {
    tokens = WidgetTokens(
        background = token { paper },
        text = token { ink },
        mutedText = token { quietInk },
        accent = token { accent },
        onAccent = token { onAccent },
    )
    onProblem = { name, cause -> println("Widget: left out '$name': ${cause ?: "unknown component"}") }
    val currency = ledger.preferences.map { it.currency }
    val months = days.map { it.yearMonth }.distinctUntilChanged()
    val month = months.flatMapLatest(ledger::summary)
    val worth = combine(ledger.balances, months.flatMapLatest(ledger::usualMonth)) { accounts, usual -> worth(accounts, usual) }

    number("month_total", month.map {
        val left = it.leftMinor
        val label = if (left == null) Res.string.widget_spent else if (left < 0) Res.string.widget_over else Res.string.widget_month
        Line(getString(label), formatMoney(left?.absoluteValue ?: it.spentMinor, it.currency))
    })
    component("month_bar", height = 40, group = WidgetGroup.Numbers.name, source = { month }) { it ->
        val limit = it.limitMinor
        if (limit != null && limit > 0) bar(it.spentMinor.toFloat() / limit, "${it.spentMinor * 100 / limit}%") // nothing without a limit
    }
    number("per_day", combine(month, days) { it, day ->
        Line(getString(Res.string.widget_per_day), it.perDayMinor(day)?.let { left -> formatMoney(left / 100 * 100, it.currency) } ?: "–")
    })
    number("net_worth", combine(worth, currency) { all, money -> Line(getString(Res.string.net_worth), formatMoney(all.netMinor, money)) })
    number("safety_net", combine(worth, currency) { all, money ->
        val months = all.safetyMonths?.let { (it * 10).roundToInt() / 10.0 }
        Line(getString(Res.string.safety_net), months?.let { getString(Res.string.widget_months_covered, "$it") } ?: formatMoney(all.safetyMinor, money))
    })
    component(
        "recent", height = LINE * 3, group = WidgetGroup.Numbers.name,
        source = { combine(ledger.recent(3), currency, ::recentLines) },
    ) { lines -> lines.forEach { line(it) } }

    component(
        "account", height = LINE, group = WidgetGroup.Accounts.name,
        variants = ledger.accounts.map { list -> list.filter { !it.archived }.map { Variant(it.name, mapOf(ID to "${it.id}")) } },
        source = { settings -> combine(ledger.balances, currency) { accounts, money -> accounts.find { "${it.account.id}" == settings[ID] }?.line(money) } },
    ) { it?.let(::line) } // nothing is drawn for an account that is gone

    component(
        "category", height = LINE, group = WidgetGroup.Categories.name,
        variants = ledger.categories.map { list -> list.filter { !it.archived && it.kind == EntryKind.Expense }.map { Variant(it.name, mapOf(ID to "${it.id}")) } },
        source = { settings ->
            combine(months.flatMapLatest(ledger::spending), currency) { categories, money ->
                categories.find { "${it.id}" == settings[ID] }?.let {
                    val limit = it.limitMinor
                    Line(it.name, when {
                        limit == null -> formatMoney(it.spentMinor, money)
                        it.spentMinor > limit -> getString(Res.string.over_by, formatMoney(it.spentMinor - limit, money))
                        else -> getString(Res.string.left, formatMoney(limit - it.spentMinor, money))
                    })
                }
            }
        },
    ) { it?.let(::line) }

    component(ADD_EXPENSE, height = 56, group = WidgetGroup.Actions.name, source = { flow { emit(getString(Res.string.widget_add)) } }) {
        button(it, action = ADD_EXPENSE)
    }
}

/** What the editor calls a component that has no variants. */
fun widgetLabel(name: String): StringResource = when (name) {
    "month_total" -> Res.string.widget_month
    "month_bar" -> Res.string.widget_bar
    "per_day" -> Res.string.widget_per_day
    "net_worth" -> Res.string.net_worth
    "safety_net" -> Res.string.safety_net
    "recent" -> Res.string.widget_recent
    else -> Res.string.widget_add
}

/** What a new widget starts with. */
val defaultWidgetLayout = WidgetLayout(listOf(Placed("month_total"), Placed(ADD_EXPENSE)))

private fun WidgetKitScope.number(name: String, source: Flow<Line>) =
    component(name, source = { source }, group = WidgetGroup.Numbers.name, height = BIG) {
        text(it.label, TextStyle.Label)
        text(it.value, TextStyle.Title)
    }

private fun NodeScope.line(line: Line) = row {
    text(line.label)
    spacer()
    text(line.value)
}

private fun AccountBalance.line(money: Currency) = Line(account.name, formatMoney(balanceMinor, money))

private suspend fun recentLines(rows: List<EntryRow>, money: Currency): List<Line> {
    if (rows.isEmpty()) return listOf(Line(getString(Res.string.widget_nothing_yet), ""))
    return rows.map { Line(it.entry.note.ifEmpty { it.categoryName ?: it.toAccountName.orEmpty() }, formatMoney(it.entry.amountMinor, money)) }
}

private fun token(pick: Palette.() -> Color) = TokenColor(Palette.Light.pick().argb(), Palette.Dark.pick().argb())
private fun Color.argb(): Long = toArgb().toLong() and 0xFFFFFFFF
