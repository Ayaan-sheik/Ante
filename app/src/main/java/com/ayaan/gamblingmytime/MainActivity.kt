package com.ayaan.gamblingmytime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.tracking.MidnightAlarmScheduler
import com.ayaan.gamblingmytime.tracking.PermissionChecker
import com.ayaan.gamblingmytime.tracking.UsageTrackingService
import com.ayaan.gamblingmytime.ui.nav.Destination
import com.ayaan.gamblingmytime.ui.nav.AnteNavHost
import com.ayaan.gamblingmytime.ui.nav.bottomBarDestinations
import com.ayaan.gamblingmytime.ui.theme.AnteTheme
import com.ayaan.gamblingmytime.ui.theme.AnteThemeMode
import kotlinx.coroutines.delay
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppContainer.init(applicationContext)
        if (PermissionChecker.hasAllEnforcementPermissions(applicationContext)) {
            UsageTrackingService.start(applicationContext)
        }
        lifecycleScope.launch { MidnightAlarmScheduler.scheduleNext(applicationContext) }
        enableEdgeToEdge()
        // Land on Onboarding whenever any enforcement permission is missing; the screen re-checks
        // on every resume and auto-navigates to the Dashboard once everything is granted.
        val startDestination = if (PermissionChecker.hasAllEnforcementPermissions(applicationContext)) {
            Destination.Dashboard.route
        } else {
            Destination.Onboarding.route
        }
        setContent {
            val themeMode by AppContainer.settingsStore().themeMode.collectAsState(
                initial = AnteThemeMode.CAPPUCCINO
            )
            AnteTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AnteApp(
                        startDestination = startDestination
                    )
                }
            }
        }
    }
}

@Composable
fun AnteApp(
    startDestination: String = Destination.Dashboard.route
) {
    val navController = rememberNavController()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination
    val policy by AppContainer.database().policyDao().observeGlobalPolicy().collectAsState(initial = null)

    // Permission state can change outside this process. Gate Ante's own UI continuously instead
    // of trusting onboarding state captured at launch.
    LaunchedEffect(navController) {
        while (true) {
            if (!PermissionChecker.hasAllEnforcementPermissions(AppContainer.appContext()) &&
                navController.currentDestination?.route != Destination.Onboarding.route
            ) {
                navController.navigate(Destination.Onboarding.route) {
                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                    launchSingleTop = true
                }
            }
            delay(1_000L)
        }
    }
    LaunchedEffect(policy?.clockTrusted, currentRoute?.route) {
        if (policy?.clockTrusted == false &&
            currentRoute?.route != Destination.Onboarding.route &&
            currentRoute?.route != Destination.Protection.route
        ) {
            navController.navigate(Destination.Protection.route) { launchSingleTop = true }
        }
    }

    val navigatePrimary: (Destination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val showPrimaryNavigation = bottomBarDestinations.any { destination ->
        currentRoute?.hierarchy?.any { it.route == destination.route } == true
    } || currentRoute?.route == Destination.Settings.route

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp && showPrimaryNavigation
        if (useRail) {
            Row(Modifier.fillMaxSize()) {
                NavigationRail {
                    (bottomBarDestinations + Destination.Settings).forEach { destination ->
                        val icon = destinationIcon(destination)
                        NavigationRailItem(
                            selected = currentRoute?.hierarchy?.any { it.route == destination.route } == true,
                            onClick = { navigatePrimary(destination) },
                            icon = { Icon(icon, contentDescription = destination.label) },
                            label = { Text(destination.label) }
                        )
                    }
                }
                Surface(Modifier.weight(1f).fillMaxSize()) {
                    AnteNavHost(navController, startDestination)
                }
            }
        } else {
            Scaffold(
                bottomBar = {
                    if (showPrimaryNavigation && currentRoute?.route != Destination.Settings.route) {
                        NavigationBar {
                            bottomBarDestinations.forEach { destination ->
                                NavigationBarItem(
                                    selected = currentRoute?.hierarchy?.any { it.route == destination.route } == true,
                                    onClick = { navigatePrimary(destination) },
                                    icon = { Icon(destinationIcon(destination), contentDescription = destination.label) },
                                    label = { Text(destination.label) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Surface(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    AnteNavHost(navController = navController, startDestination = startDestination)
                }
            }
        }
    }
}

private fun destinationIcon(destination: Destination) = when (destination) {
    Destination.Dashboard -> Icons.Filled.Home
    Destination.AppPicker -> Icons.Filled.Apps
    Destination.CasinoLobby -> Icons.Filled.AccountBalance
    Destination.WagerHistory -> Icons.Filled.History
    Destination.Protection -> Icons.Filled.Shield
    Destination.Settings -> Icons.Filled.Settings
    else -> Icons.Filled.Home
}
