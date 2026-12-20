package my.edu.um.waterwatch.wildlife

import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.createOnce
import my.edu.um.waterwatch.core.firebase.decodeEach
import my.edu.um.waterwatch.core.firebase.snapshotFlow
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.SightingCodec
import my.edu.um.waterwatch.core.model.firestore.SightingFields
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting
import javax.inject.Inject
import javax.inject.Singleton

/** Wildlife sightings in Firestore (`sightings/{id}`, schema v1). See [SessionWildlifeSightingRepository]. */
@Singleton
class FirestoreWildlifeSightingRepository @Inject constructor(
    private val session: FirebaseSession,
) {
    /** Writes [sighting] as [uid], with its localId as the document id (NFR2). */
    suspend fun submit(sighting: WildlifeSighting, uid: String) {
        val db = checkNotNull(session.firestore) { "Firebase is not configured in this build" }
        db.collection(FirestoreCollections.SIGHTINGS)
            .document(sighting.localId)
            .createOnce(
                data = SightingCodec.encode(sighting.toStored(uid), FieldValue.serverTimestamp()),
                ownerField = SightingFields.UID,
                ownerUid = uid,
            )
    }

    /** [uid]'s sightings, oldest first, including ones not yet synced. */
    fun observeMine(uid: String): Flow<List<WildlifeSighting>> {
        val db = checkNotNull(session.firestore) { "Firebase is not configured in this build" }
        return db.collection(FirestoreCollections.SIGHTINGS)
            .whereEqualTo(SightingFields.UID, uid)
            .snapshotFlow()
            .map { snapshot ->
                snapshot.decodeEach(SightingCodec).sortedBy { it.deviceTime }.mapNotNull { it.toForm() }
            }
    }
}
