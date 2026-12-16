package dev.eknath.dhanika.ui.transactions

import androidx.compose.foundation.layout.Box
import dev.eknath.dhanika.ui.SheetTitle
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.components.SheetWhile
import dev.eknath.components.Sheet
import dev.eknath.components.RollingNumber
import dev.eknath.components.PressLook
import dev.eknath.components.PressButton
import androidx.compose.ui.semantics.Role
import dev.eknath.components.InkChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.AccountFilterChip
import dev.eknath.dhanika.ui.periodName
import dev.eknath.dhanika.util.Period
import dhanika.shared.generated.resources.*
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** What the whole screen is about: the account, and the times people ask for most or any month or year. */
@Composable
fun PeriodChips(period: Period, now: YearMonth, onPick: (Period) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val thisMonth = Period(now)
    val quick = listOf(thisMonth to Res.string.this_month, thisMonth.earlier() to Res.string.last_month, Period(now.year) to Res.string.this_year)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        AccountFilterChip()
        quick.forEach { (value, label) -> InkChip(period == value, stringResource(label), { onPick(value) }) }
        val other = quick.none { it.first == period }
        InkChip(other, if (other) periodName(period, now) else stringResource(Res.string.choose_period), { choosing = true }, trailing = AppIcons.Date, role = Role.Button) // says what was picked
    }
    SheetWhile(choosing) { PeriodDialog(period, onPick = { choosing = false; onPick(it) }, onClose = { choosing = false }) }
}

@Composable
private fun PeriodDialog(period: Period, onPick: (Period) -> Unit, onClose: () -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(period.year) }
    val months = stringArrayResource(Res.array.months)
    Sheet(onClose, actions = {
        PressButton(stringResource(Res.string.cancel), onClose, Modifier.weight(1f), look = PressLook.Soft)
        PressButton(stringResource(Res.string.whole_year, "$year"), { onPick(Period(year)) }, Modifier.weight(1f))
    }) {
        SheetTitle(stringResource(Res.string.pick_period))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ year-- }) { Icon(AppIcons.Previous, stringResource(Res.string.earlier)) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                RollingNumber("$year", MaterialTheme.typography.titleLarge.forMoney().copy(color = MaterialTheme.colorScheme.onSurface))
            }
            IconButton({ year++ }) { Icon(AppIcons.Next, stringResource(Res.string.later)) }
        }
        (0 until 12).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                row.forEach { index ->
                    val value = Period(year, index + 1)
                    val name = months.getOrElse(index) { "" }
                    InkChip(period == value, name.take(3), { onPick(value) }, Modifier.weight(1f).semantics { contentDescription = name })
                }
            }
        }
    }
}
