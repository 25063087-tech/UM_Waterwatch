package my.edu.um.waterwatch.auth

import kotlinx.coroutines.flow.Flow

/**
 * Who is using the app, as far as Firebase Authentication knows.
 *
 * Only [SignedIn] may use Firebase data: a verified `@um.edu.my` or
 * `@siswa.um.edu.my` account. It matches FirebaseSession.writerUid and
 * `isMember()` in firestore.rules.
 */
sealed interface AuthState {
    /** Firebase has not reported the saved session yet. */
    data object Loading : AuthState

    /** This build has no google-services.json, so sign-in is impossible. The app runs on demo data. */
    data object Unavailable : AuthState

    data object SignedOut : AuthState

    /** Signed in with a UM email that has not been verified yet. */
    data class NeedsVerification(val email: String) : AuthState

    /** Signed in with an email outside the UM domains (for example an account made outside the app). */
    data class NotUmAccount(val email: String) : AuthState

    data class SignedIn(val uid: String, val email: String) : AuthState
}

/** Why an authentication request failed, in terms the screens can explain. */
enum class AuthError {
    InvalidCredentials,
    EmailAlreadyInUse,
    WeakPassword,
    InvalidEmail,
    NotUmEmail,
    Network,
    TooManyRequests,
    NotAvailable,
    Unknown,
}

sealed interface AuthResult<out T> {
    data class Success<T>(val value: T) : AuthResult<T>
    data class Failure(val error: AuthError) : AuthResult<Nothing>
}

/** The account Firebase created at sign-up. */
data class NewAccount(val uid: String, val email: String)

/**
 * Data access for Firebase Authentication (email and password).
 *
 * Passwords go straight to Firebase Authentication. They are never stored by the
 * app or written to Firestore.
 */
interface AuthRepository {
    /** The current [AuthState] now and on every sign-in, sign-out, verification or token refresh. */
    val authState: Flow<AuthState>

    /** Signs in. Refuses non-UM emails before contacting Firebase. */
    suspend fun signIn(email: String, password: String): AuthResult<Unit>

    /** Creates the account and signs it in. Refuses non-UM emails before contacting Firebase. */
    suspend fun createAccount(email: String, password: String): AuthResult<NewAccount>

    /** Sends (or resends) the verification link to the signed-in user's email. */
    suspend fun sendVerificationEmail(): AuthResult<Unit>

    /**
     * FR1.2: sends a password reset link to a UM email. Refuses non-UM emails before
     * contacting Firebase.
     *
     * A failure with [AuthError.InvalidCredentials] means Firebase said no account has this
     * email. Firebase only says so when its email enumeration protection is off; with it on,
     * an unknown email looks like success.
     *
     * The default body keeps other implementations (for example fakes in tests) compiling.
     */
    suspend fun sendPasswordReset(email: String): AuthResult<Unit> = AuthResult.Failure(AuthError.NotAvailable)

    /**
     * Asks Firebase for the user's latest verification status. When the email has
     * just been verified, also refreshes the ID token so Firestore sees `email_verified`.
     *
     * @return true when the signed-in user is now verified.
     */
    suspend fun refreshVerification(): Boolean

    fun signOut()
}
