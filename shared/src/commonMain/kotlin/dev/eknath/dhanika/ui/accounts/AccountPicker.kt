package dev.eknath.dhanika.ui.accounts

import dhanika.shared.generated.resources.add_account
import dev.eknath.components.PressLook
import dev.eknath.components.PressButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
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

/** Picks one account from a sheet that shows the kind and balance of each. The one that is missing can be added there, with [onAdd]. */
@Composable
fun AccountPicker(
    title: String, accounts: List<AccountBalance>, chosen: Long?, message: String?, onAdd: (AccountForm) -> Unit,
    modifier: Modifier = Modifier, onOpen: () -> Unit = {}, onChoose: (Long) -> Unit,
) {
    var adds by rememberSaveable { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    PickField(title, accounts.find { it.account.id == chosen }?.account?.name.orEmpty(), message, AppIcons.Down, stringResource(Res.string.pick_account), modifier) { onOpen(); open = true }
    SheetWhile(open) {
        Sheet({ open = false }, actions = {
            PressButton(stringResource(Res.string.add_account), { open = false; adds = true }, Modifier.weight(1f), look = PressLook.Soft, icon = AppIcons.Add)
        }) {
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
    SheetWhile(adds) { AddAccountSheet(onAdd, onClose = { adds = false }) }
}
