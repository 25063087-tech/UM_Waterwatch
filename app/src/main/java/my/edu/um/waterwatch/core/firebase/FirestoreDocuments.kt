package my.edu.um.waterwatch.core.firebase

import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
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
suspend fun Task<Void>.awaitOrQueued() {
    try {
        withTimeout(SERVER_ACK_TIMEOUT_MS) { await() }
    } catch (_: TimeoutCancellationException) {
        // Queued in the local cache; the SDK sends it when it can.
    }
}

/**
 * Emits the query's results now and on every change, including the user's own writes
 * that are still waiting to sync (NFR2). Ends with the error if the listener fails,
 * for example when the security rules refuse the query.
 */
fun Query.snapshotFlow(): Flow<QuerySnapshot> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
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

/** Decodes each document, skipping any that break the schema. */
fun <T> QuerySnapshot.decodeEach(decoder: DocumentDecoder<T>): List<T> =
    documents.mapNotNull { decoder.decodeOrNull(it.id, it.schemaData()) }
