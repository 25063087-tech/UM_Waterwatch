package my.edu.um.waterwatch.core.session

import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.model.UserRole
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [RoleProvider] that reads the `role` claim of the signed-in user's ID token through
 * [FirebaseSession.readingRole], the same verified-UM-user check the security rules use.
 */
@Singleton
class FirebaseRoleProvider @Inject constructor(
    private val session: FirebaseSession,
) : RoleProvider {
    @Volatile
    private var lastRefreshNanos: Long = 0L

    override val role: Flow<UserRole>
        get() = (session.observeUser() ?: flowOf<FirebaseUser?>(null))
            .map { user -> if (user == null) UserRole.MEMBER else roleFromClaim(readClaim(user.uid)) }
            .distinctUntilChanged()

    override suspend fun refresh() {
        val user = session.auth?.currentUser ?: return
        if (!session.canWrite(user)) return
        val now = System.nanoTime()
        if (lastRefreshNanos != 0L && now - lastRefreshNanos < REFRESH_INTERVAL_NANOS) return
        lastRefreshNanos = now
        try {
            // A new token fires the ID token listener, so [role] updates by itself.
            user.getIdToken(true).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline: keep the role from the cached token.
        }
    }

    private suspend fun readClaim(uid: String): String? = try {
        session.readingRole(uid)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val REFRESH_INTERVAL_NANOS = 10L * 60L * 1_000_000_000L
    }
}
