package my.edu.um.waterwatch.core.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firebase, when this build has it, and the user Firestore will accept writes from.
 *
 * Firebase is configured only when google-services.json was in the app module at
 * build time (it is not committed). Without it [firestore] is null and the
 * repositories keep using their in-memory versions.
 *
 * The security rules (firestore.rules) refuse signed-out users, and refuse writes
 * from an unverified or non-UM email. So the repositories use Firestore only for
 * a [writer]: a signed-in user with a verified email. Until sign-in (Track 1)
 * exists, that is nobody, and the app behaves exactly as before.
 */
@Singleton
class FirebaseSession @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val app: FirebaseApp? by lazy {
        FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(context)
    }

    private val auth: FirebaseAuth? get() = app?.let(FirebaseAuth::getInstance)

    /** Null when this build has no Firebase configuration. */
    val firestore: FirebaseFirestore? get() = app?.let(FirebaseFirestore::getInstance)

    /** The uid Firestore will accept writes from, or null. */
    val writerUid: String? get() = auth?.currentUser?.takeIf(::canWrite)?.uid

    /** Emits [writerUid] now and whenever the user signs in, out or verifies their email. */
    fun observeWriterUid(): Flow<String?> {
        val auth = auth ?: return flowOf(null)
        return callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.takeIf(::canWrite)?.uid) }
            auth.addAuthStateListener(listener)
            awaitClose { auth.removeAuthStateListener(listener) }
        }.distinctUntilChanged()
    }

    private fun canWrite(user: FirebaseUser): Boolean = user.isEmailVerified
}
