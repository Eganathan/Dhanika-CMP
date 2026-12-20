package dev.eknath.dhanika.ui.settings

import dev.eknath.components.Fold
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import dev.eknath.applock.rememberDeviceLock
import dev.eknath.dhanika.APP_COMMIT
import dev.eknath.dhanika.APP_VERSION
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.ListRow
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.highlightPast
import dev.eknath.dhanika.ui.rememberFail
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val REPORTS = "https://github.com/Eganathan/Dhanika-CMP/issues/new"
private const val CLOSED_TESTING = "https://play.google.com/apps/testing/dev.eknath.dhanika"

/** Questions that open in place, and a way to say that something is wrong. */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    val links = LocalUriHandler.current
    val fail = rememberFail()
    val locks = rememberDeviceLock {} != null
    Page(maxWidth = 640) {
        ScreenTitle(stringResource(Res.string.help), back = AppIcons.Back to stringResource(Res.string.back), onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            Group(Res.string.help_basics) {
                Question(Res.string.help_left, Res.string.help_left_text)
                Question(Res.string.help_card, Res.string.help_card_text)
                Question(Res.string.help_tag, Res.string.help_tag_text)
                Question(Res.string.help_balance, Res.string.help_balance_text)
                Question(Res.string.help_worth, Res.string.help_worth_text)
            }
            Group(Res.string.help_order) {
                Question(Res.string.help_budget, Res.string.help_budget_text)
                Question(Res.string.help_payday, Res.string.help_payday_text)
                Question(Res.string.help_charts, Res.string.help_charts_text)
            }
            Group(Res.string.help_data) {
                Question(Res.string.help_where, Res.string.your_data_text)
                Question(Res.string.help_move, Res.string.help_move_text)
                Question(Res.string.help_sheet, Res.string.help_sheet_text)
                Question(Res.string.help_import, Res.string.help_import_text)
                if (locks) Question(Res.string.help_lock, Res.string.help_lock_text)
            }
            Group(Res.string.help_more) {
                Text(stringResource(Res.string.report_private), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ListRow(stringResource(Res.string.report), stringResource(Res.string.report_text), onClick = {
                    // Only the version goes along, for whoever reads the report.
                    runCatching { links.openUri("$REPORTS?body=%0A%0ADhanika%20$APP_VERSION%20$APP_COMMIT") }.onFailure { fail() }
                }) { Icon(AppIcons.Next, null) }
                ListRow(stringResource(Res.string.closed_testing), stringResource(Res.string.closed_testing_text), onClick = {
                    runCatching { links.openUri(CLOSED_TESTING) }.onFailure { fail() }
                }) { Icon(AppIcons.Next, null) }
            }
        }
    }
}

@Composable
private fun Question(title: StringResource, answer: StringResource) = Fold(stringResource(title), Modifier.highlightPast()) {
    Text(stringResource(answer), Modifier.padding(bottom = Space.m), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
