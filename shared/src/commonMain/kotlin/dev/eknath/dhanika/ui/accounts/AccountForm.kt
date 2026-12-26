package dev.eknath.dhanika.ui.accounts

import androidx.compose.runtime.getValue
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountGroup
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.data.Payout
import dev.eknath.state.FormHandler
import dev.eknath.state.FormState
import dev.eknath.dhanika.util.parseBalance
import dev.eknath.dhanika.util.parseMoney
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.today
import dhanika.shared.generated.resources.*
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource

enum class AccountField { Type, Name, Purpose, Amount, Rate, Payout, Start, End, Monthly, SafetyNet, NetWorth, Archived }

internal val Map<AccountField, String>.type get() = AccountType.valueOf(getValue(AccountField.Type))
internal val AccountType.isDeposit get() = this == AccountType.FixedDeposit || this == AccountType.RecurringDeposit
internal val AccountType.hasRate get() = isDeposit || this == AccountType.Loan
internal val AccountType.hasMonthly get() = this == AccountType.RecurringDeposit || this == AccountType.Loan

/** Only fields that the type has are checked. A rate is optional, since not everyone knows theirs. */
fun checkAccount(values: Map<AccountField, String>): Map<AccountField, StringResource> = buildMap {
    val type = values.type
    fun text(field: AccountField) = values.getValue(field)
    if (text(AccountField.Name).isBlank()) put(AccountField.Name, Res.string.need_name)
    if (openingOf(text(AccountField.Amount)) == null) put(AccountField.Amount, Res.string.need_amount)
    if (type.hasRate && text(AccountField.Rate).isNotBlank() && (parseMoney(text(AccountField.Rate)) ?: 100_01) > 100_00) put(AccountField.Rate, Res.string.need_rate)
    if (type.hasMonthly && text(AccountField.Monthly).isNotBlank() && parseMoney(text(AccountField.Monthly)) == null) put(AccountField.Monthly, Res.string.need_amount)
    if (type.isDeposit && text(AccountField.End).isNotEmpty() && text(AccountField.End) <= text(AccountField.Start)) put(AccountField.End, Res.string.need_end)
}

/** Writes the form over [before], so what the form doesn't show is kept. */
fun Map<AccountField, String>.toAccount(before: Account?): Account {
    val type = type
    val amount = requireNotNull(openingOf(getValue(AccountField.Amount)))
    return (before ?: Account(name = "")).copy(
        name = getValue(AccountField.Name).trim(),
        type = type,
        purpose = getValue(AccountField.Purpose).trim(),
        openingMinor = if (type.group == AccountGroup.Owed) -amount else amount,
        rateBasis = parseMoney(getValue(AccountField.Rate))?.toInt()?.takeIf { type.hasRate },
        payout = Payout.valueOf(getValue(AccountField.Payout)).takeIf { type == AccountType.FixedDeposit },
        startDay = LocalDate.parse(getValue(AccountField.Start)).takeIf { type.isDeposit },
        endDay = getValue(AccountField.End).takeIf { type.isDeposit && it.isNotEmpty() }?.let(LocalDate::parse),
        monthlyMinor = parseMoney(getValue(AccountField.Monthly))?.takeIf { type.hasMonthly && it > 0 },
        inSafetyNet = getValue(AccountField.SafetyNet).toBoolean() && type.group != AccountGroup.Owed,
        inNetWorth = getValue(AccountField.NetWorth).toBoolean(),
        archived = getValue(AccountField.Archived).toBoolean(),
    )
}

/** Nothing typed is 0, so a new account doesn't start with a "0" to delete. */
private fun openingOf(text: String) = if (text.isBlank()) 0L else parseBalance(text)

private fun valuesOf(account: Account?, type: AccountType, name: String) = mapOf(
    AccountField.Type to (account?.type ?: type).name,
    AccountField.Name to (account?.name ?: name),
    AccountField.Purpose to account?.purpose.orEmpty(),
    AccountField.Amount to account?.openingMinor?.takeIf { it != 0L }?.let { editableMoney(if (account.type.group == AccountGroup.Owed) -it else it) }.orEmpty(),
    AccountField.Rate to account?.rateBasis?.let { editableMoney(it.toLong()) }.orEmpty(),
    AccountField.Payout to (account?.payout ?: Payout.AtEnd).name,
    AccountField.Start to (account?.startDay ?: today()).toString(),
    AccountField.End to account?.endDay?.toString().orEmpty(),
    AccountField.Monthly to account?.monthlyMinor?.let(::editableMoney).orEmpty(),
    AccountField.SafetyNet to (account?.inSafetyNet ?: false).toString(),
    AccountField.NetWorth to (account?.inNetWorth ?: true).toString(),
    AccountField.Archived to (account?.archived ?: false).toString(),
)

/** Adds an account, starting with [type] and [name], or edits [before]. */
class AccountForm(before: Account? = null, type: AccountType = AccountType.Bank, name: String = "") : FormState<AccountField, StringResource, Account> by FormHandler(valuesOf(before, type, name), ::checkAccount, { it.toAccount(before) })
