package dev.eknath.dhanika.ui

import dhanika.shared.generated.resources.chosen
import dhanika.shared.generated.resources.pick_account
import dev.eknath.dhanika.ui.accounts.label
import dev.eknath.dhanika.designsystem.ListRow
import androidx.compose.foundation.layout.Column
import dev.eknath.components.SheetWhile
import dev.eknath.components.Sheet
import androidx.compose.ui.semantics.Role
import dev.eknath.components.InkChip
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.designsystem.AppIcons
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.all_accounts
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The account being looked at. Home and Transactions share it, and a new transaction starts in it. */
class AccountFilter(ledger: Ledger) {
    private val id = MutableStateFlow<Long?>(null)
    val accounts: Flow<List<Account>> = ledger.accounts

    /** Null for all accounts. With a single account there is nothing to choose, and the chip is hidden. */
    val chosen: Flow<Account?> = combine(id, accounts) { id, accounts -> if (accounts.size < 2) null else accounts.find { it.id == id } }.distinctUntilChanged()

    fun choose(account: Long?) { id.value = account }

    /** [chosen] among [accounts], at once: for a screen that starts from what is in memory. */
    fun chosenAmong(accounts: List<Account>): Long? = id.value?.takeIf { wanted -> accounts.size >= 2 && accounts.any { it.id == wanted } }
}

@Composable
fun AccountFilterChip(modifier: Modifier = Modifier) {
    val filter = koinInject<AccountFilter>()
    val accounts by filter.accounts.collectAsStateWithLifecycle(emptyList())
    val chosen by filter.chosen.collectAsStateWithLifecycle(null)
    var open by remember { mutableStateOf(false) }
    if (accounts.size < 2) return
    InkChip(chosen != null, chosen?.name ?: stringResource(Res.string.all_accounts), { open = true }, modifier, trailing = AppIcons.Down, role = Role.DropdownList)
    SheetWhile(open) {
        Sheet({ open = false }) {
            SheetTitle(stringResource(Res.string.pick_account))
            Column {
                (listOf(null) + accounts).forEach { account ->
                    ListRow(
                        account?.name ?: stringResource(Res.string.all_accounts), account?.let { stringResource(it.type.label) },
                        selected = account?.id == chosen?.id, onClick = { filter.choose(account?.id); open = false },
                    ) { if (account?.id == chosen?.id) Icon(AppIcons.Check, stringResource(Res.string.chosen)) }
                }
            }
        }
    }
}
