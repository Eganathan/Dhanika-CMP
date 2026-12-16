package dev.eknath.dhanika.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.Preferences
import dev.eknath.dhanika.data.ThemeChoice
import dev.eknath.state.Answer
import dev.eknath.state.asContent
import dev.eknath.state.compose.submit
import dev.eknath.state.stateFor
import dev.eknath.dhanika.util.Currency
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The choices that the whole app depends on. */
class AppViewModel(private val ledger: Ledger) : ViewModel() {
    val state = ledger.preferences.asContent().stateFor(viewModelScope)

    /** The cards and loans an app shortcut can name. */
    val payable = ledger.accounts.map { list -> list.filter { it.canBePaid } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun start(form: WelcomeForm) = submit(form) { first -> ledger.change { it.copy(currency = first.currency, monthlyLimitMinor = first.limitMinor, welcomed = true) } }
    fun coverMonths(form: SafetyForm) = submit(form) { months -> ledger.change { it.copy(safetyMonths = months) } }

    fun choose(currency: Currency, onFail: () -> Unit) = change(onFail) { it.copy(currency = currency) }
    fun choose(theme: ThemeChoice, onFail: () -> Unit) = change(onFail) { it.copy(theme = theme) }
    fun nameInShortcut(accountId: Long?, onFail: () -> Unit) = change(onFail) { it.copy(shortcutAccountId = accountId) }
    fun startAgain(onFail: () -> Unit) = write(onFail) { ledger.startAgain() }

    private fun change(onFail: () -> Unit, change: (Preferences) -> Preferences) = write(onFail) { ledger.change(change) }
}

/** Runs a save that outlives the composable that asked for it. */
internal fun ViewModel.write(onFail: () -> Unit, block: suspend () -> Answer<*>) {
    viewModelScope.launch { if (block() is Answer.Failure) onFail() }
}
