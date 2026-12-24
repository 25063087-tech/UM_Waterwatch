package my.edu.um.waterwatch.auth

import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.UserFields
import javax.inject.Inject

enum class RoleChangeError {
    /** No user has signed up with that email. */
    NotFound,

    /** The caller is not an admin. */
    PermissionDenied,

    /** Nobody changes their own role, so an admin cannot lock everyone out by accident. */
    OwnRole,
    Network,

    /** This build has no Firebase, or nobody is signed in. */
    NotAvailable,
    Unknown,
}

sealed interface RoleChangeResult {
    data object Success : RoleChangeResult
    data class Failure(val error: RoleChangeError) : RoleChangeResult
}

/** Changes another user's role (FR1.3). Only an admin may do it, and the security rules decide. */
interface RoleAdminService {
    suspend fun setRole(email: String, role: UserRole): RoleChangeResult
}

/**
 * Writes `users/{uid}.role`. No Cloud Function is needed: firestore.rules accept the write
 * only from a verified admin, only on someone else's profile, and only for this field.
 */
class FirestoreRoleAdminService @Inject constructor(
    private val session: FirebaseSession,
) : RoleAdminService {
    override suspend fun setRole(email: String, role: UserRole): RoleChangeResult = try {
        val error = change(email, role)
        if (error == null) RoleChangeResult.Success else RoleChangeResult.Failure(error)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        RoleChangeResult.Failure(roleChangeError((error as? FirebaseFirestoreException)?.code?.name))
    }

    private suspend fun change(email: String, role: UserRole): RoleChangeError? {
        val db = session.firestore ?: return RoleChangeError.NotAvailable
        val uid = session.writerUid ?: return RoleChangeError.NotAvailable
        if (session.readingRole(uid, refresh = true) != UserRole.ADMIN.wire) return RoleChangeError.PermissionDenied

        // More than one only if an account was deleted and made again. The old uid can no
        // longer sign in, so giving its profile the same role is harmless.
        val profiles = db.collection(FirestoreCollections.USERS).whereEqualTo(UserFields.EMAIL, email)
            .get(Source.SERVER).await().documents.map { it.reference }
        roleChangeRefusal(uid, profiles.map { it.id })?.let { return it }

        // A transaction needs the server, so a change is never reported while only queued.
        db.runTransaction { transaction ->
            profiles.forEach { transaction.update(it, UserFields.ROLE, role.wire) }
            true
        }.await()
        return null
    }
}

/** Why the profiles found for an email cannot be changed by [callerUid], or null when they can. */
internal fun roleChangeRefusal(callerUid: String, foundUids: List<String>): RoleChangeError? = when {
    foundUids.isEmpty() -> RoleChangeError.NotFound
    callerUid in foundUids -> RoleChangeError.OwnRole
    else -> null
}

/** By the code's name, because the SDK's enum cannot be loaded in a unit test. */
internal fun roleChangeError(firestoreCode: String?): RoleChangeError = when (firestoreCode) {
    "PERMISSION_DENIED" -> RoleChangeError.PermissionDenied
    "UNAVAILABLE", "DEADLINE_EXCEEDED" -> RoleChangeError.Network
    else -> RoleChangeError.Unknown
}
