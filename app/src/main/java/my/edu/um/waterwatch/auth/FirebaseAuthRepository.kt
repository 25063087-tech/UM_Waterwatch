package my.edu.um.waterwatch.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.model.UmEmail
import my.edu.um.waterwatch.core.notifications.AlertSubscriptions
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [AuthRepository] on the app's one FirebaseAuth instance, from [FirebaseSession].
 *
 * Firebase keeps the signed-in session on the device, so reopening the app
 * restores it without asking for the password again.
 */
@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val session: FirebaseSession,
    private val alerts: AlertSubscriptions,
) : AuthRepository {

    override val authState: Flow<AuthState>
        get() {
            val users = session.observeUser() ?: return flowOf(AuthState.Unavailable)
            return users
                .map(::toAuthState)
                .onStart { emit(AuthState.Loading) }
                .distinctUntilChanged()
        }

    override suspend fun signIn(email: String, password: String): AuthResult<Unit> {
        val auth = session.auth ?: return AuthResult.Failure(AuthError.NotAvailable)
        val normalized = UmEmail.normalize(email)
        if (!UmEmail.isAllowed(normalized)) return AuthResult.Failure(AuthError.NotUmEmail)
        return firebaseCall {
            auth.signInWithEmailAndPassword(normalized, password).await()
        }
    }

    override suspend fun createAccount(email: String, password: String): AuthResult<NewAccount> {
        val auth = session.auth ?: return AuthResult.Failure(AuthError.NotAvailable)
        val normalized = UmEmail.normalize(email)
        if (!UmEmail.isAllowed(normalized)) return AuthResult.Failure(AuthError.NotUmEmail)
        return firebaseCall {
            val user = checkNotNull(auth.createUserWithEmailAndPassword(normalized, password).await().user)
            NewAccount(uid = user.uid, email = user.email ?: normalized)
        }
    }

    override suspend fun sendVerificationEmail(): AuthResult<Unit> {
        val user = session.auth?.currentUser ?: return AuthResult.Failure(AuthError.NotAvailable)
        return firebaseCall { user.sendEmailVerification().await() }
    }

    override suspend fun sendPasswordReset(email: String): AuthResult<Unit> {
        val auth = session.auth ?: return AuthResult.Failure(AuthError.NotAvailable)
        val normalized = UmEmail.normalize(email)
        if (!UmEmail.isAllowed(normalized)) return AuthResult.Failure(AuthError.NotUmEmail)
        return firebaseCall { auth.sendPasswordResetEmail(normalized).await() }
    }

    override suspend fun refreshVerification(): Boolean {
        val user = session.auth?.currentUser ?: return false
        try {
            user.reload().await()
            if (session.canWrite(user)) {
                // The cached ID token still says email_verified = false, and that is what
                // the security rules read. Refreshing it fires the ID token listener.
                user.getIdToken(true).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline or the account was deleted; keep the current state.
        }
        session.notifyUserReloaded()
        return session.auth?.currentUser?.let(session::canWrite) == true
    }

    override fun signOut() {
        alerts.detach()
        session.auth?.signOut()
    }

    private suspend fun <T> firebaseCall(block: suspend () -> T): AuthResult<T> =
        try {
            AuthResult.Success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthResult.Failure(e.toAuthError())
        }
}

internal fun toAuthState(user: FirebaseUser?): AuthState {
    if (user == null) return AuthState.SignedOut
    val email = user.email.orEmpty()
    return when {
        !UmEmail.isAllowed(email) -> AuthState.NotUmAccount(email)
        !user.isEmailVerified -> AuthState.NeedsVerification(email)
        else -> AuthState.SignedIn(uid = user.uid, email = email)
    }
}

/** Order matters: the weak-password and invalid-user exceptions extend the invalid-credentials one. */
internal fun Exception.toAuthError(): AuthError = when (this) {
    is FirebaseAuthWeakPasswordException -> AuthError.WeakPassword
    is FirebaseAuthUserCollisionException -> AuthError.EmailAlreadyInUse
    is FirebaseAuthInvalidUserException -> AuthError.InvalidCredentials
    is FirebaseAuthInvalidCredentialsException ->
        if (errorCode == "ERROR_INVALID_EMAIL") AuthError.InvalidEmail else AuthError.InvalidCredentials
    is FirebaseNetworkException -> AuthError.Network
    is FirebaseTooManyRequestsException -> AuthError.TooManyRequests
    else -> AuthError.Unknown
}
