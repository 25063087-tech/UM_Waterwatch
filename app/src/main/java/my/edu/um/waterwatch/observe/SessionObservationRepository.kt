package my.edu.um.waterwatch.observe

import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.photos.PhotoRecord
import my.edu.um.waterwatch.core.photos.PhotoUploadQueue
import my.edu.um.waterwatch.core.photos.uploadingPhoto
import my.edu.um.waterwatch.observe.model.Observation
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Saves to Firestore when someone who may write is signed in, and to the in-memory
 * mock otherwise. A photo saved to Firestore is uploaded in the background (NFR2).
 */
@Singleton
class SessionObservationRepository @Inject constructor(
    private val session: FirebaseSession,
    private val firestore: FirestoreObservationRepository,
    private val local: InMemoryObservationRepository,
    private val photos: PhotoUploadQueue,
) : ObservationRepository {
    override suspend fun submit(observation: Observation): SaveOutcome {
        val uid = session.writerUid ?: return local.submit(observation)
        return photos.uploadingPhoto(PhotoRecord.OBSERVATION, observation.localId, uid, observation.photoUri) {
            firestore.submit(observation, uid)
        }
    }
}
