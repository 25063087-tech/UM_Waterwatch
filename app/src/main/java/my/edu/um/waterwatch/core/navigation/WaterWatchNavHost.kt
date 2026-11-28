package my.edu.um.waterwatch.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import my.edu.um.waterwatch.events.EventsScreen
import my.edu.um.waterwatch.observe.ObservationScreen
import my.edu.um.waterwatch.profile.PersonalActivityScreen
import my.edu.um.waterwatch.sites.map.MapScreen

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
        composable(TopLevelDestination.Log.route) {
            ObservationScreen()
        }
        composable(TopLevelDestination.Events.route) {
            EventsScreen()
        }
        composable(TopLevelDestination.Me.route) {
            PersonalActivityScreen()
        }
    }
}
