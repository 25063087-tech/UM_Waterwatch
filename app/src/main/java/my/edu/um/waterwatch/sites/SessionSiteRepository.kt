package my.edu.um.waterwatch.sites

import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.decodeEach
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.FirestoreTime
import my.edu.um.waterwatch.core.model.firestore.ObservationCodec
import my.edu.um.waterwatch.core.model.firestore.ObservationFields
import my.edu.um.waterwatch.core.model.firestore.SiteCodec
import my.edu.um.waterwatch.observe.InMemoryObservationRepository
import my.edu.um.waterwatch.observe.toStored
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sites from Firestore (`sites/{id}`) for a signed-in user, and the demo sites
 * otherwise: the security rules refuse signed-out reads.
 *
 * Offline, Firestore answers from its cache, so sites seen before still load.
 */
@Singleton
class SessionSiteRepository @Inject constructor(
    private val session: FirebaseSession,
    private val demo: DemoSiteRepository,
    private val localObservations: InMemoryObservationRepository,
    private val clock: Clock,
) : SiteRepository {
    override suspend fun getSites(): List<ObservationSite> {
        val db = session.firestore
        if (db == null || session.writerUid == null) return demo.getSites()
        return db.collection(FirestoreCollections.SITES).get().await()
            .decodeEach(SiteCodec)
            .filter { it.active }
            .map(Site::toObservationSite)
    }

    override suspend fun getSitesWithConditions(): List<ObservationSite> {
        val now = clock.instant()
        val db = session.firestore
        if (db == null || session.writerUid == null) {
            return demo.getSites().assessedFrom(localObservations.submitted().map { it.toStored("local") }, now)
        }
        // One query for all sites. Filtering by flagged here would need another index.
        val recent = db.collection(FirestoreCollections.OBSERVATIONS)
            .whereGreaterThanOrEqualTo(
                ObservationFields.CREATED_AT,
                FirestoreTime.toFirestore(conditionWindowStart(now)),
            )
            .get().await().decodeEach(ObservationCodec)
        return getSites().assessedFrom(recent, now)
    }
}

internal fun Site.toObservationSite(): ObservationSite =
    ObservationSite(id = id, name = name, position = position, condition = condition, demo = demo)
