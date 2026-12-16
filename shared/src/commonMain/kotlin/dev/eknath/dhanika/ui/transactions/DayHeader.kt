package dev.eknath.dhanika.ui.transactions

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.components.PinnedHeader
import androidx.compose.runtime.remember
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.dhanika.ui.dayName
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.monthName
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.weekdays
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringArrayResource

private const val DAY = "day"

/** Each day as a card of its own, with a strip on top that names it. [showsMonth] is for when the part above doesn't say the month. Goes with [PinnedDay]. */
fun LazyListScope.days(parts: List<Part>, showsMonth: Boolean, row: @Composable (EntryRow) -> Unit) = parts.forEach { part ->
    item(key = part.key, contentType = PART) { PartHeader(part) }
    cards(part.groups, showsMonth, row)
}

private fun LazyListScope.cards(groups: List<DayGroup>, showsMonth: Boolean, row: @Composable (EntryRow) -> Unit) = groups.forEach { group ->
    item(key = "day-${group.day}", contentType = DAY) { DayHeader(group, showsMonth) }
    itemsIndexed(group.rows, key = { _, it -> it.entry.id }, contentType = { _, _ -> "entry" }) { index, it ->
        val last = index == group.rows.lastIndex
        val shape = if (last) MaterialTheme.shapes.large.copy(topStart = square, topEnd = square) else RectangleShape
        Box(
            Modifier.animateItem().padding(bottom = if (last) Space.m else 0.dp).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = Space.m),
        ) { row(it) }
    }
}

private val square = CornerSize(0.dp)

/** The part and the day that are being scrolled through, on top of the list. */
@Composable
fun PinnedDay(state: LazyListState, parts: List<Part>, showsMonth: Boolean) {
    val days = remember(parts) {
        buildMap<Any, DayGroup> { parts.flatMap { it.groups }.forEach { group -> put("day-${group.day}", group); group.rows.forEach { put(it.entry.id, group) } } }
    }
    val larger = remember(parts) {
        buildMap<Any, Part> { parts.forEach { part -> put(part.key, part); part.groups.forEach { group -> put("day-${group.day}", part); group.rows.forEach { put(it.entry.id, part) } } } }
    }
    PinnedHeader(state, days, setOf(DAY, PART), below = PART_HEIGHT) { DayHeader(it, showsMonth) }
    PinnedHeader(state, larger, setOf(PART)) { PartHeader(it) }
}

/** The strip on top of a day. What the day adds up to is only there when it says more than the single row below. */
@Composable
private fun DayHeader(group: DayGroup, showsMonth: Boolean) {
    val day = group.day
    val colors = MaterialTheme.colorScheme
    val name = dayName(day)
    val near = name.takeIf { ',' !in it } // Today or Yesterday
    val weekday = near ?: stringArrayResource(Res.array.weekdays).getOrElse(day.dayOfWeek.isoDayNumber - 1) { "" }
    Row(
        Modifier.fillMaxWidth().background(colors.background) // covers what scrolls below it, also in the corners
            .clip(MaterialTheme.shapes.large.copy(bottomStart = square, bottomEnd = square)).background(lerp(colors.surfaceContainer, colors.primary, 0.12f)) // any darker, and red on it is hard to read
            .heightIn(min = 44.dp).padding(horizontal = Space.m),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Row(
            Modifier.weight(1f).clearAndSetSemantics { heading(); contentDescription = name },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Box(Modifier.widthIn(min = 40.dp), Alignment.Center) { // as wide as the icons below
                Box(Modifier.defaultMinSize(34.dp, 34.dp).background(colors.primary, MaterialTheme.shapes.small), Alignment.Center) {
                    Text("${day.day}", style = MaterialTheme.typography.titleMedium.forMoney().copy(fontWeight = FontWeight.Bold), color = colors.onPrimary, maxLines = 1)
                }
            }
            Text(if (showsMonth && near == null) "$weekday, ${monthName(day.yearMonth, today().yearMonth)}" else weekday, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (group.rows.size > 1) {
            if (group.earnedMinor > 0) MoneyText("+" + money(group.earnedMinor), style = MaterialTheme.typography.titleSmall, color = colors.tertiary)
            if (group.spentMinor > 0) MoneyText(money(group.spentMinor), style = MaterialTheme.typography.titleSmall, color = colors.error)
        }
    }
}
