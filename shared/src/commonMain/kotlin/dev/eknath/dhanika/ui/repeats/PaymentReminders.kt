package dev.eknath.dhanika.ui.repeats

import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountGroup
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.RepeatRow
import dev.eknath.dhanika.util.today
import dev.eknath.reminders.Reminder
import dev.eknath.reminders.Reminders
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.getString

/** Keeps the phone's list up to date while the app is open, which is the only time the data changes. */
suspend fun publishReminders(ledger: Ledger, reminders: Reminders) {
    combine(ledger.preferences, ledger.repeats, ledger.accounts) { preferences, repeats, accounts ->
        if (preferences.reminds) remindersOf(repeats, accounts, today()) else emptyList()
    }.distinctUntilChanged().collect(reminders::publish)
}

/** Money that has to go out is announced the day before, income isn't. Amounts stay out: a locked phone shows this to anyone. */
internal suspend fun remindersOf(repeats: List<RepeatRow>, accounts: List<Account>, now: LocalDate): List<Reminder> {
    val payments = repeats.filter { it.repeat.kind != EntryKind.Income }.map {
        val name = it.repeat.note.ifEmpty { it.categoryName ?: it.toAccountName.orEmpty() }
        val text = getString(if (it.repeat.addsItself) Res.string.remind_tomorrow_itself else Res.string.remind_tomorrow_ask)
        Reminder("repeat-${it.repeat.id}", getString(Res.string.remind_tomorrow, name), text, it.repeat.nextDay.minus(1, DateTimeUnit.DAY))
    }
    val deposits = accounts.filter { !it.archived && it.type.group == AccountGroup.Savings }.mapNotNull { account ->
        account.endDay?.let { Reminder("account-${account.id}", getString(Res.string.remind_ends, account.name), getString(Res.string.remind_ends_text), it) }
    }
    return (payments + deposits).filter { it.day >= now }
}
