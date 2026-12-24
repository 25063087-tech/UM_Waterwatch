package my.edu.um.waterwatch.flags

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.core.data.AdminWrite
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.data.adminWrite
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.createOnce
import my.edu.um.waterwatch.core.firebase.decodeEach
import my.edu.um.waterwatch.core.firebase.schemaData
import my.edu.um.waterwatch.core.firebase.snapshotFlow
import my.edu.um.waterwatch.core.model.FlagDecision
import my.edu.um.waterwatch.core.model.FlagReason
import my.edu.um.waterwatch.core.model.FlagStatus
import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.core.model.ObservationFlag
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.ObservationCodec
import my.edu.um.waterwatch.core.model.firestore.ObservationFields
import my.edu.um.waterwatch.core.model.firestore.ObservationFlagCodec
import my.edu.um.waterwatch.core.model.firestore.ObservationFlagFields
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Reports about observations, and what admins decided (FR6.2). */
interface ObservationFlagRepository {
    /** Ids of the observations the signed-in user has flagged, including flags still waiting to sync. */
    fun observeMine(): Flow<Set<String>>

    /** Flags an observation once. Offline, the flag is queued like any other report (NFR2). */
    suspend fun flag(observationId: String, reason: FlagReason, note: String): SaveOutcome

    /** Admins only: every open flag and the latest reviewed ones, grouped by observation. */
    fun observeReviews(): Flow<List<FlagReview>>

    /**
     * Admins only: applies [decision] to the observation and records it on every flag in
     * [review], all or nothing.
     */
    suspend fun decide(review: FlagReview, decision: FlagStatus, note: String): AdminWrite
}

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreObservationFlagRepository @Inject constructor(
    private val session: FirebaseSession,
    private val clock: Clock,
) : ObservationFlagRepository {
    private val db get() = checkNotNull(session.firestore) { "Firebase is not configured in this build" }
    private val flags get() = db.collection(FirestoreCollections.OBSERVATION_FLAGS)
    private val observations get() = db.collection(FirestoreCollections.OBSERVATIONS)

    override fun observeMine(): Flow<Set<String>> = session.observeWriterUid().flatMapLatest { uid ->
        if (uid == null) return@flatMapLatest flowOf(emptySet())
        flags.whereEqualTo(ObservationFlagFields.REPORTER_UID, uid).snapshotFlow()
            .map { snapshot -> snapshot.decodeEach(ObservationFlagCodec).map { it.observationId }.toSet() }
    }

    override suspend fun flag(observationId: String, reason: FlagReason, note: String): SaveOutcome {
        val uid = checkNotNull(session.writerUid) { "Sign in with a verified UM email." }
        require(isFlagComplete(reason, note))
        val flag = ObservationFlag(observationId, uid, reason, note.trim().ifEmpty { null })
        return flags.document(flag.id).createOnce(
            data = ObservationFlagCodec.encode(flag, FieldValue.serverTimestamp()),
            ownerField = ObservationFlagFields.REPORTER_UID,
            ownerUid = uid,
        )
    }

    override fun observeReviews(): Flow<List<FlagReview>> {
        val open = flags.whereEqualTo(ObservationFlagFields.STATUS, FlagStatus.OPEN.wire)
        val recent = flags.orderBy(ObservationFlagFields.CREATED_AT, Query.Direction.DESCENDING).limit(RECENT_FLAGS)
        // An observation's answers never change, so each is read once per visit to the screen.
        val known = mutableMapOf<String, Observation?>()
        return combine(open.snapshotFlow(), recent.snapshotFlow()) { first, second ->
            first.decodeEach(ObservationFlagCodec) + second.decodeEach(ObservationFlagCodec)
        }.mapLatest { all ->
            all.map { it.observationId }.distinct().filterNot(known::containsKey).forEach { id ->
                val doc = observations.document(id).get().await()
                known[id] = if (doc.exists()) ObservationCodec.decodeOrNull(id, doc.schemaData()) else null
            }
            groupFlags(all, known)
        }
    }

    override suspend fun decide(review: FlagReview, decision: FlagStatus, note: String): AdminWrite = adminWrite {
        require(decision != FlagStatus.OPEN && note.trim().length <= FLAG_NOTE_LIMIT)
        val uid = session.writerUid
        if (uid == null || session.readingRole(uid, refresh = true) != UserRole.ADMIN.wire) {
            return@adminWrite AdminWrite.DENIED
        }
        val entry = FlagDecision(decision, uid, clock.instant(), note.trim().ifEmpty { null })
        val leaveOut = decision == FlagStatus.UPHELD
        val saved = db.runTransaction { transaction ->
            // Firestore needs every read before the first write.
            val target = observations.document(review.observationId)
            val observation = transaction.get(target)
            val unchanged = review.flags.all { shown ->
                val doc = transaction.get(flags.document(shown.id))
                doc.exists() && ObservationFlagCodec.decode(doc.id, doc.schemaData()).isUnchangedSince(shown)
            }
            if (!unchanged || (leaveOut && !observation.exists())) return@runTransaction false

            if (observation.exists() && (observation.getBoolean(ObservationFields.FLAGGED) ?: false) != leaveOut) {
                transaction.update(
                    target,
                    mapOf(
                        ObservationFields.FLAGGED to leaveOut,
                        ObservationFields.FLAG_REASON to if (leaveOut) storedFlagReason(review, note) else null,
                    ),
                )
            }
            review.flags.forEach { flag ->
                transaction.update(
                    flags.document(flag.id),
                    mapOf(
                        ObservationFlagFields.STATUS to decision.wire,
                        ObservationFlagFields.REVIEWS to
                            FieldValue.arrayUnion(ObservationFlagCodec.encodeDecision(entry)),
                        ObservationFlagFields.REVIEWED_AT to FieldValue.serverTimestamp(),
                    ),
                )
            }
            true
        }.await()
        if (saved) AdminWrite.SAVED else AdminWrite.CHANGED
    }

    private companion object {
        /** Reviewed flags are a record to look back on; the newest are enough for the screen. */
        const val RECENT_FLAGS = 100L
    }
}
