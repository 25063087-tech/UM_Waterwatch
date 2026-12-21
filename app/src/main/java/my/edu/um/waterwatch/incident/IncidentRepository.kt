package my.edu.um.waterwatch.incident

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.SERVER_ACK_TIMEOUT_MS
import my.edu.um.waterwatch.core.firebase.schemaData
import my.edu.um.waterwatch.core.model.Incident
import my.edu.um.waterwatch.core.model.IncidentAssignee
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.IncidentCodec
import my.edu.um.waterwatch.core.model.firestore.IncidentFields
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

internal enum class Receipt { DEMO, QUEUED, CONFIRMED, PHOTO_NOT_QUEUED }

internal data class IncidentFeed(
    val reports: List<Incident> = emptyList(),
    val pending: Set<String> = emptySet(),
    val cached: Boolean = false,
)

@Singleton
internal class IncidentRepository @Inject constructor(
    private val session: FirebaseSession,
    private val clock: Clock,
    private val photos: IncidentPhotos,
) {
    private val demo = MutableStateFlow(IncidentFeed())
    private val collection get() = checkNotNull(session.firestore).collection(FirestoreCollections.INCIDENTS)

    fun reports(uid: String?, admin: Boolean): Flow<IncidentFeed> {
        if (uid == null) return demo
        demo.value = IncidentFeed() // Do not preserve guest photos across a sign-in.
        val query = if (admin) collection else collection.whereEqualTo(IncidentFields.REPORTER_UID, uid)
        return callbackFlow {
            val listener = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot != null && session.writerUid == uid) {
                    val cached = snapshot.metadata.isFromCache
                    val pending = mutableSetOf<String>()
                    val reports = snapshot.documents.mapNotNull { doc ->
                        val item = IncidentCodec.decodeOrNull(doc.id, doc.schemaData()) ?: return@mapNotNull null
                        if (!item.visibleTo(uid, admin, cached)) return@mapNotNull null
                        if (doc.metadata.hasPendingWrites()) pending += item.id
                        item
                    }.sortedByDescending { it.deviceTime }
                    trySend(IncidentFeed(reports, pending, cached))
                }
            }
            awaitClose { listener.remove() }
        }
    }

    suspend fun submit(form: IncidentForm, uid: String?): Receipt {
        check(session.writerUid == uid)
        val report = form.report(uid ?: "demo", clock.instant())
        if (uid == null) {
            val local = report.copy(demo = true, photoUrl = form.photoUri)
            demo.update { IncidentFeed(listOf(local) + it.reports.filterNot { old -> old.id == local.id }) }
            return Receipt.DEMO
        }
        val image = form.photoUri?.let { photos.prepare(form.id, it) }
        val write = try {
            check(session.writerUid == uid)
            collection.document(report.id).set(IncidentCodec.encode(report, FieldValue.serverTimestamp()))
        } catch (error: Exception) {
            image?.delete()
            throw error
        }
        write.addOnFailureListener { image?.delete() }
        // Keep the report even if WorkManager cannot accept the separate attachment.
        val queuedPhoto = image == null || photos.enqueue(uid, report.id)
        val confirmed = withTimeoutOrNull(SERVER_ACK_TIMEOUT_MS) {
            write.await()
            true
        } == true
        return when {
            !queuedPhoto -> Receipt.PHOTO_NOT_QUEUED
            confirmed -> Receipt.CONFIRMED
            else -> Receipt.QUEUED
        }
    }

    suspend fun advance(uid: String?, shown: Incident, team: IncidentAssignee) {
        if (uid == null) {
            // No Firebase app at all. A guest on a configured build has no admin option.
            check(session.auth == null && shown.demo)
            val entry = shown.nextEntry("demo-admin", UserRole.ADMIN.wire, team, clock.instant())
            val next = shown.copy(
                status = entry.status, assignedTo = team,
                history = shown.history + entry, statusUpdatedAt = entry.at,
            )
            demo.update { feed -> feed.copy(reports = feed.reports.map { if (it == shown) next else it }) }
            return
        }
        val role = session.readingRole(uid, refresh = true)
        check(session.writerUid == uid && isIncidentAdmin(role))
        val ref = collection.document(shown.id)
        val now = clock.instant()
        checkNotNull(session.firestore).runTransaction { transaction ->
            val current = IncidentCodec.decode(shown.id, transaction.get(ref).schemaData())
            check(current.status == shown.status && current.assignedTo == shown.assignedTo)
            val entry = current.nextEntry(uid, role, team, now)
            transaction.update(
                ref,
                mapOf(
                    IncidentFields.STATUS to entry.status.wire,
                    IncidentFields.ASSIGNED_TO to team.wire,
                    IncidentFields.HISTORY to FieldValue.arrayUnion(IncidentCodec.encodeHistoryEntry(entry)),
                    IncidentFields.STATUS_UPDATED_AT to FieldValue.serverTimestamp(),
                ),
            )
            true
        }.await()
    }
}
