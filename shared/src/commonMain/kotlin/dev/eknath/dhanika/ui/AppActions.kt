package dev.eknath.dhanika.ui

import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountGroup
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Ledger
import dev.eknath.shortcuts.Shortcut
import dev.eknath.shortcuts.Shortcuts
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.getString

/** What can be started from outside the screens: a widget button, an app shortcut or a key. Pinned shortcuts keep these names. */
const val ADD_EXPENSE = "add_expense"
private const val ADD_INCOME = "add_income"
private const val ADD_TRANSFER = "add_transfer"
private const val PAY = "pay:"

/** The form that something outside the screens asked for. It waits here until the screens are ready. */
object FormRequest {
    private val state = MutableStateFlow<EntryRoute?>(null)
    val pending: StateFlow<EntryRoute?> = state

    fun ask(form: EntryRoute) { state.value = form }
    fun done() { state.value = null }
}

/** Settings, asked for from outside the screens, such as by the Mac's menu. It waits like a form does. */
object SettingsRequest {
    private val state = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = state

    fun ask() { state.value = true }
    fun done() { state.value = false }
}

/** Opens the form for an action. Anything else, such as a normal start of the app, is ignored. */
fun openAction(action: String?) {
    val form = when {
        action == ADD_EXPENSE -> EntryRoute()
        action == ADD_INCOME -> EntryRoute(kind = EntryKind.Income.name)
        action == ADD_TRANSFER -> EntryRoute(kind = EntryKind.Transfer.name)
        action?.startsWith(PAY) == true -> action.removePrefix(PAY).toLongOrNull()?.let { EntryRoute(to = it) }
        else -> null
    }
    form?.let(FormRequest::ask)
}

/** An account that can be named in a shortcut. */
val Account.canBePaid: Boolean get() = !archived && type.group == AccountGroup.Owed

/** An account people pay from in a shop, unlike a deposit or a loan. */
val Account.canSpend: Boolean get() = !archived && (type.group == AccountGroup.Everyday || type == AccountType.Card)

/** Keeps the app icon's shortcuts up to date. Expense stays first, so people learn where it is. */
suspend fun publishShortcuts(ledger: Ledger, shortcuts: Shortcuts) {
    combine(ledger.preferences, ledger.accounts) { preferences, accounts ->
        if (!preferences.welcomed) null else accounts.find { it.id == preferences.shortcutAccountId && it.canBePaid }.let { Chosen(it?.id, it?.name) }
    }.distinctUntilChanged().collect { chosen ->
        shortcuts.publish(if (chosen == null) emptyList() else listOfNotNull(
            Shortcut(ADD_EXPENSE, getString(Res.string.widget_add), "expense"),
            Shortcut(ADD_INCOME, getString(Res.string.add_income), "income"),
            Shortcut(ADD_TRANSFER, getString(Res.string.add_transfer), "transfer", getString(Res.string.add_transfer_long)),
            chosen.id?.let { Shortcut("$PAY$it", getString(Res.string.pay_account, chosen.name.orEmpty()), "pay") },
        ))
    }
}

private data class Chosen(val id: Long?, val name: String?)
