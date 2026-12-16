package dev.eknath.dhanika.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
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
}

@Composable
fun AccountFilterChip(modifier: Modifier = Modifier) {
    val filter = koinInject<AccountFilter>()
    val accounts by filter.accounts.collectAsStateWithLifecycle(emptyList())
    val chosen by filter.chosen.collectAsStateWithLifecycle(null)
    var open by remember { mutableStateOf(false) }
    if (accounts.size < 2) return
    Box(modifier) {
        FilterChip(
            chosen != null, { open = true },
            label = { Text(chosen?.name ?: stringResource(Res.string.all_accounts), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(AppIcons.Accounts, null) }, trailingIcon = { Icon(AppIcons.Down, null) },
        )
        DropdownMenu(open, { open = false }) {
            (listOf(null) + accounts).forEach { account ->
                DropdownMenuItem(
                    text = { Text(account?.name ?: stringResource(Res.string.all_accounts)) },
                    trailingIcon = if (account?.id == chosen?.id) { { Icon(AppIcons.Check, null) } } else null,
                    onClick = { filter.choose(account?.id); open = false },
                )
            }
        }
    }
}
