package my.edu.um.waterwatch.core.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.ui.graphics.vector.ImageVector
import my.edu.um.waterwatch.R

/**
 * Destinations shown in the bottom bar.
 *
 * Log opens the observation screen directly. There is no intermediate log hub;
 * the wildlife sighting form is opened from a button on the observation screen.
 */
enum class TopLevelDestination(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val route: String,
) {
    Map(
        labelRes = R.string.nav_map,
        icon = Icons.Filled.Place,
        route = "map",
    ),
    Log(
        labelRes = R.string.nav_log,
        icon = Icons.Filled.Edit,
        route = "log",
    ),
    Events(
        labelRes = R.string.nav_events,
        icon = Icons.Filled.DateRange,
        route = "events",
    ),
    Me(
        labelRes = R.string.nav_me,
        icon = Icons.Filled.Person,
        route = "me",
    ),
}
