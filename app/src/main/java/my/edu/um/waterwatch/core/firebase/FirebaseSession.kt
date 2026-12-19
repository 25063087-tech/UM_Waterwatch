package my.edu.um.waterwatch.core.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.core.model.UmEmail
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firebase, when this build has it, and the user Firestore will accept writes from.
 *
 * Firebase is configured only when google-services.json was in the app module at
 * build time (it is not committed). Without it [firestore] and [auth] are null and
 * the repositories keep using their in-memory versions.
 *
 * The security rules (firestore.rules) refuse non-UM and unverified users. So the
 * repositories use Firestore only for a [writerUid]: a signed-in user with a
 * verified `@um.edu.my` or `@siswa.um.edu.my` email. Anyone else (signed out,
 * unverified, or demo mode) gets the in-memory data, exactly as before sign-in existed.
 */
@Singleton
class FirebaseSession @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val app: FirebaseApp? by lazy {
        FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(context)
    }

    /** Null when this build has no Firebase configuration. The single FirebaseAuth the app uses. */
    val auth: FirebaseAuth? get() = app?.let(FirebaseAuth::getInstance)

    /** Null when this build has no Firebase configuration. */
    val firestore: FirebaseFirestore? get() = app?.let(FirebaseFirestore::getInstance)

    /**
     * Signals that [FirebaseUser.reload] changed the current user in place. Firebase
     * fires no listener for a reload, so without this a newly verified email would
     * not reach [observeUser] until the next token refresh.
     */
    private val userReloads = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** The uid Firestore will accept writes from, or null. */
    val writerUid: String? get() = auth?.currentUser?.takeIf(::canWrite)?.uid

    /**
     * Emits the current user now and on sign-in, sign-out, ID token refresh and
     * [notifyUserReloaded]. The same FirebaseUser object may be emitted again with
     * changed fields, so map it to values before using distinctUntilChanged.
     */
    fun observeUser(): Flow<FirebaseUser?>? {
        val auth = auth ?: return null
        return callbackFlow {
            // The ID token listener also fires on token refresh, which is how a
            // verification picked up by refreshVerification() reaches Firestore users.
            val listener = FirebaseAuth.IdTokenListener { trySend(it.currentUser) }
            auth.addIdTokenListener(listener)
            val reloads = launch { userReloads.collect { trySend(auth.currentUser) } }
            awaitClose {
                reloads.cancel()
                auth.removeIdTokenListener(listener)
            }
        }
    }

    /** Call after [FirebaseUser.reload] so observers see the reloaded fields. */
    fun notifyUserReloaded() {
        userReloads.tryEmit(Unit)
    }

    /** Emits [writerUid] now and whenever the user signs in, out or verifies their email. */
    fun observeWriterUid(): Flow<String?> {
        val users = observeUser() ?: return flowOf(null)
        return users.map { it?.takeIf(::canWrite)?.uid }.distinctUntilChanged()
    }

    /** Uses the same verified UM identity and custom role claim as the reading rules. */
    suspend fun readingRole(uid: String, refresh: Boolean = false): String? {
        val user = auth?.currentUser ?: return null
        if (user.uid != uid || !canWrite(user)) return null
        val token = user.getIdToken(refresh).await()
        if (auth?.currentUser?.uid != uid) return null
        return token.claims["role"] as? String
    }

    /** Matches `isMember()` in firestore.rules: a verified email in a UM domain. */
    fun canWrite(user: FirebaseUser): Boolean = canWrite(user.email, user.isEmailVerified)

    companion object {
        /** The writer test on plain values, so it can be unit tested without Firebase. */
        fun canWrite(email: String?, emailVerified: Boolean): Boolean =
            emailVerified && UmEmail.isAllowed(email)
    }
}
