package my.edu.um.waterwatch.sites.page

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.decodeEach
import my.edu.um.waterwatch.core.firebase.schemaData
import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.StewardReading
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.FirestoreTime
import my.edu.um.waterwatch.core.model.firestore.ObservationCodec
import my.edu.um.waterwatch.core.model.firestore.ObservationFields
import my.edu.um.waterwatch.core.model.firestore.SiteCodec
import my.edu.um.waterwatch.core.model.firestore.StewardReadingCodec
import my.edu.um.waterwatch.core.model.firestore.StewardReadingFields
import my.edu.um.waterwatch.core.model.firestore.WaterBodyCodec
import my.edu.um.waterwatch.observe.InMemoryObservationRepository
import my.edu.um.waterwatch.observe.toStored
import my.edu.um.waterwatch.sites.DemoSiteRepository
import my.edu.um.waterwatch.sites.assessedFrom
import my.edu.um.waterwatch.sites.readings.ReadingForm
import my.edu.um.waterwatch.sites.readings.canRecordReadings
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

internal data class SitePageData(
    val site: Site,
    val waterBody: String?,
    val weeks: List<WeekTrend>,
    val photos: List<String>,
    val readings: List<StewardReading>,
    val canRecord: Boolean = false,
    /** The newest ones, for reporting a problem (FR6.2). Null in demo mode, which has no server to report to. */
    val observations: List<Observation>? = null,
)

private const val RECENT_OBSERVATIONS = 10

internal enum class ReadingWrite { SAVED, QUEUED, DENIED }

internal class SitePageRepository @Inject constructor(
    private val session: FirebaseSession,
    private val demos: DemoSiteRepository,
    private val localObservations: InMemoryObservationRepository,
) {
    suspend fun load(siteId: String): SitePageData? {
        val now = Instant.now()
        val db = session.firestore
        val uid = session.writerUid
        if (db == null || uid == null) {
            val demo = demos.getSites().firstOrNull { it.id == siteId } ?: return null
            val local = localObservations.submitted().filter { it.siteId == siteId }
            val stored = local.map { it.toStored("local") }
            return SitePageData(
                site = Site(demo.id, demo.name, "", demo.position, demo = true).assessedFrom(stored, now),
                waterBody = null,
                weeks = weeklyTrends(stored, now),
                photos = local.sortedByDescending { it.deviceTime }.mapNotNull { it.photoUri }.distinct().take(4),
                readings = emptyList(),
            )
        }

        val siteDoc = db.collection(FirestoreCollections.SITES).document(siteId).get().await()
        if (!siteDoc.exists()) return null
        val site = SiteCodec.decode(siteDoc.id, siteDoc.schemaData())
        if (!site.active) return null
        val waterBody = db.collection(FirestoreCollections.WATER_BODIES)
            .document(site.waterBodyId).get().await()
            .let { WaterBodyCodec.decodeOrNull(it.id, it.schemaData())?.name }

        val siteObservations = db.collection(FirestoreCollections.OBSERVATIONS)
            .whereEqualTo(ObservationFields.SITE_ID, siteId)
            .whereEqualTo(ObservationFields.FLAGGED, false)
            .orderBy(ObservationFields.CREATED_AT, Query.Direction.DESCENDING)
        val recent = siteObservations
            .whereGreaterThanOrEqualTo(ObservationFields.CREATED_AT, FirestoreTime.toFirestore(trendWindowStart(now)))
            .get().await().decodeEach(ObservationCodec)
        val readings = db.collection(FirestoreCollections.STEWARD_READINGS)
            .whereEqualTo(StewardReadingFields.SITE_ID, siteId)
            .orderBy(StewardReadingFields.CREATED_AT, Query.Direction.DESCENDING)
            .limit(10).get().await().decodeEach(StewardReadingCodec)
        val role = try {
            if (site.demo) null else withTimeout(3_000L) { session.readingRole(uid) }
        } catch (_: TimeoutCancellationException) {
            null
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        check(session.writerUid == uid) { "Firebase session changed" }
        return SitePageData(
            site = site.assessedFrom(recent, now),
            waterBody = waterBody,
            weeks = weeklyTrends(recent, now),
            photos = recent.mapNotNull(Observation::photoUrl).filter { it.startsWith("https://") }.distinct().take(4),
            readings = readings,
            canRecord = canRecordReadings(role),
            observations = recent.take(RECENT_OBSERVATIONS),
        )
    }

    suspend fun save(site: Site, form: ReadingForm): ReadingWrite {
        val db = session.firestore ?: return ReadingWrite.DENIED
        val uid = session.writerUid ?: return ReadingWrite.DENIED
        val reading = form.toReading(UUID.randomUUID().toString(), site.id, uid, Instant.now())
            ?: return ReadingWrite.DENIED
        if (site.demo || !site.active || !canRecordReadings(session.readingRole(uid, refresh = true))) {
            return ReadingWrite.DENIED
        }
        if (session.writerUid != uid) return ReadingWrite.DENIED
        val write = db.collection(FirestoreCollections.STEWARD_READINGS).document(reading.id)
            .set(StewardReadingCodec.encode(reading, FieldValue.serverTimestamp()))
        return try {
            withTimeout(5_000L) { write.await() }
            ReadingWrite.SAVED
        } catch (_: TimeoutCancellationException) {
            // The SDK still owns the pending write. Do not tell the user it was accepted by the server.
            ReadingWrite.QUEUED
        }
    }
}
