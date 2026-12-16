package dev.eknath.dhanika.ui.screens.transaction

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.eknath.dhanika.room.EXPENSE_CATEGORY
import dev.eknath.dhanika.room.INCOME_CATEGORY
import dev.eknath.dhanika.room.models.LocalCategory
import dev.eknath.dhanika.room.models.transactions.LocalExpense
import dev.eknath.dhanika.room.models.transactions.LocalIncome
import dev.eknath.dhanika.ui.AddExpenseRequest
import dev.eknath.dhanika.ui.ErrorText
import dev.eknath.dhanika.ui.viewmodel.TransactionViewModel
import dev.eknath.dhanika.util.formatDate
import dev.eknath.dhanika.util.formatMoney
import dev.eknath.dhanika.util.parseMoney
import kotlin.time.Clock

@Composable
fun TransactionScreen(viewModel: TransactionViewModel) {
    val expenses by viewModel.expenses.collectAsState()
    val incomes by viewModel.incomes.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val isLoading by viewModel.isLoading
    val error by viewModel.error
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var transactionType by rememberSaveable { mutableStateOf(TransactionType.EXPENSE) }

    val addExpenseRequested by AddExpenseRequest.pending.collectAsState()
    LaunchedEffect(addExpenseRequested) {
        if (addExpenseRequested) {
            selectedTab = 0
            transactionType = TransactionType.EXPENSE
            showAddDialog = true
            AddExpenseRequest.done()
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = {
                transactionType = if (selectedTab == 0) TransactionType.EXPENSE else TransactionType.INCOME
                showAddDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = "Add Transaction")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            Text(
                text = "Transactions",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Expenses") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Income") }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                when (selectedTab) {
                    0 -> ExpenseList(expenses, viewModel)
                    1 -> IncomeList(incomes, viewModel)
                }
            }
        }

        if (showAddDialog) {
            AddTransactionDialog(
                type = transactionType,
                categories = categories,
                error = error,
                onDismiss = { showAddDialog = false },
                onSave = { transaction ->
                    when (transaction) {
                        is LocalExpense -> viewModel.saveExpense(transaction, onSuccess = {
                            showAddDialog = false
                        })
                        is LocalIncome -> viewModel.saveIncome(transaction, onSuccess = {
                            showAddDialog = false
                        })
                    }
                }
            )
        }
    }
}

@Composable
fun ExpenseList(expenses: List<LocalExpense>, viewModel: TransactionViewModel) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(expenses) { expense ->
            TransactionItem(
                title = expense.title,
                amountMinor = expense.amountMinor,
                date = expense.date,
                isExpense = true,
                onDelete = { viewModel.deleteExpense(expense) }
            )
        }
    }
}

@Composable
fun IncomeList(incomes: List<LocalIncome>, viewModel: TransactionViewModel) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(incomes) { income ->
            TransactionItem(
                title = income.title,
                amountMinor = income.amountMinor,
                date = income.date,
                isExpense = false,
                onDelete = { viewModel.deleteIncome(income) }
            )
        }
    }
}

@Composable
fun TransactionItem(
    title: String,
    amountMinor: Long,
    date: Long,
    isExpense: Boolean,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatDate(date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isExpense) "-" else "+"}${formatMoney(amountMinor)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isExpense) Color(0xFFF44336) else Color(0xFF4CAF50)
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete Transaction",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun AddTransactionDialog(
    type: TransactionType,
    categories: List<LocalCategory>,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (Any) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var pickedCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }

    val wanted = if (type == TransactionType.EXPENSE) EXPENSE_CATEGORY else INCOME_CATEGORY
    val options = categories.filter { it.accountType == wanted }
    val categoryId = pickedCategoryId ?: options.firstOrNull()?.categoryId
    val amountMinor = parseMoney(amount)?.takeIf { it > 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add ${if (type == TransactionType.EXPENSE) "Expense" else "Income"}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount") },
                    singleLine = true,
                    isError = amount.isNotEmpty() && amountMinor == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                if (options.isEmpty()) {
                    ErrorText("Add a category first, on the Categories screen.")
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        options.forEach {
                            FilterChip(
                                selected = it.categoryId == categoryId,
                                onClick = { pickedCategoryId = it.categoryId },
                                label = { Text(it.name) }
                            )
                        }
                    }
                }

                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && amountMinor != null && categoryId != null,
                onClick = {
                    val now = Clock.System.now().toEpochMilliseconds()
                    onSave(
                        when (type) {
                            TransactionType.EXPENSE -> LocalExpense(
                                id = now,
                                title = title.trim(),
                                amountMinor = amountMinor!!,
                                date = now,
                                createdDate = now,
                                updatedDate = now,
                                associatedCategoryId = categoryId!!
                            )

                            TransactionType.INCOME -> LocalIncome(
                                id = now,
                                title = title.trim(),
                                amountMinor = amountMinor!!,
                                date = now,
                                createdDate = now,
                                updatedDate = now,
                                associatedCategoryId = categoryId!!
                            )
                        }
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

enum class TransactionType {
    EXPENSE, INCOME
}
