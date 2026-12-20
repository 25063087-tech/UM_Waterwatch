package my.edu.um.waterwatch.observe

import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.observe.model.Observation
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Saves to Firestore when someone who may write is signed in, and to the in-memory
 * mock otherwise. Until sign-in exists (Track 1) everything goes to the mock, as before.
 */
@Singleton
class SessionObservationRepository @Inject constructor(
    private val session: FirebaseSession,
    private val firestore: FirestoreObservationRepository,
    private val local: InMemoryObservationRepository,
) : ObservationRepository {
    override suspend fun submit(observation: Observation): SaveOutcome {
        val uid = session.writerUid
        return if (uid != null) firestore.submit(observation, uid) else local.submit(observation)
    }
}
