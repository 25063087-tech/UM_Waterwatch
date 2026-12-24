package my.edu.um.waterwatch.core.data

import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

/**
 * How an admin change ended. Admin changes are never queued offline: a queued one could
 * overwrite another admin's work, or be refused after the screen said it was saved.
 */
enum class AdminWrite {
    SAVED,

    /** Someone else changed it first. Nothing was written. */
    CHANGED,

    /** Not an admin, or the security rules refused. */
    DENIED,
    OFFLINE,
    FAILED,
}

/** Runs [write] and turns a Firestore error into the matching result. */
internal suspend fun adminWrite(write: suspend () -> AdminWrite): AdminWrite = try {
    write()
} catch (error: CancellationException) {
    throw error
} catch (error: Exception) {
    adminWriteFailure((error as? FirebaseFirestoreException)?.code?.name)
}

/** By the code's name, because the SDK's enum cannot be loaded in a unit test. */
internal fun adminWriteFailure(firestoreCode: String?): AdminWrite = when (firestoreCode) {
    "PERMISSION_DENIED" -> AdminWrite.DENIED
    "UNAVAILABLE", "DEADLINE_EXCEEDED" -> AdminWrite.OFFLINE
    "ABORTED" -> AdminWrite.CHANGED
    else -> AdminWrite.FAILED
}
