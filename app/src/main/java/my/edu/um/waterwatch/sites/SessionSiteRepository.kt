package my.edu.um.waterwatch.sites

import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.decodeEach
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.SiteCodec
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
) : SiteRepository {
    override suspend fun getSites(): List<ObservationSite> {
        val db = session.firestore
        if (db == null || session.writerUid == null) return demo.getSites()
        return db.collection(FirestoreCollections.SITES).get().await()
            .decodeEach(SiteCodec)
            .filter { it.active }
            .map(Site::toObservationSite)
    }
}

internal fun Site.toObservationSite(): ObservationSite =
    ObservationSite(id = id, name = name, position = position, condition = condition, demo = demo)
