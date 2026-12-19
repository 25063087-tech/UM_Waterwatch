package my.edu.um.waterwatch.profile

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.awaitOrQueued
import my.edu.um.waterwatch.core.firebase.schemaData
import my.edu.um.waterwatch.core.firebase.snapshotFlow
import my.edu.um.waterwatch.core.model.AppLanguage
import my.edu.um.waterwatch.core.model.UserProfile
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.UserCodec
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [UserProfileRepository] on `users/{uid}`, through the app's one Firestore
 * instance from [FirebaseSession]. Writes made offline are queued (NFR2).
 */
@Singleton
class FirestoreUserProfileRepository @Inject constructor(
    private val session: FirebaseSession,
) : UserProfileRepository {

    override fun observeProfile(uid: String): Flow<UserProfile?> =
        document(uid).snapshotFlow().map { snapshot ->
            if (snapshot.exists()) UserCodec.decodeOrNull(snapshot.id, snapshot.schemaData()) else null
        }

    override suspend fun createProfile(uid: String, email: String, details: ProfileDetails) {
        val profile = newProfile(uid, email, details, deviceLanguage())
        document(uid).set(UserCodec.encode(profile, FieldValue.serverTimestamp())).awaitReportingDenial()
    }

    override suspend fun updateProfile(uid: String, details: ProfileDetails) {
        document(uid)
            .update(UserCodec.encodeProfileEdit(details.name, details.age, details.bio))
            .awaitReportingDenial()
    }

    /** Like awaitOrQueued, but a rules refusal becomes [ProfileWriteDeniedException]. */
    private suspend fun Task<Void>.awaitReportingDenial() {
        try {
            awaitOrQueued()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) throw ProfileWriteDeniedException(e)
            throw e
        }
    }

    private fun document(uid: String) =
        checkNotNull(session.firestore) { "Firebase is not configured in this build" }
            .collection(FirestoreCollections.USERS)
            .document(uid)

    private fun deviceLanguage(): AppLanguage =
        if (Locale.getDefault().language == "ms") AppLanguage.MALAY else AppLanguage.ENGLISH
}

/** A new profile as the security rules accept it: a member, real data, with the account's email. */
internal fun newProfile(uid: String, email: String, details: ProfileDetails, language: AppLanguage): UserProfile =
    UserProfile(
        uid = uid,
        email = email,
        name = details.name,
        age = details.age,
        bio = details.bio,
        role = UserRole.MEMBER,
        language = language,
        fcmToken = null,
        demo = false,
    )
