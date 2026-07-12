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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.tracking.MidnightAlarmScheduler
import com.ayaan.gamblingmytime.tracking.PermissionChecker
import com.ayaan.gamblingmytime.tracking.UsageTrackingService
import com.ayaan.gamblingmytime.ui.nav.Destination
import com.ayaan.gamblingmytime.ui.nav.GamblingMyTimeNavHost
import com.ayaan.gamblingmytime.ui.nav.bottomBarDestinations
import com.ayaan.gamblingmytime.ui.theme.GamblingMyTimeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppContainer.init(applicationContext)
        UsageTrackingService.start(applicationContext)
        MidnightAlarmScheduler.scheduleNext(applicationContext)
        enableEdgeToEdge()
        // Land on Onboarding whenever any enforcement permission is missing; the screen re-checks
        // on every resume and auto-navigates to the Dashboard once everything is granted.
        val startDestination = if (PermissionChecker.hasAllEnforcementPermissions(applicationContext)) {
            Destination.Dashboard.route
        } else {
            Destination.Onboarding.route
        }
        val deepLinkRoute = intent?.getStringExtra(EXTRA_NAVIGATE_TO)
        val deepLinkPackage = intent?.getStringExtra(EXTRA_NAVIGATE_PACKAGE)
        setContent {
            GamblingMyTimeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    GamblingMyTimeApp(
                        startDestination = startDestination,
                        deepLinkRoute = deepLinkRoute,
                        deepLinkPackage = deepLinkPackage
                    )
                }
            }
        }
    }

    companion object {
        /** Intent extra naming a [Destination] route to navigate to on launch — e.g. the low-time
         * overlay banner's "Feeling lucky?" button deep-links to [Destination.CasinoLobby]. */
        const val EXTRA_NAVIGATE_TO = "com.ayaan.gamblingmytime.NAVIGATE_TO"
        /** Optional companion extra: the monitored app package to preselect when [EXTRA_NAVIGATE_TO]
         * targets [Destination.CasinoLobby] (set by the low-time overlay banner). */
        const val EXTRA_NAVIGATE_PACKAGE = "com.ayaan.gamblingmytime.NAVIGATE_PACKAGE"
    }
}

@Composable
fun GamblingMyTimeApp(
    startDestination: String = Destination.Dashboard.route,
    deepLinkRoute: String? = null,
    deepLinkPackage: String? = null
) {
    val navController = rememberNavController()

    LaunchedEffect(deepLinkRoute, deepLinkPackage) {
        // Honor the deep link unless we're mid-onboarding — permissions come first.
        if (deepLinkRoute != null && startDestination != Destination.Onboarding.route) {
            val resolvedRoute = if (deepLinkRoute == Destination.CasinoLobby.BASE_ROUTE) {
                Destination.CasinoLobby.routeFor(deepLinkPackage)
            } else {
                deepLinkRoute
            }
            navController.navigate(resolvedRoute) { launchSingleTop = true }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination

    Scaffold(
        bottomBar = {
            // No bottom bar during onboarding — the rest of the app isn't usable yet anyway.
            if (currentRoute?.hierarchy?.any { it.route == Destination.Onboarding.route } != true) {
                NavigationBar {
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
        }
    ) { _ ->
        // Each destination screen owns its own Scaffold/padding, so the outer
        // padding value from this Scaffold is intentionally unused here.
        Surface(modifier = Modifier.fillMaxSize()) {
            GamblingMyTimeNavHost(navController = navController, startDestination = startDestination)
        }
    }
}
