package com.ayaan.gamblingmytime.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ayaan.gamblingmytime.ui.screens.AppPickerScreen
import com.ayaan.gamblingmytime.ui.screens.BlockedScreen
import com.ayaan.gamblingmytime.ui.screens.CasinoLobbyScreen
import com.ayaan.gamblingmytime.ui.screens.DashboardScreen
import com.ayaan.gamblingmytime.ui.screens.OnboardingScreen

sealed class Destination(val route: String, val label: String) {
    data object Onboarding : Destination("onboarding", "Setup")
    data object Dashboard : Destination("dashboard", "Dashboard")
    data object AppPicker : Destination("app_picker", "Apps")
    data object CasinoLobby : Destination("casino_lobby", "Casino")
    data object Blocked : Destination("blocked", "Blocked")
}

val bottomBarDestinations = listOf(
    Destination.Dashboard,
    Destination.AppPicker,
    Destination.CasinoLobby
)

@Composable
fun GamblingMyTimeNavHost(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Destination.Dashboard.route
) {
    NavHost(navController = navController, startDestination = startDestination) {
        composable(Destination.Onboarding.route) {
            OnboardingScreen(
                onAllGranted = {
                    navController.navigate(Destination.Dashboard.route) {
                        popUpTo(Destination.Onboarding.route) { inclusive = true }
                    }
                }
            )
        }
        composable(Destination.Dashboard.route) {
            DashboardScreen(
                onNavigateToApps = { navController.navigate(Destination.AppPicker.route) },
                onNavigateToCasino = { navController.navigate(Destination.CasinoLobby.route) },
                onNavigateToBlocked = { navController.navigate(Destination.Blocked.route) }
            )
        }
        composable(Destination.AppPicker.route) {
            AppPickerScreen()
        }
        composable(Destination.CasinoLobby.route) {
            CasinoLobbyScreen()
        }
        composable(Destination.Blocked.route) {
            BlockedScreen(onDismiss = { navController.popBackStack() })
        }
    }
}
