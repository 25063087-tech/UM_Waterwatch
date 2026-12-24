package my.edu.um.waterwatch.core.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import my.edu.um.waterwatch.auth.ui.NoAccessScreen
import my.edu.um.waterwatch.auth.ui.RoleManagementScreen
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.session.RequireRole
import my.edu.um.waterwatch.core.session.RoleViewModel
import my.edu.um.waterwatch.events.EventsScreen
import my.edu.um.waterwatch.flags.ui.FlagReviewScreen
import my.edu.um.waterwatch.incident.IncidentScreen
import my.edu.um.waterwatch.observe.ObservationScreen
import my.edu.um.waterwatch.observe.ObservationViewModel
import my.edu.um.waterwatch.profile.AdminActions
import my.edu.um.waterwatch.profile.PersonalActivityScreen
import my.edu.um.waterwatch.sites.admin.SiteAdminScreen
import my.edu.um.waterwatch.sites.map.MapScreen
import my.edu.um.waterwatch.sites.page.SITE_ID_ARG
import my.edu.um.waterwatch.sites.page.SitePageScreen
import my.edu.um.waterwatch.wildlife.WildlifeSightingScreen
import my.edu.um.waterwatch.wildlife.toSharedLocation

/** Screens inside the Log tab. The tab opens the observation form first. */
object LogRoutes {
    const val OBSERVATION = "log/observation"
    const val WILDLIFE = "log/wildlife"
}

internal const val INCIDENT_REPORT = "incident/report"
internal const val MAP_HOME = "map/home"
internal const val ME_HOME = "me/home"
internal const val ROLE_MANAGEMENT = "me/admin/roles"
internal const val SITE_MANAGEMENT = "me/admin/sites"
internal const val FLAG_REVIEW = "me/admin/flags"
internal const val SITE_PAGE = "map/site/{$SITE_ID_ARG}"

@Composable
fun WaterWatchNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    signedIn: Boolean = false,
    onRequestSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    NavHost(
        navController = navController,
        startDestination = TopLevelDestination.Map.route,
        modifier = modifier,
    ) {
        navigation(route = TopLevelDestination.Map.route, startDestination = MAP_HOME) {
            composable(MAP_HOME) {
                MapScreen(
                    onOpenSite = { siteId ->
                        navController.navigate("map/site/${Uri.encode(siteId)}") { launchSingleTop = true }
                    },
                    onReportIncident = {
                        navController.navigate(INCIDENT_REPORT) { launchSingleTop = true }
                    },
                )
            }
            composable(INCIDENT_REPORT) {
                IncidentScreen(onBack = { navController.popBackStack() })
            }
            composable(SITE_PAGE, arguments = listOf(navArgument(SITE_ID_ARG) { type = NavType.StringType })) {
                SitePageScreen(onBack = { navController.popBackStack() })
            }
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
        navigation(route = TopLevelDestination.Me.route, startDestination = ME_HOME) {
            composable(ME_HOME) {
                val roleViewModel: RoleViewModel = hiltViewModel()
                val role by roleViewModel.role.collectAsState()
                // Only an admin is offered these (FR1.3, TC-14). The server enforces it too.
                val open = { route: String -> navController.navigate(route) { launchSingleTop = true } }
                val admin = if (role == UserRole.ADMIN) {
                    AdminActions(
                        onManageRoles = { open(ROLE_MANAGEMENT) },
                        onManageSites = { open(SITE_MANAGEMENT) },
                        onReviewFlags = { open(FLAG_REVIEW) },
                    )
                } else {
                    null
                }
                PersonalActivityScreen(
                    signedIn = signedIn,
                    onRequestSignIn = onRequestSignIn,
                    onSignOut = onSignOut,
                    admin = admin,
                )
            }
            adminScreen(ROLE_MANAGEMENT, navController) { onBack -> RoleManagementScreen(onBack) }
            adminScreen(SITE_MANAGEMENT, navController) { onBack -> SiteAdminScreen(onBack) }
            adminScreen(FLAG_REVIEW, navController) { onBack -> FlagReviewScreen(onBack) }
        }
    }
}

/** A screen that shows its [content] only to an admin, even if the role changes while it is open. */
private fun NavGraphBuilder.adminScreen(
    route: String,
    navController: NavHostController,
    content: @Composable (onBack: () -> Unit) -> Unit,
) = composable(route) {
    val onBack: () -> Unit = { navController.popBackStack() }
    RequireRole(minimum = UserRole.ADMIN, fallback = { NoAccessScreen(onBack = onBack) }) { content(onBack) }
}
