package my.edu.um.waterwatch.core.session

import my.edu.um.waterwatch.core.model.UserRole

/**
 * True when this role may use something that needs at least [minimum]:
 * an admin may do what a steward may, and a steward what a member may.
 */
fun UserRole.canActAs(minimum: UserRole): Boolean = rank >= minimum.rank

private val UserRole.rank: Int
    get() = when (this) {
        UserRole.MEMBER -> 0
        UserRole.STEWARD -> 1
        UserRole.ADMIN -> 2
    }

/**
 * The role stored in the user's profile. Anything missing or
 * unknown counts as a member, so a bad value can never unlock more.
 */
fun roleFromStored(role: String?): UserRole =
    UserRole.entries.firstOrNull { it.wire == role } ?: UserRole.MEMBER
