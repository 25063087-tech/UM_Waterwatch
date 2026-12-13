package my.edu.um.waterwatch.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import my.edu.um.waterwatch.events.EventsScreen
import my.edu.um.waterwatch.observe.ObservationScreen
import my.edu.um.waterwatch.observe.ObservationViewModel
import my.edu.um.waterwatch.profile.PersonalActivityScreen
import my.edu.um.waterwatch.sites.map.MapScreen
import my.edu.um.waterwatch.wildlife.WildlifeSightingScreen
import my.edu.um.waterwatch.wildlife.toSharedLocation

/** Screens inside the Log tab. The tab opens the observation form first. */
object LogRoutes {
    const val OBSERVATION = "log/observation"
    const val WILDLIFE = "log/wildlife"
}

@Composable
fun WaterWatchNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = TopLevelDestination.Map.route,
        modifier = modifier,
    ) {
        composable(TopLevelDestination.Map.route) {
            MapScreen()
        }
        navigation(route = TopLevelDestination.Log.route, startDestination = LogRoutes.OBSERVATION) {
            composable(LogRoutes.OBSERVATION) {
                ObservationScreen(
                    onReportWildlife = {
                        navController.navigate(LogRoutes.WILDLIFE) { launchSingleTop = true }
                    },
                )
            }
            composable(LogRoutes.WILDLIFE) { entry ->
                // The sighting reuses the observation page's location, so the user sets it once.
                // The wildlife form is only reachable from that page, so its entry is on the back stack.
                val observationEntry = remember(entry) { navController.getBackStackEntry(LogRoutes.OBSERVATION) }
                val observationViewModel: ObservationViewModel = hiltViewModel(observationEntry)
                val observationState by observationViewModel.uiState.collectAsState()
                WildlifeSightingScreen(
                    sharedLocation = observationState.toSharedLocation(),
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(TopLevelDestination.Events.route) {
            EventsScreen()
        }
        composable(TopLevelDestination.Me.route) {
            PersonalActivityScreen()
        }
    }
}
