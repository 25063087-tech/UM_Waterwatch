package my.edu.um.waterwatch.observe

import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.createOnce
import my.edu.um.waterwatch.core.firebase.decodeEachWithSyncState
import my.edu.um.waterwatch.core.firebase.snapshotFlow
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.ObservationCodec
import my.edu.um.waterwatch.core.model.firestore.ObservationFields
import my.edu.um.waterwatch.observe.model.Observation
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Observations in Firestore (`observations/{id}`, schema v1).
 *
 * Used through [SessionObservationRepository], which calls it only for a signed-in
 * user with a verified email; the security rules refuse anyone else.
 */
@Singleton
class FirestoreObservationRepository @Inject constructor(
    private val session: FirebaseSession,
) {
    /**
     * Writes [observation] as [uid]. The form's localId is the document id, so the
     * write is idempotent (NFR2). Offline, it returns once the write is queued.
     */
    suspend fun submit(observation: Observation, uid: String): SaveOutcome {
        val db = checkNotNull(session.firestore) { "Firebase is not configured in this build" }
        return db.collection(FirestoreCollections.OBSERVATIONS)
            .document(observation.localId)
            .createOnce(
                data = ObservationCodec.encode(observation.toStored(uid), FieldValue.serverTimestamp()),
                ownerField = ObservationFields.UID,
                ownerUid = uid,
            )
    }

    /**
     * [uid]'s observations, oldest first, including ones not yet synced. Each is
     * marked [Observation.waitingToSync] until the server has it, and the list is
     * emitted again when that changes.
     */
    fun observeMine(uid: String): Flow<List<Observation>> {
        val db = checkNotNull(session.firestore) { "Firebase is not configured in this build" }
        return db.collection(FirestoreCollections.OBSERVATIONS)
            .whereEqualTo(ObservationFields.UID, uid)
            .snapshotFlow(includeSyncChanges = true)
            .map { snapshot ->
                snapshot.decodeEachWithSyncState(ObservationCodec) { stored, waiting ->
                    stored.toForm().copy(waitingToSync = waiting)
                }
                    // Sorted by deviceTime: createdAt is null until a record syncs.
                    .sortedBy { it.deviceTime }
            }
    }
}
