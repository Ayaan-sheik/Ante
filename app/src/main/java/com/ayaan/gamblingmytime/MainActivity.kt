package com.ayaan.gamblingmytime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.tracking.MidnightAlarmScheduler
import com.ayaan.gamblingmytime.tracking.UsageTrackingService
import com.ayaan.gamblingmytime.ui.nav.Destination
import com.ayaan.gamblingmytime.ui.nav.GamblingMyTimeNavHost
import com.ayaan.gamblingmytime.ui.nav.bottomBarDestinations
import com.ayaan.gamblingmytime.ui.theme.GamblingMyTimeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppContainer.init(applicationContext)
        // Usage Access / notification permission checks happen inside the service itself
        // (it degrades to a "grant permission" notification); full onboarding is Phase 3.
        UsageTrackingService.start(applicationContext)
        MidnightAlarmScheduler.scheduleNext(applicationContext)
        enableEdgeToEdge()
        setContent {
            GamblingMyTimeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    GamblingMyTimeApp()
                }
            }
        }
    }
}

@Composable
fun GamblingMyTimeApp() {
    val navController = rememberNavController()

    Scaffold(
        bottomBar = {
            NavigationBar {
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination

                bottomBarDestinations.forEach { destination ->
                    val icon = when (destination) {
                        Destination.Dashboard -> Icons.Filled.Home
                        Destination.AppPicker -> Icons.Filled.Apps
                        Destination.CasinoLobby -> Icons.Filled.AccountBalance
                        else -> Icons.Filled.Home
                    }
                    NavigationBarItem(
                        selected = currentRoute?.hierarchy?.any { it.route == destination.route } == true,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(icon, contentDescription = destination.label) },
                        label = { Text(destination.label) }
                    )
                }
            }
        }
    ) { _ ->
        // Each destination screen owns its own Scaffold/padding, so the outer
        // padding value from this Scaffold is intentionally unused here.
        Surface(modifier = Modifier.fillMaxSize()) {
            GamblingMyTimeNavHost(navController = navController)
        }
    }
}
