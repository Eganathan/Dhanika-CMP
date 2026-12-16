package dev.eknath.dhanika.ui.accounts

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.eknath.components.Sheet
import dev.eknath.components.SheetWhile
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.PickField
import dev.eknath.dhanika.ui.SheetTitle
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.pick_account
import org.jetbrains.compose.resources.stringResource

/** Picks one account from a sheet that shows the kind and balance of each. */
@Composable
fun AccountPicker(title: String, accounts: List<AccountBalance>, chosen: Long?, message: String? = null, onOpen: () -> Unit = {}, onChoose: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    PickField(title, accounts.find { it.account.id == chosen }?.account?.name.orEmpty(), message, AppIcons.Down, stringResource(Res.string.pick_account)) { onOpen(); open = true }
    SheetWhile(open) {
        Sheet({ open = false }) {
            SheetTitle(title)
            Column {
                accounts.forEach { item ->
                    ListRow(item.account.name, stringResource(item.account.type.label), selected = item.account.id == chosen, onClick = { onChoose(item.account.id); open = false }) {
                        Balance(item.balanceMinor, MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}
