package dev.eknath.dhanika.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.EmptyMessage
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.EntryLine
import dev.eknath.dhanika.ui.dayName
import dev.eknath.dhanika.ui.entry.EntryScreen
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.monthName
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.*
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** A list. On a wide window the form opens beside it, otherwise [onOpen] shows it as its own screen. */
@Composable
fun TransactionsScreen(onOpen: (Long) -> Unit) {
    if (LocalWindowWidth.current != WindowWidth.Expanded) {
        MonthPane(selected = 0, onOpen = onOpen)
        return
    }
    var selected by rememberSaveable { mutableLongStateOf(0) }
    var opened by rememberSaveable { mutableIntStateOf(0) } // a new form each time, also for the same transaction
    Row {
        Box(Modifier.weight(1f)) { MonthPane(selected) { selected = it; opened++ } }
        VerticalDivider()
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (selected == 0L) {
                EmptyMessage(stringResource(Res.string.pick_one), stringResource(Res.string.pick_one_text))
            } else {
                key(opened) { EntryScreen(selected, onClose = { selected = 0 }, modelKey = "pane-$opened", beside = true) }
            }
        }
    }
}

@Composable
private fun MonthPane(selected: Long, onOpen: (Long) -> Unit) {
    val model = koinViewModel<TransactionsViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    val now = today().yearMonth
    val month by model.month.collectAsStateWithLifecycle(now)
    val search by model.search.collectAsStateWithLifecycle()
    val kind by model.kind.collectAsStateWithLifecycle(null)
    val name = monthName(month, now)

    Page {
        ScreenTitle(name, actions = {
            IconButton(model::earlier) { Icon(AppIcons.Previous, stringResource(Res.string.previous_month)) }
            IconButton(model::later) { Icon(AppIcons.Next, stringResource(Res.string.next_month)) }
        })
        OutlinedTextField(
            value = search,
            onValueChange = model::search,
            placeholder = { Text(stringResource(Res.string.search), maxLines = 1) },
            leadingIcon = { Icon(AppIcons.Search, null) },
            trailingIcon = { if (search.isNotEmpty()) IconButton({ model.search("") }) { Icon(AppIcons.Close, stringResource(Res.string.clear_search)) } },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.padding(vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            listOf(null to Res.string.all, EntryKind.Expense to Res.string.expenses, EntryKind.Income to Res.string.income).forEach { (value, label) ->
                FilterChip(kind == value, { model.show(value) }, label = { Text(stringResource(label)) })
            }
        }
        ContentHost(state) { list ->
            if (list.groups.isEmpty()) {
                if (list.filtered) EmptyMessage(stringResource(Res.string.no_match), stringResource(Res.string.no_match_text))
                else EmptyMessage(stringResource(Res.string.month_empty, name), stringResource(Res.string.month_empty_text))
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    list.groups.forEach { group ->
                        item(key = "day-${group.day}", contentType = "day") {
                            SectionTitle(dayName(group.day), Modifier.padding(top = Space.m)) {
                                if (group.spentMinor > 0) {
                                    MoneyText(money(group.spentMinor), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        items(group.rows, key = { it.entry.id }, contentType = { "entry" }) { row ->
                            EntryLine(row, showDay = false, selected = row.entry.id == selected) { onOpen(row.entry.id) }
                        }
                    }
                }
            }
        }
    }
}
