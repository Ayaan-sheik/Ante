package com.ayaan.gamblingmytime.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ayaan.gamblingmytime.ui.screens.AppPickerScreen
import com.ayaan.gamblingmytime.ui.screens.BlackjackScreen
import com.ayaan.gamblingmytime.ui.screens.BlockedScreen
import com.ayaan.gamblingmytime.ui.screens.CasinoLobbyScreen
import com.ayaan.gamblingmytime.ui.screens.CoinFlipScreen
import com.ayaan.gamblingmytime.ui.screens.DashboardScreen
import com.ayaan.gamblingmytime.ui.screens.OnboardingScreen
import com.ayaan.gamblingmytime.ui.screens.QuitterScreen
import com.ayaan.gamblingmytime.ui.screens.RouletteScreen
import com.ayaan.gamblingmytime.ui.screens.SettingsScreen
import com.ayaan.gamblingmytime.ui.screens.StatsScreen
import com.ayaan.gamblingmytime.ui.screens.WagerHistoryScreen

sealed class Destination(val route: String, val label: String) {
    data object Onboarding : Destination("onboarding", "Setup")
    data object Dashboard : Destination("dashboard", "Dashboard")
    data object AppPicker : Destination("app_picker", "Apps")
    data object CasinoLobby : Destination("casino_lobby?pkg={pkg}", "Casino") {
        const val BASE_ROUTE = "casino_lobby"
        const val ARG_PKG = "pkg"
        fun routeFor(packageName: String?): String =
            if (packageName != null) "$BASE_ROUTE?$ARG_PKG=$packageName" else BASE_ROUTE
    }
    data object Blocked : Destination("blocked", "Blocked")
    data object WagerHistory : Destination("wager_history", "History")
    data object Settings : Destination("settings", "Settings")
    data object Stats : Destination("stats", "Stats")
    data object Quitter : Destination("quitter", "Quitter?")

    data object Blackjack : Destination("blackjack/{pkg}", "Blackjack") {
        fun routeFor(packageName: String) = "blackjack/$packageName"
    }
    data object CoinFlip : Destination("coin_flip/{pkg}", "Coin Flip") {
        fun routeFor(packageName: String) = "coin_flip/$packageName"
    }
    data object Roulette : Destination("roulette/{pkg}", "Roulette") {
        fun routeFor(packageName: String) = "roulette/$packageName"
    }
}

val bottomBarDestinations = listOf(
    Destination.Dashboard,
    Destination.AppPicker,
    Destination.CasinoLobby
)

/** The route prefix used for bottom-nav "is this tab selected" matching (the lobby route carries an optional arg). */
fun destinationBaseRoute(destination: Destination): String = when (destination) {
    Destination.CasinoLobby -> Destination.CasinoLobby.BASE_ROUTE
    else -> destination.route
}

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
                onNavigateToCasino = { navController.navigate(Destination.CasinoLobby.BASE_ROUTE) },
                onNavigateToBlocked = { navController.navigate(Destination.Blocked.route) },
                onNavigateToHistory = { navController.navigate(Destination.WagerHistory.route) },
                onNavigateToStats = { navController.navigate(Destination.Stats.route) },
                onNavigateToSettings = { navController.navigate(Destination.Settings.route) }
            )
        }
        composable(Destination.Settings.route) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToStats = { navController.navigate(Destination.Stats.route) },
                onNavigateToQuitter = { navController.navigate(Destination.Quitter.route) }
            )
        }
        composable(Destination.Stats.route) {
            StatsScreen(onBack = { navController.popBackStack() })
        }
        composable(Destination.Quitter.route) {
            QuitterScreen(onBack = { navController.popBackStack() })
        }
        composable(Destination.AppPicker.route) {
            AppPickerScreen()
        }
        composable(
            route = Destination.CasinoLobby.route,
            arguments = listOf(navArgument(Destination.CasinoLobby.ARG_PKG) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            })
        ) { backStackEntry ->
            val preselectedPackage = backStackEntry.arguments?.getString(Destination.CasinoLobby.ARG_PKG)
            CasinoLobbyScreen(
                preselectedPackage = preselectedPackage,
                onPlayBlackjack = { pkg -> navController.navigate(Destination.Blackjack.routeFor(pkg)) },
                onPlayCoinFlip = { pkg -> navController.navigate(Destination.CoinFlip.routeFor(pkg)) },
                onPlayRoulette = { pkg -> navController.navigate(Destination.Roulette.routeFor(pkg)) }
            )
        }
        composable(
            route = Destination.Blackjack.route,
            arguments = listOf(navArgument("pkg") { type = NavType.StringType })
        ) { backStackEntry ->
            val pkg = backStackEntry.arguments?.getString("pkg").orEmpty()
            BlackjackScreen(
                packageName = pkg,
                onBackToDashboard = {
                    navController.navigate(Destination.Dashboard.route) {
                        popUpTo(Destination.Dashboard.route) { inclusive = true }
                    }
                },
                onExit = { navController.popBackStack() }
            )
        }
        composable(
            route = Destination.CoinFlip.route,
            arguments = listOf(navArgument("pkg") { type = NavType.StringType })
        ) { backStackEntry ->
            val pkg = backStackEntry.arguments?.getString("pkg").orEmpty()
            CoinFlipScreen(
                packageName = pkg,
                onBackToDashboard = {
                    navController.navigate(Destination.Dashboard.route) {
                        popUpTo(Destination.Dashboard.route) { inclusive = true }
                    }
                },
                onExit = { navController.popBackStack() }
            )
        }
        composable(
            route = Destination.Roulette.route,
            arguments = listOf(navArgument("pkg") { type = NavType.StringType })
        ) { backStackEntry ->
            val pkg = backStackEntry.arguments?.getString("pkg").orEmpty()
            RouletteScreen(
                packageName = pkg,
                onBackToDashboard = {
                    navController.navigate(Destination.Dashboard.route) {
                        popUpTo(Destination.Dashboard.route) { inclusive = true }
                    }
                },
                onExit = { navController.popBackStack() }
            )
        }
        composable(Destination.WagerHistory.route) {
            WagerHistoryScreen(onBack = { navController.popBackStack() })
        }
        composable(Destination.Blocked.route) {
            BlockedScreen(onDismiss = { navController.popBackStack() })
        }
    }
}
