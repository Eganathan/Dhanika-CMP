package dev.eknath.dhanika.ui.entry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.state.Answer
import dev.eknath.dhanika.state.ContentState
import dev.eknath.dhanika.state.FormHandler
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.parseMoney
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.need_account
import dhanika.shared.generated.resources.need_amount
import dhanika.shared.generated.resources.need_category
import dhanika.shared.generated.resources.need_more_than_zero
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource

enum class EntryField { Kind, Amount, Category, Account, Day, Note }

typealias EntryFormHandler = FormHandler<EntryField, StringResource>

class EntryForm(val handler: EntryFormHandler, val entry: Entry?, val categories: List<Category>, val accounts: List<Account>)

fun checkEntry(values: Map<EntryField, String>): Map<EntryField, StringResource> = buildMap {
    val amount = parseMoney(values.getValue(EntryField.Amount))
    if (amount == null) put(EntryField.Amount, Res.string.need_amount)
    if (amount == 0L) put(EntryField.Amount, Res.string.need_more_than_zero)
    if (values.getValue(EntryField.Category).isEmpty()) put(EntryField.Category, Res.string.need_category)
    if (values.getValue(EntryField.Account).isEmpty()) put(EntryField.Account, Res.string.need_account)
}

/** Adds a transaction, or edits the one with [id]. What was typed survives the system closing the app. */
class EntryViewModel(private val id: Long, private val ledger: Ledger, private val saved: SavedStateHandle) : ViewModel() {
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
            val accounts = ledger.accounts.first().filter { !it.archived || it.id == entry?.accountId }
            val handler = EntryFormHandler(initialValues(entry, startAccount(accounts)), ::checkEntry)
            handler.change(EntryField.entries.mapNotNull { field -> saved.get<String>(field.name)?.let { field to it } }.toMap())
            _state.value = ContentState.Content(EntryForm(handler, entry, categories, accounts))
            handler.state.collect { form -> form.values.forEach { (field, value) -> saved[field.name] = value } }
        }
    }

    /** The account used last, if it can still be picked. */
    private suspend fun startAccount(accounts: List<Account>): Long? {
        val last = ledger.recent(1).first().firstOrNull()?.entry?.accountId
        return (accounts.find { it.id == last } ?: accounts.firstOrNull())?.id
    }

    private fun initialValues(entry: Entry?, startAccount: Long?) = mapOf(
        EntryField.Kind to (entry?.kind ?: EntryKind.Expense).name,
        EntryField.Amount to (entry?.let { editableMoney(it.amountMinor) } ?: ""),
        EntryField.Category to (entry?.categoryId?.toString() ?: ""),
        EntryField.Account to (entry?.accountId ?: startAccount)?.toString().orEmpty(),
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
    categoryId = getValue(EntryField.Category).toLong(),
    accountId = getValue(EntryField.Account).toLong(),
    day = LocalDate.parse(getValue(EntryField.Day)),
    note = getValue(EntryField.Note).trim(),
)
