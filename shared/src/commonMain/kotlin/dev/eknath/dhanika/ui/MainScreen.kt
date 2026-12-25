package dev.eknath.dhanika.ui

import dhanika.shared.generated.resources.new_item
import dev.eknath.components.ShellAction
import dhanika.shared.generated.resources.find_nothing
import dhanika.shared.generated.resources.menu
import dev.eknath.components.SearchIcons
import dev.eknath.components.SearchFrame
import dhanika.shared.generated.resources.search
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import dev.eknath.dhanika.ui.settings.HelpScreen
import dev.eknath.dhanika.ui.sheet.SheetScreen
import dev.eknath.dhanika.ui.budget.BudgetsScreen
import dev.eknath.dhanika.ui.transactions.TransactionsActions
import dev.eknath.dhanika.ui.analysis.AnalysisScreen
import dev.eknath.dhanika.ui.entry.EntryDetail
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import dev.eknath.components.tracksTouch
import dev.eknath.components.LastTouch
import dev.eknath.components.InkReveal
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Preferences
import dev.eknath.dhanika.designsystem.AppFrame
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.LocalWindowWidth
import dev.eknath.dhanika.designsystem.Place
import dev.eknath.dhanika.designsystem.WindowWidth
import dev.eknath.dhanika.ui.accounts.AccountActions
import dev.eknath.dhanika.ui.accounts.AccountFormScreen
import dev.eknath.dhanika.ui.accounts.AccountScreen
import dev.eknath.dhanika.ui.accounts.AccountsScreen
import dev.eknath.dhanika.ui.budget.BudgetScreen
import dev.eknath.dhanika.ui.categories.CategoriesScreen
import dev.eknath.dhanika.ui.categories.TagsScreen
import dev.eknath.dhanika.ui.data.DataScreen
import dev.eknath.dhanika.ui.entry.EntryScreen
import dev.eknath.dhanika.ui.home.HomeScreen
import dev.eknath.dhanika.ui.repeats.RepeatsScreen
import dev.eknath.dhanika.ui.settings.SettingsScreen
import dev.eknath.dhanika.ui.transactions.TransactionsScreen
import dev.eknath.dhanika.ui.widgets.WidgetEditorScreen
import dev.eknath.dhanika.ui.widgets.WidgetsScreen
import dev.eknath.dhanika.util.Currency
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.accounts
import dhanika.shared.generated.resources.add_account
import dhanika.shared.generated.resources.add_transaction
import dhanika.shared.generated.resources.app_name
import dhanika.shared.generated.resources.budget
import dhanika.shared.generated.resources.home
import dhanika.shared.generated.resources.settings
import dhanika.shared.generated.resources.transactions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.stringResource

@Serializable object HomeRoute
@Serializable object TransactionsRoute
@Serializable object BudgetRoute
@Serializable object AccountsRoute
@Serializable object CategoriesRoute
@Serializable object TagsRoute
@Serializable object BudgetsRoute
@Serializable data class BudgetDetailRoute(val id: Long)
@Serializable object SettingsRoute
@Serializable object WidgetsRoute
@Serializable object RepeatsRoute
@Serializable object DataRoute
@Serializable object SheetRoute
@Serializable object HelpRoute
@Serializable data class WidgetEditorRoute(val id: Long)

@Serializable data class AccountRoute(val id: Long)
@Serializable data class EntryDetailRoute(val id: Long)

/** [period] is a [dev.eknath.dhanika.util.Period] as text. */
@Serializable data class AnalysisRoute(val period: String)

/** The forms. An id of 0 is a new one. With [to], a new transaction starts as a transfer to that account; otherwise as [kind], an EntryKind, in [account], or as a [copy] of another one. */
@Serializable data class AccountFormRoute(val id: Long = 0)
@Serializable data class EntryRoute(val id: Long = 0, val to: Long = 0, val kind: String = EntryKind.Expense.name, val account: Long = 0, val copy: Long = 0)

val LocalCurrency = staticCompositionLocalOf { Currency.INR }
val LocalHours24 = staticCompositionLocalOf { false }
val LocalMessages = staticCompositionLocalOf<Messages> { error("No messages outside MainScreen") }

/** Short messages at the bottom of the window. They outlive the screen that sent them. */
class Messages(private val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(text: String, action: String? = null, onAction: () -> Unit = {}) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            if (host.showSnackbar(text, action, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) onAction()
        }
    }
}

