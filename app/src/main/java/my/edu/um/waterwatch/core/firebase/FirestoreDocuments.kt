package my.edu.um.waterwatch.core.firebase

import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.model.firestore.DocumentDecoder

/**
 * The document's fields with Firestore timestamps turned into java.util.Date, which
 * is what the codecs in core/model/firestore read (docs/firestore-schema.md).
 */
fun DocumentSnapshot.schemaData(): Map<String, Any?> =
    data.orEmpty().mapValues { (_, value) -> value.withDates() }

private fun Any?.withDates(): Any? = when (this) {
    is Timestamp -> toDate()
    is Map<*, *> -> entries.associate { (key, value) -> key.toString() to value.withDates() }
    is List<*> -> map { it.withDates() }
    else -> this
}

/** How long a write waits for the server before it counts as queued offline. */
const val SERVER_ACK_TIMEOUT_MS = 5_000L

/**
 * Waits for a Firestore write, but not forever.
 *
 * The SDK applies a write to its local cache at once and sends it when the device
 * is online; the task completes only when the server answers. Offline that can be
 * hours, so after [SERVER_ACK_TIMEOUT_MS] the write is treated as saved and queued
 * (NFR2). A refusal that arrives in time, for example from the security rules,
 * is thrown to the caller.
 */
suspend fun Task<Void>.awaitOrQueued(): SaveOutcome = try {
    withTimeout(SERVER_ACK_TIMEOUT_MS) { await() }
    SaveOutcome.SAVED_TO_SERVER
} catch (_: TimeoutCancellationException) {
    // Queued in the local cache; the SDK sends it when it can.
    SaveOutcome.WAITING_TO_SYNC
}

/**
 * Creates the record at this device-generated id, once (NFR2).
 *
 * firestore.rules allow only a create on observations and sightings, so writing an
 * id that already exists is refused with PERMISSION_DENIED. That happens when an
 * earlier attempt reached the server but its answer was lost (the SDK resends the
 * write, or the user taps Retry). In that case the record is already saved, so a
 * refusal is treated as success when the server holds a document at this id owned
 * by [ownerUid]. Any other refusal, or a check that cannot reach the server, is
 * thrown to the caller.
 *
 * @param ownerField The field holding the writer's uid, for example `uid`.
 */
suspend fun DocumentReference.createOnce(data: Map<String, Any?>, ownerField: String, ownerUid: String): SaveOutcome {
    try {
        return set(data).awaitOrQueued()
    } catch (refusal: FirebaseFirestoreException) {
        if (refusal.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw refusal
        val stored = try {
            get(Source.SERVER).await()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            throw refusal
        }
        if (!isAlreadySavedBy(stored.exists(), stored.getString(ownerField), ownerUid)) throw refusal
        // Read from the server, so the record is confirmed there.
        return SaveOutcome.SAVED_TO_SERVER
    }
}

/** The decision in [createOnce], on plain values so it can be unit tested without Firebase. */
internal fun isAlreadySavedBy(exists: Boolean, storedOwner: String?, ownerUid: String): Boolean =
    exists && storedOwner == ownerUid

/**
 * Emits the query's results now and on every change, including the user's own writes
 * that are still waiting to sync (NFR2). Ends with the error if the listener fails,
 * for example when the security rules refuse the query.
 *
 * @param includeSyncChanges Also emit when only a document's sync state changes, for
 *   example when a write that was waiting on the phone reaches the server. Needed to
 *   keep a "waiting to sync" badge up to date.
 */
fun Query.snapshotFlow(includeSyncChanges: Boolean = false): Flow<QuerySnapshot> = callbackFlow {
    val changes = if (includeSyncChanges) MetadataChanges.INCLUDE else MetadataChanges.EXCLUDE
    val registration = addSnapshotListener(changes) { snapshot, error ->
        when {
            error != null -> close(error)
            snapshot != null -> trySend(snapshot)
        }
    }
    awaitClose { registration.remove() }
}

/**
 * Emits the document now and on every change, including the user's own pending
 * writes. Ends with the error if the listener fails, for example when the security
 * rules refuse the read.
 */
fun DocumentReference.snapshotFlow(): Flow<DocumentSnapshot> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        when {
            error != null -> close(error)
            snapshot != null -> trySend(snapshot)
        }
    }
    awaitClose { registration.remove() }
}

/**
 * Decodes each document with [transform], skipping any that break the schema. The
 * second argument says whether the document has a write still waiting on the phone.
 */
fun <T, R> QuerySnapshot.decodeEachWithSyncState(
    decoder: DocumentDecoder<T>,
    transform: (T, Boolean) -> R?,
): List<R> = documents.mapNotNull { document ->
    decoder.decodeOrNull(document.id, document.schemaData())
        ?.let { transform(it, document.metadata.hasPendingWrites()) }
}

/** Decodes each document, skipping any that break the schema. */
fun <T> QuerySnapshot.decodeEach(decoder: DocumentDecoder<T>): List<T> =
    documents.mapNotNull { decoder.decodeOrNull(it.id, it.schemaData()) }
