package dev.eknath.dhanika.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.repository.TransactionRepository
import dev.eknath.dhanika.room.models.transactions.LocalExpense
import dev.eknath.dhanika.util.monthRange
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Clock
import org.koin.android.annotation.KoinViewModel

data class HomeState(
    val spentMinor: Long = 0,
    val earnedMinor: Long = 0,
    val recent: List<LocalExpense> = emptyList()
)

@KoinViewModel
class HomeViewModel(repository: TransactionRepository) : ViewModel() {
    private val month = monthRange(Clock.System.now())

    val state: StateFlow<HomeState> = combine(
        repository.observeExpenseTotal(month),
        repository.observeIncomeTotal(month),
        repository.observeRecentExpenses(limit = 5),
        ::HomeState
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeState())
}
