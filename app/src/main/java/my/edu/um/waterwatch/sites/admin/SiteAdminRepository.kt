package my.edu.um.waterwatch.sites.admin

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.core.data.AdminWrite
import my.edu.um.waterwatch.core.data.adminWrite
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.decodeEach
import my.edu.um.waterwatch.core.firebase.schemaData
import my.edu.um.waterwatch.core.firebase.snapshotFlow
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.SiteCodec
import javax.inject.Inject
import javax.inject.Singleton

/** Sites as admins manage them (FR6.1). Everyone else reads sites through SiteRepository. */
interface SiteAdminRepository {
    /** Every site, hidden ones included, updated live. */
    fun observeSites(): Flow<List<Site>>

    /** Saves the fields that differ between [before], as the admin saw it, and [after]. */
    suspend fun save(before: Site, after: Site): AdminWrite
}

@Singleton
class FirestoreSiteAdminRepository @Inject constructor(
    private val session: FirebaseSession,
) : SiteAdminRepository {
    private val db get() = checkNotNull(session.firestore) { "Firebase is not configured in this build" }

    override fun observeSites(): Flow<List<Site>> =
        db.collection(FirestoreCollections.SITES).snapshotFlow().map { it.decodeEach(SiteCodec) }

    override suspend fun save(before: Site, after: Site): AdminWrite = adminWrite {
        val changes = changedFields(before, after)
        if (changes.isEmpty()) return@adminWrite AdminWrite.SAVED
        val uid = session.writerUid
        if (uid == null || session.readingRole(uid, refresh = true) != UserRole.ADMIN.wire) {
            return@adminWrite AdminWrite.DENIED
        }
        val ref = db.collection(FirestoreCollections.SITES).document(before.id)
        val saved = db.runTransaction { transaction ->
            val doc = transaction.get(ref)
            // Refuse rather than overwrite what another admin saved meanwhile.
            val unchanged = doc.exists() &&
                changedFields(before, SiteCodec.decode(doc.id, doc.schemaData())).isEmpty()
            if (unchanged) transaction.update(ref, changes)
            unchanged
        }.await()
        if (saved) AdminWrite.SAVED else AdminWrite.CHANGED
    }
}
