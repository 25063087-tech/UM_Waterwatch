package my.edu.um.waterwatch.wildlife

import my.edu.um.waterwatch.core.location.OffSitePolicy
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.observe.LocationStatus
import my.edu.um.waterwatch.observe.ObservationUiState
import my.edu.um.waterwatch.sites.ObservationSite

/**
 * The location a wildlife sighting uses. It is taken from the observation
 * page, so the user sets their location and site only once. A sighting passes
 * or fails the 100 m check exactly as the observation does.
 */
sealed interface SharedLocation {
    /** The observation page is still waiting for a fix. */
    data object Locating : SharedLocation

    /** The observation page has no usable fix or site (denied, unavailable, no sites). */
    data object Missing : SharedLocation

    data class Located(
        val site: ObservationSite,
        val userLocation: Coordinates,
        val distanceM: Double,
    ) : SharedLocation {
        /** Same rule as the observation: more than 100 m from the site. */
        val isOffSite: Boolean get() = OffSitePolicy.isOffSite(distanceM)
    }
}

/** The observation page's current location and site as a [SharedLocation]. */
fun ObservationUiState.toSharedLocation(): SharedLocation {
    val status = locationStatus
    val option = selectedSite
    return when {
        status is LocationStatus.Available && option != null ->
            SharedLocation.Located(option.site, status.coordinates, option.distanceM)
        status == LocationStatus.Locating -> SharedLocation.Locating
        else -> SharedLocation.Missing
    }
}
