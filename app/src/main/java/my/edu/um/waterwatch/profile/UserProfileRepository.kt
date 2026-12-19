package my.edu.um.waterwatch.profile

import kotlinx.coroutines.flow.Flow
import my.edu.um.waterwatch.core.model.UserProfile

/** What a user fills in about themselves: at sign-up, or later on the Me tab. */
data class ProfileDetails(
    val name: String,
    val age: Int?,
    val bio: String?,
)

/** The security rules refused a profile write (for example, rules on the server that are out of date). */
class ProfileWriteDeniedException(cause: Throwable? = null) : Exception("Profile write refused by the security rules", cause)

/**
 * The signed-in user's own profile at `users/{uid}` (docs/firestore-schema.md).
 *
 * The security rules let a user read and change only their own document, and
 * never its role or email.
 */
interface UserProfileRepository {
    /** Emits the profile now and on every change, or null when the document does not exist. */
    fun observeProfile(uid: String): Flow<UserProfile?>

    /**
     * Creates the profile, always as a member. Used at sign-up and to repair a missing profile.
     *
     * @throws ProfileWriteDeniedException when the security rules refuse it.
     */
    suspend fun createProfile(uid: String, email: String, details: ProfileDetails)

    /**
     * Changes name, age and bio of an existing profile. A null bio removes it.
     *
     * @throws ProfileWriteDeniedException when the security rules refuse it.
     */
    suspend fun updateProfile(uid: String, details: ProfileDetails)
}
