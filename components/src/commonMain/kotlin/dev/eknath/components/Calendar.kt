package dev.eknath.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth

/** The words and pictures of a [Calendar], in the app's language. [months] starts with January and [weekdays] with Monday. [dayName] is what a screen reader says. */
public class CalendarWords(
    public val months: List<String>,
    public val weekdays: List<String>,
    public val dayName: (LocalDate) -> String,
    public val earlier: String,
    public val later: String,
    public val pickMonth: String,
    public val previousIcon: ImageVector,
    public val nextIcon: ImageVector,
)

/**
 * One month to pick a day from. Pressing its name shows the whole year, so a day far away takes a few presses too. [today] has a ring.
 *
 * On iPhone and iPad it is the system's calendar, in the device's language: [words] are not used there, and the system
 * marks its own today. A day is a year, a month and a day of the month both ways, so no time zone can move it.
 *
 *     Calendar(day, today, words, onPick = { day = it })
 */
@Composable
public fun Calendar(chosen: LocalDate?, today: LocalDate, words: CalendarWords, onPick: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val system = LocalNative.current
    if (system != null) {
        system.Calendar(chosen, today, onPick, modifier)
        return
    }
    val kit = LocalKit.current
    val calm = LocalCalm.current
    var month by remember { mutableStateOf((chosen ?: today).yearMonth) }
    var picksMonth by remember { mutableStateOf(false) }
    val step = if (picksMonth) 12 else 1
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Arrow(words.previousIcon, words.earlier) { month = month.plus(-step, DateTimeUnit.MONTH) }
            Box(
                Modifier.weight(1f).height(48.dp).clip(CircleShape).clickable(onClickLabel = words.pickMonth, role = Role.Button) { picksMonth = !picksMonth },
                Alignment.Center,
            ) { Label(if (picksMonth) "${month.year}" else "${words.months[month.month.number - 1]} ${month.year}", { kit.ink }) }
            Arrow(words.nextIcon, words.later) { month = month.plus(step, DateTimeUnit.MONTH) }
        }
        AnimatedContent(month to picksMonth, transitionSpec = {
            if (calm) return@AnimatedContent EnterTransition.None togetherWith ExitTransition.None
            if (initialState.second != targetState.second) return@AnimatedContent fadeIn() togetherWith fadeOut()
            val way = if (targetState.first > initialState.first) 1 else -1
            (slideInHorizontally(Motion.arrive()) { it * way } + fadeIn()) togetherWith (slideOutHorizontally(Motion.arrive()) { -it * way } + fadeOut())
        }) { (shown, year) ->
            if (year) Months(shown, words) { month = it; picksMonth = false } else Days(shown, chosen, today, words, onPick)
        }
    }
}

@Composable
private fun Days(month: YearMonth, chosen: LocalDate?, today: LocalDate, words: CalendarWords, onPick: (LocalDate) -> Unit) {
    val kit = LocalKit.current
    val before = month.firstDay.dayOfWeek.isoDayNumber - 1
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.clearAndSetSemantics { }) { // each day says its weekday itself
            words.weekdays.forEach { Box(Modifier.weight(1f).height(32.dp), Alignment.Center) { Label(it.take(1), { kit.quietInk }) } }
        }
        repeat(6) { week -> // always six, so the sheet keeps its height
            Row {
                repeat(7) { place ->
                    val number = week * 7 + place - before + 1
                    Box(Modifier.weight(1f).height(44.dp), Alignment.Center) {
                        if (number in 1..month.numberOfDays) {
                            val day = LocalDate(month.year, month.month, number)
                            Day(day, day == chosen, day == today, words.dayName(day)) { onPick(day) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Day(day: LocalDate, chosen: Boolean, today: Boolean, name: String, onPick: () -> Unit) {
    val kit = LocalKit.current
    val touch = LocalHapticFeedback.current
    val presses = remember { MutableInteractionSource() }
    val focused by presses.collectIsFocusedAsState()
    val hovered by presses.collectIsHoveredAsState()
    val filled by animateFloatAsState(if (chosen) 1f else 0f, moving(Motion.ink()))
    val size by animateFloatAsState(if (hovered && !chosen) 1.12f else 1f, moving(Motion.hop()))
    Box(
        Modifier.size(44.dp).graphicsLayer { scaleX = size; scaleY = size }.clip(CircleShape)
            .ink(kit.accent, { filled }, { null })
            .then(if (focused) Modifier.border(2.dp, kit.ink, CircleShape) else if (today && !chosen) Modifier.border(1.5.dp, kit.accent, CircleShape) else Modifier)
            .selectable(chosen, presses, indication = null, role = Role.Button) {
                touch.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onPick()
            }
            .semantics { contentDescription = name },
        Alignment.Center,
    ) { Label("${day.day}", { if (chosen) kit.onAccent else kit.ink }) }
}

@Composable
private fun Months(shown: YearMonth, words: CalendarWords, onPick: (YearMonth) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        words.months.withIndex().chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (index, name) ->
                    InkChip(index + 1 == shown.month.number, name.take(3), { onPick(YearMonth(shown.year, index + 1)) }, Modifier.weight(1f).semantics { contentDescription = name })
                }
            }
        }
    }
}

@Composable
private fun Arrow(icon: ImageVector, name: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), Alignment.Center) {
        Image(icon, name, Modifier.size(24.dp), colorFilter = ColorFilter.tint(LocalKit.current.ink))
    }
}
