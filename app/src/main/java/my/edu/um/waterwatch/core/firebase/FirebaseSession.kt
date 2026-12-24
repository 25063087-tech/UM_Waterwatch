package my.edu.um.waterwatch.core.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import my.edu.um.waterwatch.core.model.UmEmail
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.UserFields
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

    /**
     * The role in `users/{uid}`, which is also what firestore.rules read (FR1.3). Null when
     * [uid] is not the verified UM user signed in now, or has no profile.
     *
     * @param refresh Ask the server and never the phone's cache; fails when offline.
     */
    suspend fun readingRole(uid: String, refresh: Boolean = false): String? {
        val db = firestore ?: return null
        if (writerUid != uid) return null
        val profile = db.collection(FirestoreCollections.USERS).document(uid)
            .get(if (refresh) Source.SERVER else Source.DEFAULT).await()
        return profile.getString(UserFields.ROLE).takeIf { writerUid == uid }
    }

    /**
     * [uid]'s role now and whenever an admin changes it. Null, so no extra rights, while it
     * is unknown: before it has loaded on a slow connection, or when it cannot be read.
     */
    fun observeRole(uid: String): Flow<String?> {
        val db = firestore ?: return flowOf(null)
        return db.collection(FirestoreCollections.USERS).document(uid).snapshotFlow()
            .map { it.getString(UserFields.ROLE) }
            .nullUntilKnown(ROLE_WAIT_MS)
    }

    /** Matches `isMember()` in firestore.rules: a verified email in a UM domain. */
    fun canWrite(user: FirebaseUser): Boolean = canWrite(user.email, user.isEmailVerified)

    companion object {
        private const val ROLE_WAIT_MS = 3_000L

        /** The writer test on plain values, so it can be unit tested without Firebase. */
        fun canWrite(email: String?, emailVerified: Boolean): Boolean =
            emailVerified && UmEmail.isAllowed(email)
    }
}

/**
 * These values, but null first when none arrives within [waitMs], and null when they fail,
 * so a screen never waits for them or breaks because of them.
 */
internal fun Flow<String?>.nullUntilKnown(waitMs: Long): Flow<String?> {
    val values = this
    return flow {
        emit(withTimeoutOrNull(waitMs) { values.firstOrNull() })
        emitAll(values)
    }.catch { emit(null) }.distinctUntilChanged()
}
