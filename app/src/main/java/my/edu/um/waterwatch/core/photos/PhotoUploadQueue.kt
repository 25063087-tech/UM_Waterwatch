package my.edu.um.waterwatch.core.photos

import kotlinx.coroutines.CancellationException
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.IncidentFields
import my.edu.um.waterwatch.core.model.firestore.ObservationFields
import my.edu.um.waterwatch.core.model.firestore.SightingFields

/** The kinds of report whose photo is uploaded, and where the link to it is stored. */
enum class PhotoRecord(val collection: String, val ownerField: String, val linkField: String) {
    OBSERVATION(FirestoreCollections.OBSERVATIONS, ObservationFields.UID, ObservationFields.PHOTO_URL),
    SIGHTING(FirestoreCollections.SIGHTINGS, SightingFields.UID, SightingFields.PHOTO_URL),
    INCIDENT(FirestoreCollections.INCIDENTS, IncidentFields.REPORTER_UID, IncidentFields.PHOTO_URL),
}

/**
 * Uploads report photos in the background and then stores the link in the report (NFR2).
 *
 * The report is always saved first and never waits for its photo.
 */
interface PhotoUploadQueue {
    /** Queues the photo at [keptUri] (from [PhotoStore.keep]). Queueing the same report again does nothing. */
    suspend fun add(record: PhotoRecord, reportId: String, uid: String, keptUri: String)

    /** Drops a queued upload, for a report that could not be saved. The photo itself is kept. */
    suspend fun cancel(record: PhotoRecord, reportId: String)
}

/**
 * Runs [save] with the report's photo queued for upload.
 *
 * The photo is queued before the save, because offline a save waits a few seconds and
 * the app may be closed in that time. The upload itself starts by checking that the
 * report reached the server. A failed save drops the upload; the photo stays in the
 * form for the next try. A photo that cannot be queued never stops the report.
 */
suspend fun <T> PhotoUploadQueue.uploadingPhoto(
    record: PhotoRecord,
    reportId: String,
    uid: String,
    keptUri: String?,
    save: suspend () -> T,
): T {
    if (keptUri == null) return save()
    ignoringFailure { add(record, reportId, uid, keptUri) }
    return try {
        save()
    } catch (error: CancellationException) {
        // The screen was closed. Firestore still has the write, so the upload goes on too.
        throw error
    } catch (error: Exception) {
        ignoringFailure { cancel(record, reportId) }
        throw error
    }
}

private suspend fun ignoringFailure(block: suspend () -> Unit) {
    try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        // The report matters more than its photo.
    }
}
