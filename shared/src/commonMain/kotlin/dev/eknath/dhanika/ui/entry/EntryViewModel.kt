package dev.eknath.dhanika.ui.entry

import dev.eknath.dhanika.data.EntryRow
import kotlinx.coroutines.flow.combine
import dev.eknath.dhanika.ui.categories.CategoryForm
import dev.eknath.dhanika.ui.accounts.AccountForm
import dev.eknath.state.compose.submit
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.state.Answer
import dev.eknath.state.ContentState
import dev.eknath.dhanika.ui.AccountFilter
import dev.eknath.dhanika.ui.EntryRoute
import dev.eknath.state.compose.keepIn
import dev.eknath.state.compose.restoreFrom
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.launch

/** The form, and what can be picked in it. [often] is what gets recorded again and again, to fill in at once. */
class EntryData(val form: EntryForm, val entry: Entry?, val categories: List<Category>, val accounts: List<AccountBalance>, val often: List<EntryRow> = emptyList(), val tags: List<String> = emptyList())

/** Adds or edits a transaction, see [EntryRoute]. What was typed survives the system closing the app. */
class EntryViewModel(route: EntryRoute, private val ledger: Ledger, private val filter: AccountFilter, private val saved: SavedStateHandle) : ViewModel() {
    private val id = route.id
    private val _state = MutableStateFlow<ContentState<EntryData>>(ContentState.Loading)
    val state: StateFlow<ContentState<EntryData>> = _state

    /** What the form picks from, as the app already holds it. */
    private class Known(val categories: List<Category>, val balances: List<AccountBalance>, val tags: List<String>, val often: List<EntryRow>, val lastAccount: Long)

    /** From memory, or null in the moment after the app starts, before Room has answered. */
    private fun known(): Known? = Known(
        ledger.keptCategories.now ?: return null, ledger.keptBalances.now ?: return null, ledger.keptTagCounts.now?.keys?.toList() ?: return null,
        ledger.keptOften.now ?: return null, ledger.keptLastAccount.now ?: return null,
    )

    private suspend fun waitForKnown() = Known(
        ledger.keptCategories.flow.first(), ledger.keptBalances.flow.first(), ledger.keptTagCounts.flow.first().keys.toList(),
        ledger.keptOften.flow.first(), ledger.keptLastAccount.flow.first(),
    )

    init {
        // A new transaction starts from memory, so the form is there in its first frame: no loading, nothing fetched.
        val ready = if (id == 0L && route.copy == 0L) known() else null
        if (ready != null) begin(route, null, null, ready)
        else viewModelScope.launch {
            val entry = if (id == 0L) null else ledger.entry(id)
            if (id != 0L && entry == null) {
                _state.value = ContentState.Empty
                return@launch
            }
            val copy = if (route.copy == 0L) null else ledger.entry(route.copy)
            begin(route, entry, copy, known() ?: waitForKnown())
        }
    }

    private fun begin(route: EntryRoute, entry: Entry?, copy: Entry?, known: Known) {
        val often = if (id == 0L && copy == null && route.to == 0L) known.often else emptyList()
        val accounts = offered(known.balances, entry ?: copy)
        val to = route.to.takeIf { to -> accounts.any { it.account.id == to } } // a pinned shortcut can outlive its account
        val form = EntryForm(entry, startAccount(accounts.map { it.account }, route.account, to, known.lastAccount), to, if (to != null) EntryKind.Transfer else EntryKind.valueOf(route.kind), copy)
        form.restoreFrom(saved)
        viewModelScope.launch { form.keepIn(saved) }
        fun data(categories: List<Category>, balances: List<AccountBalance>, tags: List<String>): EntryData {
            val known = entry ?: copy
            val offered = offered(balances, known)
            val choices = categories.filter { !it.archived || it.id == known?.categoryId }
            return EntryData(form, entry, choices, offered, often.filter { row -> choices.any { it.id == row.entry.categoryId } && offered.any { it.account.id == row.entry.accountId } }, tags.take(8))
        }
        _state.value = ContentState.Content(data(known.categories, known.balances, known.tags))
        // Then it follows memory, without queries of its own: a category added from the form, or memory catching up.
        val shown = Triple(known.categories, known.balances, known.tags)
        viewModelScope.launch {
            combine(ledger.keptCategories.flow, ledger.keptBalances.flow, ledger.keptTagCounts.flow) { c, b, t -> Triple(c, b, t.keys.toList()) }
                .dropWhile { it == shown }.collect { (c, b, t) -> _state.value = ContentState.Content(data(c, b, t)) }
        }
    }

    /** An archived one is offered only where it is already used. */
    private fun offered(accounts: List<AccountBalance>, entry: Entry?) =
        accounts.filter { !it.account.archived || it.account.id == entry?.accountId || it.account.id == entry?.toAccountId }

    /** The [asked] account, the one being looked at, or the one used last: the first that can be picked. */
    private fun startAccount(accounts: List<Account>, asked: Long, to: Long?, last: Long): Long? {
        val wishes = listOf(asked, filter.chosenAmong(accounts), last)
        val choices = accounts.filter { it.id != to }
        return wishes.firstOrNull { wish -> choices.any { it.id == wish } } ?: choices.firstOrNull()?.id
    }

    fun save(form: EntryForm) = submit(form) { entry -> form.repeatOf(entry)?.let { ledger.save(entry, it) } ?: ledger.save(entry) }

    // What is missing can be added from the form, and is then picked in it.
    fun addAccount(form: EntryForm, field: EntryField, account: AccountForm) = submit(account) { ledger.save(it).pickedIn(form, field) }
    fun addCategory(form: EntryForm, category: CategoryForm) = submit(category) { ledger.save(it).pickedIn(form, EntryField.Category) }

    private fun Answer<Long>.pickedIn(form: EntryForm, field: EntryField) = also { if (it is Answer.Success) form.change(field, it.data.toString()) }
}
