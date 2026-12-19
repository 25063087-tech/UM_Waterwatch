package my.edu.um.waterwatch.core.model

import java.time.Instant

/**
 * A registered person. Stored at `users/{uid}`.
 *
 * [role] mirrors the custom claim that Track 2's setRole function sets. Security
 * rules trust the claim, not this field. [email] is never included in exports (FR6.3).
 *
 * [age] and [bio] are shown and edited on the Me tab. Both are optional in storage
 * (profiles created before they existed, and the seed data, have neither); the
 * sign-up form always asks for an age.
 *
 * Personal counts for the Me tab (FR2.3) are not stored here. The app computes them
 * from the user's own observations and registrations, which also works offline.
 */
data class UserProfile(
    val uid: String,
    val email: String,
    val name: String = "",
    val age: Int? = null,
    val bio: String? = null,
    val role: UserRole = UserRole.MEMBER,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val fcmToken: String? = null,
    val createdAt: Instant? = null,
    val demo: Boolean = false,
)

enum class UserRole(override val wire: String) : WireEnum {
    MEMBER("member"),
    STEWARD("steward"),
    ADMIN("admin"),
}

enum class AppLanguage(override val wire: String) : WireEnum {
    ENGLISH("en"),
    MALAY("ms"),
}
