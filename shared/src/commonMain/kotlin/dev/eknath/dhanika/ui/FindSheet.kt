package dev.eknath.dhanika.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import dev.eknath.components.SearchHit
import dev.eknath.components.SearchPanel
import dev.eknath.components.Sheet
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.find.Choice
import dev.eknath.find.Destination
import dev.eknath.find.search
import dhanika.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Type what you are looking for and go there. Every place that can be found is listed here, once. */
@Composable
internal fun FindSheet(onGo: (Any) -> Unit, onClose: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }

    @Composable
    fun at(to: Any, icon: ImageVector, title: StringResource, words: StringResource, choices: List<Choice<Any>> = emptyList()) =
        Destination(to, stringResource(title), stringResource(words).split(','), choices) to icon

    val places = listOf(
        at(
            EntryRoute(), AppIcons.Add, Res.string.add_transaction, Res.string.find_add,
            listOf(
                Choice(stringResource(Res.string.expense), EntryRoute(kind = EntryKind.Expense.name)),
                Choice(stringResource(Res.string.income), EntryRoute(kind = EntryKind.Income.name)),
                Choice(stringResource(Res.string.transfer), EntryRoute(kind = EntryKind.Transfer.name)),
            ),
        ),
        at(HomeRoute, AppIcons.Home, Res.string.home, Res.string.find_home),
        at(TransactionsRoute, AppIcons.List, Res.string.transactions, Res.string.find_transactions),
        at(BudgetRoute, AppIcons.Budget, Res.string.budget, Res.string.find_budget),
        at(AccountsRoute, AppIcons.Accounts, Res.string.accounts, Res.string.find_accounts),
        at(SettingsRoute, AppIcons.Settings, Res.string.settings, Res.string.find_settings),
        at(DataRoute, AppIcons.Settings, Res.string.data, Res.string.find_data),
        at(SheetRoute, AppIcons.Settings, Res.string.sheet, Res.string.find_sheet),
        at(CategoriesRoute, AppIcons.Settings, Res.string.categories, Res.string.find_categories),
        at(TagsRoute, AppIcons.Settings, Res.string.tags, Res.string.find_tags),
        at(BudgetsRoute, AppIcons.Budget, Res.string.budgets, Res.string.find_budgets),
        at(RepeatsRoute, AppIcons.Settings, Res.string.repeats, Res.string.find_repeats),
        at(HelpRoute, AppIcons.Settings, Res.string.help, Res.string.find_help),
    )
    val icons = places.associate { it.first.to to it.second }
    val hits = search(query, places.map { it.first }).map { found ->
        SearchHit(found.title, found.to, icon = icons[found.to], choices = found.choices.map { it.label to it.to })
    }
    Sheet(onClose) {
        SearchPanel(query, { query = it }, stringResource(Res.string.search), hits, stringResource(Res.string.find_nothing), onPick = { onClose(); onGo(it) })
    }
}
