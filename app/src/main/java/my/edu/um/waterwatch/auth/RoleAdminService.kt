package my.edu.um.waterwatch.auth

import my.edu.um.waterwatch.core.model.UserRole
import javax.inject.Inject

enum class RoleChangeError {
    /** No user has signed up with that email. */
    NotFound,

    /** The server refused: the caller is not an admin. */
    PermissionDenied,
    Network,

    /** The server side (Track 2's setRole function) is not there yet. */
    NotAvailable,
    Unknown,
}

sealed interface RoleChangeResult {
    data object Success : RoleChangeResult
    data class Failure(val error: RoleChangeError) : RoleChangeResult
}

/**
 * Changes another user's role (FR1.3). Only an admin may do it, and the server decides:
 * the function sets the `role` custom claim and `users/{uid}.role`.
 *
 * Proposed contract for Track 2's `setRole` callable function:
 * - input `{ email: string, role: "member" | "steward" }`
 * - success `{ uid: string, role: string }`
 * - errors `permission-denied` (caller is not an admin), `not-found` (no such user),
 *   `invalid-argument` (bad email or role)
 */
interface RoleAdminService {
    suspend fun setRole(email: String, role: UserRole): RoleChangeResult
}

/**
 * Placeholder until `setRole` exists. It changes nothing and says so, so the screen never
 * reports a promotion that did not happen.
 */
class StubRoleAdminService @Inject constructor() : RoleAdminService {
    override suspend fun setRole(email: String, role: UserRole): RoleChangeResult =
        RoleChangeResult.Failure(RoleChangeError.NotAvailable)
}
