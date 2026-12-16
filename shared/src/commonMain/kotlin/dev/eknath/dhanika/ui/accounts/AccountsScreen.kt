package dev.eknath.dhanika.ui.accounts

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.designsystem.FormField
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.state.asContent
import dev.eknath.dhanika.state.stateFor
import dev.eknath.dhanika.ui.ArchiveSwitch
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.EditDialog
import dev.eknath.dhanika.ui.LocalCurrency
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.parseBalance
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

class AccountsViewModel(private val ledger: Ledger) : ViewModel() {
    val state = ledger.balances.asContent().stateFor(viewModelScope)
    fun save(account: Account, onFail: () -> Unit) = write(onFail) { ledger.save(account) }
}

@Composable
fun AccountsScreen() {
    val model = koinViewModel<AccountsViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<Long?>(null) } // an account, or 0 for a new one
    val fail = rememberFail()
    Page(maxWidth = 640) {
        ScreenTitle(stringResource(Res.string.accounts), actions = { TextButton({ editing = 0 }) { Text(stringResource(Res.string.add_account)) } })
        ContentHost(state) { accounts ->
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                item {
                    Panel {
                        Text(stringResource(Res.string.total_balance), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Balance(accounts.sumOf { it.balanceMinor }, large = true)
                    }
                }
                items(accounts, key = { it.account.id }) {
                    ListRow(
                        title = it.account.name,
                        subtitle = if (it.account.archived) stringResource(Res.string.archived) else null,
                        onClick = { editing = it.account.id },
                    ) { Balance(it.balanceMinor) }
                }
            }
            editing?.let { id ->
                AccountDialog(accounts.find { it.account.id == id }?.account, onSave = { model.save(it, fail) }, onClose = { editing = null })
            }
        }
    }
}

@Composable
private fun Balance(minor: Long, large: Boolean = false) = MoneyText(
    money(minor),
    style = if (large) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleMedium,
    color = if (minor < 0) MaterialTheme.colorScheme.error else Color.Unspecified,
)

@Composable
private fun AccountDialog(account: Account?, onSave: (Account) -> Unit, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(account?.name.orEmpty()) }
    var opening by rememberSaveable { mutableStateOf(editableMoney(account?.openingMinor ?: 0)) }
    var archived by rememberSaveable { mutableStateOf(account?.archived ?: false) }
    var tried by rememberSaveable { mutableStateOf(false) }
    EditDialog(stringResource(if (account == null) Res.string.add_account else Res.string.edit_account), onClose = onClose, onSave = {
        tried = true
        val amount = parseBalance(opening)
        if (name.isNotBlank() && amount != null) {
            onSave((account ?: Account(name = "")).copy(name = name.trim(), openingMinor = amount, archived = archived))
            onClose()
        }
    }) {
        FormField(stringResource(Res.string.name), name, stringResource(Res.string.need_name).takeIf { tried && name.isBlank() }, { name = it.take(40) }, {})
        FormField(
            stringResource(Res.string.opening_balance), opening,
            stringResource(Res.string.need_amount).takeIf { tried && parseBalance(opening) == null },
            { opening = it }, {}, prefix = LocalCurrency.current.symbol,
        )
        if (account != null) ArchiveSwitch(archived) { archived = it }
    }
}
