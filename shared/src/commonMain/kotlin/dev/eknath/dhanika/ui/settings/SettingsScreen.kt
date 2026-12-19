package dev.eknath.dhanika.ui.settings

import androidx.compose.foundation.layout.ColumnScope
import org.jetbrains.compose.resources.StringResource
import dev.eknath.dhanika.ui.timeName
import kotlinx.datetime.LocalTime
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import dev.eknath.dhanika.util.today
import dev.eknath.dhanika.util.Period
import dev.eknath.dhanika.ui.dayAndMonth
import dev.eknath.dhanika.ui.SheetTitle
import dev.eknath.components.Sheet
import dev.eknath.applock.rememberDeviceLock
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
import androidx.compose.ui.platform.LocalUriHandler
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
fun SettingsScreen(preferences: Preferences, app: AppViewModel, onBack: (() -> Unit)?, onCategories: () -> Unit, onTags: () -> Unit, onBudgets: () -> Unit, onWidgets: () -> Unit, onRepeats: () -> Unit, onData: () -> Unit, onSheet: () -> Unit, onHelp: () -> Unit) {
    var asksToDelete by rememberSaveable { mutableStateOf(false) }
    val fail = rememberFail()
    val links = LocalUriHandler.current
    Page(maxWidth = 640) {
        ScreenTitle(stringResource(Res.string.settings), back = if (onBack == null) null else AppIcons.Back to stringResource(Res.string.back), onBack = { onBack?.invoke() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            Group(Res.string.settings_organise) {
                Opens(Res.string.categories, Res.string.categories_text, onCategories)
                Opens(Res.string.tags, Res.string.tags_text, onTags)
                Opens(Res.string.budgets, Res.string.budgets_text, onBudgets)
                Opens(Res.string.repeats, Res.string.repeats_text, onRepeats)
            }
            Group(Res.string.settings_money) {
                MonthStart(preferences.monthStart) { app.startMonthOn(it, fail) }
                Choice(Res.string.currency) { CurrencyChoice(preferences.currency) { app.choose(it, fail) } }
                Text(stringResource(Res.string.currency_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Group(Res.string.settings_look) {
                Choice(Res.string.theme) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        listOf(ThemeChoice.System to Res.string.theme_system, ThemeChoice.Light to Res.string.theme_light, ThemeChoice.Dark to Res.string.theme_dark).forEach { (value, label) ->
                            InkChip(preferences.theme == value, stringResource(label), { app.choose(value, fail) })
                        }
                    }
                }
                Choice(Res.string.clock) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        listOf(false, true).forEach { InkChip(preferences.hours24 == it, timeName(LocalTime(13, 30), it), { app.showHours24(it, fail) }) }
                    }
                }
            }
            // Only where the device has them.
            val widgets = getKoin().getOrNull<WidgetHost>() != null
            val shortcuts = getKoin().getOrNull<Shortcuts>() != null
            if (widgets || shortcuts) Group(Res.string.settings_phone) {
                if (widgets) Opens(Res.string.widgets, Res.string.widgets_text, onWidgets)
                if (shortcuts) ShortcutChoice(preferences.shortcutAccountId, app, fail)
            }
            if (getKoin().getOrNull<Reminders>() != null) Group(Res.string.settings_reminders) { ReminderChoice(preferences, app, fail) }
            Group(Res.string.settings_private) {
                LockChoice(preferences.locked, app, fail)
                Opens(Res.string.data, Res.string.data_text, onData)
                Opens(Res.string.sheet, Res.string.sheet_text, onSheet)
                Opens(Res.string.privacy_policy, Res.string.privacy_policy_text) { runCatching { links.openUri(PRIVACY) }.onFailure { fail() } }
                Opens(Res.string.terms, Res.string.terms_text) { runCatching { links.openUri(TERMS) }.onFailure { fail() } }
                Text(stringResource(Res.string.your_data_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton({ asksToDelete = true }) { Text(stringResource(Res.string.start_again), color = MaterialTheme.colorScheme.error) }
            }
            Panel {
                DevicesRow()
                Opens(Res.string.help, Res.string.help_text, onHelp)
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

/** Settings that belong together, with their title above. */
@Composable
internal fun Group(title: StringResource, content: @Composable ColumnScope.() -> Unit) = Column {
    SectionTitle(stringResource(title))
    Panel(content = content)
}

/** A setting with a page of its own. */
@Composable
private fun Opens(title: StringResource, text: StringResource, onClick: () -> Unit) =
    ListRow(stringResource(title), stringResource(text), onClick = onClick) { Icon(AppIcons.Next, null) }

/** The privacy policy and the terms of use, on the website: webApp/src/wasmJsMain/resources/privacy and terms. */
private const val PRIVACY = "https://dhanika.eknath.dev/privacy/"
private const val TERMS = "https://dhanika.eknath.dev/terms/"

/** A setting that is chosen right here. */
@Composable
private fun Choice(title: StringResource, content: @Composable () -> Unit) = Column(Modifier.padding(vertical = Space.xs), verticalArrangement = Arrangement.spacedBy(Space.s)) {
    Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
    content()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortcutChoice(chosen: Long?, app: AppViewModel, fail: () -> Unit) {
    val accounts by app.payable.collectAsStateWithLifecycle()
    Column(Modifier.padding(vertical = Space.xs), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(stringResource(Res.string.shortcuts), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(Res.string.shortcuts_text), style = MaterialTheme.typography.bodyMedium)
        if (accounts.isEmpty()) return@Column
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
private fun ReminderChoice(preferences: Preferences, app: AppViewModel, fail: () -> Unit) {
    val messages = LocalMessages.current
    val refused = stringResource(Res.string.reminders_refused)
    val payments = rememberReminderPermission { if (it) app.remind(true, fail) else messages.show(refused) }
    val daily = rememberReminderPermission { if (it) app.remindDaily(true, fail) else messages.show(refused) }
    SwitchRow(stringResource(Res.string.reminders), stringResource(Res.string.reminders_text), preferences.reminds) { if (it) payments() else app.remind(false, fail) }
    SwitchRow(stringResource(Res.string.reminders_daily), stringResource(Res.string.reminders_daily_text), preferences.remindsDaily) { if (it) daily() else app.remindDaily(false, fail) }
}

/** Says what the chosen day means for the month that is now. */
@Composable
private fun MonthStart(day: Int, onChoose: (Int) -> Unit) {
    var picks by rememberSaveable { mutableStateOf(false) }
    val now = Period.of(today(), day)
    val text = if (day == 1) stringResource(Res.string.month_start_first)
    else stringResource(Res.string.from_to, dayAndMonth(now.firstDay), dayAndMonth(now.lastDay))
    ListRow(stringResource(Res.string.month_start), text, onClick = { picks = true }) { Icon(AppIcons.Next, null) }
    SheetWhile(picks) {
        Sheet({ picks = false }) {
            SheetTitle(stringResource(Res.string.month_start))
            Text(stringResource(Res.string.month_start_help), style = MaterialTheme.typography.bodyMedium)
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Period.Starts.chunked(7).forEach { week ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        week.forEach { value ->
                            val chosen = value == day
                            val colors = MaterialTheme.colorScheme
                            Box(
                                Modifier.weight(1f).height(48.dp).clip(MaterialTheme.shapes.small).background(if (chosen) colors.primary else colors.surfaceContainerHighest)
                                    .selectable(chosen, role = Role.RadioButton) { picks = false; onChoose(value) },
                                Alignment.Center,
                            ) { Text("$value", style = MaterialTheme.typography.bodyLarge, color = if (chosen) colors.onPrimary else colors.onSurface) }
                        }
                    }
                }
            }
        }
    }
}

/** Only where the device can ask whose it is. Turning it off asks too, or anyone could. */
@Composable
private fun LockChoice(on: Boolean, app: AppViewModel, fail: () -> Unit) {
    val messages = LocalMessages.current
    val missing = stringResource(Res.string.lock_missing)
    val title = stringResource(Res.string.lock)
    val reason = stringResource(Res.string.lock_reason)
    val lock = rememberDeviceLock { if (it) { app.recognised(); app.lock(!on, fail) } } ?: return
    SwitchRow(title, stringResource(Res.string.lock_text), on) {
        if (lock.isSet) lock.ask(title, reason) else if (on) app.lock(false, fail) else messages.show(missing)
    }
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
