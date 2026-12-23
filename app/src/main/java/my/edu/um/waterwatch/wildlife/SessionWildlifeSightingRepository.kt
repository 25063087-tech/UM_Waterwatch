package my.edu.um.waterwatch.wildlife

import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.photos.PhotoRecord
import my.edu.um.waterwatch.core.photos.PhotoUploadQueue
import my.edu.um.waterwatch.core.photos.uploadingPhoto
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting
import javax.inject.Inject
import javax.inject.Singleton

/** Firestore for a user who may write, the in-memory mock otherwise. See [SessionObservationRepository]. */
@Singleton
class SessionWildlifeSightingRepository @Inject constructor(
    private val session: FirebaseSession,
    private val firestore: FirestoreWildlifeSightingRepository,
    private val local: InMemoryWildlifeSightingRepository,
    private val photos: PhotoUploadQueue,
) : WildlifeSightingRepository {
    override suspend fun submit(sighting: WildlifeSighting): SaveOutcome {
        val uid = session.writerUid ?: return local.submit(sighting)
        return photos.uploadingPhoto(PhotoRecord.SIGHTING, sighting.localId, uid, sighting.photoUri) {
            firestore.submit(sighting, uid)
        }
    }
}
