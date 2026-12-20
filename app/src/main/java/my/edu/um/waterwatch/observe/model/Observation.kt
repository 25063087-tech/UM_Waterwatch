package my.edu.um.waterwatch.observe.model

import my.edu.um.waterwatch.core.model.Coordinates
import java.time.Instant

/**
 * A water observation ready to hand to [my.edu.um.waterwatch.observe.ObservationRepository].
 *
 * This is a domain model, not the Firestore document. Track 6 owns the schema,
 * so field names, the site reference format and how the photo is linked are
 * decided in the Firestore repository mapping, not here.
 *
 * @property localId Generated on the device so a submission can be retried
 *   or queued without creating duplicates.
 * @property siteId Id of the selected site, as returned by the site repository.
 * @property userLocation The device fix used to calculate [distanceFromSiteM].
 * @property distanceFromSiteM Great-circle distance from [userLocation] to the site.
 * @property offSiteFlag True when [distanceFromSiteM] is above 100 m. See
 *   [my.edu.um.waterwatch.core.location.OffSitePolicy].
 * @property deviceTime Clock time on the device when the user submitted.
 *   This is never a server timestamp.
 * @property waitingToSync True while the saved record is still on the phone and the
 *   server has not received it (NFR2). Only Firestore records can be waiting.
 * @property photoUri Local content URI from the photo picker. Uploading it to
 *   Cloud Storage and storing the resulting reference is not implemented.
 */
data class Observation(
    val localId: String,
    val siteId: String,
    val checklist: WaterChecklist,
    val userLocation: Coordinates,
    val distanceFromSiteM: Double,
    val offSiteFlag: Boolean,
    val deviceTime: Instant,
    val note: String?,
    val photoUri: String?,
    val waitingToSync: Boolean = false,
)
