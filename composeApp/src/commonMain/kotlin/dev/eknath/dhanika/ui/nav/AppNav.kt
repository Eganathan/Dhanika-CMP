package dev.eknath.dhanika.ui.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.eknath.dhanika.ui.AddExpenseRequest
import dev.eknath.dhanika.ui.nav.routes.AccountRoute
import dev.eknath.dhanika.ui.nav.routes.AllScreens
import dev.eknath.dhanika.ui.nav.routes.AppNavRoute
import dev.eknath.dhanika.ui.nav.routes.CategoryRoute
import dev.eknath.dhanika.ui.nav.routes.HomeRoute
import dev.eknath.dhanika.ui.nav.routes.SettingsNavItem
import dev.eknath.dhanika.ui.nav.routes.TransactionRoute
import dev.eknath.dhanika.ui.nav.routes.UserDetailRoute

@Composable
fun AppNav() {
    val navController = rememberNavController()
    val addExpenseRequested by AddExpenseRequest.pending.collectAsState()

    // The transactions screen opens the form and clears the request.
    LaunchedEffect(addExpenseRequested) {
        // Going there again would reset the screen and close the form.
        val alreadyThere = navController.currentDestination?.hasRoute<TransactionRoute>() == true
        if (addExpenseRequested && !alreadyThere) navController.navigate(TransactionRoute)
    }

    Scaffold(
        bottomBar = { AppBottomNavigationBar(navController = navController) }
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = androidx.compose.ui.Modifier.padding(paddingValues)
        ) { /*addRoutes(AllScreens, navController)*/

            composable<HomeRoute> {
                HomeRoute.Content((navController))
            }

            composable<UserDetailRoute> {
                UserDetailRoute.Content((navController))
            }

            composable<SettingsNavItem> {
                UserDetailRoute.Content((navController))
            }

            composable<AccountRoute> {
                AccountRoute.Content(navController)
            }

            composable<CategoryRoute> {
                CategoryRoute.Content(navController)
            }

            composable<TransactionRoute> {
                TransactionRoute.Content(navController)
            }

        }
    }
}

/**
 * This helper functions help me to simplify adding new screen process much simpler and easy in the future, especially when i have too may screens
 */
private fun NavGraphBuilder.addRoutes(routes: List<AppNavRoute>, navController: NavController) =
    routes.forEach { addRoute(route = it, navController = navController) }

private inline fun <reified T : AppNavRoute> NavGraphBuilder.addRoute(
    route: T,
    navController: NavController
) {
    composable<T>(
        content = {
            route.Content(navController)
        }
    )
}