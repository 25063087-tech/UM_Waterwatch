package my.edu.um.waterwatch.wildlife

import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting
import javax.inject.Inject
import javax.inject.Singleton

/** Firestore for a user who may write, the in-memory mock otherwise. See [SessionObservationRepository]. */
@Singleton
class SessionWildlifeSightingRepository @Inject constructor(
    private val session: FirebaseSession,
    private val firestore: FirestoreWildlifeSightingRepository,
    private val local: InMemoryWildlifeSightingRepository,
) : WildlifeSightingRepository {
    override suspend fun submit(sighting: WildlifeSighting): SaveOutcome {
        val uid = session.writerUid
        return if (uid != null) firestore.submit(sighting, uid) else local.submit(sighting)
    }
}
