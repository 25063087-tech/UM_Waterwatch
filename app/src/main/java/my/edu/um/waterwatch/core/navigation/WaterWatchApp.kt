package my.edu.um.waterwatch.core.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

/**
 * The four tabs.
 *
 * @param signedIn True for a verified UM user (Firestore data); false in demo mode
 *   or without Firebase (on-device data).
 * @param onRequestSignIn Leaves demo mode for the login screen.
 * @param onSignOut Signs out; the app then shows the login screen.
 */
@Composable
fun WaterWatchApp(
    modifier: Modifier = Modifier,
    signedIn: Boolean = false,
    onRequestSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    // Screens nested inside a tab (for example the wildlife form in Log) keep that tab selected.
    val currentRoute = backStackEntry?.destination?.hierarchy
        ?.map { it.route }
        ?.firstOrNull { route -> TopLevelDestination.entries.any { it.route == route } }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            WaterWatchBottomBar(
                currentRoute = currentRoute,
                onDestinationSelected = { destination ->
                    navController.navigate(destination.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        },
    ) { innerPadding ->
        WaterWatchNavHost(
            navController = navController,
            signedIn = signedIn,
            onRequestSignIn = onRequestSignIn,
            onSignOut = onSignOut,
            modifier = Modifier.padding(innerPadding),
        )
    }
}
