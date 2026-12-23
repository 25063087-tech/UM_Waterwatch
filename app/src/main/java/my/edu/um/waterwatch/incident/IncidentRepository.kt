package my.edu.um.waterwatch.incident

import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.awaitOrQueued
import my.edu.um.waterwatch.core.firebase.decodeEachWithSyncState
import my.edu.um.waterwatch.core.firebase.schemaData
import my.edu.um.waterwatch.core.firebase.snapshotFlow
import my.edu.um.waterwatch.core.model.Incident
import my.edu.um.waterwatch.core.model.IncidentAssignee
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.IncidentCodec
import my.edu.um.waterwatch.core.model.firestore.IncidentFields
import my.edu.um.waterwatch.sites.ObservationSite
import my.edu.um.waterwatch.sites.SiteRepository
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

internal enum class Receipt(val pending: Boolean = false) {
    DEMO, QUEUED(true), CONFIRMED, CONFIRMED_WITHOUT_PHOTO, QUEUED_WITHOUT_PHOTO(true),
}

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
    private val sites: SiteRepository,
) {
    private val demo = MutableStateFlow(IncidentFeed())
    private val collection get() = checkNotNull(session.firestore).collection(FirestoreCollections.INCIDENTS)

    fun reports(uid: String?, admin: Boolean): Flow<IncidentFeed> {
        if (uid == null) return demo
        demo.value = IncidentFeed() // Do not preserve guest photos across a sign-in.
        val query = if (admin) collection else collection.whereEqualTo(IncidentFields.REPORTER_UID, uid)
        return query.snapshotFlow(includeSyncChanges = true)
            .filter { session.writerUid == uid }
            .map { snapshot ->
                val cached = snapshot.metadata.isFromCache
                val pending = mutableSetOf<String>()
                val reports = snapshot.decodeEachWithSyncState(IncidentCodec) { report, waiting ->
                    if (!report.visibleTo(uid, admin, cached)) return@decodeEachWithSyncState null
                    if (waiting) pending += report.id
                    report
                }
                IncidentFeed(reports.sortedByDescending { it.deviceTime }, pending, cached)
            }
    }

    suspend fun submit(form: IncidentForm, uid: String?): Receipt {
        check(session.writerUid == uid)
        val report = form.report(uid ?: "demo", clock.instant(), sitesForReport())
        check(session.writerUid == uid)
        if (uid == null) {
            val local = report.copy(demo = true, photoUrl = form.photoUri)
            demo.update { IncidentFeed(listOf(local) + it.reports.filterNot { old -> old.id == local.id }) }
            return Receipt.DEMO
        }
        return photos.save(report, form.photoUri) {
            check(session.writerUid == uid)
            val data = IncidentCodec.encode(report, FieldValue.serverTimestamp())
            val result = collection.document(report.id).set(data).awaitOrQueued()
            if (result == SaveOutcome.SAVED_TO_SERVER) Receipt.CONFIRMED else Receipt.QUEUED
        }
    }

    // Site association is optional. An offline user may have no cached sites yet.
    private suspend fun sitesForReport(): List<ObservationSite> = try {
        withTimeoutOrNull(3_000L) { sites.getSites() }.orEmpty()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        emptyList()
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
