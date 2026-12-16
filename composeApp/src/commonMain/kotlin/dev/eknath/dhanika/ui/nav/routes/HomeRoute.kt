package dev.eknath.dhanika.ui.nav.routes

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import dev.eknath.dhanika.ui.AddExpenseRequest
import dev.eknath.dhanika.ui.screens.home.UserHomeScreen
import dev.eknath.dhanika.ui.viewmodel.HomeViewModel
import kotlinx.serialization.Serializable
import org.koin.compose.viewmodel.koinViewModel

@Serializable
internal object HomeRoute : AppNavRoute() {

    override val label = "Home"

    @Composable
    override fun Content(navController: NavController) {
        UserHomeScreen(koinViewModel<HomeViewModel>(), onAddExpense = AddExpenseRequest::ask)
    }
}
