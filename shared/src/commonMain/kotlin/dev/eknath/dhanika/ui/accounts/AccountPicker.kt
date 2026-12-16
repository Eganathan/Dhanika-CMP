package dev.eknath.dhanika.ui.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.designsystem.Space
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.need_account
import org.jetbrains.compose.resources.stringResource

/** Picks one account from a menu that shows the kind and balance of each. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountPicker(title: String, accounts: List<AccountBalance>, chosen: Long?, message: String? = null, onChoose: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val account = accounts.find { it.account.id == chosen }?.account
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        ExposedDropdownMenuBox(open, { open = it }) {
            OutlinedTextField(
                value = account?.name.orEmpty(),
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                isError = message != null,
                placeholder = { Text(stringResource(Res.string.need_account)) },
                supportingText = message?.let { { Text(it) } },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).semantics { contentDescription = title },
            )
            ExposedDropdownMenu(open, { open = false }) {
                accounts.forEach { item ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(item.account.name)
                                Text(stringResource(item.account.type.label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        trailingIcon = { Balance(item.balanceMinor, MaterialTheme.typography.titleSmall) },
                        onClick = { onChoose(item.account.id); open = false },
                    )
                }
            }
        }
    }
}
