package my.edu.um.waterwatch.sites

import my.edu.um.waterwatch.core.model.Coordinates

/**
 * The fields of a site that the observation flow needs.
 *
 * This is not the Firestore document. Track 6 may store more fields.
 */
data class ObservationSite(
    val id: String,
    val name: String,
    val position: Coordinates,
)
