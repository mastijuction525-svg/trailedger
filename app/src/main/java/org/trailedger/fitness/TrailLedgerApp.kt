package org.trailedger.fitness

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.map
import org.trailedger.core.database.AppDatabase
import org.trailedger.feature.history.HistoryScreen
import org.trailedger.feature.live.LiveScreen
import org.trailedger.feature.mapdata.MapDataScreen
import org.trailedger.feature.settings.SettingsScreen

private data class Destination(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
fun TrailLedgerApp() {
    val context = LocalContext.current
    val darkThemeFlow = remember {
        AppDatabase.get(context).settingsDao().observe().map { it?.darkTheme ?: true }
    }
    val darkTheme by darkThemeFlow.collectAsState(initial = true)

    TrailLedgerTheme(darkTheme = darkTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route
            val destinations = listOf(
                Destination("live", "Live", Icons.Filled.PlayArrow),
                Destination("history", "History", Icons.Filled.History),
                Destination("mapdata", "Map data", Icons.Filled.Map),
                Destination("settings", "Settings", Icons.Filled.Settings)
            )

            Scaffold(
                bottomBar = {
                    NavigationBar {
                        destinations.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = {
                                    if (currentRoute != item.route) {
                                        navController.navigate(item.route) {
                                            popUpTo("live") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }
            ) { padding ->
                NavHost(
                    navController = navController,
                    startDestination = "live",
                    modifier = Modifier.padding(padding)
                ) {
                    composable("live") { LiveScreen() }
                    composable("history") { HistoryScreen() }
                    composable("mapdata") { MapDataScreen() }
                    composable("settings") { SettingsScreen() }
                }
            }
        }
    }
}
