package tinkersnook.ukvehiclechecker.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

@Composable
fun AppNav(startVehicleId: String? = null, onStartHandled: () -> Unit = {}) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    LaunchedEffect(startVehicleId) {
        startVehicleId?.let {
            nav.navigate("overview/$it")
            onStartHandled()
        }
    }
    Scaffold(
        bottomBar = {
            if (route == "home" || route == "settings") {
                NavigationBar {
                    NavigationBarItem(
                        selected = route == "home",
                        onClick = { nav.navigate("home") { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true } },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text("Home") },
                    )
                    NavigationBarItem(
                        selected = route == "settings",
                        onClick = { nav.navigate("settings") { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true } },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Settings") },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            nav,
            startDestination = "home",
            modifier = Modifier.padding(padding),
            // The default is a 700 ms cross-fade, which makes switching screens feel slow.
            enterTransition = { fadeIn(tween(90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            composable("home") {
                HomeScreen(onOpenVehicle = { nav.navigate("overview/$it") }, onOpenDvsa = { nav.navigate("dvsa") }, onOpenScan = { nav.navigate("scan") }, onOpenDvla = { nav.navigate("dvla") })
            }
            composable("overview/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                OverviewScreen(
                    id = id,
                    onBack = { nav.popBackStack() },
                    onOpen = { nav.navigate("$it/$id") },
                )
            }
            composable("history/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                HistoryScreen(id = entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable("dates/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                DatesScreen(id = entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
            }
            val idArg = listOf(navArgument("id") { type = NavType.StringType })
            composable("faults/{id}", arguments = idArg) { e -> FaultsScreen(e.arguments?.getString("id").orEmpty()) { nav.popBackStack() } }
            composable("recalls/{id}", arguments = idArg) { e -> RecallsScreen(e.arguments?.getString("id").orEmpty()) { nav.popBackStack() } }
            composable("checklist/{id}", arguments = idArg) { e -> ChecklistScreen(e.arguments?.getString("id").orEmpty()) { nav.popBackStack() } }
            composable("ownership/{id}", arguments = idArg) { e -> OwnershipScreen(e.arguments?.getString("id").orEmpty()) { nav.popBackStack() } }
            composable("checks/{id}", arguments = idArg) { e -> PaidChecksScreen(e.arguments?.getString("id").orEmpty()) { nav.popBackStack() } }
            composable("settings") {
                SettingsScreen(
                    onOpenStorage = { nav.navigate("storage") },
                    onOpenAbout = { nav.navigate("about") },
                    onOpenDvsa = { nav.navigate("dvsa") },
                )
            }
            composable("scan") { ScanScreen(onBack = { nav.popBackStack() }) }
            composable("dvla") { DvlaDetailsScreen(onBack = { nav.popBackStack() }) }
            composable("dvsa") { DvsaDetailsScreen(onBack = { nav.popBackStack() }) }
            composable("storage") { StorageScreen(onBack = { nav.popBackStack() }) }
            composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
