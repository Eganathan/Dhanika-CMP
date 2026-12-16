package dev.eknath.dhanika.ui.repeats

import dev.eknath.dhanika.util.currentDay
import kotlinx.datetime.plus
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountGroup
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.RepeatRow
import dev.eknath.reminders.Reminder
import dev.eknath.reminders.Reminders
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.getString

private const val EVENING = 20

/** Keeps the phone's list up to date while the app is open, which is the only time the data changes. */
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun publishReminders(ledger: Ledger, reminders: Reminders) {
    val recorded = currentDay().flatMapLatest { day -> ledger.hasEntryOn(day).map { day to it } }
    combine(ledger.preferences, ledger.repeats, ledger.accounts, recorded) { preferences, repeats, accounts, (day, isRecorded) ->
        (if (preferences.reminds) remindersOf(repeats, accounts, day) else emptyList()) + if (preferences.remindsDaily) dailyReminders(day, isRecorded) else emptyList()
    }.distinctUntilChanged().collect(reminders::publish)
}

/** For two weeks, and opening the app plans them anew. So it goes quiet for someone who stopped using it. */
internal suspend fun dailyReminders(now: LocalDate, isRecorded: Boolean): List<Reminder> {
    val title = getString(Res.string.remind_daily)
    val text = getString(Res.string.remind_daily_text)
    return (if (isRecorded) 1..14 else 0..13).map { now.plus(it, DateTimeUnit.DAY) }.map { Reminder("daily-$it", title, text, it, EVENING, "daily") }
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
