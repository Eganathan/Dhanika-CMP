package dev.eknath.dhanika.ui

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.Clock
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import dev.eknath.dhanika.ui.accounts.AccountForm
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
import dev.eknath.dhanika.util.currentDay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The choices that the whole app depends on. */
class AppViewModel(private val ledger: Ledger) : ViewModel() {
    val state = ledger.preferences.asContent().stateFor(viewModelScope)

    init {
        viewModelScope.launch {
            // A new day, a new repeating transaction or a restored backup can each bring something due.
            combine(currentDay(), ledger.repeats) { day, repeats -> day.takeIf { repeats.any { it.repeat.addsItself && it.repeat.nextDay <= day } } }
                .filterNotNull().collect { ledger.addDue(it) }
        }
    }

    /** The cards and loans an app shortcut can name. */
    val payable = ledger.accounts.map { list -> list.filter { it.canBePaid } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** For the first steps, before there are screens with models of their own. */
    val balances = ledger.balances.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun save(form: AccountForm) = submit(form) { ledger.save(it) }

    fun start(form: WelcomeForm) = submit(form) { first -> ledger.change { it.copy(currency = first.currency, monthlyLimitMinor = first.limitMinor, welcomed = true) } }
    fun coverMonths(form: SafetyForm) = submit(form) { months -> ledger.change { it.copy(safetyMonths = months) } }

    fun choose(currency: Currency, onFail: () -> Unit) = change(onFail) { it.copy(currency = currency) }
    fun choose(theme: ThemeChoice, onFail: () -> Unit) = change(onFail) { it.copy(theme = theme) }
    fun nameInShortcut(accountId: Long?, onFail: () -> Unit) = change(onFail) { it.copy(shortcutAccountId = accountId) }
    fun remind(on: Boolean, onFail: () -> Unit) = change(onFail) { it.copy(reminds = on) }
    fun showHours24(on: Boolean, onFail: () -> Unit) = change(onFail) { it.copy(hours24 = on) }
    fun startMonthOn(day: Int, onFail: () -> Unit) = change(onFail) { it.copy(monthStart = day) }
    fun lock(on: Boolean, onFail: () -> Unit) = change(onFail) { it.copy(locked = on) }
    fun remindDaily(on: Boolean, onFail: () -> Unit) = change(onFail) { it.copy(remindsDaily = on) }
    fun showDemo(currency: Currency, onFail: () -> Unit) = write(onFail) { ledger.showDemo(currency) }
    fun startAgain(onFail: () -> Unit) = write(onFail) { ledger.startAgain() }

    /** Whether the owner of the device was recognised. It is kept here so that turning the phone doesn't ask again, and it ends with the app. */
    var isOwner by mutableStateOf(false)
        private set
    private var leftAt: Instant? = null

    fun recognised() { isOwner = true }
    fun left() { leftAt = Clock.System.now() }

    /** A short look at another app doesn't ask again. */
    fun cameBack() {
        val away = leftAt?.let { (Clock.System.now() - it).absoluteValue } ?: return // the clock of the phone, because others stop while it sleeps
        leftAt = null
        if (away > 1.minutes) isOwner = false
    }

    private fun change(onFail: () -> Unit, change: (Preferences) -> Preferences) = write(onFail) { ledger.change(change) }
}

/** Runs a save that outlives the composable that asked for it. */
internal fun ViewModel.write(onFail: () -> Unit, block: suspend () -> Answer<*>) {
    viewModelScope.launch { if (block() is Answer.Failure) onFail() }
}
