package dev.eknath.dhanika.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.eknath.dhanika.data.CategoryIcon
import dev.eknath.dhanika.data.CategorySpend
import dev.eknath.dhanika.data.Ledger
import dev.eknath.components.Ring
import dev.eknath.components.Slice
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.forMoney
import dev.eknath.dhanika.ui.transactions.of
import dev.eknath.dhanika.util.Period
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

class RingPart(val name: String, val minor: Long, val color: Long, val icon: CategoryIcon?)

/**
 * Categories as a ring of [whole]. Pressing one puts it in the middle, and pressing the middle then opens it, if there is something [to open][onOpen]. Otherwise [idle] is there.
 * The same categories are always in a list on the screen too, which is what a screen reader uses.
 */
@Composable
fun PartsRing(parts: List<RingPart>, whole: Long, modifier: Modifier = Modifier, onOpen: ((Int) -> Unit)?, idle: @Composable () -> Unit) {
    var name by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = parts.indexOfFirst { it.name == name }.takeIf { it >= 0 }
    val all = parts.sumOf { it.minor }
    Ring(parts.map { Slice(it.minor.toFloat() / whole.coerceAtLeast(1), dotColor(it.color)) }, modifier, width = 26.dp, chosen = chosen, onChoose = { index -> name = index?.let { parts[it].name } }) {
        AnimatedContent(chosen, transitionSpec = { fadeIn() togetherWith fadeOut() }, contentAlignment = Alignment.Center) { index ->
            val part = index?.let(parts::getOrNull)
            if (part == null) idle()
            else Column(
                // Inside the ring's line, and smaller where the ring is.
                Modifier.padding(26.dp).size(180.dp).clip(CircleShape).then(if (onOpen == null) Modifier else Modifier.clickable(onClickLabel = stringResource(Res.string.ring_open)) { onOpen(index) }).padding(Space.m),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(part.icon.vector, null, Modifier.size(24.dp), tint = dotColor(part.color))
                Text(part.name, Modifier.widthIn(max = 150.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(
                    money(part.minor), style = MaterialTheme.typography.headlineMedium.forMoney().copy(color = MaterialTheme.colorScheme.onBackground),
                    maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 28.sp),
                )
                Text(shareOf(part.minor, all), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (onOpen != null) Text(stringResource(Res.string.ring_open), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            }
        }
    }
}

/** What was spent in a category in a month. Goes inside a SheetFor. */
@Composable
fun SpentSheet(category: CategorySpend, month: Period, account: Long?, onOpen: (Long) -> Unit, onClose: () -> Unit) {
    val ledger = koinInject<Ledger>()
    val rows by remember(category.id, month, account) { ledger.entries(month).map { all -> all.filter { it.entry.categoryId == category.id }.of(account) } }.collectAsState(emptyList())
    RowsSheet(category.name, rows, onOpen, onClose)
}
