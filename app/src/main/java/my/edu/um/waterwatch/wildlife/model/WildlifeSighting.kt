package my.edu.um.waterwatch.wildlife.model

import my.edu.um.waterwatch.core.model.Coordinates
import java.time.Instant

/**
 * A wildlife sighting ready to hand to
 * [my.edu.um.waterwatch.wildlife.WildlifeSightingRepository].
 *
 * This is a domain model, not a Firestore document. Track 6 owns the schema,
 * so field names and how the site, species and photo are referenced are decided
 * in the Firestore repository mapping, not here.
 *
 * @property localId Generated on the device. A retry after a failure reuses it,
 *   so the same sighting is not stored twice.
 * @property speciesId [WildlifeSpecies.id] of the selected option.
 * @property count Number of animals seen. Always at least 1.
 * @property photoUri The app's own copy of the picked photo, or the link to the
 *   uploaded photo for a record read back from Firestore.
 * @property location Site and fix, imported from the observation page.
 * @property waitingToSync True while the saved record is still on the phone and the
 *   server has not received it (NFR2). Only Firestore records can be waiting.
 * @property deviceTime Clock time on the device when the user submitted. This
 *   is never a server timestamp.
 */
data class WildlifeSighting(
    val localId: String,
    val speciesId: String,
    val count: Int,
    val photoUri: String?,
    val location: SightingLocation,
    val deviceTime: Instant,
    val waitingToSync: Boolean = false,
)

/**
 * Where a sighting was made. It uses the same fields as the FR2.1
 * observation, and the same values when both are logged from one visit.
 */
data class SightingLocation(
    val siteId: String,
    val userLocation: Coordinates,
    val distanceFromSiteM: Double,
    val offSiteFlag: Boolean,
)