@Composable
fun MainScreen(preferences: Preferences, app: AppViewModel) {
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val asked by FormRequest.pending.collectAsStateWithLifecycle()
    val leaving = remember { Leaving() }
    val trail = remember(nav) { Trail(nav, leaving) }
    val wide = LocalWindowWidth.current != WindowWidth.Compact
    val destination = current?.destination
    val motion = rememberScreenMotion()
    val touch = remember { LastTouch() }

    /** Opens a new form on top. A form with changes stays below it, and Back returns to it. */
    fun openNew(form: EntryRoute) {
        val top = nav.currentBackStackEntry
        val open = top?.takeIf { it.destination.hasRoute<EntryRoute>() }
        if (open?.toRoute<EntryRoute>() == form) return
        nav.navigate(form) {
            if (open != null && !leaving.isChanged(open.id)) popUpTo<EntryRoute> { inclusive = true }
        }
    }

    /** Shows a main place from anywhere. What is open on top of one closes first, or it would be saved with that place and come straight back. */
    fun goTo(place: Any) {
        fun onPlace() = nav.currentDestination?.isPlace() != false
        if (onPlace()) return nav.openPlace(place)
        leaving.leave {
            do nav.popBackStack() while (!onPlace() && nav.currentBackStackEntry?.let { leaving.isChanged(it.id) } != true) // a form with changes below is shown, not lost
            if (onPlace() && nav.currentDestination?.hasRoute(place::class) != true) nav.openPlace(place)
        }
    }

    LaunchedEffect(asked, destination != null) {
        val form = asked
        if (form != null && destination != null) {
            FormRequest.done()
            openNew(form)
        }
    }

    val asksSettings by SettingsRequest.pending.collectAsStateWithLifecycle()
    LaunchedEffect(asksSettings, destination != null) {
        if (asksSettings && destination != null) {
            SettingsRequest.done()
            goTo(SettingsRoute)
        }
    }

    val actions = remember(nav) {
        AccountActions(
            onForm = { nav.navigate(AccountFormRoute(it)) },
            onEntry = { nav.navigate(EntryDetailRoute(it)) },
            onMoveTo = { nav.navigate(EntryRoute(to = it)) },
            onAdd = { nav.navigate(EntryRoute(account = it)) },
        )
    }

    val list = remember(nav) {
        TransactionsActions(onAdd = { nav.navigate(EntryRoute()) }, onCopy = { nav.navigate(EntryRoute(copy = it)) }, onAnalyse = { nav.navigate(AnalysisRoute(it.toString())) })
    }

    @Composable
    fun place(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, route: Any) =
        Place(label, icon, (if (wide) trail.place?.destination else destination)?.hasRoute(route::class) == true) { goTo(route) } // beside a page, the menu says where it belongs

    val places = listOfNotNull(
        place(stringResource(Res.string.home), AppIcons.Home, HomeRoute),
        place(stringResource(Res.string.transactions), AppIcons.List, TransactionsRoute),
        place(stringResource(Res.string.budget), AppIcons.Budget, BudgetRoute),
        place(stringResource(Res.string.accounts), AppIcons.Accounts, AccountsRoute),
        if (wide) place(stringResource(Res.string.settings), AppIcons.Settings, SettingsRoute) else null, // on a phone it is on Home
    )
    val addsAccount = destination?.hasRoute<AccountsRoute>() == true // the add button adds what the screen lists
    var finds by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    fun go(to: Any) = when (to) {
        HomeRoute, TransactionsRoute, BudgetRoute, AccountsRoute, SettingsRoute -> goTo(to)
        is EntryRoute -> openNew(to)
        else -> { nav.navigate(to) { launchSingleTop = true } }
    }
    // Only the screens that list money have something to add; Settings and the pages under it have nothing main to do.
    val placed = if (wide) trail.place?.destination else destination
    val adds = listOf(HomeRoute::class, TransactionsRoute::class, BudgetRoute::class, AccountsRoute::class).any { placed?.hasRoute(it) == true }
    CompositionLocalProvider(
        LocalCurrency provides preferences.currency,
        LocalHours24 provides preferences.hours24,
        LocalMessages provides remember { Messages(host, scope) },
        LocalLeaving provides leaving,
        LocalTrail provides trail,
        LocalOpenForms provides remember { OpenForms() },
    ) {
        Box(Modifier.fillMaxSize().tracksTouch(touch)) { AppFrame(
            places = places,
            showPlaces = wide || places.any { it.selected },
            appName = stringResource(Res.string.app_name),
            add = ShellAction(
                stringResource(if (addsAccount) Res.string.add_account else Res.string.add_transaction),
                stringResource(Res.string.new_item), AppIcons.Add,
            ) { if (addsAccount) nav.navigate(AccountFormRoute()) else openNew(EntryRoute()) }.takeIf { adds },
            messages = host,
            menuLabel = stringResource(Res.string.menu),
            topBar = { start, end, body ->
                SearchFrame(
                    query, { query = it }, finds, { finds = it }, stringResource(Res.string.search), if (finds) findHits(query) else emptyList(),
                    stringResource(Res.string.find_nothing), ::go, SearchIcons(AppIcons.Search, AppIcons.Close, AppIcons.Back),
                    narrow = !wide, showBar = wide || places.any { it.selected }, start = start, end = end, content = body,
                )
            },
        ) { Column(Modifier.fillMaxSize()) {
            // Above the screens, so it covers nothing. Only on a main place: a form with a screen of its own is on top of one.
            NewVersionLine(onMainPlace = destination?.isPlace() == true, Modifier.align(Alignment.CenterHorizontally))
            NavHost(
                nav, startDestination = HomeRoute, modifier = Modifier.weight(1f),
                enterTransition = { motion.enter(this, back = false) }, exitTransition = { motion.exit(this, back = false) },
                popEnterTransition = { motion.enter(this, back = true) }, popExitTransition = { motion.exit(this, back = true) },
                predictivePopEnterTransition = { motion.enterUnderFinger(this, it) }, predictivePopExitTransition = { motion.exitUnderFinger(this, it) },
            ) {
                page<HomeRoute> {
                    val fail = rememberFail()
                    HomeScreen(
                        onEndDemo = { app.startAgain(fail) }.takeIf { preferences.demo },
                        onAdd = { nav.navigate(EntryRoute()) },
                        onOpen = { nav.navigate(EntryDetailRoute(it)) },
                        onSeeAll = { nav.openPlace(TransactionsRoute) },
                        onBudget = { nav.openPlace(BudgetRoute) },
                        onSettings = { nav.navigate(SettingsRoute) { launchSingleTop = true } }.takeIf { !wide },
                        onSheet = { nav.navigate(SheetRoute) },
                    )
                }
                page<TransactionsRoute> { TransactionsScreen(list, onOpen = { nav.navigate(EntryDetailRoute(it)) }) }
                page<BudgetRoute> { BudgetScreen(onOpen = { nav.navigate(EntryDetailRoute(it)) }) }
                page<AccountsRoute> {
                    AccountsScreen(preferences.safetyMonths, app::coverMonths, actions, onOpen = { nav.navigate(AccountRoute(it)) })
                }
                page<AccountRoute> { AccountScreen(it.toRoute<AccountRoute>().id, actions, onClose = { nav.navigateUp() }) }
                page<AnalysisRoute> { AnalysisScreen(it.toRoute<AnalysisRoute>().period, onOpen = { id -> nav.navigate(EntryDetailRoute(id)) }, onBack = { nav.navigateUp() }) }
                page<EntryDetailRoute> { entry ->
                    val id = entry.toRoute<EntryDetailRoute>().id
                    EntryDetail(id, onEdit = { nav.navigate(EntryRoute(id)) }, onCopy = { nav.navigate(EntryRoute(copy = id)) }, onOpen = { nav.navigate(EntryDetailRoute(it)) }, onClose = { nav.navigateUp() })
                }
                composable<AccountFormRoute> { InkReveal(touch) { trail.Around(it) { AccountFormScreen(it.toRoute<AccountFormRoute>().id, onClose = { nav.navigateUp() }) } } }
                page<CategoriesRoute> { CategoriesScreen(onBack = nav::navigateUp) }
                page<TagsRoute> { TagsScreen(onBack = nav::navigateUp) }
                page<BudgetsRoute> { BudgetsScreen(onOpen = { nav.navigate(BudgetDetailRoute(it)) }, onBack = nav::navigateUp) }
                page<BudgetDetailRoute> { BudgetScreen(onOpen = { row -> nav.navigate(EntryDetailRoute(row)) }, it.toRoute<BudgetDetailRoute>().id, onClose = { nav.navigateUp() }) }
                page<SettingsRoute> {
                    SettingsScreen(preferences, app, onBack = if (wide) null else ({ nav.navigateUp() }), onCategories = { nav.navigate(CategoriesRoute) }, onTags = { nav.navigate(TagsRoute) }, onBudgets = { nav.navigate(BudgetsRoute) }, onWidgets = { nav.navigate(WidgetsRoute) }, onRepeats = { nav.navigate(RepeatsRoute) }, onData = { nav.navigate(DataRoute) }, onSheet = { nav.navigate(SheetRoute) }, onHelp = { nav.navigate(HelpRoute) })
                }
                page<RepeatsRoute> { RepeatsScreen(onBack = { nav.navigateUp() }) }
                page<DataRoute> { DataScreen(onBack = { nav.navigateUp() }) }
                page<SheetRoute> { SheetScreen(onBack = { nav.navigateUp() }) }
                page<HelpRoute> { HelpScreen(onBack = { nav.navigateUp() }) }
                page<WidgetsRoute> { WidgetsScreen(onBack = { nav.navigateUp() }, onEdit = { nav.navigate(WidgetEditorRoute(it)) }) }
                page<WidgetEditorRoute> { WidgetEditorScreen(it.toRoute<WidgetEditorRoute>().id, onClose = { nav.navigateUp() }) }
                composable<EntryRoute> { entry ->
                    InkReveal(touch) { trail.Around(entry) { EntryScreen(entry.toRoute<EntryRoute>(), onClose = { nav.navigateUp() }) } }
                }
            }
        } } }
    }
}

/** A screen with paper of its own, so the one below doesn't show through while it is dragged away. A form gets its paper from InkReveal. */
private inline fun <reified T : Any> NavGraphBuilder.page(crossinline content: @Composable (NavBackStackEntry) -> Unit) = composable<T> { entry ->
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { LocalTrail.current.Around(entry) { content(entry) } }
}

/** Opens a main place. Each one keeps its own state, and Back always leads to Home. */
private fun NavHostController.openPlace(route: Any) = navigate(route) {
    popUpTo<HomeRoute> { saveState = true }
    launchSingleTop = true
    restoreState = true
}
