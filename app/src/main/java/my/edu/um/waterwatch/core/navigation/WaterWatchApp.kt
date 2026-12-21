package my.edu.um.waterwatch.core.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import my.edu.um.waterwatch.core.notifications.Alert
import my.edu.um.waterwatch.core.notifications.NotificationPermission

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
    pendingAlert: String? = null,
    onAlertHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    // Screens nested inside a tab (for example the wildlife form in Log) keep that tab selected.
    val currentRoute = backStackEntry?.destination?.hierarchy
        ?.map { it.route }
        ?.firstOrNull { route -> TopLevelDestination.entries.any { it.route == route } }

    // The payload can select a screen, never a Firestore document or an arbitrary route.
    LaunchedEffect(pendingAlert, signedIn) {
        if (pendingAlert == null) return@LaunchedEffect
        if (signedIn) {
            val target = when (pendingAlert) {
                Alert.EVENT.wire -> TopLevelDestination.Events.route
                Alert.INCIDENT.wire -> INCIDENT_ALL
                Alert.RESOLVED.wire -> INCIDENT_LIST
                else -> null
            }
            if (target != null) navController.navigate(target) {
                popUpTo(navController.graph.findStartDestination().id)
                launchSingleTop = true
            }
        }
        onAlertHandled()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            if (signedIn && (currentRoute == TopLevelDestination.Events.route ||
                    backStackEntry?.destination?.route?.startsWith("incident/") == true)
            ) {
                androidx.compose.foundation.layout.Box(Modifier.statusBarsPadding()) { NotificationPermission() }
            }
        },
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
