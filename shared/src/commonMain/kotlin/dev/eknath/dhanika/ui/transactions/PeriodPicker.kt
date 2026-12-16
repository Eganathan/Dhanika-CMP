package dev.eknath.dhanika.ui.transactions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.util.Period
import dhanika.shared.generated.resources.*
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** The times people ask for most, and a way to pick any month or year. */
@Composable
fun PeriodChips(period: Period, now: YearMonth, onPick: (Period) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val thisMonth = Period(now)
    val quick = listOf(thisMonth to Res.string.this_month, thisMonth.earlier() to Res.string.last_month, Period(now.year) to Res.string.this_year)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        quick.forEach { (value, label) -> FilterChip(period == value, { onPick(value) }, label = { Text(stringResource(label)) }) }
        FilterChip(
            quick.none { it.first == period }, { choosing = true },
            label = { Text(stringResource(Res.string.choose_period)) }, trailingIcon = { Icon(AppIcons.Date, null) },
        )
    }
    if (choosing) PeriodDialog(period, onPick = { choosing = false; onPick(it) }, onClose = { choosing = false })
}

@Composable
private fun PeriodDialog(period: Period, onPick: (Period) -> Unit, onClose: () -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(period.year) }
    val months = stringArrayResource(Res.array.months)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(Res.string.pick_period)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ year-- }) { Icon(AppIcons.Previous, stringResource(Res.string.earlier)) }
                    Text("$year", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    IconButton({ year++ }) { Icon(AppIcons.Next, stringResource(Res.string.later)) }
                }
                (0 until 12).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        row.forEach { index ->
                            val value = Period(year, index + 1)
                            val name = months.getOrElse(index) { "" }
                            FilterChip(
                                period == value, { onPick(value) }, modifier = Modifier.weight(1f),
                                label = { Text(name.take(3), Modifier.fillMaxWidth().semantics { contentDescription = name }, textAlign = TextAlign.Center) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ onPick(Period(year)) }) { Text(stringResource(Res.string.whole_year, "$year")) } },
        dismissButton = { TextButton(onClose) { Text(stringResource(Res.string.cancel)) } },
    )
}
