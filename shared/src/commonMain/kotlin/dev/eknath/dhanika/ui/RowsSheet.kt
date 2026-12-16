package dev.eknath.dhanika.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.eknath.components.Sheet
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.EntryRow
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Space

/** Transactions that belong together, with what they add up to. */
@Composable
fun RowsSheet(title: String, rows: List<EntryRow>, onOpen: (Long) -> Unit, onClose: () -> Unit) = Sheet(onClose) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.m, Alignment.Start), Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SheetTitle(title) }
        listOf(EntryKind.Income, EntryKind.Expense).forEach { kind ->
            val sum = rows.filter { it.entry.kind == kind }.sumOf { it.entry.amountMinor }
            if (sum > 0) MoneyText((if (kind == EntryKind.Income) "+" else "") + money(sum), style = MaterialTheme.typography.titleMedium, color = kind.color ?: MaterialTheme.colorScheme.onSurface)
        }
    }
    LazyColumn(Modifier.heightIn(max = 480.dp)) { items(rows, key = { it.entry.id }) { EntryLine(it, showDay = true) { onOpen(it.entry.id) } } }
}
