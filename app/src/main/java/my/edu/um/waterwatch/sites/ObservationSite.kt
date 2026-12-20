package my.edu.um.waterwatch.sites

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.SiteCondition

/**
 * The fields of a site that the observation flow and the map need.
 *
 * This is not the Firestore document. Track 6 may store more fields.
 *
 * @property condition Written by the site condition function (Track 2). Sites it has
 *   not scored, and the demo sites, are [SiteCondition.NO_DATA].
 */
data class ObservationSite(
    val id: String,
    val name: String,
    val position: Coordinates,
    val condition: SiteCondition = SiteCondition.NO_DATA,
)
