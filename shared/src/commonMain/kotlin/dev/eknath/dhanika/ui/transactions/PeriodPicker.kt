package dev.eknath.dhanika.ui.transactions

import dev.eknath.dhanika.util.today
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import dev.eknath.dhanika.ui.SheetTitle
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.components.Sheet
import dev.eknath.components.RollingNumber
import dev.eknath.components.PressLook
import dev.eknath.components.PressButton
import dev.eknath.components.InkChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.util.Period
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** Any month or year, with the times people ask for most on top. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodSheet(period: Period, onPick: (Period) -> Unit, onClose: () -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(period.year) }
    val months = stringArrayResource(Res.array.months)
    Sheet(onClose, actions = {
        PressButton(stringResource(Res.string.cancel), onClose, Modifier.weight(1f), look = PressLook.Soft)
        PressButton(stringResource(Res.string.whole_year, "$year"), { onPick(period.copy(year = year, month = null)) }, Modifier.weight(1f))
    }) {
        SheetTitle(stringResource(Res.string.pick_period))
        val month = Period.of(today(), period.startsOn)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            listOf(month to Res.string.this_month, month.earlier() to Res.string.last_month, month.copy(month = null) to Res.string.this_year)
                .forEach { (value, label) -> InkChip(period == value, stringResource(label), { onPick(value) }) }
        }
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
                    val value = period.copy(year = year, month = index + 1)
                    val name = months.getOrElse(index) { "" }
                    InkChip(period == value, name.take(3), { onPick(value) }, Modifier.weight(1f).semantics { contentDescription = name })
                }
            }
        }
    }
}
