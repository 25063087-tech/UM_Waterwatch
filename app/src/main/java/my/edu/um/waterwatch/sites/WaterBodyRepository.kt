package my.edu.um.waterwatch.sites

import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.decodeEach
import my.edu.um.waterwatch.core.model.WaterBody
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.WaterBodyCodec
import javax.inject.Inject
import javax.inject.Singleton

/** Data access for lakes and streams (`waterBodies/{id}`), whose outlines the map draws (FR4.1). */
interface WaterBodyRepository {
    /** Every water body. Bodies without an outline are included; the map skips them. */
    suspend fun getWaterBodies(): List<WaterBody>
}

/**
 * Water bodies from Firestore for a signed-in UM user.
 *
 * Signed out, in demo mode or without Firebase there are none: the demo sites are
 * not real places, so no outline is invented for them. Offline, Firestore answers
 * from its cache.
 */
@Singleton
class SessionWaterBodyRepository @Inject constructor(
    private val session: FirebaseSession,
) : WaterBodyRepository {
    override suspend fun getWaterBodies(): List<WaterBody> {
        val db = session.firestore
        if (db == null || session.writerUid == null) return emptyList()
        return db.collection(FirestoreCollections.WATER_BODIES).get().await().decodeEach(WaterBodyCodec)
    }
}
