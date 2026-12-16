package dev.eknath.dhanika.ui.entry

import dev.eknath.state.FormState
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.state.FormHandler
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.parseMoney
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.need_account
import dhanika.shared.generated.resources.need_amount
import dhanika.shared.generated.resources.need_category
import dhanika.shared.generated.resources.need_more_than_zero
import dhanika.shared.generated.resources.need_other_account
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource

enum class EntryField { Kind, Amount, Category, Account, ToAccount, Day, Note }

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

private fun valuesOf(entry: Entry?, account: Long?, to: Long?, kind: EntryKind) = mapOf(
    EntryField.Kind to (entry?.kind ?: kind).name,
    EntryField.Amount to (entry?.let { editableMoney(it.amountMinor) } ?: ""),
    EntryField.Category to (entry?.categoryId?.toString() ?: ""),
    EntryField.Account to (entry?.accountId ?: account)?.toString().orEmpty(),
    EntryField.ToAccount to (entry?.toAccountId ?: to)?.toString().orEmpty(),
    EntryField.Day to (entry?.day ?: today()).toString(),
    EntryField.Note to entry?.note.orEmpty(),
)

/** Edits [entry], or adds one that starts with the rest. */
class EntryForm(entry: Entry?, account: Long?, to: Long?, kind: EntryKind) : FormState<EntryField, StringResource, Entry> by FormHandler(
    valuesOf(entry, account, to, kind), ::checkEntry, { it.toEntry(entry?.id ?: 0) },
) {
    /** A category belongs to one kind, so changing the kind clears it. */
    fun changeKind(kind: EntryKind) {
        if (state.value[EntryField.Kind] != kind.name) change(mapOf(EntryField.Kind to kind.name, EntryField.Category to ""))
    }
}
