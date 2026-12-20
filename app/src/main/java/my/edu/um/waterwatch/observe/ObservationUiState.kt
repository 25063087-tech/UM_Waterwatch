package my.edu.um.waterwatch.observe

import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.location.GeoDistance
import my.edu.um.waterwatch.core.location.OffSitePolicy
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.sites.ObservationSite

/** Where the location step stands. */
sealed interface LocationStatus {
    /** Waiting for permission or for a fix. */
    data object Locating : LocationStatus

    data object PermissionDenied : LocationStatus

    /** Permission is granted but no fix was obtained, for example location is off. */
    data object Unavailable : LocationStatus

    /** A fix was obtained but there are no sites to log against. */
    data object SiteNotFound : LocationStatus

    data class Available(val coordinates: Coordinates) : LocationStatus
}

/** A site with its distance from the current fix. */
data class SiteOption(
    val site: ObservationSite,
    val distanceM: Double,
) {
    val isOffSite: Boolean get() = OffSitePolicy.isOffSite(distanceM)
}

/** Sites ordered from nearest to farthest from [origin]. */
fun rankSitesByDistance(
    origin: Coordinates,
    sites: List<ObservationSite>,
): List<SiteOption> = sites
    .map { SiteOption(it, GeoDistance.metresBetween(origin, it.position)) }
    .sortedBy { it.distanceM }

/** What to show after a successful submission. */
data class SubmissionReceipt(
    val localId: String,
    val siteName: String,
    val distanceM: Double,
    val offSite: Boolean,
    /** Whether the server has it, it is waiting on the phone, or it is demo-only. */
    val outcome: SaveOutcome,
)

sealed interface SubmissionState {
    data object Idle : SubmissionState

    data object Submitting : SubmissionState

    data class Success(val receipt: SubmissionReceipt) : SubmissionState

    data object Failed : SubmissionState
}

data class ObservationUiState(
    val form: ObservationForm = ObservationForm(),
    val locationStatus: LocationStatus = LocationStatus.Locating,
    val siteOptions: List<SiteOption> = emptyList(),
    val selectedSiteId: String? = null,
    val submission: SubmissionState = SubmissionState.Idle,
) {
    val selectedSite: SiteOption?
        get() = siteOptions.firstOrNull { it.site.id == selectedSiteId }

    /** True when a fix and a selected site exist, so distance can be stored. */
    val hasLocatedSite: Boolean
        get() = locationStatus is LocationStatus.Available && selectedSite != null

    val isSubmitting: Boolean
        get() = submission == SubmissionState.Submitting

    val canSubmit: Boolean
        get() = form.missingFields.isEmpty() && hasLocatedSite && !isSubmitting
}
