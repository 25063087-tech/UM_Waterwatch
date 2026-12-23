package my.edu.um.waterwatch.profile

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.decodeEach
import my.edu.um.waterwatch.core.firebase.snapshotFlow
import my.edu.um.waterwatch.core.model.EventType
import my.edu.um.waterwatch.core.model.firestore.EventFields
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.RegistrationCodec
import my.edu.um.waterwatch.core.model.firestore.RegistrationFields
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Me tab's "Clean-ups joined" (FR2.3): how many clean-up events the user has
 * registered for. Agreed 2026-12-20: a registration counts, check-in is not needed.
 *
 * Registrations are written by Track 4 at `events/{eventId}/registrations/{uid}`.
 * They are found with a collection-group query on `uid`, which firestore.rules and
 * firestore.indexes.json already allow. Talks and monitoring sessions do not count.
 */
@Singleton
class FirestoreCleanUpRepository @Inject constructor(
    private val session: FirebaseSession,
) {
    /**
     * [uid]'s clean-up count, updated live. Emits null when it cannot be read, for
     * example when the query is refused, so the Me tab shows "Not available yet"
     * instead of a wrong number, and the rest of the tab keeps working.
     */
    fun observeCleanUpsJoined(uid: String): Flow<Int?> {
        val db = session.firestore ?: return flowOf(null)
        val registeredEventIds = db.collectionGroup(FirestoreCollections.REGISTRATIONS)
            .whereEqualTo(RegistrationFields.UID, uid)
            .snapshotFlow()
            .map { snapshot -> snapshot.decodeEach(RegistrationCodec).map { it.eventId } }
        val cleanUpEventIds = db.collection(FirestoreCollections.EVENTS)
            .whereEqualTo(EventFields.TYPE, EventType.CLEANUP.wire)
            .snapshotFlow()
            .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
        return combine(registeredEventIds, cleanUpEventIds) { registered, cleanUps ->
            countCleanUpsJoined(registered, cleanUps) as Int?
        }.catch { emit(null) }
    }
}

/**
 * The number of different clean-up events among [registeredEventIds]. An event
 * that is not a clean-up, or no longer exists, is not counted.
 */
internal fun countCleanUpsJoined(registeredEventIds: Collection<String>, cleanUpEventIds: Set<String>): Int =
    registeredEventIds.toSet().count { it in cleanUpEventIds }
