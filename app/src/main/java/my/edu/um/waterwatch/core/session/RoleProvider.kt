package my.edu.um.waterwatch.core.session

import kotlinx.coroutines.flow.Flow
import my.edu.um.waterwatch.core.model.UserRole

/**
 * The signed-in user's role (FR1.3).
 *
 * The role only decides what the app shows. The real limits are in firestore.rules,
 * which read the same custom claim on the server, so hiding a button here never
 * replaces a rule there.
 */
interface RoleProvider {
    /** The role now and whenever the user or their ID token changes. A member when nobody is signed in. */
    val role: Flow<UserRole>

    /**
     * Fetches a fresh ID token so a role changed on the server shows up without signing
     * out. Does nothing when nobody is signed in, and is skipped if it ran a few minutes ago.
     */
    suspend fun refresh()
}
