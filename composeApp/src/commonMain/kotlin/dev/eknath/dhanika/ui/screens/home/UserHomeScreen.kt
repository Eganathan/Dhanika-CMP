package dev.eknath.dhanika.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.eknath.dhanika.ui.viewmodel.HomeViewModel
import dev.eknath.dhanika.util.formatDate
import dev.eknath.dhanika.util.formatMoney

@Composable
fun UserHomeScreen(viewModel: HomeViewModel, onAddExpense: () -> Unit) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Spent this month", style = MaterialTheme.typography.labelLarge)
                Text(
                    formatMoney(state.spentMinor),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text("Income: ${formatMoney(state.earnedMinor)}", style = MaterialTheme.typography.bodyMedium)
            }
        }

        Button(onClick = onAddExpense, modifier = Modifier.fillMaxWidth()) { Text("Add expense") }

        Text("Recent expenses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (state.recent.isEmpty()) Text("Nothing yet.")
        state.recent.forEach { expense ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(expense.title)
                    Text(formatDate(expense.date), style = MaterialTheme.typography.bodySmall)
                }
                Text(formatMoney(expense.amountMinor), fontWeight = FontWeight.Bold)
            }
        }
    }
}
