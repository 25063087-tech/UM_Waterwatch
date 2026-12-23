package my.edu.um.waterwatch.incident

import kotlinx.coroutines.CancellationException
import my.edu.um.waterwatch.core.model.Incident
import my.edu.um.waterwatch.core.photos.PhotoRecord
import my.edu.um.waterwatch.core.photos.PhotoStore
import my.edu.um.waterwatch.core.photos.PhotoUploadQueue
import javax.inject.Inject

// WorkManagerPhotoUploadQueue uses one job per collection and report.
internal fun photoJob(id: String) = "photo-${PhotoRecord.INCIDENT.collection}-$id"

// Accept the thumbnail format returned by tools/drive-photos/Code.gs.
// A remote document must never make the app read a local file.
private val driveThumbnail = Regex("""https://drive\.google\.com/thumbnail\?id=[A-Za-z0-9_-]+(?:&sz=w[0-9]+)?""")

internal fun Incident.displayPhotoUrl(uid: String?): String? = photoUrl?.takeIf { url ->
    if (uid == null) demo && url.startsWith("content://") else driveThumbnail.matches(url)
}

internal class IncidentPhotos @Inject constructor(
    private val store: PhotoStore,
    private val uploads: PhotoUploadQueue,
) {
    // Queue before waiting for Firestore so an offline report can outlive the screen.
    // The shared worker checks the saved document and its owner before uploading.
    suspend fun save(report: Incident, pickedUri: String?, write: suspend () -> Receipt): Receipt {
        if (pickedUri == null) return write()
        val kept = tryPhoto { store.keep(pickedUri) } ?: return write().withoutPhoto()

        val queued = tryPhoto {
            uploads.add(PhotoRecord.INCIDENT, report.id, report.reporterUid, kept)
            true
        } ?: false
        if (!queued) {
            tryPhoto { store.discard(kept) }
            return write().withoutPhoto()
        }

        return try {
            write()
        } catch (error: CancellationException) {
            // Firestore keeps pending writes when the screen closes.
            throw error
        } catch (error: Exception) {
            tryPhoto { uploads.cancel(PhotoRecord.INCIDENT, report.id) }
            tryPhoto { store.discard(kept) }
            throw error
        }
    }

    private fun Receipt.withoutPhoto() =
        if (pending) Receipt.QUEUED_WITHOUT_PHOTO else Receipt.CONFIRMED_WITHOUT_PHOTO

    // A photo failure must not prevent the report from being saved.
    private suspend fun <T> tryPhoto(action: suspend () -> T): T? = try {
        action()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }
}
