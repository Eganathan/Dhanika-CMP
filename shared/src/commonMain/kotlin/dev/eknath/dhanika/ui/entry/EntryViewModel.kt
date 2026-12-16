package dev.eknath.dhanika.ui.entry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.state.Answer
import dev.eknath.dhanika.state.ContentState
import dev.eknath.dhanika.state.FormHandler
import dev.eknath.dhanika.ui.AccountFilter
import dev.eknath.dhanika.ui.EntryRoute
import dev.eknath.dhanika.ui.keepIn
import dev.eknath.dhanika.ui.restoreFrom
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.parseMoney
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.need_account
import dhanika.shared.generated.resources.need_amount
import dhanika.shared.generated.resources.need_category
import dhanika.shared.generated.resources.need_more_than_zero
import dhanika.shared.generated.resources.need_other_account
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource

enum class EntryField { Kind, Amount, Category, Account, ToAccount, Day, Note }

typealias EntryFormHandler = FormHandler<EntryField, StringResource>

class EntryForm(val handler: EntryFormHandler, val entry: Entry?, val categories: List<Category>, val accounts: List<AccountBalance>)

fun checkEntry(values: Map<EntryField, String>): Map<EntryField, StringResource> = buildMap {
    val amount = parseMoney(values.getValue(EntryField.Amount))
    if (amount == null) put(EntryField.Amount, Res.string.need_amount)
    if (amount == 0L) put(EntryField.Amount, Res.string.need_more_than_zero)
    if (values[EntryField.Kind] == EntryKind.Transfer.name) {
        val to = values.getValue(EntryField.ToAccount)
        if (to.isEmpty() || to == values[EntryField.Account]) put(EntryField.ToAccount, Res.string.need_other_account)
    } else if (values.getValue(EntryField.Category).isEmpty()) {
        put(EntryField.Category, Res.string.need_category)
    }
    if (values.getValue(EntryField.Account).isEmpty()) put(EntryField.Account, Res.string.need_account)
}

/** Adds or edits a transaction, see [EntryRoute]. What was typed survives the system closing the app. */
class EntryViewModel(form: EntryRoute, private val ledger: Ledger, private val filter: AccountFilter, private val saved: SavedStateHandle) : ViewModel() {
    private val id = form.id
    private val _state = MutableStateFlow<ContentState<EntryForm>>(ContentState.Loading)
    val state: StateFlow<ContentState<EntryForm>> = _state

    init {
        viewModelScope.launch {
            val entry = if (id == 0L) null else ledger.entry(id)
            if (id != 0L && entry == null) {
                _state.value = ContentState.Empty
                return@launch
            }
            // An archived one is offered only where it is already used.
            val categories = ledger.categories.first().filter { !it.archived || it.id == entry?.categoryId }
            val accounts = ledger.balances.first().filter { !it.account.archived || it.account.id == entry?.accountId || it.account.id == entry?.toAccountId }
            val to = form.to.takeIf { to -> accounts.any { it.account.id == to } } // a pinned shortcut can outlive its account
            val handler = EntryFormHandler(initialValues(entry, startAccount(accounts.map { it.account }, form.account, to), to, if (to != null) EntryKind.Transfer else EntryKind.valueOf(form.kind)), ::checkEntry)
            handler.restoreFrom(saved)
            _state.value = ContentState.Content(EntryForm(handler, entry, categories, accounts))
            handler.keepIn(saved)
        }
    }

    /** The [asked] account, the one being looked at, or the one used last: the first that can be picked. */
    private suspend fun startAccount(accounts: List<Account>, asked: Long, to: Long?): Long? {
        val wishes = listOf(asked, filter.chosen.first()?.id, ledger.recent(1).first().firstOrNull()?.entry?.accountId)
        val choices = accounts.filter { it.id != to }
        return wishes.firstOrNull { wish -> choices.any { it.id == wish } } ?: choices.firstOrNull()?.id
    }

    private fun initialValues(entry: Entry?, startAccount: Long?, to: Long?, kind: EntryKind) = mapOf(
        EntryField.Kind to (entry?.kind ?: kind).name,
        EntryField.Amount to (entry?.let { editableMoney(it.amountMinor) } ?: ""),
        EntryField.Category to (entry?.categoryId?.toString() ?: ""),
        EntryField.Account to (entry?.accountId ?: startAccount)?.toString().orEmpty(),
        EntryField.ToAccount to (entry?.toAccountId ?: to)?.toString().orEmpty(),
        EntryField.Day to (entry?.day ?: today()).toString(),
        EntryField.Note to entry?.note.orEmpty(),
    )

    /** A category belongs to one kind, so changing the kind clears it. */
    fun changeKind(form: EntryForm, kind: EntryKind) {
        if (form.handler.state.value[EntryField.Kind] != kind.name) {
            form.handler.change(mapOf(EntryField.Kind to kind.name, EntryField.Category to ""))
        }
    }

    fun save(form: EntryForm) {
        viewModelScope.launch { form.handler.submit { ledger.save(it.toEntry(id)) } }
    }

    fun delete(entry: Entry, onFail: () -> Unit, onDone: () -> Unit) = write(onFail) {
        ledger.delete(entry).also { if (it is Answer.Success<*>) onDone() }
    }
}

internal fun Map<EntryField, String>.toEntry(id: Long) = Entry(
    id = id,
    kind = EntryKind.valueOf(getValue(EntryField.Kind)),
    amountMinor = requireNotNull(parseMoney(getValue(EntryField.Amount))),
    categoryId = getValue(EntryField.Category).toLongOrNull()?.takeIf { getValue(EntryField.Kind) != EntryKind.Transfer.name },
    accountId = getValue(EntryField.Account).toLong(),
    toAccountId = getValue(EntryField.ToAccount).toLongOrNull()?.takeIf { getValue(EntryField.Kind) == EntryKind.Transfer.name },
    day = LocalDate.parse(getValue(EntryField.Day)),
    note = getValue(EntryField.Note).trim(),
)
