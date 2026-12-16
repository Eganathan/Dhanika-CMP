package dev.eknath.dhanika.ui.settings

import dev.eknath.dhanika.APP_VERSION
import dev.eknath.dhanika.APP_COMMIT
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.selection.SelectionContainer
import dev.eknath.dhanika.ui.SwitchRow
import dev.eknath.dhanika.ui.LocalMessages
import dev.eknath.reminders.rememberReminderPermission
import dev.eknath.reminders.Reminders
import dev.eknath.components.InkChip
import dev.eknath.components.SheetWhile
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eknath.dhanika.data.Preferences
import dev.eknath.dhanika.data.ThemeChoice
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.ui.AppViewModel
import dev.eknath.dhanika.ui.ConfirmDialog
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.widget.WidgetHost
import dev.eknath.shortcuts.Shortcuts
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.getKoin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(preferences: Preferences, app: AppViewModel, onBack: () -> Unit, onCategories: () -> Unit, onWidgets: () -> Unit, onRepeats: () -> Unit, onData: () -> Unit) {
    var asksToDelete by rememberSaveable { mutableStateOf(false) }
    val fail = rememberFail()
    Page(maxWidth = 640) {
        ScreenTitle(stringResource(Res.string.settings), back = AppIcons.Back to stringResource(Res.string.back), onBack = { onBack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            ListRow(stringResource(Res.string.categories), null, onClick = onCategories) { Icon(AppIcons.Next, null) }
            ListRow(stringResource(Res.string.repeats), stringResource(Res.string.repeats_text), onClick = onRepeats) { Icon(AppIcons.Next, null) }
            ListRow(stringResource(Res.string.data), stringResource(Res.string.data_text), onClick = onData) { Icon(AppIcons.Next, null) }
            // Only where the Home Screen can show one.
            if (getKoin().getOrNull<WidgetHost>() != null) {
                ListRow(stringResource(Res.string.widgets), stringResource(Res.string.widgets_text), onClick = onWidgets) { Icon(AppIcons.Next, null) }
            }
            Panel {
                SectionTitle(stringResource(Res.string.currency))
                CurrencyChoice(preferences.currency) { app.choose(it, fail) }
                Text(stringResource(Res.string.currency_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Panel {
                SectionTitle(stringResource(Res.string.theme))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    listOf(ThemeChoice.System to Res.string.theme_system, ThemeChoice.Light to Res.string.theme_light, ThemeChoice.Dark to Res.string.theme_dark).forEach { (value, label) ->
                        InkChip(preferences.theme == value, stringResource(label), { app.choose(value, fail) })
                    }
                }
            }
            if (getKoin().getOrNull<Shortcuts>() != null) ShortcutChoice(preferences.shortcutAccountId, app, fail)
            if (getKoin().getOrNull<Reminders>() != null) ReminderChoice(preferences.reminds, app, fail)
            Panel {
                SectionTitle(stringResource(Res.string.your_data))
                Text(stringResource(Res.string.your_data_text), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton({ asksToDelete = true }) { Text(stringResource(Res.string.start_again), color = MaterialTheme.colorScheme.error) }
            }
            SelectionContainer(Modifier.align(Alignment.CenterHorizontally)) { // to copy into a report
                Text(
                    stringResource(Res.string.version, if (APP_COMMIT.isEmpty()) APP_VERSION else "$APP_VERSION ($APP_COMMIT)"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    SheetWhile(asksToDelete) {
        ConfirmDialog(
            stringResource(Res.string.start_again_title), stringResource(Res.string.start_again_text),
            stringResource(Res.string.start_again), stringResource(Res.string.cancel),
            onConfirm = { asksToDelete = false; app.startAgain(fail) }, onClose = { asksToDelete = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortcutChoice(chosen: Long?, app: AppViewModel, fail: () -> Unit) {
    val accounts by app.payable.collectAsStateWithLifecycle()
    Panel {
        SectionTitle(stringResource(Res.string.shortcuts))
        Text(stringResource(Res.string.shortcuts_text), style = MaterialTheme.typography.bodyMedium)
        if (accounts.isEmpty()) return@Panel
        Text(stringResource(Res.string.shortcuts_pay), style = MaterialTheme.typography.bodyMedium)
        val current = chosen?.takeIf { id -> accounts.any { it.id == id } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            InkChip(current == null, stringResource(Res.string.none), { app.nameInShortcut(null, fail) })
            accounts.forEach { InkChip(current == it.id, it.name, { app.nameInShortcut(it.id, fail) }) }
        }
        Text(stringResource(Res.string.shortcuts_private), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReminderChoice(on: Boolean, app: AppViewModel, fail: () -> Unit) {
    val messages = LocalMessages.current
    val refused = stringResource(Res.string.reminders_refused)
    val ask = rememberReminderPermission { if (it) app.remind(true, fail) else messages.show(refused) }
    Panel { SwitchRow(stringResource(Res.string.reminders), stringResource(Res.string.reminders_text), on) { if (it) ask() else app.remind(false, fail) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CurrencyChoice(chosen: Currency, onChoose: (Currency) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Currency.entries.forEach {
            val label = if (it.symbol.startsWith(it.name)) it.name else "${it.symbol} ${it.name}"
            InkChip(chosen == it, label, { onChoose(it) })
        }
    }
}
