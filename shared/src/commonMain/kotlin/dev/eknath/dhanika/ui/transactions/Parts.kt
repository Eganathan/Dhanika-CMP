package dev.eknath.dhanika.ui.transactions

import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.absoluteValue
import dev.eknath.dhanika.data.WeekSummary
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.periodName
import dev.eknath.dhanika.util.Period
import dhanika.shared.generated.resources.*
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.stringResource

internal const val PART = "part"
internal val PART_HEIGHT = 44.dp

/** What a long list is divided into: the months of a year, or the weeks of a month. [week] is null for a whole [month]. [leftMinor] is only there for the week that is now. */
data class Part(val month: Period, val week: Int?, val groups: List<DayGroup>, val leftMinor: Long? = null) {
    val key = "part-$month-$week"
    val spentMinor: Long = groups.sumOf { it.spentMinor }
    val earnedMinor: Long = groups.sumOf { it.earnedMinor }
}

/** Divides [groups] for a list about [time], or about everything when it is null. */
fun parts(groups: List<DayGroup>, time: Period?, startsOn: Int, now: WeekSummary? = null): List<Part> {
    if (time?.month == null) return groups.groupBy { Period.of(it.day, startsOn) }.map { (month, days) -> Part(month, null, days) }
    return groups.groupBy { time.week(it.day).number }.map { (week, days) -> Part(time, week, days, now?.takeIf { it.month == time && it.number == week }?.leftMinor) }
}

/** Names a part and says what it adds up to. Plain, so it isn't taken for a day. */
@Composable
internal fun PartHeader(part: Part) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(colors.background).height(PART_HEIGHT).padding(horizontal = Space.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Text(
            if (part.week == null) periodName(part.month, NO_YEAR) else stringResource(Res.string.week, part.week),
            Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, maxLines = 1,
        )
        val left = part.leftMinor
        Text(
            if (left == null) "" else stringResource(if (left < 0) Res.string.over_by else Res.string.left, money(left.absoluteValue / 100 * 100)),
            Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (left != null && left < 0) colors.error else colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (part.earnedMinor > 0) Total("+" + money(part.earnedMinor), colors.tertiary, colors.onTertiary)
        if (part.spentMinor > 0) Total(money(part.spentMinor), colors.error, colors.onError)
    }
}

private val NO_YEAR = YearMonth(1, 1) // a month of this year shows its year too, because the list goes on into others

/** Filled, so what a whole month or week adds up to stands out from the amounts of days and rows. */
@Composable
private fun Total(text: String, color: Color, ink: Color) =
    MoneyText(text, Modifier.background(color, MaterialTheme.shapes.small).padding(horizontal = Space.s, vertical = 3.dp), MaterialTheme.typography.titleSmall, ink)
